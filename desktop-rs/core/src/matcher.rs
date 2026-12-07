// conservative cross-catalogue matching, a port of sonara's DesktopTrackMatcher: the same recording or nothing, so a
// source standing in for youtube never plays the live take, a remix or a stem for the album cut

use std::collections::BTreeSet;
use std::sync::OnceLock;

use regex::Regex;

/// the song wanted or a catalogue's candidate for it
#[derive(Clone, Debug, PartialEq)]
pub struct Candidate {
    pub title: String,
    /// every credited artist, as one string ("A, B & C")
    pub artist: String,
    pub duration_secs: Option<i64>,
}

#[derive(Debug, PartialEq)]
pub(crate) struct TitleParts {
    pub words: Vec<String>,
    pub core: String,
    pub versions: BTreeSet<String>,
}

const DURATION_TOLERANCE_SECS: i64 = 30;

const VERSION_WORDS: &[&str] = &[
    "remix", "remixes", "rmx", "refix", "flip", "bootleg", "mashup", "medley", "live", "concert", "unplugged", "acoustic",
    "instrumental", "karaoke", "vocals", "vocal", "acapella", "acappella", "backing", "stems", "stem", "cover", "demo",
    "reprise", "remake", "rework", "extended", "edit", "version", "mix", "dub", "vip", "session", "sessions", "sped",
    "slowed", "reverb", "nightcore", "lofi", "orchestral", "symphonic", "part", "pt", "chapter",
];

const NEUTRAL_SEGMENTS: &[&str] = &[
    "albumversion", "originalversion", "originalmix", "singleversion", "radioversion", "radioedit", "stereoversion",
    "monoversion", "studioversion", "fullversion", "standardversion", "explicitversion", "deluxeversion", "originaltrack",
];

const TRAILING_NOISE: &[&str] = &[
    "song", "songs", "video", "audio", "lyrics", "lyric", "lyrical", "official", "full", "hd", "hq", "4k", "mp3", "ost", "soundtrack",
];

fn re(cell: &'static OnceLock<Regex>, pattern: &str) -> &'static Regex {
    cell.get_or_init(|| Regex::new(pattern).unwrap())
}

fn word_separator() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    re(&R, r"[\s.·]+")
}

fn artist_separator() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    re(&R, r"\s*(?:[,&/;·|]|\band\b|\bx\b|\bvs\.?|\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b)\s*")
}

fn alnum(word: &str) -> String {
    word.chars().filter(|c| c.is_ascii_lowercase() || c.is_ascii_digit()).collect()
}

fn words_of(text: &str) -> Vec<String> {
    word_separator().split(text).map(alnum).filter(|w| !w.is_empty()).collect()
}

/// what to ask a catalogue for, in the order to ask it
pub fn queries(target: &Candidate) -> Vec<String> {
    let title = searchable_title(&target.title, &target.artist);
    if title.is_empty() {
        return Vec::new();
    }
    let artist = primary_artist(&target.artist);
    if artist.is_empty() { vec![title] } else { vec![format!("{title} {artist}"), title] }
}

/// the title with the packaging taken off, version markers kept
pub fn searchable_title(title: &str, artist: &str) -> String {
    let p = parse_title(title, artist);
    p.words.iter().cloned().chain(p.versions.iter().cloned()).collect::<Vec<_>>().join(" ")
}

/// the first credited artist, who a catalogue most likely files the track under
pub fn primary_artist(artist: &str) -> String {
    artist_separator().split(&artist.to_lowercase()).next().unwrap_or("").trim().to_string()
}

/// every candidate that's the same recording, most confident first
pub fn ranked<'a, T>(candidates: &'a [T], target: &Candidate, view: impl Fn(&T) -> Candidate) -> Vec<&'a T> {
    let mut scored: Vec<(&T, i32)> = candidates.iter().filter_map(|c| score(&view(c), target).map(|s| (c, s))).collect();
    scored.sort_by(|a, b| b.1.cmp(&a.1));
    scored.into_iter().map(|(c, _)| c).collect()
}

/// whether two titles share a real word: the bar for taking a search's first hit when nothing matched for sure, so a
/// song a search only half knows still comes in while one it doesn't know at all isn't swapped for a stranger
pub fn loosely_same_title(a: &str, b: &str) -> bool {
    let words = |s: &str| -> BTreeSet<String> {
        s.to_lowercase().split(|c: char| !c.is_alphanumeric()).filter(|w| w.chars().count() >= 3 || w.chars().any(|c| !c.is_ascii())).map(str::to_string).collect()
    };
    let (a, b) = (words(a), words(b));
    a.iter().any(|w| b.contains(w))
}

fn score(candidate: &Candidate, target: &Candidate) -> Option<i32> {
    let wanted = parse_title(&target.title, &target.artist);
    let got = parse_title(&candidate.title, &candidate.artist);
    if wanted.core.is_empty() || got.core.is_empty() || wanted.core != got.core {
        return None;
    }
    // both ways round: the album cut must not land on the live take, nor the live take on the album cut
    if wanted.versions != got.versions {
        return None;
    }
    let target_artists = artist_names(&target.artist);
    let candidate_artists = artist_names(&candidate.artist);
    if !target_artists.is_empty() && !candidate_artists.is_empty() && !target_artists.iter().any(|w| candidate_artists.iter().any(|g| same_artist(w, g))) {
        return None;
    }
    let gap = match (target.duration_secs.filter(|d| *d > 0), candidate.duration_secs.filter(|d| *d > 0)) {
        (Some(a), Some(b)) => Some((a - b).abs()),
        _ => None,
    };
    if gap.is_some_and(|g| g > DURATION_TOLERANCE_SECS) {
        return None;
    }
    let artist_score = if target_artists.is_empty() || candidate_artists.is_empty() {
        0
    } else if target_artists == candidate_artists {
        30
    } else {
        20
    };
    let duration_score = gap.map_or(0, |g| (20 - g as i32).max(0));
    Some(100 + artist_score + duration_score)
}

/// a title split into its core words and the qualifiers around them
pub(crate) fn parse_title(raw: &str, artist: &str) -> TitleParts {
    static BRACKETED: OnceLock<Regex> = OnceLock::new();
    static DASH: OnceLock<Regex> = OnceLock::new();
    static FEATURING: OnceLock<Regex> = OnceLock::new();
    let bracketed = re(&BRACKETED, r"[(\[]([^()\[\]]*)[)\]]");
    let dash = re(&DASH, r"\s+[-–—|]+\s+");
    let featuring = re(&FEATURING, r"\b(feat|ft|featuring|with)\b.*");

    let mut versions = BTreeSet::new();
    let mut text = raw.to_lowercase().replace('&', " and ");
    // bracketed asides, innermost first: (From "Awarapan 2"), [Official Audio], (Live at Wembley)
    for _ in 0..3 {
        if !bracketed.is_match(&text) {
            break;
        }
        let mut found = Vec::new();
        text = bracketed
            .replace_all(&text, |c: &regex::Captures| {
                found.push(c[1].to_string());
                " "
            })
            .into_owned();
        for f in found {
            classify(&f, &mut versions);
        }
    }
    // an unbalanced bracket, a title cut off mid-aside, takes the rest of the line with it
    if let Some(open) = text.find(['(', '[']) {
        classify(&text[open..].to_string(), &mut versions);
        text.truncate(open);
    }
    // dash- and pipe-separated tails
    for _ in 0..3 {
        let Some(m) = dash.find(&text) else { break };
        let (head, tail) = (text[..m.start()].to_string(), text[m.end()..].to_string());
        if is_artist_name(&head, artist) {
            classify(&head, &mut versions);
            text = tail;
        } else {
            classify(&tail, &mut versions);
            text = head;
        }
    }
    let text = featuring.replace(&text, " ");
    let mut words: Vec<String> = words_of(&text).into_iter().filter(|w| w != "and").collect();
    // an upload's trailing label, printed without brackets to hang it on
    while words.len() > 1 && TRAILING_NOISE.contains(&words.last().unwrap().as_str()) {
        words.pop();
    }
    let core = words.concat();
    TitleParts { words, core, versions }
}

fn classify(segment: &str, versions: &mut BTreeSet<String>) {
    let words = words_of(segment);
    if words.is_empty() || NEUTRAL_SEGMENTS.contains(&words.concat().as_str()) {
        return;
    }
    versions.extend(words.into_iter().filter(|w| VERSION_WORDS.contains(&w.as_str())));
}

fn is_artist_name(text: &str, artist: &str) -> bool {
    if artist.trim().is_empty() {
        return false;
    }
    let words = words_of(text);
    let credited: BTreeSet<String> = words_of(&artist.to_lowercase()).into_iter().collect();
    !words.is_empty() && words.iter().all(|w| credited.contains(w))
}

fn artist_names(value: &str) -> BTreeSet<Vec<String>> {
    let normalized = value.to_lowercase().trim().to_string();
    if ["unknown", "unknown artist", "unknown artist(s)"].contains(&normalized.as_str()) {
        return BTreeSet::new();
    }
    artist_separator()
        .split(&normalized)
        .map(|name| words_of(name).into_iter().filter(|w| w.len() > 1).collect::<Vec<_>>())
        .filter(|n| !n.is_empty())
        .collect()
}

fn same_artist(a: &[String], b: &[String]) -> bool {
    contains_words(a, b) || contains_words(b, a)
}

fn contains_words(outer: &[String], inner: &[String]) -> bool {
    !inner.is_empty() && inner.len() <= outer.len() && outer.windows(inner.len()).any(|w| w == inner)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn c(title: &str, artist: &str, secs: i64) -> Candidate {
        Candidate { title: title.into(), artist: artist.into(), duration_secs: Some(secs) }
    }

    #[test]
    fn packaging_comes_off_and_versions_stay() {
        let p = parse_title("Tum Hi Ho (From \"Aashiqui 2\") [Official Audio]", "Arijit Singh");
        assert_eq!(p.core, "tumhiho");
        assert!(p.versions.is_empty());
        let live = parse_title("Yellow (Live at Glastonbury)", "Coldplay");
        assert_eq!(live.core, "yellow");
        assert!(live.versions.contains("live"));
        assert_eq!(parse_title("Coldplay - Yellow", "Coldplay").core, "yellow");
        assert_eq!(parse_title("Shape of You (Radio Edit)", "").versions.len(), 0);
        assert_eq!(parse_title("Despacito ft. Daddy Yankee", "").core, "despacito");
    }

    #[test]
    fn the_same_recording_matches_and_others_dont() {
        let target = c("Tum Hi Ho", "Arijit Singh", 262);
        let pool = vec![
            c("Tum Hi Ho (Live)", "Arijit Singh", 300),
            c("Tum Hi Ho - Remix", "DJ Someone", 250),
            c("Tum Hi Ho", "Arijit Singh, Mithoon", 261),
            c("Tum Hi Ho", "Arijit Singh", 400),
        ];
        let got = ranked(&pool, &target, Candidate::clone);
        assert_eq!(got.len(), 1);
        assert_eq!(got[0].duration_secs, Some(261));
    }

    #[test]
    fn a_first_hit_needs_a_word_in_common() {
        assert!(loosely_same_title("Rein Me In (with Olivia Dean)", "Rein Me In"));
        assert!(loosely_same_title("तुम ही हो", "तुम ही हो (Tum Hi Ho)"));
        assert!(!loosely_same_title("Zzqxv Plonkwhistle Gargantuan", "Dame Tu Cosita"));
    }

    #[test]
    fn a_different_artist_is_a_different_song() {
        let target = c("Hello", "Adele", 295);
        assert!(ranked(&[c("Hello", "Lionel Richie", 295)], &target, Candidate::clone).is_empty());
    }

    #[test]
    fn queries_lead_with_title_and_artist() {
        let q = queries(&c("Kesariya (From \"Brahmastra\")", "Pritam, Arijit Singh", 268));
        assert_eq!(q, vec!["kesariya pritam".to_string(), "kesariya".to_string()]);
    }
}
