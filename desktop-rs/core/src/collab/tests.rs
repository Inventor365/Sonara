use super::invite::{collaborators_panel_params, invite_browse_params, parse, Invite};
use super::parse as p;
use super::summary_count;
use crate::youtube::json::Json;
use serde_json::json;

fn j(v: serde_json::Value) -> Json {
    Json(v)
}

#[test]
fn reads_every_form_of_invite_link() {
    let want = Invite { playlist_id: "PLabcdefgh123".into(), token: "AbCdEfGhIjKl".into() };
    for link in [
        "https://music.youtube.com/playlist?list=PLabcdefgh123&jct=AbCdEfGhIjKl",
        "https://www.youtube.com/playlist?list=VLPLabcdefgh123&jct=AbCdEfGhIjKl",
        "https://youtube.com/playlist?jct=AbCdEfGhIjKl&list=PLabcdefgh123#x",
        "bitchord://collab/ytm/PLabcdefgh123?jct=AbCdEfGhIjKl",
        "ytm:PLabcdefgh123:AbCdEfGhIjKl",
        "Join my playlist! https://music.youtube.com/playlist?list=PLabcdefgh123&jct=AbCdEfGhIjKl.",
    ] {
        assert_eq!(parse(link).as_ref(), Some(&want), "{link}");
    }
    // a padded token survives being percent-encoded
    let padded = parse("https://music.youtube.com/playlist?list=PLabcdefgh123&jct=AbC%3D").unwrap();
    assert_eq!(padded.token, "AbC=");
    assert_eq!(parse(&padded.url()), Some(padded));
    assert_eq!(parse("https://evil.example/playlist?list=PLabcdefgh123&jct=AbCdEfGhIjKl"), None);
    assert_eq!(parse("https://music.youtube.com/playlist?list=PLabcdefgh123"), None);
    assert_eq!(parse("hello"), None);
}

// the samples in CLAUDE.md: captured from music.youtube.com and from ytmusicapi's test data
#[test]
fn builds_the_params_youtube_music_builds() {
    assert_eq!(invite_browse_params("AbCdEfGhIjKlMnOpQrStUv"), "ugIWQWJDZEVmR2hJaktsTW5PcFFyU3RVdsIFAwjYBA%3D%3D");
    assert_eq!(collaborators_panel_params("PLxyTaDz8f5PBc-8kE36gvB-eflhODG2dw"), "0ggkCiJQTHh5VGFEejhmNVBCYy04a0UzNmd2Qi1lZmxoT0RHMmR3");
    assert_eq!(collaborators_panel_params("VLPLxyTaDz8f5PBc-8kE36gvB-eflhODG2dw"), "0ggkCiJQTHh5VGFEejhmNVBCYy04a0UzNmd2Qi1lZmxoT0RHMmR3");
}

#[test]
fn counts_collaborators_from_the_summary() {
    assert_eq!(summary_count(Some("by Ana and 2 others")), 3);
    assert_eq!(summary_count(Some("by Ana")), 1);
    assert_eq!(summary_count(None), 0);
}

fn avatar(url: &str) -> serde_json::Value {
    json!({ "avatarViewModel": { "image": { "sources": [{ "url": "small" }, { "url": url }] } } })
}

#[test]
fn reads_a_collaborative_header() {
    let page = j(json!({ "contents": { "twoColumnBrowseResultsRenderer": { "tabs": [{ "tabRenderer": { "content": { "sectionListRenderer": { "contents": [{
        "musicResponsiveHeaderRenderer": {
            "title": { "runs": [{ "text": "Road trip" }] },
            "secondSubtitle": { "runs": [{ "text": "1,204 songs" }, { "text": " • 3 hours" }] },
            "facepile": { "avatarStackViewModel": {
                "avatars": [avatar("ana.jpg"), avatar("ben.jpg")],
                "text": { "content": "Ana" },
                "rendererContext": {
                    "accessibilityContext": { "label": "by Ana and 1 other" },
                    "commandContext": { "onTap": { "innertubeCommand": { "showEngagementPanelEndpoint": {
                        "identifier": { "tag": "PAplaylist_collaborate" },
                        "globalConfiguration": { "params": "PARAMS" }
                    } } } }
                }
            } }
        }
    }] } } } }] } } }));
    let h = p::header(&page, "VLPLroad").unwrap();
    assert_eq!(h.title, "Road trip");
    assert!(h.collaborative && !h.owned);
    assert_eq!(h.owner_name, "Ana");
    assert_eq!(h.facepile, ["ana.jpg", "ben.jpg"]);
    assert_eq!(h.panel_params.as_deref(), Some("PARAMS"));
    assert_eq!(h.playlist_id, "PLroad");
    assert_eq!(p::header_track_count(&page), Some(1204));
}

#[test]
fn reads_the_collaborators_panel() {
    let panel = j(json!({ "content": { "playlistCollaborationViewModel": { "playlistCollaborators": [
        { "contentListItemViewModel": { "title": { "content": "Ana" }, "avatar": avatar("ana.jpg"),
            "rendererContext": { "commandContext": { "onTap": { "innertubeCommand": { "browseEndpoint": { "browseId": "UCana" } } } } } } },
        { "contentListItemViewModel": { "title": { "content": "Ben" } } },
        { "contentListItemViewModel": { "title": { "content": "Collaborate" } } }
    ] } } }));
    let members = p::panel_members(&panel, true);
    assert_eq!(members.len(), 2);
    assert_eq!((members[0].id.as_str(), members[0].name.as_str(), members[0].avatar.as_deref()), ("UCana", "Ana", Some("ana.jpg")));
    assert_eq!(members[1].id, "ytm:ben");
    // a bare list item outside a panel is any row, which strict leaves alone
    let stray = j(json!({ "x": { "contentListItemViewModel": { "title": { "content": "Some row" } } } }));
    assert!(p::panel_members(&stray, true).is_empty());
    assert_eq!(p::panel_members(&stray, false).len(), 1);
}

#[test]
fn reads_who_added_each_row() {
    let page = j(json!({ "continuationContents": { "musicPlaylistShelfContinuation": { "contents": [
        { "musicResponsiveListItemRenderer": {
            "playlistItemData": { "playlistSetVideoId": "SET1", "videoId": "vid00000001" },
            "contributorsAvatars": { "avatarStackViewModel": { "avatars": [{ "avatarViewModel": {
                "image": { "sources": [{ "url": "ben.jpg" }] }, "accessibilityText": "Added by Ben" } }] } }
        } },
        { "musicResponsiveListItemRenderer": { "playlistItemData": { "videoId": "vid00000002" } } }
    ] } } }));
    let c = p::track_contributors(&page);
    assert_eq!(c["SET1"].name, "Ben");
    assert_eq!(c["vid00000001"].avatar.as_deref(), Some("ben.jpg"));
    assert!(!c.contains_key("vid00000002"));
}

#[test]
fn tells_write_access_from_an_invitation() {
    let member = j(json!({ "a": { "playlistEditEndpoint": { "playlistId": "PLx1234567", "actions": [{ "action": "ACTION_REMOVE_VIDEO" }] } } }));
    let invited = j(json!({ "a": { "playlistEditEndpoint": { "playlistId": "PLx1234567", "actions": [{ "action": "ACTION_JOIN_COLLABORATION", "joinCollaborationToken": "t" }] } } }));
    assert!(p::has_edit_affordance(&member, "VLPLx1234567"));
    assert!(!p::has_edit_affordance(&invited, "PLx1234567"));
    let joins = p::join_commands(&invited, "PLx1234567");
    assert_eq!(joins.len(), 1);
    assert_eq!(joins[0].endpoint, "browse/edit_playlist");
    assert!(p::add_to_playlist_ids(&member).contains("PLx1234567"));
    assert!(p::add_to_playlist_ids(&invited).is_empty());
}

#[test]
fn reads_a_join_button_on_the_invite_dialog_but_not_a_decline() {
    let page = j(json!({ "collaborativePlaylistInviteMessageViewModel": { "buttons": [
        { "onTap": { "commandMetadata": { "webCommandMetadata": { "apiUrl": "/youtubei/v1/playlist/join", "sendPost": true } }, "joinCollaborativePlaylistCommand": { "token": "t" } } },
        { "onTap": { "commandMetadata": { "webCommandMetadata": { "apiUrl": "/youtubei/v1/playlist/decline" } }, "declineJoinPlaylistCommand": { "token": "t" } } }
    ] } }));
    let joins = p::join_commands(&page, "PLx1234567");
    assert_eq!(joins.len(), 1);
    assert_eq!(joins[0].endpoint, "playlist/join");
    assert_eq!(joins[0].body, json!({ "token": "t" }));
}

#[test]
fn finds_the_invite_link_and_new_playlist_id() {
    let edit = j(json!({ "actions": [{ "x": { "collaborationInviteLink": "https://www.youtube.com/playlist?list=PLx1234567&jct=tok" } }] }));
    assert_eq!(p::invite_url(&edit, "PLx1234567").as_deref(), Some("https://music.youtube.com/playlist?list=PLx1234567&jct=tok"));
    let bare = j(json!({ "y": { "joinCollaborationToken": "tok2" } }));
    assert_eq!(p::invite_url(&bare, "PLx1234567").as_deref(), Some("https://music.youtube.com/playlist?list=PLx1234567&jct=tok2"));
    assert_eq!(p::created_playlist_id(&j(json!({ "playlistId": "PLnew12345" }))).as_deref(), Some("PLnew12345"));
    let toast = j(json!({ "responseContext": { "playlistId": "PLwrong123" }, "actions": [{ "navigationEndpoint": { "browseEndpoint": { "browseId": "VLPLnew12345" } } }] }));
    assert_eq!(p::created_playlist_id(&toast).as_deref(), Some("PLnew12345"));
    assert_eq!(p::created_playlist_id(&j(json!({ "browseId": "FEmusic_home" }))), None);
}

#[test]
fn lists_library_playlists_without_the_automatic_ones() {
    let lib = j(json!({ "grid": { "items": [
        { "musicTwoRowItemRenderer": { "title": { "runs": [{ "text": "Liked" }] }, "navigationEndpoint": { "browseEndpoint": { "browseId": "VLLM" } } } },
        { "musicTwoRowItemRenderer": { "title": { "runs": [{ "text": "Mine" }] }, "navigationEndpoint": { "browseEndpoint": { "browseId": "VLPLmine1234" } } } },
        { "musicTwoRowItemRenderer": { "title": { "runs": [{ "text": "Mix" }] }, "navigationEndpoint": { "browseEndpoint": { "browseId": "VLRDmix" } } } },
        { "musicTwoRowItemRenderer": { "title": { "runs": [{ "text": "Artist" }] }, "navigationEndpoint": { "browseEndpoint": { "browseId": "UCartist" } } } }
    ] } }));
    assert_eq!(p::library_playlists(&lib), vec![("PLmine1234".to_string(), "Mine".to_string())]);
}

#[test]
fn cleans_titles_and_descriptions() {
    assert_eq!(super::api::clean_title("  <b>Hi</b> "), "‹b›Hi‹/b›");
    assert_eq!(super::api::clean_title("   "), "Collaborative Playlist");
    assert_eq!(super::api::clean_description("<i>for</i> the drive > home").as_deref(), Some("for the drive › home"));
    assert_eq!(super::api::clean_description("<br>"), None);
}
