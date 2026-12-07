// invite links for youtube music's own collaborative playlists, as sonara's CollabInviteLink reads and writes them:
// music.youtube.com / www.youtube.com / youtube.com `playlist?list=<id>&jct=<token>`, `bitchord://collab/ytm/<id>?jct=`,
// a bare `ytm:<id>:<token>`, or any of those inside a pasted sentence. sonara's own server links (`bci_…`) aren't read:
// the desktop never had a server set, so it only ever made youtube music links.

use base64::Engine;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Invite {
    pub playlist_id: String,
    pub token: String,
}

impl Invite {
    /// the link music.youtube.com itself hands out, which opens in a browser as well as in sonara
    pub fn url(&self) -> String {
        format!("https://music.youtube.com/playlist?list={}&jct={}", self.playlist_id, percent_encode(&self.token))
    }
}

fn is_playlist_id(s: &str) -> bool {
    (8..=128).contains(&s.len()) && s.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_' || b == b'-')
}

fn is_token(s: &str) -> bool {
    (4..=512).contains(&s.len()) && s.bytes().all(|b| b.is_ascii_alphanumeric() || b"_+=/.-".contains(&b))
}

/// the invite in whatever was pasted, or None
pub fn parse(raw: &str) -> Option<Invite> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }
    if let Some(found) = parse_one(trimmed) {
        return Some(found);
    }
    // a link inside a message, "join my playlist: https://…"
    trimmed.split_whitespace().find_map(|w| {
        let lower = w.to_ascii_lowercase();
        let start = ["https://", "http://", "bitchord://", "intent://"].iter().filter_map(|p| lower.find(p)).min()?;
        parse_one(w[start..].trim_end_matches(['.', ',', ')', ']', '>', '"', '\'']))
    })
}

fn parse_one(input: &str) -> Option<Invite> {
    if let Some(rest) = input.strip_prefix("ytm:") {
        let (id, token) = rest.split_once(':')?;
        return (is_playlist_id(id) && is_token(token)).then(|| Invite { playlist_id: id.into(), token: token.into() });
    }
    let cleaned = input.split('#').next().unwrap_or(input);
    let (path, query) = cleaned.split_once('?').unwrap_or((cleaned, ""));
    let token = query_param(query, "jct")?;
    if !is_token(&token) {
        return None;
    }
    let lower = path.to_ascii_lowercase();
    if lower.starts_with("bitchord://collab/ytm/") || lower.starts_with("intent://collab/ytm/") {
        let id = path.rsplit('/').next()?.trim_start_matches("VL");
        return is_playlist_id(id).then(|| Invite { playlist_id: id.into(), token });
    }
    let list = query_param(query, "list")?;
    let list = list.strip_prefix("VL").unwrap_or(&list).trim().to_string();
    (is_playlist_id(&list) && is_youtube(&lower)).then_some(Invite { playlist_id: list, token })
}

fn is_youtube(lower_path: &str) -> bool {
    let Some(rest) = lower_path.strip_prefix("https://").or_else(|| lower_path.strip_prefix("http://")) else { return false };
    let host = rest.split(['/', ':']).next().unwrap_or("");
    matches!(host, "music.youtube.com" | "www.youtube.com" | "youtube.com" | "m.youtube.com")
}

fn query_param(query: &str, key: &str) -> Option<String> {
    query.split('&').find_map(|pair| {
        let (k, v) = pair.split_once('=')?;
        k.eq_ignore_ascii_case(key).then(|| percent_decode(v))
    })
}

fn percent_decode(s: &str) -> String {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Some(v) = std::str::from_utf8(&bytes[i + 1..i + 3]).ok().and_then(|h| u8::from_str_radix(h, 16).ok()) {
                out.push(v);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn percent_encode(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    for b in s.bytes() {
        if b.is_ascii_alphanumeric() || b"-_.~".contains(&b) {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

fn varint(mut value: usize, out: &mut Vec<u8>) {
    while value >= 0x80 {
        out.push((value as u8 & 0x7f) | 0x80);
        value >>= 7;
    }
    out.push(value as u8);
}

// url-safe base64 with the padding percent-encoded, as youtube's pages embed params
fn params(bytes: &[u8]) -> String {
    base64::engine::general_purpose::URL_SAFE.encode(bytes).replace('=', "%3D")
}

/// `browse` params carrying an invite's token, byte for byte what music.youtube.com's server builds for
/// `/playlist?list=…&jct=…`: field 39 holds the token, field 88 a fixed `{1: 600}`
pub fn invite_browse_params(token: &str) -> String {
    let mut bytes = vec![0xBA, 0x02];
    varint(token.len(), &mut bytes);
    bytes.extend_from_slice(token.as_bytes());
    bytes.extend_from_slice(&[0xC2, 0x05, 0x03, 0x08, 0xD8, 0x04]);
    params(&bytes)
}

/// `get_panel` params for a playlist's collaborators panel: field 138 wrapping `{1: playlist id}`
pub fn collaborators_panel_params(playlist_id: &str) -> String {
    let id = playlist_id.strip_prefix("VL").unwrap_or(playlist_id).as_bytes();
    let mut inner = vec![0x0A];
    varint(id.len(), &mut inner);
    inner.extend_from_slice(id);
    let mut bytes = vec![0xD2, 0x08];
    varint(inner.len(), &mut bytes);
    bytes.extend_from_slice(&inner);
    params(&bytes)
}
