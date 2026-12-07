// what youtube music's pages say about a collaborative playlist, ported from sonara's InnertubeParser (the collaborative
// playlists part): the header's facepile and panel, each row's contributor, the collaborators panel, the invite link an
// edit answers with, and the join command on an invite page

use crate::youtube::json::Json;
use crate::youtube::models::SongItem;
use crate::youtube::renderers;
use serde_json::Value;
use std::collections::{HashMap, HashSet};

/// every object held under `name`, anywhere below `root`
pub fn collect<'a>(root: &'a Json, name: &str) -> Vec<&'a Json> {
    let mut out = Vec::new();
    fn walk<'a>(node: &'a Json, name: &str, out: &mut Vec<&'a Json>) {
        match &node.0 {
            Value::Object(map) => {
                let hit = node.get(name);
                if hit.0.is_object() {
                    out.push(hit);
                }
                for key in map.keys() {
                    walk(node.get(key), name, out);
                }
            }
            Value::Array(_) => node.array().iter().for_each(|child| walk(child, name, out)),
            _ => {}
        }
    }
    walk(root, name, &mut out);
    out
}

/// the first string under `key`, anywhere below `root`
pub fn find_string(root: &Json, key: &str) -> Option<String> {
    match &root.0 {
        Value::Object(map) => root.get(key).string().or_else(|| map.keys().find_map(|k| find_string(root.get(k), key))),
        Value::Array(_) => root.array().iter().find_map(|c| find_string(c, key)),
        _ => None,
    }
}

pub fn has_key(root: &Json, key: &str) -> bool {
    match &root.0 {
        Value::Object(map) => map.contains_key(key) || map.keys().any(|k| has_key(root.get(k), key)),
        Value::Array(_) => root.array().iter().any(|c| has_key(c, key)),
        _ => false,
    }
}

fn last_source(avatar_view_model: &Json) -> Option<String> {
    avatar_view_model.get("image").get("sources").last().get("url").string()
}

const COLLABORATE_PANEL: &str = "PAplaylist_collaborate";

#[derive(Clone, Debug, Default)]
pub struct Header {
    pub playlist_id: String,
    pub title: String,
    pub description: String,
    pub thumbnail: Option<String>,
    pub owned: bool,
    pub privacy: String,
    pub collaborative: bool,
    pub owner_name: String,
    // "by Ana and 2 others", how many collaborators there are when the panel won't say
    pub collaborator_summary: Option<String>,
    pub facepile: Vec<String>,
    pub panel_params: Option<String>,
}

fn description(root: &Json) -> Option<String> {
    if let Some(shelf) = collect(root, "musicDescriptionShelfRenderer").first().and_then(|d| d.get("description").text()) {
        if !shelf.trim().is_empty() {
            return Some(shelf);
        }
    }
    ["musicResponsiveHeaderRenderer", "musicDetailHeaderRenderer", "musicImmersiveHeaderRenderer"]
        .iter()
        .find_map(|name| collect(root, name).first().and_then(|h| h.get("description").text()).filter(|d| !d.trim().is_empty()))
}

fn cover_editable(root: &Json) -> bool {
    if !collect(root, "musicEditablePlaylistDetailHeaderRenderer").is_empty() {
        return true;
    }
    let Some(header) = collect(root, "musicResponsiveHeaderRenderer").into_iter().next() else { return false };
    collect(header, "menuNavigationItemRenderer").iter().any(|m| matches!(m.get("icon").get("iconType").str(), Some("DELETE" | "EDIT")))
}

/// a playlist page's header, whoever's it is; None when the page has no playlist header
pub fn header(root: &Json, fallback_id: &str) -> Option<Header> {
    let editable = collect(root, "musicEditablePlaylistDetailHeaderRenderer").into_iter().next();
    let owned = editable.is_some() || cover_editable(root);
    let privacy = editable.and_then(|e| e.get("editHeader").get("musicPlaylistEditHeaderRenderer").get("privacy").string()).unwrap_or_else(|| "UNLISTED".into());
    let header = editable
        .map(|e| e.get("header").get("musicResponsiveHeaderRenderer"))
        .filter(|h| h.exists())
        .or_else(|| collect(root, "musicResponsiveHeaderRenderer").into_iter().next())
        .or_else(|| collect(root, "musicDetailHeaderRenderer").into_iter().next())?;
    let title = header.get("title").text().filter(|t| !t.trim().is_empty())?;
    let thumbnail = collect(header, "musicThumbnailRenderer")
        .first()
        .and_then(|t| t.get("thumbnail").get("thumbnails").last().get("url").string())
        .or_else(|| header.get("thumbnail").get("croppedSquareThumbnailRenderer").get("thumbnail").get("thumbnails").last().get("url").string());
    let stack = header.get("facepile").get("avatarStackViewModel");
    let show = stack.get("rendererContext").get("commandContext").get("onTap").get("innertubeCommand").get("showEngagementPanelEndpoint");
    let tag = show.get("identifier").get("tag").string().or_else(|| show.get("panelIdentifier").string());
    let collaborative = tag.as_deref() == Some(COLLABORATE_PANEL) || find_string(root, "panelIdentifier").as_deref() == Some(COLLABORATE_PANEL);
    let panel_params = show.get("globalConfiguration").get("params").string().or_else(|| show.get("params").string());
    let facepile = stack.get("avatars").array().iter().filter_map(|a| last_source(a.get("avatarViewModel"))).collect();
    let summary = stack.get("rendererContext").get("accessibilityContext").get("label").string();
    let owner_name = stack
        .get("text")
        .get("content")
        .string()
        .or_else(|| header.get("straplineTextOne").text().filter(|t| !t.trim().is_empty()))
        .or_else(|| summary.as_ref().map(|l| l.trim_start_matches("by ").split(" and ").next().unwrap_or("").trim().to_string()))
        .unwrap_or_else(|| "Collaborator".into());
    let playlist_id = editable.and_then(|e| e.get("playlistId").string()).unwrap_or_else(|| fallback_id.trim_start_matches("VL").to_string());
    Some(Header {
        playlist_id,
        title,
        description: description(root).unwrap_or_default(),
        thumbnail,
        owned,
        privacy,
        collaborative,
        owner_name,
        collaborator_summary: summary,
        facepile,
        panel_params,
    })
}

/// "150 songs" from the header's second subtitle, since a first page lists a hundred at most
pub fn header_track_count(root: &Json) -> Option<usize> {
    let header = collect(root, "musicResponsiveHeaderRenderer").into_iter().next()?;
    let first = header.get("secondSubtitle").runs().into_iter().next()?.text;
    let lead: String = first.trim().chars().take_while(|c| c.is_ascii_digit() || *c == ',' || *c == '.').filter(char::is_ascii_digit).collect();
    lead.parse().ok().filter(|n| *n <= 10_000)
}

#[derive(Clone, Debug, PartialEq)]
pub struct PanelMember {
    pub id: String,
    pub name: String,
    pub avatar: Option<String>,
}

/// the collaborators a `get_panel` answer lists. `strict` reads only a `playlistCollaborationViewModel`, which a whole
/// playlist page must be read with, since a bare list item there is any row at all
pub fn panel_members(root: &Json, strict: bool) -> Vec<PanelMember> {
    fn add(out: &mut Vec<PanelMember>, row: &Json, explicit: Option<String>) {
        let vm = if row.get("contentListItemViewModel").exists() { row.get("contentListItemViewModel") } else { row };
        let name = vm.get("title").get("content").string().or_else(|| vm.get("title").text()).or_else(|| find_string(vm, "accessibilityText")).unwrap_or_default();
        let name = name.trim().to_string();
        if name.is_empty() || name.eq_ignore_ascii_case("collaborate") {
            return;
        }
        let avatar = last_source(vm.get("avatar").get("avatarViewModel")).or_else(|| collect(vm, "avatarViewModel").first().and_then(|a| last_source(a)));
        let id = explicit
            .filter(|c| !c.is_empty())
            .or_else(|| vm.get("rendererContext").get("commandContext").get("onTap").get("innertubeCommand").get("browseEndpoint").get("browseId").string())
            .or_else(|| find_string(vm, "browseId"))
            .filter(|c| !c.is_empty())
            .unwrap_or_else(|| format!("ytm:{}", name.to_lowercase()));
        let key = format!("{id}:{}", name.to_lowercase());
        if !out.iter().any(|m: &PanelMember| format!("{}:{}", m.id, m.name.to_lowercase()) == key) {
            out.push(PanelMember { id, name, avatar });
        }
    }
    let mut out: Vec<PanelMember> = Vec::new();
    for vm in collect(root, "playlistCollaborationViewModel") {
        for item in vm.get("playlistCollaboratorsData").array() {
            add(&mut out, item.get("collaboratorContentListItem"), item.get("externalChannelId").string());
        }
        for item in vm.get("playlistCollaborators").array() {
            add(&mut out, item, None);
        }
    }
    if out.is_empty() && !strict {
        for row in collect(root, "contentListItemViewModel") {
            add(&mut out, row, None);
        }
    }
    out
}

pub fn panel_params(root: &Json) -> Option<String> {
    collect(root, "showEngagementPanelEndpoint").into_iter().find_map(|show| {
        let tag = show.get("identifier").get("tag").string().or_else(|| show.get("panelIdentifier").string());
        if tag.as_deref() != Some(COLLABORATE_PANEL) {
            return None;
        }
        show.get("globalConfiguration").get("params").string().or_else(|| show.get("params").string()).filter(|p| !p.is_empty())
    })
}

const MEMBER_ONLY_EDITS: [&str; 5] = ["ACTION_REMOVE_VIDEO", "ACTION_MOVE_VIDEO", "ACTION_SET_PLAYLIST", "ACTION_SET_CLOSED_TO_CONTRIBUTIONS", "ACTION_LEAVE"];

/// whether a playlist page hands this account commands that change the playlist, which youtube music serves only to
/// the owner and accepted collaborators. a join command is what a non-member gets, so it doesn't count
pub fn has_edit_affordance(root: &Json, playlist_id: &str) -> bool {
    let raw = playlist_id.trim_start_matches("VL");
    collect(root, "playlistEditEndpoint").iter().any(|ep| {
        ep.get("playlistId").str().map(|p| p.trim_start_matches("VL")) == Some(raw)
            && ep.get("actions").array().iter().any(|a| a.get("action").str().is_some_and(|name| MEMBER_ONLY_EDITS.iter().any(|m| name.starts_with(m))))
    })
}

/// a command lifted out of a page, where to post it and with what
#[derive(Clone, Debug, PartialEq)]
pub struct Command {
    pub endpoint: String,
    pub body: Value,
}

const REFUSALS: [&str; 5] = ["decline", "reject", "dismiss", "leave", "cancel"];

/// the commands on an invite page that accept the invite: a `playlistEditEndpoint` that joins, or (only when the invite
/// dialog is there) a posted command whose payload is named like a collaboration join
pub fn join_commands(root: &Json, playlist_id: &str) -> Vec<Command> {
    let raw = playlist_id.trim_start_matches("VL");
    let mut out: Vec<Command> = Vec::new();
    for ep in collect(root, "playlistEditEndpoint") {
        let target = ep.get("playlistId").str().map(|p| p.trim_start_matches("VL").to_string());
        if target.as_deref().is_some_and(|t| t != raw) {
            continue;
        }
        let joins = ep.get("actions").array().iter().any(|a| a.get("action").str().is_some_and(|n| n.contains("JOIN")) || a.get("joinCollaborationToken").exists());
        if !joins {
            continue;
        }
        let mut body = ep.0.clone();
        if target.is_none() {
            body["playlistId"] = Value::String(raw.to_string());
        }
        let command = Command { endpoint: "browse/edit_playlist".into(), body };
        if !out.contains(&command) {
            out.push(command);
        }
    }
    if has_key(root, "collaborativePlaylistInviteMessageViewModel") {
        fn walk(node: &Json, out: &mut Vec<Command>) {
            match &node.0 {
                Value::Object(map) => {
                    let web = node.get("commandMetadata").get("webCommandMetadata");
                    if let Some(api) = web.get("apiUrl").str().and_then(|u| u.strip_prefix("/youtubei/v1/")) {
                        if web.get("sendPost").bool() != Some(false) {
                            let payload = map.iter().find(|(k, v)| !matches!(k.as_str(), "commandMetadata" | "clickTrackingParams" | "loggingDirectives") && v.is_object());
                            if let Some((name, body)) = payload {
                                let name = name.to_lowercase();
                                let joins = name.contains("join") && (name.contains("collab") || name.contains("playlist"));
                                if joins && !REFUSALS.iter().any(|r| name.contains(r)) {
                                    let command = Command { endpoint: api.to_string(), body: body.clone() };
                                    if !out.contains(&command) {
                                        out.push(command);
                                    }
                                }
                            }
                        }
                    }
                    for key in map.keys() {
                        walk(node.get(key), out);
                    }
                }
                Value::Array(_) => node.array().iter().for_each(|c| walk(c, out)),
                _ => {}
            }
        }
        walk(root, &mut out);
    }
    out
}

#[derive(Clone, Debug, PartialEq)]
pub struct Contributor {
    pub name: String,
    pub avatar: Option<String>,
    pub channel_id: Option<String>,
}

/// who added each row of a collaborative playlist, keyed by the row's set-video id (and its video id)
pub fn track_contributors(root: &Json) -> HashMap<String, Contributor> {
    let mut out = HashMap::new();
    let scope = if root.get("continuationContents").exists() {
        root.get("continuationContents")
    } else if root.get("contents").get("twoColumnBrowseResultsRenderer").get("secondaryContents").exists() {
        root.get("contents").get("twoColumnBrowseResultsRenderer").get("secondaryContents")
    } else {
        root
    };
    for row in collect(scope, "musicResponsiveListItemRenderer") {
        let data = row.get("playlistItemData");
        let set_vid = data.get("playlistSetVideoId").string();
        let vid = data.get("videoId").string();
        let Some(key) = set_vid.clone().or_else(|| vid.clone()) else { continue };
        let stack = row.get("contributorsAvatars").get("avatarStackViewModel");
        let first = stack.get("avatars").first().get("avatarViewModel");
        let first = if first.exists() { Some(first) } else { collect(row, "avatarViewModel").into_iter().next() };
        let avatar = first.and_then(last_source);
        let mut channel = stack.get("rendererContext").get("commandContext").get("onTap").get("innertubeCommand").get("browseEndpoint").get("browseId").string().filter(|c| !c.is_empty());
        let mut name = first
            .and_then(|f| f.get("accessibilityText").string().or_else(|| find_string(f, "accessibilityText")).or_else(|| find_string(f, "label")))
            .or_else(|| stack.get("rendererContext").get("accessibilityContext").get("label").string())
            .map(|n| n.trim_start_matches("Added by ").trim_start_matches("by ").trim().to_string())
            .filter(|n| !n.is_empty());
        if name.is_none() {
            'cols: for col in row.get("flexColumns").array().iter().skip(1) {
                for run in col.get("musicResponsiveListItemFlexColumnRenderer").get("text").runs() {
                    if run.page_type().as_deref() == Some("MUSIC_PAGE_TYPE_USER_CHANNEL") {
                        name = Some(run.text.clone()).filter(|t| !t.trim().is_empty());
                        if channel.is_none() {
                            channel = run.browse_id().filter(|c| !c.is_empty());
                        }
                        break 'cols;
                    }
                }
            }
        }
        if name.is_some() || avatar.is_some() {
            let info = Contributor { name: name.unwrap_or_else(|| "Collaborator".into()), avatar, channel_id: channel };
            if let Some(v) = vid.filter(|v| *v != key) {
                out.entry(v).or_insert_with(|| info.clone());
            }
            out.insert(key, info);
        }
    }
    out
}

/// the playlists `playlist/get_add_to_playlist` says this account may add to, its own and the ones it has joined
pub fn add_to_playlist_ids(root: &Json) -> HashSet<String> {
    let mut ids = HashSet::new();
    for opt in collect(root, "playlistAddToOptionRenderer") {
        for id in [opt.get("playlistId").string(), find_string(opt, "playlistId")].into_iter().flatten() {
            if !id.is_empty() {
                ids.insert(id.trim_start_matches("VL").to_string());
            }
        }
    }
    for ep in collect(root, "playlistEditEndpoint") {
        let joins = ep.get("actions").array().iter().any(|a| a.get("action").str().is_some_and(|n| n.contains("JOIN")));
        if let Some(id) = ep.get("playlistId").string().filter(|i| !joins && !i.is_empty()) {
            ids.insert(id.trim_start_matches("VL").to_string());
        }
    }
    ids
}

/// the invite link an edit or a panel answered with, as a music.youtube.com link
pub fn invite_url(root: &Json, playlist_id: &str) -> Option<String> {
    let to_music = |u: String| u.replace("https://www.youtube.com/", "https://music.youtube.com/");
    if let Some(direct) = find_string(root, "collaborationInviteLink").filter(|d| !d.trim().is_empty()) {
        return Some(if direct.starts_with("http") { to_music(direct) } else { format!("https://music.youtube.com/playlist?list={playlist_id}&jct={direct}") });
    }
    if let Some(jct) = find_string(root, "joinCollaborationToken").filter(|j| !j.trim().is_empty()) {
        return Some(format!("https://music.youtube.com/playlist?list={playlist_id}&jct={jct}"));
    }
    fn any_jct_url(node: &Json) -> Option<String> {
        match &node.0 {
            Value::String(s) if s.starts_with("http") && s.contains("jct=") => Some(s.clone()),
            Value::Object(map) => map.keys().find_map(|k| any_jct_url(node.get(k))),
            Value::Array(_) => node.array().iter().find_map(any_jct_url),
            _ => None,
        }
    }
    any_jct_url(root).map(to_music)
}

fn playlist_id_like(candidate: &str) -> Option<String> {
    let cleaned = candidate.trim().trim_start_matches("VL").trim();
    if cleaned.len() < 4 || cleaned == "LM" || cleaned == "SE" {
        return None;
    }
    if ["FE", "UC", "MP", "SP"].iter().any(|p| cleaned.starts_with(p)) {
        return None;
    }
    cleaned.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_' || b == b'-').then(|| cleaned.to_string())
}

/// a new playlist's id, wherever `playlist/create`'s answer put it
pub fn created_playlist_id(root: &Json) -> Option<String> {
    if let Some(id) = root.get("playlistId").str().and_then(playlist_id_like) {
        return Some(id);
    }
    fn search(node: &Json) -> Option<String> {
        match &node.0 {
            Value::Object(map) => {
                if let Some(id) = node.get("playlistId").str().and_then(playlist_id_like) {
                    return Some(id);
                }
                if let Some(bid) = node.get("browseId").str().filter(|b| b.starts_with("VL") || b.starts_with("PL") || b.starts_with("OL")) {
                    if let Some(id) = playlist_id_like(bid) {
                        return Some(id);
                    }
                }
                map.keys().filter(|k| k.as_str() != "responseContext").find_map(|k| search(node.get(k)))
            }
            Value::Array(_) => node.array().iter().find_map(search),
            Value::String(s) if s.contains("list=PL") => {
                let tail = &s[s.find("list=").unwrap() + 5..];
                playlist_id_like(tail.split(['&', '#']).next().unwrap_or(""))
            }
            _ => None,
        }
    }
    search(root)
}

/// one row of a playlist: the song and the id of this entry, which removing it takes
#[derive(Clone, Debug)]
pub struct Row {
    pub song: SongItem,
    pub set_video_id: Option<String>,
}

/// the rows of a playlist's own shelf on a first page or a continuation, and the token for more
pub fn rows(root: &Json) -> (Vec<Row>, Option<String>) {
    let appended = root.get("onResponseReceivedActions").first().get("appendContinuationItemsAction").get("continuationItems");
    let (items, token) = if appended.exists() {
        (appended, appended.continuation())
    } else if root.get("continuationContents").get("musicPlaylistShelfContinuation").exists() {
        let shelf = root.get("continuationContents").get("musicPlaylistShelfContinuation");
        (shelf.get("contents"), shelf.continuation())
    } else {
        let Some(shelf) = collect(root.get("contents").get("twoColumnBrowseResultsRenderer").get("secondaryContents"), "musicPlaylistShelfRenderer").into_iter().next() else {
            return (Vec::new(), None);
        };
        (shelf.get("contents"), shelf.get("contents").continuation().or_else(|| shelf.continuation()))
    };
    let rows = items
        .children("musicResponsiveListItemRenderer")
        .into_iter()
        .filter_map(|r| {
            let song = renderers::list_item(r, None).and_then(|i| i.song().cloned())?;
            Some(Row { song, set_video_id: r.get("playlistItemData").get("playlistSetVideoId").string() })
        })
        .collect();
    (rows, token)
}

/// the playlists in the account's library (`FEmusic_liked_playlists`), id and title, without liked music, episodes for
/// later or youtube's own mixes
pub fn library_playlists(root: &Json) -> Vec<(String, String)> {
    let mut out: Vec<(String, String)> = Vec::new();
    for item in collect(root, "musicTwoRowItemRenderer") {
        let Some(browse) = item.get("navigationEndpoint").get("browseEndpoint").get("browseId").string() else { continue };
        let id = browse.trim_start_matches("VL").to_string();
        if !browse.starts_with("VL") || id == "LM" || id == "SE" || id.starts_with("RD") || out.iter().any(|(i, _)| *i == id) {
            continue;
        }
        out.push((id, item.get("title").text().unwrap_or_default()));
    }
    out
}
