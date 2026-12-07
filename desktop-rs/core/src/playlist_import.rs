// playlists from other services as (title, artist) lists, a port of sonara's SpotifyImporter, AppleMusicImporter,
// AmazonMusicImporter and ImportPaging. matching the songs on youtube music is the caller's, with crate::matcher
//
// spotify: the public embed page carries the title, the first 100 songs and an anonymous token, and the rest is paged
// with that token through the web player's own query, spotify's web api if that refuses
// apple music: the playlist page's embedded data holds the first page, and the rest comes from apple's catalog api with
// the developer token the web app ships in its script
// amazon music: no api, embed or oembed gives an amazon playlist's songs without the listener's password, so a link is
// only recognised, and the songs come from text: a track list copied off the page, "title - artist" lines, or a csv

use std::sync::{Mutex, OnceLock};
use std::time::Duration;

use base64::Engine;
use regex::Regex;
use serde_json::Value;

const USER_AGENT: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
// youtube music playlists hold 5,000 songs
pub const MAX_TRACKS: usize = 5_000;
const MAX_PAGES: usize = 120;
const CALL_TIMEOUT: Duration = Duration::from_secs(20);
// a retry-after longer than this is the service refusing rather than busy (spotify's web api tells an anonymous token
// to wait hours), so it fails at once and the caller takes another path
const MAX_RETRY_AFTER_SECS: u64 = 10;
const SPOTIFY_EMBED_LIMIT: usize = 100;
const SPOTIFY_PAGE: usize = 100;
const PATHFINDER_URL: &str = "https://api-partner.spotify.com/pathfinder/v1/query";
const FETCH_PLAYLIST_HASH: &str = "19ff1327c29e99c208c86d7a9d8f1929cfdf3d3202a0ff4253c821f1901aa94d";
const APPLE_WEB: &str = "https://music.apple.com";
const APPLE_API: &str = "https://amp-api.music.apple.com";
const APPLE_PAGE: usize = 100;

#[derive(Clone, Debug, PartialEq, Eq, Hash)]
pub struct ImportTrack {
    pub title: String,
    pub artist: String,
}

impl ImportTrack {
    fn new(title: &str, artist: &str) -> Self {
        Self { title: title.trim().to_string(), artist: artist.trim().to_string() }
    }
}

/// a playlist's songs as read from its service, with how much of it couldn't be read
#[derive(Clone, Debug, Default)]
pub struct Fetched {
    pub title: String,
    pub cover: Option<String>,
    pub tracks: Vec<ImportTrack>,
    /// the playlist's size when the service says
    pub declared: Option<usize>,
    /// why reading stopped early; the songs before it stand
    pub stopped_by: Option<String>,
    /// rows the service gave no title for here, tracks not licensed in this country
    pub region_hidden: usize,
}

impl Fetched {
    /// songs the service has that weren't read, for any reason
    pub fn missing(&self) -> usize {
        self.declared.map_or(0, |d| d.saturating_sub(self.tracks.len()))
    }
}

/// what a pasted import is
#[derive(Clone, Debug, PartialEq)]
pub enum Source {
    Spotify(String),
    Apple(String),
    /// an amazon music link, whose songs can't be read from it
    AmazonLink,
    /// pasted songs: a copied track list, lines or a csv
    Text(Vec<ImportTrack>),
}

impl Source {
    pub fn service(&self) -> &'static str {
        match self {
            Source::Spotify(_) => "Spotify",
            Source::Apple(_) => "Apple Music",
            Source::AmazonLink => "Amazon Music",
            Source::Text(_) => "a song list",
        }
    }
}

/// works out what the pasted text is, or None when it's nothing importable
pub fn detect(input: &str) -> Option<Source> {
    let input = input.trim();
    if input.is_empty() {
        return None;
    }
    if let Some(id) = spotify_playlist_id(input) {
        return Some(Source::Spotify(id));
    }
    if let Some(url) = apple_playlist_url(input) {
        return Some(Source::Apple(url));
    }
    let tracks = parse_tracklist(input);
    if !tracks.is_empty() {
        return Some(Source::Text(tracks));
    }
    is_amazon_link(input).then_some(Source::AmazonLink)
}

/// reads the whole playlist; on_progress gets the songs read so far and the total when known
pub async fn fetch(http: &reqwest::Client, source: &Source, on_progress: &mut (dyn FnMut(usize, Option<usize>) + Send)) -> Result<Fetched, String> {
    match source {
        Source::Spotify(id) => spotify_fetch(http, id, on_progress).await,
        Source::Apple(url) => apple_fetch(http, url, on_progress).await,
        Source::Text(tracks) => Ok(Fetched { title: "Imported playlist".into(), tracks: tracks.clone(), declared: Some(tracks.len()), ..Fetched::default() }),
        Source::AmazonLink => Err(
            "Amazon Music doesn't let apps read a playlist from its link. Open the playlist in a browser, select the songs, copy them and paste them here."
                .into(),
        ),
    }
}

// ── http with backoff ───────────────────────────────────────────────────────────────────────────

#[derive(Debug)]
enum Failure {
    Status(u16, Option<u64>),
    Network(String),
}

impl Failure {
    fn passes(&self) -> bool {
        match self {
            Failure::Status(code, after) => (*code == 429 || *code >= 500) && after.is_none_or(|a| a <= MAX_RETRY_AFTER_SECS),
            Failure::Network(_) => true,
        }
    }

    fn message(&self) -> String {
        match self {
            Failure::Status(code, _) => format!("HTTP {code}"),
            Failure::Network(e) => e.clone(),
        }
    }
}

async fn get_once(req: reqwest::RequestBuilder) -> Result<String, Failure> {
    let resp = req.header("User-Agent", USER_AGENT).timeout(CALL_TIMEOUT).send().await.map_err(|e| Failure::Network(e.to_string()))?;
    let status = resp.status();
    if !status.is_success() {
        let after = resp.headers().get("retry-after").and_then(|v| v.to_str().ok()).and_then(|v| v.trim().parse().ok());
        return Err(Failure::Status(status.as_u16(), after));
    }
    resp.text().await.map_err(|e| Failure::Network(e.to_string()))
}

// a 429, a 5xx or a dropped connection is usually gone a moment later; anything else fails at once
async fn get_with_backoff(make: impl Fn() -> reqwest::RequestBuilder) -> Result<String, Failure> {
    let mut wait = Duration::from_millis(800);
    for attempt in 0..5 {
        match get_once(make()).await {
            Ok(body) => return Ok(body),
            Err(e) if !e.passes() || attempt == 4 => return Err(e),
            Err(Failure::Status(_, Some(after))) => tokio::time::sleep(Duration::from_secs(after)).await,
            Err(_) => tokio::time::sleep(wait).await,
        }
        wait *= 2;
    }
    unreachable!()
}

/// one page of songs and where the next one is
#[derive(Debug, Default, PartialEq)]
pub(crate) struct Page {
    pub tracks: Vec<ImportTrack>,
    pub total: Option<usize>,
    pub next: Option<String>,
    /// rows moved past, a skipped row included
    pub rows: usize,
}

struct Paged {
    tracks: Vec<ImportTrack>,
    total: Option<usize>,
    stopped_by: Option<String>,
}

// pages from start until the service says there's no more, never looping on one that repeats itself
async fn page_all<F, Fut>(start: usize, on_page: &mut (dyn FnMut(usize, Option<usize>) + Send), fetch: F) -> Paged
where
    F: Fn(usize) -> Fut,
    Fut: std::future::Future<Output = Result<Page, Failure>>,
{
    let mut out = Vec::new();
    let (mut offset, mut total) = (start, None);
    for _ in 0..MAX_PAGES {
        if offset >= MAX_TRACKS {
            break;
        }
        let page = {
            let mut wait = Duration::from_millis(800);
            let mut attempt = 0;
            loop {
                match fetch(offset).await {
                    Ok(p) => break p,
                    Err(e) if !e.passes() || attempt == 4 => return Paged { tracks: out, total, stopped_by: Some(e.message()) },
                    Err(_) => {
                        tokio::time::sleep(wait).await;
                        wait *= 2;
                        attempt += 1;
                    }
                }
            }
        };
        total = page.total.or(total);
        out.extend(page.tracks);
        on_page(out.len(), total);
        if page.rows == 0 {
            break;
        }
        offset += page.rows;
        let at_end = page.next.is_none() && page.total.is_none_or(|t| offset >= t);
        if at_end {
            break;
        }
    }
    Paged { tracks: out, total, stopped_by: None }
}

fn obj<'a>(v: &'a Value, path: &str) -> Option<&'a Value> {
    v.pointer(path)
}

fn str_at<'a>(v: &'a Value, key: &str) -> Option<&'a str> {
    v.get(key).and_then(Value::as_str)
}

// ── spotify ─────────────────────────────────────────────────────────────────────────────────────

/// a spotify playlist's id from a link or a spotify: uri
pub fn spotify_playlist_id(input: &str) -> Option<String> {
    static ID: OnceLock<Regex> = OnceLock::new();
    let id_re = ID.get_or_init(|| Regex::new("^[A-Za-z0-9]{22}$").unwrap());
    let input = input.trim();
    if let Some(rest) = input.strip_prefix("spotify:playlist:") {
        let id = rest.split(['?', '/']).next().unwrap_or("");
        return id_re.is_match(id).then(|| id.to_string());
    }
    let url = url::Url::parse(input).ok()?;
    if !matches!(url.scheme(), "http" | "https") {
        return None;
    }
    let host = url.host_str()?.to_lowercase();
    if host != "spotify.com" && !host.ends_with(".spotify.com") {
        return None;
    }
    let segments: Vec<&str> = url.path_segments()?.filter(|s| !s.is_empty()).collect();
    let at = segments.iter().position(|s| *s == "playlist")?;
    let id = segments.get(at + 1)?;
    id_re.is_match(id).then(|| id.to_string())
}

async fn spotify_fetch(http: &reqwest::Client, id: &str, on_progress: &mut (dyn FnMut(usize, Option<usize>) + Send)) -> Result<Fetched, String> {
    let url = format!("https://open.spotify.com/embed/playlist/{id}");
    let html = get_with_backoff(|| http.get(&url)).await.map_err(|e| match e {
        Failure::Status(404, _) => "Spotify couldn't find that playlist. Check that it's public.".to_string(),
        e => format!("Couldn't load the Spotify playlist ({}).", e.message()),
    })?;
    let embed = parse_spotify_embed(&html).ok_or("Couldn't read that Spotify playlist. Make sure it's public.")?;
    let mut tracks = embed.tracks;
    if tracks.is_empty() {
        return Err("That Spotify playlist has no songs.".into());
    }
    if embed.rows < SPOTIFY_EMBED_LIMIT {
        let hidden = drop_region_hidden(&mut tracks);
        return Ok(Fetched { title: embed.title, cover: embed.cover, tracks, declared: Some(embed.rows), region_hidden: hidden, ..Fetched::default() });
    }
    let Some(token) = embed.token else {
        let hidden = drop_region_hidden(&mut tracks);
        return Ok(Fetched {
            title: embed.title,
            cover: embed.cover,
            tracks,
            stopped_by: Some(format!("Spotify gave no way to read past the first {SPOTIFY_EMBED_LIMIT} songs")),
            region_hidden: hidden,
            ..Fetched::default()
        });
    };
    let first = tracks.len();
    on_progress(first, None);
    let mut progress = |read: usize, total: Option<usize>| on_progress(first + read, total);
    let mut rest = page_all(embed.rows, &mut progress, |offset| spotify_pathfinder_page(http, id, &token, offset)).await;
    if rest.stopped_by.is_some() && rest.tracks.is_empty() {
        // the web player's query refused outright (a changed query hash, say): the web api
        rest = page_all(embed.rows, &mut progress, |offset| spotify_web_api_page(http, id, &token, offset)).await;
    }
    tracks.extend(rest.tracks);
    let hidden = drop_region_hidden(&mut tracks);
    let declared = rest.total.or_else(|| rest.stopped_by.is_none().then_some(tracks.len() + hidden));
    Ok(Fetched { title: embed.title, cover: embed.cover, tracks, declared, stopped_by: rest.stopped_by, region_hidden: hidden })
}

// a row spotify blanked here, a track not licensed in this country, is kept until the end to be counted
fn drop_region_hidden(tracks: &mut Vec<ImportTrack>) -> usize {
    let before = tracks.len();
    tracks.retain(|t| !t.title.is_empty());
    before - tracks.len()
}

#[derive(Debug)]
pub(crate) struct SpotifyEmbed {
    pub title: String,
    pub cover: Option<String>,
    pub tracks: Vec<ImportTrack>,
    /// rows the embed listed, blank ones included
    pub rows: usize,
    pub token: Option<String>,
}

pub(crate) fn parse_spotify_embed(html: &str) -> Option<SpotifyEmbed> {
    static NEXT_DATA: OnceLock<Regex> = OnceLock::new();
    let re = NEXT_DATA.get_or_init(|| Regex::new(r#"(?s)<script id="__NEXT_DATA__" type="application/json">(.*?)</script>"#).unwrap());
    let root: Value = serde_json::from_str(re.captures(html)?.get(1)?.as_str()).ok()?;
    let props = obj(&root, "/props/pageProps")?;
    let entity = obj(props, "/state/data/entity").or_else(|| props.get("entity"))?;
    let title = str_at(entity, "name").or_else(|| str_at(entity, "title")).unwrap_or("Imported Spotify playlist").to_string();
    let cover = entity
        .pointer("/coverArt/sources")
        .and_then(Value::as_array)
        .and_then(|s| s.iter().max_by_key(|x| x.get("width").and_then(Value::as_u64).unwrap_or(0)))
        .and_then(|s| str_at(s, "url"))
        .map(str::to_string);
    let list = entity.get("trackList").or_else(|| entity.get("tracks")).and_then(Value::as_array).cloned().unwrap_or_default();
    let tracks = list
        .iter()
        .filter_map(|row| {
            let title = str_at(row, "title").or_else(|| str_at(row, "name"))?;
            let artist = str_at(row, "subtitle").map(str::to_string).unwrap_or_else(|| {
                row.get("artists").and_then(Value::as_array).map_or(String::new(), |a| a.iter().filter_map(|x| str_at(x, "name")).collect::<Vec<_>>().join(", "))
            });
            Some(ImportTrack::new(title, &artist.replace('\u{a0}', " ")))
        })
        .collect();
    let token = obj(props, "/state/settings/session/accessToken").and_then(Value::as_str).map(str::to_string);
    Some(SpotifyEmbed { title, cover, tracks, rows: list.len(), token })
}

async fn spotify_pathfinder_page(http: &reqwest::Client, id: &str, token: &str, offset: usize) -> Result<Page, Failure> {
    let variables = format!(r#"{{"uri":"spotify:playlist:{id}","offset":{offset},"limit":{SPOTIFY_PAGE},"enableWatchFeedEntrypoint":false}}"#);
    let extensions = format!(r#"{{"persistedQuery":{{"version":1,"sha256Hash":"{FETCH_PLAYLIST_HASH}"}}}}"#);
    let body = get_once(
        http.get(PATHFINDER_URL)
            .query(&[("operationName", "fetchPlaylist"), ("variables", &variables), ("extensions", &extensions)])
            .bearer_auth(token)
            .header("App-platform", "WebPlayer")
            .header("Accept", "application/json"),
    )
    .await?;
    parse_spotify_pathfinder(&body).ok_or(Failure::Status(422, None))
}

pub(crate) fn parse_spotify_pathfinder(body: &str) -> Option<Page> {
    let root: Value = serde_json::from_str(body).ok()?;
    let content = obj(&root, "/data/playlistV2/content")?;
    let items = content.get("items")?.as_array()?;
    let tracks = items
        .iter()
        .filter_map(|item| {
            let data = obj(item, "/itemV2/data")?;
            let artist = data
                .pointer("/artists/items")
                .and_then(Value::as_array)
                .map_or(String::new(), |a| a.iter().filter_map(|x| x.pointer("/profile/name").and_then(Value::as_str)).collect::<Vec<_>>().join(", "));
            Some(ImportTrack::new(str_at(data, "name").unwrap_or(""), &artist))
        })
        .collect();
    Some(Page { tracks, total: content.get("totalCount").and_then(Value::as_u64).map(|t| t as usize), next: None, rows: items.len() })
}

async fn spotify_web_api_page(http: &reqwest::Client, id: &str, token: &str, offset: usize) -> Result<Page, Failure> {
    let url = format!("https://api.spotify.com/v1/playlists/{id}/tracks");
    let (offset_s, limit_s) = (offset.to_string(), SPOTIFY_PAGE.to_string());
    let body = get_once(
        http.get(url)
            .query(&[("offset", offset_s.as_str()), ("limit", &limit_s), ("fields", "items(track(name,artists(name))),total,next")])
            .bearer_auth(token)
            .header("Accept", "application/json"),
    )
    .await?;
    let mut page = parse_spotify_web_api(&body).ok_or(Failure::Status(422, None))?;
    page.rows = if page.next.is_none() { page.tracks.len() } else { SPOTIFY_PAGE };
    Ok(page)
}

pub(crate) fn parse_spotify_web_api(body: &str) -> Option<Page> {
    let root: Value = serde_json::from_str(body).ok()?;
    let tracks = root
        .get("items")?
        .as_array()?
        .iter()
        .filter_map(|item| {
            let track = item.get("track")?;
            let title = str_at(track, "name")?.trim();
            if title.is_empty() {
                return None;
            }
            let artist = track.get("artists").and_then(Value::as_array).map_or(String::new(), |a| a.iter().filter_map(|x| str_at(x, "name")).collect::<Vec<_>>().join(", "));
            Some(ImportTrack::new(title, &artist))
        })
        .collect();
    Some(Page {
        tracks,
        total: root.get("total").and_then(Value::as_u64).map(|t| t as usize),
        next: str_at(&root, "next").map(str::to_string),
        rows: 0,
    })
}

// ── apple music ─────────────────────────────────────────────────────────────────────────────────

/// the canonical playlist url in a pasted link or share text
pub fn apple_playlist_url(input: &str) -> Option<String> {
    static EMBEDDED: OnceLock<Regex> = OnceLock::new();
    static ID: OnceLock<Regex> = OnceLock::new();
    let candidate = EMBEDDED.get_or_init(|| Regex::new(r"(?i)https?://\S*music\.apple\.com/\S+").unwrap()).find(input.trim())?.as_str();
    let url = url::Url::parse(candidate.trim_end_matches(['.', ',', ')', '"'])).ok()?;
    let host = url.host_str()?.to_lowercase();
    if host != "music.apple.com" && !host.ends_with(".music.apple.com") {
        return None;
    }
    let segments: Vec<&str> = url.path_segments()?.filter(|s| !s.is_empty()).collect();
    let at = segments.iter().position(|s| *s == "playlist")?;
    let id_re = ID.get_or_init(|| Regex::new(r"^pl\.(u-)?[A-Za-z0-9]{6,64}$").unwrap());
    let id = segments[at + 1..].iter().rev().find(|s| id_re.is_match(s))?;
    let storefront = segments.first().filter(|s| s.len() == 2 && s.chars().all(|c| c.is_ascii_alphabetic())).copied().unwrap_or("us");
    let slug = segments.get(at + 1).filter(|s| *s != id).copied().unwrap_or("playlist");
    Some(format!("https://music.apple.com/{storefront}/playlist/{slug}/{id}"))
}

static APPLE_TOKEN: Mutex<Option<String>> = Mutex::new(None);

async fn apple_fetch(http: &reqwest::Client, url: &str, on_progress: &mut (dyn FnMut(usize, Option<usize>) + Send)) -> Result<Fetched, String> {
    let html = get_with_backoff(|| http.get(url).header("Accept-Language", "en-US,en;q=0.9")).await.map_err(|e| match e {
        Failure::Status(404, _) => "Apple Music couldn't find that playlist. Check that it's shared publicly.".to_string(),
        e => format!("Couldn't load the Apple Music playlist ({}).", e.message()),
    })?;
    let page = parse_apple_page(&html).ok_or("Couldn't read that Apple Music playlist. Make sure it's shared publicly.")?;
    on_progress(page.tracks.len(), None);
    let Some(_) = apple_next_offset(&html) else {
        let n = page.tracks.len();
        return Ok(Fetched { declared: Some(n), ..page });
    };
    let segments: Vec<&str> = url.trim_start_matches("https://music.apple.com/").split('/').collect();
    let (storefront, id) = (segments.first().copied().unwrap_or("us").to_string(), segments.last().copied().unwrap_or("").to_string());
    let first = page.tracks.len();
    let rest = match apple_developer_token(http, &html).await {
        Ok(token) => {
            let mut progress = |read: usize, total: Option<usize>| on_progress(first + read, total);
            page_all(first, &mut progress, |offset| apple_catalog_page(http, &storefront, &id, token.clone(), offset)).await
        }
        Err(e) => Paged { tracks: Vec::new(), total: None, stopped_by: Some(e) },
    };
    let mut tracks = page.tracks;
    tracks.extend(rest.tracks);
    let declared = rest.total.or_else(|| rest.stopped_by.is_none().then_some(tracks.len()));
    Ok(Fetched { title: page.title, cover: page.cover, tracks, declared, stopped_by: rest.stopped_by, region_hidden: 0 })
}

pub(crate) fn apple_next_offset(html: &str) -> Option<usize> {
    static NEXT: OnceLock<Regex> = OnceLock::new();
    NEXT.get_or_init(|| Regex::new(r#"/v1/catalog/[a-z]{2}/playlists/[^"?]+/tracks\?[^"]*?offset=(\d+)"#).unwrap()).captures(html)?.get(1)?.as_str().parse().ok()
}

async fn apple_developer_token(http: &reqwest::Client, html: &str) -> Result<String, String> {
    if let Some(t) = APPLE_TOKEN.lock().unwrap().clone() {
        return Ok(t);
    }
    let mut scripts = apple_app_scripts(html);
    if scripts.is_empty() {
        // the page in hand may be trimmed; the browse page always loads the app
        let home = get_with_backoff(|| http.get(format!("{APPLE_WEB}/us/browse"))).await.map_err(|e| e.message())?;
        scripts = apple_app_scripts(&home);
    }
    for path in scripts {
        let script = get_with_backoff(|| http.get(format!("{APPLE_WEB}{path}"))).await.map_err(|e| e.message())?;
        if let Some(token) = apple_token_in(&script) {
            *APPLE_TOKEN.lock().unwrap() = Some(token.clone());
            return Ok(token);
        }
    }
    Err("Apple Music's web app had no token to read past the playlist's first page".into())
}

pub(crate) fn apple_app_scripts(html: &str) -> Vec<String> {
    static SRC: OnceLock<Regex> = OnceLock::new();
    SRC.get_or_init(|| Regex::new(r#"<script[^>]+src="(/assets/index[^"]*\.js)""#).unwrap()).captures_iter(html).map(|c| c[1].to_string()).collect()
}

// the bundle holds several jwts for different apple services; the web player's is the one issued to AMPWebPlay
pub(crate) fn apple_token_in(script: &str) -> Option<String> {
    static JWT: OnceLock<Regex> = OnceLock::new();
    let re = JWT.get_or_init(|| Regex::new(r#"["'`](eyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,})["'`]"#).unwrap());
    let mut tokens: Vec<String> = Vec::new();
    for c in re.captures_iter(script) {
        if !tokens.iter().any(|t| t == &c[1]) {
            tokens.push(c[1].to_string());
        }
    }
    let web_play = |t: &String| {
        let payload = t.split('.').nth(1).unwrap_or("");
        base64::engine::general_purpose::URL_SAFE_NO_PAD.decode(payload.trim_end_matches('=')).ok().is_some_and(|b| String::from_utf8_lossy(&b).contains("AMPWebPlay"))
    };
    tokens.iter().find(|t| web_play(t)).or(tokens.first()).cloned()
}

async fn apple_catalog_page(http: &reqwest::Client, storefront: &str, id: &str, token: String, offset: usize) -> Result<Page, Failure> {
    let url = format!("{APPLE_API}/v1/catalog/{storefront}/playlists/{id}/tracks?offset={offset}&limit={APPLE_PAGE}");
    let body = get_once(http.get(url).bearer_auth(&token).header("Origin", APPLE_WEB).header("Accept", "application/json")).await.inspect_err(|e| {
        // a stale token: fetch a fresh one next time instead of failing every import
        if matches!(e, Failure::Status(401 | 403, _)) {
            *APPLE_TOKEN.lock().unwrap() = None;
        }
    })?;
    let mut page = parse_apple_tracks(&body).ok_or(Failure::Status(422, None))?;
    page.rows = if page.next.is_none() { page.tracks.len() } else { APPLE_PAGE };
    Ok(page)
}

pub(crate) fn parse_apple_tracks(body: &str) -> Option<Page> {
    let root: Value = serde_json::from_str(body).ok()?;
    let tracks = root
        .get("data")?
        .as_array()?
        .iter()
        .filter_map(|row| {
            let a = row.get("attributes")?;
            let title = str_at(a, "name")?.trim();
            (!title.is_empty()).then(|| ImportTrack::new(title, str_at(a, "artistName").unwrap_or("")))
        })
        .collect();
    Some(Page {
        tracks,
        total: root.pointer("/meta/total").and_then(Value::as_u64).map(|t| t as usize),
        next: str_at(&root, "next").map(str::to_string),
        rows: 0,
    })
}

/// a playlist page's embedded songs, or its schema.org block when that shape changes
pub(crate) fn parse_apple_page(html: &str) -> Option<Fetched> {
    static SERVER: OnceLock<Regex> = OnceLock::new();
    static LD: OnceLock<Regex> = OnceLock::new();
    let server = SERVER.get_or_init(|| Regex::new(r#"(?s)<script[^>]*id="serialized-server-data"[^>]*>(.*?)</script>"#).unwrap());
    let ld = LD.get_or_init(|| Regex::new(r#"(?s)<script[^>]*type="application/ld\+json"[^>]*>(.*?)</script>"#).unwrap());
    server
        .captures(html)
        .and_then(|c| apple_server_data(&c[1]))
        .or_else(|| ld.captures_iter(html).find_map(|c| apple_ld_json(&c[1])))
}

fn find_arrays<'a>(v: &'a Value, key: &str, out: &mut Vec<&'a Vec<Value>>) {
    match v {
        Value::Object(m) => {
            for (k, x) in m {
                match x {
                    Value::Array(a) if k == key => out.push(a),
                    _ => find_arrays(x, key, out),
                }
            }
        }
        Value::Array(a) => a.iter().for_each(|x| find_arrays(x, key, out)),
        _ => {}
    }
}

fn apple_server_data(raw: &str) -> Option<Fetched> {
    let root: Value = serde_json::from_str(raw).ok()?;
    let mut arrays = Vec::new();
    find_arrays(&root, "sections", &mut arrays);
    let sections: Vec<&Value> = arrays.into_iter().flatten().filter(|s| s.is_object()).collect();
    let items = |s: &&Value| s.get("items").and_then(Value::as_array).cloned().unwrap_or_default();
    let header = sections.iter().find(|s| str_at(s, "itemKind").is_some_and(|k| k.to_lowercase().contains("headerlockup"))).and_then(|s| items(s).into_iter().next());
    let tracks: Vec<ImportTrack> = sections
        .iter()
        .filter(|s| str_at(s, "itemKind") == Some("trackLockup"))
        .flat_map(items)
        .filter_map(|item| {
            let title = str_at(&item, "title")?.trim().to_string();
            if title.is_empty() {
                return None;
            }
            let artist = str_at(&item, "artistName").map(str::to_string).unwrap_or_else(|| {
                item.get("subtitleLinks").and_then(Value::as_array).map_or(String::new(), |l| l.iter().filter_map(|x| str_at(x, "title")).collect::<Vec<_>>().join(", "))
            });
            Some(ImportTrack::new(&title, &artist))
        })
        .collect();
    if tracks.is_empty() {
        return None;
    }
    let header = header.unwrap_or(Value::Null);
    let cover = header.get("artwork").map(|a| a.get("dictionary").unwrap_or(a)).and_then(|d| str_at(d, "url")).map(|u| u.replace("{w}", "600").replace("{h}", "600").replace("{f}", "jpg"));
    Some(Fetched {
        title: str_at(&header, "title").map(str::trim).filter(|t| !t.is_empty()).unwrap_or("Imported Apple Music playlist").to_string(),
        cover,
        tracks,
        ..Fetched::default()
    })
}

fn apple_ld_json(raw: &str) -> Option<Fetched> {
    let v: Value = serde_json::from_str(raw).ok()?;
    if str_at(&v, "@type") != Some("MusicPlaylist") {
        return None;
    }
    let tracks: Vec<ImportTrack> = v
        .get("track")
        .and_then(Value::as_array)?
        .iter()
        .filter_map(|t| {
            let title = str_at(t, "name")?.trim();
            if title.is_empty() {
                return None;
            }
            let artist = match t.get("byArtist") {
                Some(Value::Array(a)) => a.iter().filter_map(|x| str_at(x, "name")).collect::<Vec<_>>().join(", "),
                Some(o @ Value::Object(_)) => str_at(o, "name").unwrap_or("").to_string(),
                _ => String::new(),
            };
            Some(ImportTrack::new(title, &artist))
        })
        .collect();
    (!tracks.is_empty()).then(|| Fetched {
        title: str_at(&v, "name").unwrap_or("Imported Apple Music playlist").to_string(),
        cover: str_at(&v, "image").map(str::to_string),
        tracks,
        ..Fetched::default()
    })
}

// ── amazon music and pasted text ────────────────────────────────────────────────────────────────

fn amazon_url() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    R.get_or_init(|| Regex::new(r"(?i)https?://(?:www\.)?(?:music\.amazon\.[a-z.]{2,10}(?:/\S*)?|amazon\.[a-z.]{2,10}/music\S*)").unwrap())
}

pub fn is_amazon_link(input: &str) -> bool {
    amazon_url().is_match(input.trim())
}

/// the songs in pasted text, in order and without exact repeats
pub fn parse_tracklist(text: &str) -> Vec<ImportTrack> {
    let lines: Vec<&str> = text
        .lines()
        .map(str::trim)
        .filter(|l| !l.is_empty() && !amazon_url().is_match(l) && !l.to_lowercase().starts_with("http"))
        .collect();
    if lines.is_empty() {
        return Vec::new();
    }
    let parsed = parse_csv(&lines).or_else(|| parse_copied_page(&lines)).unwrap_or_else(|| parse_simple_lines(&lines));
    let mut seen = std::collections::HashSet::new();
    parsed
        .into_iter()
        .map(|t| ImportTrack::new(&clean_title(&t.title), &t.artist))
        .filter(|t| !t.title.is_empty() && seen.insert(t.clone()))
        .collect()
}

// amazon tags titles "Song [Explicit]", which no other service prints
fn clean_title(title: &str) -> String {
    static TAG: OnceLock<Regex> = OnceLock::new();
    let t = TAG.get_or_init(|| Regex::new(r"(?i)\s*\[(explicit|clean)]\s*$").unwrap()).replace(title, "");
    leading_index().replace(&t, "").trim().to_string()
}

fn leading_index() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    R.get_or_init(|| Regex::new(r"^\d{1,4}[.)]\s+").unwrap())
}

fn duration_line() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    R.get_or_init(|| Regex::new(r"^\d{1,2}:\d{2}(:\d{2})?$").unwrap())
}

fn parse_csv(lines: &[&str]) -> Option<Vec<ImportTrack>> {
    const TITLES: &[&str] = &["title", "track", "track name", "track title", "song", "song name", "name"];
    const ARTISTS: &[&str] = &["artist", "artists", "artist name", "artist name(s)", "artist(s)", "performer"];
    let header: Vec<String> = split_csv(lines[0]).iter().map(|h| h.trim().to_lowercase()).collect();
    let title_col = header.iter().position(|h| TITLES.contains(&h.as_str()))?;
    let artist_col = header.iter().position(|h| ARTISTS.contains(&h.as_str()))?;
    Some(
        lines[1..]
            .iter()
            .filter_map(|line| {
                let cells = split_csv(line);
                let title = cells.get(title_col)?.trim();
                (!title.is_empty()).then(|| ImportTrack::new(title, cells.get(artist_col).map_or("", |s| s.as_str())))
            })
            .collect(),
    )
}

fn split_csv(line: &str) -> Vec<String> {
    let count = |c| line.chars().filter(|x| *x == c).count();
    let sep = if count('\t') > count(',') {
        '\t'
    } else if count(';') > count(',') {
        ';'
    } else {
        ','
    };
    let (mut out, mut cell, mut quoted) = (Vec::new(), String::new(), false);
    let mut chars = line.chars().peekable();
    while let Some(c) = chars.next() {
        match c {
            '"' if quoted && chars.peek() == Some(&'"') => {
                cell.push('"');
                chars.next();
            }
            '"' => quoted = !quoted,
            c if c == sep && !quoted => out.push(std::mem::take(&mut cell)),
            c => cell.push(c),
        }
    }
    out.push(cell);
    out
}

// a copied amazon track list reads as one block per song, title, artist, maybe the album, then its duration
fn parse_copied_page(lines: &[&str]) -> Option<Vec<ImportTrack>> {
    static INDEX_ONLY: OnceLock<Regex> = OnceLock::new();
    let index_only = INDEX_ONLY.get_or_init(|| Regex::new(r"^\d{1,4}\.?$").unwrap());
    let durations = lines.iter().filter(|l| duration_line().is_match(l)).count();
    if durations < 2 || durations < lines.len() / 6 {
        return None;
    }
    let (mut out, mut block) = (Vec::new(), Vec::new());
    for line in lines {
        if duration_line().is_match(line) {
            let fields: Vec<&&str> = block.iter().filter(|l: &&&str| !index_only.is_match(l) && !l.eq_ignore_ascii_case("explicit") && !l.eq_ignore_ascii_case("e")).collect();
            if let Some(title) = fields.first() {
                out.push(ImportTrack::new(title, fields.get(1).map_or("", |a| a)));
            }
            block.clear();
        } else {
            block.push(*line);
        }
    }
    (!out.is_empty()).then_some(out)
}

fn parse_simple_lines(lines: &[&str]) -> Vec<ImportTrack> {
    static SEP: OnceLock<Regex> = OnceLock::new();
    static BY: OnceLock<Regex> = OnceLock::new();
    let sep = SEP.get_or_init(|| Regex::new(r"\s+[-–—]\s+").unwrap());
    let by = BY.get_or_init(|| Regex::new(r"(?i)\s+by\s+").unwrap());
    lines
        .iter()
        .filter_map(|line| {
            let text = leading_index().replace(line, "").trim().to_string();
            if text.is_empty() || duration_line().is_match(&text) {
                return None;
            }
            let tab: Vec<&str> = text.split('\t').map(str::trim).filter(|s| !s.is_empty()).collect();
            Some(if tab.len() >= 2 {
                ImportTrack::new(tab[0], tab[1])
            } else if let Some((t, a)) = sep.splitn(&text, 2).collect::<Vec<_>>().split_first().filter(|(_, r)| !r.is_empty()).map(|(t, r)| (*t, r[0])) {
                ImportTrack::new(t, a)
            } else if let Some((t, a)) = by.splitn(&text, 2).collect::<Vec<_>>().split_first().filter(|(_, r)| !r.is_empty()).map(|(t, r)| (*t, r[0])) {
                ImportTrack::new(t, a)
            } else {
                ImportTrack::new(&text, "")
            })
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn t(title: &str, artist: &str) -> ImportTrack {
        ImportTrack::new(title, artist)
    }

    #[test]
    fn links_are_recognised() {
        assert_eq!(spotify_playlist_id("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc").as_deref(), Some("37i9dQZF1DXcBWIGoYBM5M"));
        assert_eq!(spotify_playlist_id("https://open.spotify.com/intl-de/playlist/37i9dQZF1DXcBWIGoYBM5M").as_deref(), Some("37i9dQZF1DXcBWIGoYBM5M"));
        assert_eq!(spotify_playlist_id("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M").as_deref(), Some("37i9dQZF1DXcBWIGoYBM5M"));
        assert_eq!(spotify_playlist_id("https://evil.com/playlist/37i9dQZF1DXcBWIGoYBM5M"), None);
        assert_eq!(
            apple_playlist_url("Listen on Apple Music: https://music.apple.com/in/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb.").as_deref(),
            Some("https://music.apple.com/in/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb")
        );
        assert!(matches!(detect("https://music.amazon.in/playlists/B0ABCDEF12"), Some(Source::AmazonLink)));
    }

    #[test]
    fn pasted_text_reads_in_every_shape() {
        assert_eq!(parse_tracklist("1. Yellow - Coldplay\nHello by Adele\nShape of You\tEd Sheeran"), vec![t("Yellow", "Coldplay"), t("Hello", "Adele"), t("Shape of You", "Ed Sheeran")]);
        assert_eq!(parse_tracklist("Track Name,Artist Name(s)\n\"Hello, Goodbye\",The Beatles\nYesterday,The Beatles"), vec![t("Hello, Goodbye", "The Beatles"), t("Yesterday", "The Beatles")]);
        let copied = "1\nKesariya [Explicit]\nPritam\nBrahmastra\n4:28\n2\nApna Bana Le\nSachin-Jigar\nBhediya\n3:24";
        assert_eq!(parse_tracklist(copied), vec![t("Kesariya", "Pritam"), t("Apna Bana Le", "Sachin-Jigar")]);
        assert_eq!(parse_tracklist("Yellow - Coldplay\nYellow - Coldplay"), vec![t("Yellow", "Coldplay")]);
    }

    #[test]
    fn spotify_pages_parse() {
        let html = r#"<html><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{"name":"Mix","coverArt":{"sources":[{"url":"https://i/a.jpg","width":300},{"url":"https://i/b.jpg","width":640}]},"trackList":[{"title":"Yellow","subtitle":"Coldplay"},{"title":"","subtitle":"X","uri":"spotify:track:0000000000000000000000"}]}},"settings":{"session":{"accessToken":"tok"}}}}}}</script></html>"#;
        let e = parse_spotify_embed(html).unwrap();
        assert_eq!((e.title.as_str(), e.cover.as_deref(), e.rows, e.token.as_deref()), ("Mix", Some("https://i/b.jpg"), 2, Some("tok")));
        let mut tracks = e.tracks;
        assert_eq!(drop_region_hidden(&mut tracks), 1);
        assert_eq!(tracks, vec![t("Yellow", "Coldplay")]);

        let pf = r#"{"data":{"playlistV2":{"content":{"totalCount":250,"items":[{"itemV2":{"data":{"name":"Hello","artists":{"items":[{"profile":{"name":"Adele"}}]}}}}]}}}}"#;
        assert_eq!(parse_spotify_pathfinder(pf).unwrap(), Page { tracks: vec![t("Hello", "Adele")], total: Some(250), next: None, rows: 1 });
        let api = r#"{"items":[{"track":{"name":"Hello","artists":[{"name":"Adele"}]}},{"track":null}],"total":2,"next":null}"#;
        assert_eq!(parse_spotify_web_api(api).unwrap().tracks, vec![t("Hello", "Adele")]);
    }

    #[test]
    fn apple_pages_parse() {
        let html = r#"<script type="application/json" id="serialized-server-data">[{"data":{"sections":[{"itemKind":"containerDetailHeaderLockup","items":[{"title":"Hits","artwork":{"dictionary":{"url":"https://a/{w}x{h}bb.{f}"}}}]},{"itemKind":"trackLockup","items":[{"title":"Yellow","artistName":"Coldplay"}]}]}}]</script><a href="/v1/catalog/us/playlists/pl.abc/tracks?l=en&amp;offset=100">"#;
        let p = parse_apple_page(html).unwrap();
        assert_eq!((p.title.as_str(), p.cover.as_deref(), p.tracks.clone()), ("Hits", Some("https://a/600x600bb.jpg"), vec![t("Yellow", "Coldplay")]));
        assert_eq!(apple_next_offset(html), Some(100));
        let body = r#"{"data":[{"attributes":{"name":"Hello","artistName":"Adele"}}],"next":"/v1/x?offset=200","meta":{"total":321}}"#;
        let page = parse_apple_tracks(body).unwrap();
        assert_eq!((page.tracks, page.total, page.next.is_some()), (vec![t("Hello", "Adele")], Some(321), true));
        // a payload naming AMPWebPlay is the web player's token
        let enc = |s: &str| base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(s);
        let other = format!("eyJhbGciOiJFUzI1NiJ9.{}.sigsigsigsig", enc(r#"{"iss":"OtherService1"}"#));
        let web = format!("eyJhbGciOiJFUzI1NiJ9.{}.sigsigsigsig", enc(r#"{"iss":"AMPWebPlay"}"#));
        assert_eq!(apple_token_in(&format!(r#"a="{other}";b="{web}""#)), Some(web));
    }

    #[tokio::test]
    async fn paging_stops_at_the_end_and_never_loops() {
        let mut seen = Vec::new();
        let mut progress = |read: usize, _| seen.push(read);
        let got = page_all(100, &mut progress, |offset| async move {
            Ok(Page { tracks: vec![ImportTrack::new(&format!("s{offset}"), "")], total: Some(300), next: None, rows: 100 })
        })
        .await;
        assert_eq!(got.tracks.len(), 2);
        assert_eq!(seen, vec![1, 2]);
        let stuck = page_all(0, &mut |_, _| {}, |_| async { Ok(Page { tracks: vec![], total: None, next: Some("x".into()), rows: 0 }) }).await;
        assert!(stuck.tracks.is_empty() && stuck.stopped_by.is_none());
    }

    // reaches the service, so only run by hand: IMPORT_URL=<link> cargo test live_import -- --ignored --nocapture
    #[tokio::test]
    #[ignore]
    async fn live_import() {
        let http = reqwest::Client::new();
        let link = std::env::var("IMPORT_URL").unwrap_or_else(|_| "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M".into());
        let source = detect(&link).unwrap();
        let got = fetch(&http, &source, &mut |r, t| println!("read {r} of {t:?}")).await.unwrap();
        println!("{} songs={} declared={:?} stopped={:?} first={:?}", got.title, got.tracks.len(), got.declared, got.stopped_by, got.tracks.first());
        for t in &got.tracks {
            println!("SRC {} | {}", t.title, t.artist);
        }
        assert!(!got.tracks.is_empty());
    }
}
