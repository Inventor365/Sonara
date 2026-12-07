// the youtube music calls a collaborative playlist is made of, ported from sonara's Innertube (createPlaylist,
// editPlaylist and the collaboration calls). all go through music.youtube.com's own client, signed with the session

use super::parse;
use crate::youtube::innertube::{ApiError, InnerTube};
use crate::youtube::json::Json;
use serde_json::{json, Value};
use std::collections::{HashMap, HashSet};
use std::time::Duration;

/// how long a new playlist or a fresh invite takes to reach every replica is waited out in steps this long
pub const SETTLE: Duration = Duration::from_millis(2_500);

// rounds of a join; with SETTLE this spans the ~20 s a fresh invite token takes to propagate
const JOIN_ATTEMPTS: usize = 7;
const RETRYABLE_JOIN: [u16; 9] = [400, 401, 403, 404, 409, 429, 500, 502, 503];

// any catalogue track: get_add_to_playlist needs something to "save" to list where it could go
const PROBE_VIDEO: &str = "dQw4w9WgXcQ";

const CHANNEL_CREATION_KEYS: [&str; 3] = ["channelCreationDialogRenderer", "createCoreIdentityModalRenderer", "channelCreationFormEndpoint"];

fn refused(message: String) -> ApiError {
    ApiError { status: None, message, detail: String::new() }
}

pub fn is_video_id(id: &str) -> bool {
    id.len() == 11 && id.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_' || b == b'-')
}

fn raw(id: &str) -> &str {
    id.strip_prefix("VL").unwrap_or(id)
}

fn require_session(it: &InnerTube) -> Result<(), ApiError> {
    if it.session().is_none() {
        return Err(refused("Sign in to YouTube Music first (Settings → Integrations → YouTube Music).".into()));
    }
    Ok(())
}

/// a playlist page, retried over a network hiccup or a 5xx
pub async fn browse(it: &InnerTube, browse_id: &str, params: Option<&str>) -> Result<Json, ApiError> {
    let mut body = json!({ "browseId": browse_id });
    if let Some(p) = params {
        body["params"] = Value::String(p.to_string());
    }
    let mut last = None;
    for attempt in 0..3 {
        if attempt > 0 {
            tokio::time::sleep(Duration::from_millis(400 * attempt as u64)).await;
        }
        match it.post_status("browse", body.clone(), &[]).await {
            Ok(page) => return Ok(page),
            Err(e) if e.status.is_none_or(|s| s >= 500) => last = Some(e),
            Err(e) => return Err(e),
        }
    }
    Err(last.unwrap())
}

pub async fn browse_continuation(it: &InnerTube, token: &str) -> Result<Json, ApiError> {
    let mut last = None;
    for attempt in 0..3 {
        if attempt > 0 {
            tokio::time::sleep(Duration::from_millis(400 * attempt as u64)).await;
        }
        match it.post_status("browse", json!({}), &[("continuation", token), ("ctoken", token), ("type", "next")]).await {
            Ok(page) => return Ok(page),
            Err(e) if e.status.is_none_or(|s| s >= 500) => last = Some(e),
            Err(e) => return Err(e),
        }
    }
    Err(last.unwrap())
}

/// edits to a playlist applied together. the endpoint answers 200 with a failed status when it refuses (a playlist the
/// account only saved, say), so the body is read as well as the status line
pub async fn edit(it: &InnerTube, playlist_id: &str, actions: Vec<Value>) -> Result<Json, ApiError> {
    require_session(it)?;
    let response = it.post_status("browse/edit_playlist", json!({ "playlistId": raw(playlist_id), "actions": actions }), &[]).await?;
    if let Some(status) = response.get("status").str() {
        if !status.contains("SUCCEEDED") {
            return Err(refused(format!("YouTube Music refused the edit ({status}).")));
        }
    }
    Ok(response)
}

pub async fn rename(it: &InnerTube, playlist_id: &str, title: &str) -> Result<(), ApiError> {
    edit(it, playlist_id, vec![json!({ "action": "ACTION_SET_PLAYLIST_NAME", "playlistName": clean_title(title) })]).await.map(|_| ())
}

pub async fn set_description(it: &InnerTube, playlist_id: &str, description: &str) -> Result<(), ApiError> {
    let text = clean_description(description).unwrap_or_default();
    edit(it, playlist_id, vec![json!({ "action": "ACTION_SET_PLAYLIST_DESCRIPTION", "playlistDescription": text })]).await.map(|_| ())
}

pub async fn set_privacy(it: &InnerTube, playlist_id: &str, privacy: &str) -> Result<(), ApiError> {
    edit(it, playlist_id, vec![json!({ "action": "ACTION_SET_PLAYLIST_PRIVACY", "playlistPrivacy": privacy })]).await.map(|_| ())
}

/// the titles youtube music takes: no angle brackets, never blank
pub fn clean_title(raw: &str) -> String {
    let t = raw.trim().replace('<', "‹").replace('>', "›");
    if t.is_empty() { "Collaborative Playlist".into() } else { t }
}

pub fn clean_description(raw: &str) -> Option<String> {
    let mut out = String::with_capacity(raw.len());
    let mut in_tag = false;
    for c in raw.chars() {
        match c {
            '<' => in_tag = true,
            '>' if in_tag => in_tag = false,
            _ if !in_tag => out.push(c),
            _ => {}
        }
    }
    let t = out.replace('>', "›").trim().to_string();
    (!t.is_empty()).then_some(t)
}

/// makes a playlist and returns its id. an unlisted create youtube refuses is tried again private and promoted after,
/// and an account with no youtube channel is told so
pub async fn create_playlist(it: &InnerTube, title: &str, privacy: &str, description: &str, video_ids: &[String]) -> Result<String, ApiError> {
    require_session(it)?;
    let title = clean_title(title);
    let description = clean_description(description);
    let videos: Vec<&String> = video_ids.iter().filter(|v| is_video_id(v)).collect();
    let send = |privacy: &'static str| {
        let mut body = json!({ "title": title, "privacyStatus": privacy });
        if let Some(d) = &description {
            body["description"] = Value::String(d.clone());
        }
        if !videos.is_empty() {
            body["videoIds"] = json!(videos);
        }
        async move { it.post_status("playlist/create", body, &[]).await }
    };
    let wanted: &'static str = match privacy {
        "PUBLIC" => "PUBLIC",
        "PRIVATE" => "PRIVATE",
        _ => "UNLISTED",
    };
    let mut last = send(wanted).await?;
    if let Some(id) = parse::created_playlist_id(&last) {
        return Ok(id);
    }
    if wanted != "PRIVATE" {
        if let Ok(private) = send("PRIVATE").await {
            if let Some(id) = parse::created_playlist_id(&private) {
                let _ = set_privacy(it, &id, wanted).await;
                return Ok(id);
            }
            last = private;
        }
    }
    // a 200 with no id and no dialog may still have made it: look in the library once
    if !last.get("error").exists() && !CHANNEL_CREATION_KEYS.iter().any(|k| parse::has_key(&last, k)) {
        if let Ok(lib) = it.post_status("browse", json!({ "browseId": "FEmusic_liked_playlists" }), &[]).await {
            if let Some((id, _)) = parse::library_playlists(&lib).into_iter().find(|(_, t)| *t == title) {
                if wanted != "PRIVATE" {
                    let _ = set_privacy(it, &id, wanted).await;
                }
                return Ok(id);
            }
        }
    }
    Err(refused(diagnose_create(&last)))
}

fn diagnose_create(response: &Json) -> String {
    if let Some(msg) = response.get("error").get("message").string() {
        return format!("YouTube Music refused to make the playlist: {msg}");
    }
    if CHANNEL_CREATION_KEYS.iter().any(|k| parse::has_key(response, k)) || response.0.to_string().to_lowercase().contains("youtubesignuprequired") {
        return "This Google account doesn't have a YouTube channel yet, and YouTube Music needs one to make playlists. Open youtube.com, make the channel once, then try again.".into();
    }
    if parse::find_string(response, "tag").as_deref() == Some("PAfeature_enablement") {
        return "YouTube Music held back making playlists on this account for now. Wait a moment and try again.".into();
    }
    "YouTube Music didn't hand back a playlist. Check this Google account has YouTube Music and try again.".into()
}

pub async fn delete_playlist(it: &InnerTube, playlist_id: &str) -> Result<(), ApiError> {
    require_session(it)?;
    it.post_status("playlist/delete", json!({ "playlistId": raw(playlist_id) }), &[]).await.map(|_| ())
}

/// adds songs and returns video id → set-video id for the rows the answer named, which a later removal needs. with
/// `settle`, a refusal a just-made playlist gives (403, 409, 503) is waited out a few times
pub async fn add_songs(it: &InnerTube, playlist_id: &str, video_ids: &[String], allow_duplicates: bool, settle: bool) -> Result<HashMap<String, String>, ApiError> {
    let actions: Vec<Value> = video_ids
        .iter()
        .map(|v| v.trim())
        .filter(|v| !v.is_empty())
        .map(|v| {
            let mut a = json!({ "action": "ACTION_ADD_VIDEO", "addedVideoId": v });
            if allow_duplicates {
                a["dedupeOption"] = json!("DEDUPE_OPTION_SKIP");
            }
            a
        })
        .collect();
    if actions.is_empty() {
        return Ok(HashMap::new());
    }
    let attempts = if settle { 4 } else { 1 };
    let mut last = None;
    for attempt in 0..attempts {
        if attempt > 0 {
            tokio::time::sleep(SETTLE).await;
        }
        match edit(it, playlist_id, actions.clone()).await {
            Ok(response) => {
                return Ok(response
                    .get("playlistEditResults")
                    .array()
                    .iter()
                    .filter_map(|r| {
                        let added = r.get("playlistEditVideoAddedResultData");
                        Some((added.get("videoId").string()?, added.get("setVideoId").string()?))
                    })
                    .collect());
            }
            Err(e) => {
                let retry = settle && matches!(e.status, Some(403 | 409 | 503));
                last = Some(e);
                if !retry {
                    break;
                }
            }
        }
    }
    Err(last.unwrap())
}

/// removes rows, each named by its set-video id and video id (the same song added twice is two rows)
pub async fn remove_songs(it: &InnerTube, playlist_id: &str, entries: &[(String, String)]) -> Result<(), ApiError> {
    let actions = entries.iter().map(|(set, vid)| json!({ "action": "ACTION_REMOVE_VIDEO", "setVideoId": set, "removedVideoId": vid })).collect();
    edit(it, playlist_id, actions).await.map(|_| ())
}

/// saves a playlist to the library, or takes it off
pub async fn rate_playlist(it: &InnerTube, playlist_id: &str, saved: bool) -> Result<(), ApiError> {
    require_session(it)?;
    let endpoint = if saved { "like/like" } else { "like/removelike" };
    let response = it.post_status(endpoint, json!({ "target": { "playlistId": raw(playlist_id) } }), &[]).await?;
    match response.get("error").get("message").string() {
        Some(msg) => Err(refused(format!("YouTube Music refused the change: {msg}"))),
        None => Ok(()),
    }
}

/// turns on collaboration and returns the `…&jct=` invite link. collaborators can't edit a private playlist, so with
/// `ensure_unlisted` it's made unlisted first (once: youtube takes a while to pass that on, and asking again restarts it)
pub async fn enable_collaboration(it: &InnerTube, playlist_id: &str, ensure_unlisted: bool, attempts: usize) -> Result<String, ApiError> {
    let id = raw(playlist_id);
    if ensure_unlisted {
        let _ = set_privacy(it, id, "UNLISTED").await;
    }
    let mut last = None;
    for attempt in 0..attempts.max(1) {
        if attempt > 0 {
            tokio::time::sleep(SETTLE).await;
        }
        match edit(it, id, vec![json!({ "action": "ACTION_CREATE_COLLABORATION_INVITE_LINK" })]).await {
            Ok(response) => {
                if let Some(url) = parse::invite_url(&response, id).filter(|u| u.contains("jct=")) {
                    return Ok(url);
                }
                if let Ok(page) = browse(it, &format!("VL{id}"), None).await {
                    let params = parse::header(&page, id).and_then(|h| h.panel_params);
                    if let Ok(panel) = collaborators_panel(it, params.as_deref(), id).await {
                        if let Some(url) = parse::invite_url(&panel, id).filter(|u| u.contains("jct=")) {
                            return Ok(url);
                        }
                    }
                }
            }
            Err(e) => {
                let message = e.message.clone();
                if attempt == 0 && !ensure_unlisted && (e.status == Some(400) || message.contains("PRECONDITION")) {
                    let _ = set_privacy(it, id, "UNLISTED").await;
                }
                let retry = matches!(e.status, Some(400 | 404 | 409 | 500 | 503)) || message.contains("PRECONDITION") || message.contains("STATUS_FAILED");
                last = Some(e);
                if !retry {
                    break;
                }
            }
        }
    }
    Err(last.unwrap_or_else(|| refused("YouTube Music is still setting up sharing on this playlist. Try again in a few seconds.".into())))
}

/// every playlist youtube music would let this account add a song to: its own and the ones it has joined. a read-only
/// viewer of a collaborative playlist is never among them, which makes this the word on whether a join took
pub async fn editable_ids(it: &InnerTube, probe: Option<&str>) -> HashSet<String> {
    if it.session().is_none() {
        return HashSet::new();
    }
    let probe = probe.filter(|p| is_video_id(p)).unwrap_or(PROBE_VIDEO);
    let mut ids = HashSet::new();
    if let Ok(r) = it.post_status("playlist/get_add_to_playlist", json!({ "videoIds": [probe], "excludeWatchLater": true }), &[]).await {
        ids.extend(parse::add_to_playlist_ids(&r));
    }
    if ids.is_empty() {
        if let Ok(r) = it.post_status("playlist/get_add_to_playlist", json!({ "playlistId": "LM", "excludeWatchLater": true }), &[]).await {
            ids.extend(parse::add_to_playlist_ids(&r));
        }
    }
    ids
}

pub async fn is_editable(it: &InnerTube, playlist_id: &str) -> bool {
    let id = raw(playlist_id);
    let page = browse(it, &format!("VL{id}"), None).await.ok();
    if let Some(page) = &page {
        if parse::header(page, id).is_some_and(|h| h.owned) || parse::has_edit_affordance(page, id) {
            return true;
        }
    }
    let probe = page.as_ref().and_then(|p| parse::rows(p).0.into_iter().next()).map(|r| r.song.id);
    editable_ids(it, probe.as_deref()).await.contains(id)
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Joined {
    Joined,
    AlreadyIn,
}

/// joins through an invite's token. youtube music's refusals here are ambiguous: 401 "not authorized" is also what an
/// account that's already in gets, and what anyone gets while a fresh token is still reaching the replica answering.
/// so after a refusal, write access is checked, and the join is tried again over the propagation window and through the
/// invite page music.youtube.com itself loads, before it's reported as failed
pub async fn join(it: &InnerTube, playlist_id: &str, token: &str) -> Result<Joined, String> {
    require_session(it).map_err(|e| e.message)?;
    let id = raw(playlist_id).to_string();
    let token = token.trim();
    if token.is_empty() {
        return Err("This invite link is missing its YouTube Music token.".into());
    }
    let action = || vec![json!({ "action": "ACTION_JOIN_COLLABORATION", "joinCollaborationToken": token })];
    let saved = id.clone();
    let finish = |outcome: Joined| {
        let saved = saved.clone();
        async move {
            let _ = rate_playlist(it, &saved, true).await;
            Ok(outcome)
        }
    };
    let mut last: Option<ApiError> = None;
    let mut channel_checked = false;
    let mut needs_channel = false;
    for attempt in 0..JOIN_ATTEMPTS {
        if attempt > 0 {
            tokio::time::sleep(SETTLE).await;
        }
        match edit(it, &id, action()).await {
            Ok(_) => return finish(Joined::Joined).await,
            Err(e) => last = Some(e),
        }
        if is_editable(it, &id).await {
            return finish(if attempt == 0 { Joined::AlreadyIn } else { Joined::Joined }).await;
        }
        if !channel_checked {
            channel_checked = true;
            match ensure_channel(it).await {
                Channel::Created => continue,
                Channel::NeedsSetup => needs_channel = true,
                Channel::Present => {}
            }
        }
        if attempt % 2 == 0 {
            if join_via_invite_page(it, &id, token).await {
                return finish(Joined::Joined).await;
            }
            if is_editable(it, &id).await {
                return finish(Joined::Joined).await;
            }
        }
        let retry = last.as_ref().is_some_and(|e| match e.status {
            Some(s) => RETRYABLE_JOIN.contains(&s),
            None => e.message.contains("PRECONDITION") || e.message.contains("STATUS_FAILED"),
        });
        if !retry {
            break;
        }
    }
    eprintln!("collab: join of {id} refused: {:?}", last.as_ref().map(|e| (e.status, &e.detail)));
    if needs_channel {
        return Err("This Google account doesn't have a YouTube channel yet, and YouTube Music only lets accounts with one collaborate. Make the channel once on youtube.com, then join again.".into());
    }
    Err(match last.and_then(|e| e.status) {
        Some(400 | 401 | 403) => "YouTube Music didn't accept this invite for the signed-in account. The link may have been replaced by a newer one, or sharing was turned off: ask for a fresh invite link. Check you're signed in with the Google account you want to join with.".into(),
        Some(404) => "This playlist isn't on YouTube Music any more. It may have been deleted or made private.".into(),
        Some(s) => format!("YouTube Music couldn't finish the join right now (HTTP {s}). Try again in a moment."),
        None => "Couldn't reach YouTube Music. Check your connection and try again.".into(),
    })
}

// the join the way music.youtube.com does it when an invite link is opened: the page asked for with the token folded
// into its params carries a dialog whose button holds the join, which is sent exactly as served
async fn join_via_invite_page(it: &InnerTube, id: &str, token: &str) -> bool {
    let Ok(page) = browse(it, &format!("VL{id}"), Some(&super::invite::invite_browse_params(token))).await else { return false };
    for command in parse::join_commands(&page, id) {
        if let Ok(response) = it.post_status(&command.endpoint, command.body.clone(), &[]).await {
            if response.get("status").str().is_none_or(|s| s.contains("SUCCEEDED")) {
                return true;
            }
        }
    }
    false
}

enum Channel {
    Present,
    Created,
    NeedsSetup,
}

// a google account that never opened youtube has no channel, and can't own or join a playlist without one
async fn ensure_channel(it: &InnerTube) -> Channel {
    let Ok(accounts) = it.post_status("account/accounts_list", json!({ "triggerChannelCreation": true }), &[]).await else { return Channel::Present };
    let Some(token) = parse::find_string(&accounts, "channelCreationToken").filter(|t| !t.is_empty()) else {
        return if CHANNEL_CREATION_KEYS.iter().any(|k| parse::has_key(&accounts, k)) { Channel::NeedsSetup } else { Channel::Present };
    };
    match it.post_status("channel/create_channel", json!({ "channelCreationToken": token }), &[]).await {
        Ok(_) => Channel::Created,
        Err(_) => Channel::NeedsSetup,
    }
}

/// leaves a collaborative playlist and takes it out of the library
pub async fn leave(it: &InnerTube, playlist_id: &str) {
    let _ = edit(it, playlist_id, vec![json!({ "action": "ACTION_LEAVE_COLLABORATIVE_PLAYLIST" })]).await;
    let _ = rate_playlist(it, playlist_id, false).await;
}

/// closes a playlist to collaborators' additions, and makes it private again
pub async fn close(it: &InnerTube, playlist_id: &str) {
    let _ = edit(it, playlist_id, vec![json!({ "action": "ACTION_SET_CLOSED_TO_CONTRIBUTIONS", "closedToContributions": true })]).await;
    let _ = set_privacy(it, playlist_id, "PRIVATE").await;
}

/// the collaborators panel, with the header's params and then ones built from the id; the first answer that lists
/// anyone wins. (the kotlin app also asks www.youtube.com's client; this doesn't)
pub async fn collaborators_panel(it: &InnerTube, params: Option<&str>, playlist_id: &str) -> Result<Json, ApiError> {
    require_session(it)?;
    let id = raw(playlist_id);
    let built = super::invite::collaborators_panel_params(id);
    let mut candidates: Vec<String> = params.filter(|p| !p.is_empty()).map(String::from).into_iter().collect();
    if !candidates.contains(&built) {
        candidates.push(built);
    }
    let mut first = None;
    for params in candidates {
        if let Ok(panel) = it.post_status("get_panel", json!({ "panelId": "PAplaylist_collaborate", "params": params, "playlistId": id }), &[]).await {
            if !parse::panel_members(&panel, false).is_empty() {
                return Ok(panel);
            }
            first.get_or_insert(panel);
        }
    }
    Ok(first.unwrap_or_else(Json::null))
}

/// the account's library playlists, id and title
pub async fn library_playlists(it: &InnerTube) -> Result<Vec<(String, String)>, ApiError> {
    require_session(it)?;
    let page = browse(it, "FEmusic_liked_playlists", None).await?;
    Ok(parse::library_playlists(&page))
}
