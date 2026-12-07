// lyric translation on demand, a port of sonara's LyricsTranslation (shared by the phone and the compose desktop):
// lines go to google translate in batches joined by numbered private-use markers, the answer is cut back at those
// markers, and the result is kept in a small cache so a song is only translated once per language

use std::collections::HashMap;
use std::io::{Read, Write};
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

use regex::Regex;
use ring::digest;
use serde::{Deserialize, Serialize};

const ENDPOINT: &str = "https://translate.googleapis.com/translate_a/single";
const INPUT_TOOLS_ENDPOINT: &str = "https://inputtools.google.com/request";
const CACHE_VERSION: u32 = 3;
const CACHE_DIRECTORY: &str = "lyrics_translation_v3";
const MAX_CACHE_BYTES: u64 = 2 * 1024 * 1024;
const MAX_BATCH_CHARS: usize = 3_500;
const MEMORY_ENTRIES: usize = 12;

/// the languages offered, the same short list the phone offers first
pub const LANGUAGES: [(&str, &str); 16] = [
    ("en", "English"),
    ("es", "Spanish"),
    ("fr", "French"),
    ("de", "German"),
    ("it", "Italian"),
    ("pt", "Portuguese"),
    ("hi", "Hindi"),
    ("ja", "Japanese"),
    ("ko", "Korean"),
    ("zh-CN", "Chinese (Simplified)"),
    ("zh-TW", "Chinese (Traditional)"),
    ("ru", "Russian"),
    ("ar", "Arabic"),
    ("tr", "Turkish"),
    ("id", "Indonesian"),
    ("nl", "Dutch"),
];

#[derive(Clone, Debug, PartialEq)]
pub enum Translation {
    /// one translation per line given, none for a blank line
    Translated { lines: Vec<Option<String>>, source_language: String },
    /// the song is already in the language asked for
    SameLanguage(String),
    Unavailable,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
struct Cached {
    version: u32,
    source_language: String,
    target_language: String,
    texts: Vec<String>,
}

struct Batch {
    slots: Vec<usize>,
    payload: String,
}

struct Answer {
    texts: Vec<String>,
    source_language: String,
    weight: usize,
}

fn memory() -> &'static Mutex<Vec<(String, Cached)>> {
    static MEMORY: OnceLock<Mutex<Vec<(String, Cached)>>> = OnceLock::new();
    MEMORY.get_or_init(|| Mutex::new(Vec::new()))
}

/// translates `lines` (a song's lyric lines in order) into `target`, such as "en" or "zh-TW"
pub async fn translate(http: &reqwest::Client, cache_dir: Option<PathBuf>, track_id: &str, lines: &[String], target: &str) -> Translation {
    let target = target.trim();
    let slots: Vec<(usize, String)> = lines.iter().enumerate().filter(|(_, t)| !t.trim().is_empty()).map(|(i, t)| (i, t.clone())).collect();
    if target.is_empty() || slots.is_empty() {
        return Translation::Unavailable;
    }
    let texts: Vec<String> = slots.iter().map(|(_, t)| t.clone()).collect();
    let key = cache_key(track_id, target, &texts);
    if let Some(c) = recall(&key, cache_dir.as_ref()) {
        if c.texts.len() == texts.len() {
            return finish(lines.len(), &slots, c.texts, &c.source_language, target);
        }
    }

    let batches = batches(&texts);
    let mut answers = Vec::new();
    for b in &batches {
        match request_batch(http, b, target, "auto").await {
            Some(a) => answers.push(a),
            None => return Translation::Unavailable,
        }
    }
    let source = dominant_language(&answers);
    if source.is_empty() {
        return Translation::Unavailable;
    }
    let mut translated: Vec<String> = answers.into_iter().flat_map(|a| a.texts).collect();
    if translated.len() != texts.len() {
        return Translation::Unavailable;
    }

    // google often leaves latin-script hindi, urdu or punjabi as it was; then the lines go to input tools for their
    // native script and are translated from that, kept only when it changes more of the song
    let total: usize = texts.iter().map(|t| t.chars().count()).sum();
    if !same_language(&source, target) && predominantly_latin(&texts) && unchanged_weight(&texts, &translated) * 3 >= total {
        if let Some(retried) = retry_native_script(http, &batches, &source, target).await {
            if retried.len() == texts.len() && unchanged_weight(&texts, &retried) < unchanged_weight(&texts, &translated) {
                translated = retried;
            }
        }
    }

    let entry = Cached { version: CACHE_VERSION, source_language: source.clone(), target_language: target.to_string(), texts: translated.clone() };
    remember(&key, entry, cache_dir.as_ref());
    finish(lines.len(), &slots, translated, &source, target)
}

fn finish(count: usize, slots: &[(usize, String)], texts: Vec<String>, source: &str, target: &str) -> Translation {
    if same_language(source, target) {
        return Translation::SameLanguage(source.to_string());
    }
    let mut lines = vec![None; count];
    for ((i, _), t) in slots.iter().zip(texts) {
        lines[*i] = Some(t);
    }
    Translation::Translated { lines, source_language: source.to_string() }
}

fn batches(texts: &[String]) -> Vec<Batch> {
    let mut out = Vec::new();
    let mut slots = Vec::new();
    let mut length = 0;
    for (i, t) in texts.iter().enumerate() {
        let added = t.chars().count() + if slots.is_empty() { 0 } else { 8 };
        if !slots.is_empty() && length + added > MAX_BATCH_CHARS {
            out.push(make_batch(texts, std::mem::take(&mut slots)));
            length = 0;
        }
        slots.push(i);
        length += added;
    }
    if !slots.is_empty() {
        out.push(make_batch(texts, slots));
    }
    out
}

fn make_batch(texts: &[String], slots: Vec<usize>) -> Batch {
    let mut payload = String::new();
    for (k, i) in slots.iter().enumerate() {
        if k > 0 {
            payload.push('\n');
            payload.push_str(&marker(k));
            payload.push('\n');
        }
        payload.push_str(&texts[*i]);
    }
    Batch { slots, payload }
}

fn marker(index: usize) -> String {
    format!("\u{E000}{index:04}\u{E001}")
}

/// a batch's answer, cut back into one string per line it was sent
pub(crate) fn split_marked(body: &str) -> Vec<String> {
    // either private-use character closes a marker: chinese answers turn the closing one into a second opener
    static MARKER: OnceLock<Regex> = OnceLock::new();
    let marker = MARKER.get_or_init(|| Regex::new("\u{E000}[^\u{E000}\u{E001}]*[\u{E000}\u{E001}]").unwrap());
    if marker.is_match(body) {
        return marker.split(body).map(|s| s.trim().to_string()).collect();
    }
    // arabic answers drop both and leave the counter alone on its line; a lyric can be "1999" too, so a line only
    // counts as a marker when it holds the next counter
    static BARE: OnceLock<Regex> = OnceLock::new();
    let bare = BARE.get_or_init(|| Regex::new(r"(?m)^[\p{Zs}\t\u{200E}\u{200F}]*(\p{Nd}{4})[\p{Zs}\t\u{200E}\u{200F}]*$").unwrap());
    let mut parts = Vec::new();
    let mut start = 0;
    for m in bare.captures_iter(body) {
        let counter = m[1].chars().filter_map(|c| c.to_digit(10)).fold(0usize, |v, d| v * 10 + d as usize);
        if counter != parts.len() + 1 {
            continue;
        }
        let whole = m.get(0).unwrap();
        parts.push(body[start..whole.start()].trim().to_string());
        start = whole.end();
    }
    parts.push(body[start..].trim().to_string());
    parts
}

async fn post_form(http: &reqwest::Client, url: &str, fields: &[(&str, &str)]) -> Option<serde_json::Value> {
    let body: String = url::form_urlencoded::Serializer::new(String::new()).extend_pairs(fields).finish();
    let resp = http
        .post(url)
        .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
        .header("Accept", "application/json")
        .header("User-Agent", "Sonara-Desktop")
        .timeout(Duration::from_secs(12))
        .body(body)
        .send()
        .await
        .ok()?;
    if !resp.status().is_success() {
        return None;
    }
    resp.json().await.ok()
}

async fn request_batch(http: &reqwest::Client, batch: &Batch, target: &str, source: &str) -> Option<Answer> {
    let root = post_form(http, ENDPOINT, &[("client", "dict-chrome-ex"), ("sl", source), ("tl", target), ("dt", "t"), ("q", &batch.payload)]).await?;
    parse_answer(&root, batch.slots.len(), batch.payload.chars().count())
}

pub(crate) fn parse_answer(root: &serde_json::Value, expected: usize, weight: usize) -> Option<Answer> {
    let body: String = root.get(0)?.as_array()?.iter().filter_map(|seg| seg.get(0).and_then(|s| s.as_str())).collect();
    let source = root.get(2).and_then(|s| s.as_str()).unwrap_or("").to_string();
    let texts = split_marked(&body);
    (texts.len() == expected && texts.iter().all(|t| !t.trim().is_empty())).then_some(Answer { texts, source_language: source, weight })
}

async fn retry_native_script(http: &reqwest::Client, batches: &[Batch], source: &str, target: &str) -> Option<Vec<String>> {
    let source = canonical_language(source);
    if source.is_empty() || source == "en" {
        return None;
    }
    let mut out = Vec::new();
    for b in batches {
        let itc = format!("{source}-t-i0-und");
        let root = post_form(http, INPUT_TOOLS_ENDPOINT, &[("text", &b.payload), ("itc", &itc), ("num", "1"), ("cp", "0"), ("cs", "1"), ("ie", "utf-8"), ("oe", "utf-8")]).await?;
        if root.get(0)?.as_str()? != "SUCCESS" {
            return None;
        }
        let native = root.pointer("/1/0/1/0")?.as_str()?.to_string();
        if native.trim().is_empty() {
            return None;
        }
        let again = Batch { slots: b.slots.clone(), payload: native };
        out.extend(request_batch(http, &again, target, &source).await?.texts);
    }
    Some(out)
}

fn dominant_language(answers: &[Answer]) -> String {
    let mut weights: HashMap<String, usize> = HashMap::new();
    for a in answers {
        *weights.entry(canonical_language(&a.source_language)).or_default() += a.weight;
    }
    weights.into_iter().filter(|(l, _)| !l.is_empty()).max_by(|a, b| a.1.cmp(&b.1).then(b.0.cmp(&a.0))).map(|(l, _)| l).unwrap_or_default()
}

/// the base language of a tag, with java's old codes for hebrew, indonesian and yiddish brought up to date
pub fn canonical_language(tag: &str) -> String {
    let base = tag.trim().split(['-', '_']).next().unwrap_or("").to_ascii_lowercase();
    match base.as_str() {
        "iw" => "he".into(),
        "in" => "id".into(),
        "ji" => "yi".into(),
        _ => base,
    }
}

pub fn same_language(a: &str, b: &str) -> bool {
    canonical_language(a) == canonical_language(b)
}

fn predominantly_latin(texts: &[String]) -> bool {
    let (mut latin, mut other) = (0usize, 0usize);
    for c in texts.iter().flat_map(|t| t.chars()).filter(|c| c.is_alphabetic()) {
        if is_latin(c) {
            latin += 1;
        } else {
            other += 1;
        }
    }
    latin > 0 && latin >= other * 4
}

fn is_latin(c: char) -> bool {
    matches!(c as u32, 0x41..=0x5A | 0x61..=0x7A | 0xC0..=0x24F | 0x1E00..=0x1EFF)
}

fn comparable(text: &str) -> String {
    text.split_whitespace().collect::<Vec<_>>().join(" ").to_lowercase()
}

fn unchanged_weight(texts: &[String], transformed: &[String]) -> usize {
    texts.iter().zip(transformed).filter(|(a, b)| comparable(a) == comparable(b)).map(|(a, _)| a.chars().count()).sum()
}

fn cache_key(track_id: &str, target: &str, texts: &[String]) -> String {
    let mut s = format!("{track_id}\0{target}");
    for t in texts {
        s.push('\0');
        s.push_str(t);
    }
    digest::digest(&digest::SHA256, s.as_bytes()).as_ref().iter().map(|b| format!("{b:02x}")).collect()
}

fn recall(key: &str, dir: Option<&PathBuf>) -> Option<Cached> {
    if let Some(hit) = memory().lock().ok()?.iter().find(|(k, _)| k == key).map(|(_, c)| c.clone()) {
        return Some(hit);
    }
    let file = dir?.join(CACHE_DIRECTORY).join(format!("{key}.json.gz"));
    let mut text = String::new();
    flate2::read::GzDecoder::new(std::fs::File::open(&file).ok()?).read_to_string(&mut text).ok()?;
    let cached: Cached = serde_json::from_str(&text).ok()?;
    (cached.version == CACHE_VERSION).then(|| {
        remember_in_memory(key, cached.clone());
        cached
    })
}

fn remember_in_memory(key: &str, value: Cached) {
    if let Ok(mut m) = memory().lock() {
        m.retain(|(k, _)| k != key);
        m.push((key.to_string(), value));
        if m.len() > MEMORY_ENTRIES {
            m.remove(0);
        }
    }
}

fn remember(key: &str, value: Cached, dir: Option<&PathBuf>) {
    remember_in_memory(key, value.clone());
    let Some(dir) = dir.map(|d| d.join(CACHE_DIRECTORY)) else { return };
    if std::fs::create_dir_all(&dir).is_err() {
        return;
    }
    let Ok(json) = serde_json::to_vec(&value) else { return };
    let tmp = dir.join(format!("{key}.tmp"));
    let ok = std::fs::File::create(&tmp)
        .ok()
        .and_then(|f| {
            let mut gz = flate2::write::GzEncoder::new(f, flate2::Compression::default());
            gz.write_all(&json).ok()?;
            gz.finish().ok()
        })
        .is_some();
    if ok && std::fs::rename(&tmp, dir.join(format!("{key}.json.gz"))).is_ok() {
        trim_cache(&dir);
    } else {
        let _ = std::fs::remove_file(&tmp);
    }
}

// the newest translations kept, up to a couple of megabytes
fn trim_cache(dir: &PathBuf) {
    let Ok(entries) = std::fs::read_dir(dir) else { return };
    let mut files: Vec<(std::time::SystemTime, u64, PathBuf)> = entries
        .flatten()
        .filter(|e| e.path().extension().is_some_and(|x| x == "gz"))
        .filter_map(|e| {
            let m = e.metadata().ok()?;
            Some((m.modified().ok()?, m.len(), e.path()))
        })
        .collect();
    files.sort_by(|a, b| b.0.cmp(&a.0));
    let mut kept = 0;
    for (_, len, path) in files {
        kept += len;
        if kept > MAX_CACHE_BYTES {
            let _ = std::fs::remove_file(path);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn answers_split_at_their_markers() {
        let body = format!("hello\n{}\nworld\n{}\nagain", marker(1), marker(2));
        assert_eq!(split_marked(&body), vec!["hello", "world", "again"]);
        // a chinese answer closes with a second opener
        assert_eq!(split_marked("你好\n\u{E000}0001\u{E000}\n世界"), vec!["你好", "世界"]);
        // an arabic answer keeps only the counter, and a lyric "1999" isn't taken for one
        assert_eq!(split_marked("مرحبا\n0001\n1999\n0002\nعالم"), vec!["مرحبا", "1999", "عالم"]);
    }

    #[test]
    fn batches_carry_markers_and_stay_under_the_limit() {
        let texts: Vec<String> = (0..400).map(|i| format!("line number {i} of a long song")).collect();
        let b = batches(&texts);
        assert!(b.len() > 1);
        assert!(b.iter().all(|x| x.payload.chars().count() <= MAX_BATCH_CHARS + 40));
        assert_eq!(b.iter().map(|x| x.slots.len()).sum::<usize>(), 400);
        assert_eq!(split_marked(&b[0].payload).len(), b[0].slots.len());
    }

    #[test]
    fn a_google_answer_parses_into_lines() {
        let root = serde_json::json!([[["Hola\n\u{E000}0001\u{E001}\n", "Hello\n", null], ["Mundo", "World", null]], null, "en"]);
        let a = parse_answer(&root, 2, 10).unwrap();
        assert_eq!(a.texts, vec!["Hola", "Mundo"]);
        assert_eq!(a.source_language, "en");
        assert!(parse_answer(&root, 3, 10).is_none());
    }

    // reaches google, so only run by hand: cargo test live_translation -- --ignored
    #[tokio::test]
    #[ignore]
    async fn live_translation() {
        let lines = vec!["Hola mundo".to_string(), String::new(), "Te quiero mucho".to_string()];
        let got = translate(&reqwest::Client::new(), None, "live-test", &lines, "en").await;
        println!("{got:?}");
        assert!(matches!(got, Translation::Translated { .. }));
    }

    #[test]
    fn languages_compare_by_their_base() {
        assert!(same_language("zh-CN", "zh-TW"));
        assert!(same_language("iw", "he"));
        assert!(!same_language("en", "es"));
        assert!(predominantly_latin(&["tera hone laga hoon".into()]));
        assert!(!predominantly_latin(&["तेरा होने लगा हूँ".into()]));
    }

    #[test]
    fn a_translation_skips_blank_lines_and_reports_the_same_language() {
        let slots = vec![(0, "Hola".to_string()), (2, "Mundo".to_string())];
        match finish(3, &slots, vec!["Hello".into(), "World".into()], "es", "en") {
            Translation::Translated { lines, .. } => assert_eq!(lines, vec![Some("Hello".into()), None, Some("World".into())]),
            other => panic!("{other:?}"),
        }
        assert_eq!(finish(3, &slots, vec!["Hola".into(), "Mundo".into()], "en", "en-GB"), Translation::SameLanguage("en".into()));
    }
}
