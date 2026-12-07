// jiosaavn as a playback source, a port of sonara's DesktopJioSaavn: a youtube song is looked up in jiosaavn's
// catalogue, kept only when it's the same recording, and played from jiosaavn's 320 kbps aac where it has it

use std::sync::OnceLock;
use std::time::Duration;

use base64::Engine;
use regex::Regex;
use serde_json::Value;

use crate::matcher::{self, Candidate};

const BASE_URL: &str = "https://www.jiosaavn.com/api.php";
const USER_AGENT: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36";
// jiosaavn's own key for its media urls
const MEDIA_KEY: &[u8; 8] = b"38346591";

#[derive(Clone, Debug, PartialEq)]
pub struct SaavnSong {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub album: Option<String>,
    pub duration_secs: Option<i64>,
    pub image: String,
    pub explicit: bool,
    encrypted_media_url: String,
    supports_320: bool,
}

#[derive(Clone, Debug, PartialEq)]
pub struct SaavnStream {
    pub url: String,
    pub kbps: Option<u32>,
}

async fn call(http: &reqwest::Client, params: &[(&str, &str)]) -> Option<Value> {
    let mut query = vec![("_format", "json"), ("_marker", "0"), ("api_version", "4"), ("ctx", "android")];
    query.extend_from_slice(params);
    let resp = http
        .get(BASE_URL)
        .query(&query)
        .header("Accept", "application/json")
        .header("Accept-Language", "en-IN,en;q=0.9")
        .header("User-Agent", USER_AGENT)
        .header("Cookie", "explicit_content=1")
        .timeout(Duration::from_secs(10))
        .send()
        .await
        .ok()?;
    if !resp.status().is_success() {
        return None;
    }
    resp.json().await.ok()
}

/// jiosaavn's songs for a query, explicit versions first as the phone does
pub async fn search(http: &reqwest::Client, query: &str, limit: usize) -> Vec<SaavnSong> {
    let n = limit.to_string();
    let Some(root) = call(http, &[("__call", "search.getResults"), ("q", query.trim()), ("p", "1"), ("n", &n)]).await else {
        return Vec::new();
    };
    let mut songs: Vec<SaavnSong> = root.get("results").and_then(Value::as_array).into_iter().flatten().filter_map(parse_song).collect();
    songs.sort_by_key(|s| !s.explicit);
    songs.truncate(limit);
    songs
}

pub(crate) fn parse_song(v: &Value) -> Option<SaavnSong> {
    let s = |v: &Value, k: &str| v.get(k).and_then(Value::as_str).unwrap_or("").to_string();
    let id = s(v, "id");
    if id.is_empty() {
        return None;
    }
    let more = v.get("more_info").cloned().unwrap_or(Value::Null);
    let artist = more
        .pointer("/artistMap/primary_artists")
        .and_then(Value::as_array)
        .map(|a| a.iter().filter_map(|x| x.get("name").and_then(Value::as_str)).collect::<Vec<_>>().join(", "))
        .filter(|a| !a.is_empty())
        .unwrap_or_else(|| "Unknown Artist".into());
    static SIZE: OnceLock<Regex> = OnceLock::new();
    let image = SIZE.get_or_init(|| Regex::new("150x150|50x50").unwrap()).replace_all(&s(v, "image"), "500x500").replacen("http://", "https://", 1);
    let flag = |x: Option<&Value>| match x {
        Some(Value::Bool(b)) => *b,
        Some(Value::String(t)) => t == "1" || t.eq_ignore_ascii_case("true"),
        Some(Value::Number(n)) => n.as_i64() == Some(1),
        _ => false,
    };
    Some(SaavnSong {
        id,
        title: decode_entities(&s(v, "title")),
        artist: decode_entities(&artist),
        album: Some(decode_entities(&s(&more, "album"))).filter(|a| !a.is_empty()),
        duration_secs: s(&more, "duration").parse().ok(),
        image,
        explicit: flag(v.get("explicit_content")),
        encrypted_media_url: s(&more, "encrypted_media_url"),
        supports_320: flag(more.get("320kbps")),
    })
}

// jiosaavn sends titles html-escaped
fn decode_entities(s: &str) -> String {
    s.replace("&quot;", "\"").replace("&#039;", "'").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
}

/// the playable file for a song, at 320 kbps when jiosaavn offers it
pub async fn stream(http: &reqwest::Client, id: &str) -> Option<SaavnStream> {
    let root = call(http, &[("__call", "song.getDetails"), ("pids", id)]).await?;
    let song = root
        .get("songs")
        .and_then(Value::as_array)
        .and_then(|a| a.first().cloned())
        .or_else(|| root.as_object()?.values().find(|v| v.is_object()).cloned())?;
    let song = parse_song(&song)?;
    let url = decrypt_url(&song.encrypted_media_url)?;
    Some(best_url(&url, song.supports_320))
}

/// the same recording as the song wanted, from jiosaavn, with where to play it from
pub async fn find(http: &reqwest::Client, target: &Candidate) -> Option<(SaavnSong, SaavnStream)> {
    if target.title.trim().is_empty() {
        return None;
    }
    for q in matcher::queries(target) {
        let pool = search(http, &q, 25).await;
        let ranked = matcher::ranked(&pool, target, |s| Candidate { title: s.title.clone(), artist: s.artist.clone(), duration_secs: s.duration_secs });
        if let Some(best) = ranked.first() {
            let found = stream(http, &best.id).await?;
            return Some(((*best).clone(), found));
        }
    }
    None
}

pub(crate) fn decrypt_url(encrypted: &str) -> Option<String> {
    use des::cipher::{BlockDecrypt, KeyInit};
    let data = base64::engine::general_purpose::STANDARD.decode(encrypted.trim()).ok()?;
    if data.is_empty() || data.len() % 8 != 0 {
        return None;
    }
    let cipher = des::Des::new_from_slice(MEDIA_KEY).ok()?;
    let mut out = data;
    for block in out.chunks_mut(8) {
        cipher.decrypt_block(block.into());
    }
    // pkcs5 padding
    let pad = *out.last()? as usize;
    if pad == 0 || pad > 8 || out.len() < pad || !out[out.len() - pad..].iter().all(|b| *b as usize == pad) {
        return None;
    }
    out.truncate(out.len() - pad);
    let url = String::from_utf8(out).ok()?.trim().to_string();
    (!url.is_empty()).then_some(url)
}

pub(crate) fn best_url(url: &str, supports_320: bool) -> SaavnStream {
    static SUFFIX: OnceLock<Regex> = OnceLock::new();
    let suffix = SUFFIX.get_or_init(|| Regex::new(r"_(48|96|160|320)\.(mp4|aac|mp3)$").unwrap());
    match suffix.captures(url) {
        None => SaavnStream { url: url.to_string(), kbps: supports_320.then_some(320) },
        Some(c) if supports_320 => {
            let whole = c.get(0).unwrap();
            SaavnStream { url: format!("{}_320.{}", &url[..whole.start()], &c[2]), kbps: Some(320) }
        }
        Some(c) => SaavnStream { url: url.to_string(), kbps: c[1].parse().ok() },
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn encrypt(plain: &str) -> String {
        use des::cipher::{BlockEncrypt, KeyInit};
        let cipher = des::Des::new_from_slice(MEDIA_KEY).unwrap();
        let mut data = plain.as_bytes().to_vec();
        let pad = 8 - data.len() % 8;
        data.extend(std::iter::repeat(pad as u8).take(pad));
        for block in data.chunks_mut(8) {
            cipher.encrypt_block(block.into());
        }
        base64::engine::general_purpose::STANDARD.encode(data)
    }

    #[test]
    fn media_urls_decrypt() {
        let url = "https://aac.saavncdn.com/123/abc_96.mp4";
        assert_eq!(decrypt_url(&encrypt(url)).as_deref(), Some(url));
        assert_eq!(decrypt_url("not base64!"), None);
    }

    #[test]
    fn the_best_file_is_asked_for() {
        assert_eq!(best_url("https://x/abc_96.mp4", true), SaavnStream { url: "https://x/abc_320.mp4".into(), kbps: Some(320) });
        assert_eq!(best_url("https://x/abc_160.mp4", false), SaavnStream { url: "https://x/abc_160.mp4".into(), kbps: Some(160) });
    }

    #[test]
    fn a_search_row_parses() {
        let row = serde_json::json!({
            "id": "AbC123", "title": "Tum Hi Ho", "image": "http://c.saavncdn.com/a-150x150.jpg", "explicit_content": "0",
            "more_info": {"album": "Aashiqui 2", "duration": "262", "320kbps": "true", "encrypted_media_url": "x",
                "artistMap": {"primary_artists": [{"name": "Arijit Singh"}, {"name": "Mithoon"}]}}
        });
        let s = parse_song(&row).unwrap();
        assert_eq!(s.artist, "Arijit Singh, Mithoon");
        assert_eq!(s.duration_secs, Some(262));
        assert_eq!(s.image, "https://c.saavncdn.com/a-500x500.jpg");
        assert!(s.supports_320 && !s.explicit);
    }

    // reaches jiosaavn, so only run by hand: cargo test live_jiosaavn -- --ignored
    #[tokio::test]
    #[ignore]
    async fn live_jiosaavn() {
        let http = reqwest::Client::new();
        let target = Candidate { title: "Tum Hi Ho".into(), artist: "Arijit Singh".into(), duration_secs: Some(262) };
        let found = find(&http, &target).await;
        println!("{found:?}");
        assert!(found.is_some());
    }
}
