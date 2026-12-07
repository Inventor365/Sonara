// collaborative playlists, as youtube music's own: a playlist the signed-in account owns or has joined, which friends
// add songs to through an invite link. ported from sonara's CollabManager in the mode the desktop always ran in (no
// collaboration server set, so everything lives on youtube music and nothing else is needed)

pub mod api;
pub mod invite;
pub mod parse;
#[cfg(test)]
mod tests;

use crate::youtube::innertube::InnerTube;
use crate::youtube::models::SongItem;
use api::Joined;
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};
use std::path::PathBuf;
use std::sync::Mutex;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

// the first fifty songs ride along with the create call, the rest go fifty at a time
const SEED: usize = 50;
const CHUNK: usize = 50;
// a refusal a playlist seconds old gives is waited out this many times
const SETTLE_WAITS: usize = 8;
const MAX_PAGES: usize = 60;
// a first page shorter than this is the whole playlist, whatever continuation it carries (an owned playlist's always
// leads on to the suggestions shelf)
const FIRST_PAGE_ROWS: usize = 50;
// a title, description or added row this computer just set, vouched for until youtube's pages catch up
const PENDING_META: Duration = Duration::from_secs(30);
const PENDING_ADD: Duration = Duration::from_secs(45);
// library playlists seen to be plain aren't looked at again for this long
const PLAIN_RECHECK: Duration = Duration::from_secs(15 * 60);
const MAX_CANDIDATES: usize = 150;

fn now_ms() -> u64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map_or(0, |d| d.as_millis() as u64)
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Role {
    Owner,
    Editor,
    Viewer,
}

/// who this computer is signed in as
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct Me {
    pub id: String,
    pub name: String,
    pub avatar: Option<String>,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Member {
    pub id: String,
    pub name: String,
    pub avatar: Option<String>,
    pub role: Role,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Track {
    // the row's set-video id, or its video id when youtube didn't name the row
    pub entry_id: String,
    pub song: SongItem,
    pub contributor_id: Option<String>,
    pub contributor_name: Option<String>,
    pub contributor_avatar: Option<String>,
    #[serde(default)]
    pub added_ms: u64,
}

impl Track {
    pub fn added_by(&self, me: Option<&Me>) -> Option<String> {
        if me.is_some_and(|m| self.contributor_id.as_deref() == Some(m.id.as_str())) {
            return Some("Added by you".into());
        }
        self.contributor_name.as_ref().filter(|n| !n.trim().is_empty()).map(|n| format!("Added by {n}"))
    }
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Activity {
    pub actor: String,
    pub avatar: Option<String>,
    pub summary: String,
    pub at_ms: u64,
}

/// a collaborative playlist as the library lists it
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Summary {
    // youtube music's playlist id, without VL
    pub id: String,
    pub title: String,
    pub description: String,
    pub artwork: Option<String>,
    pub owner_name: String,
    pub owner_avatar: Option<String>,
    pub role: Role,
    pub sharing: bool,
    pub member_count: usize,
    pub member_avatars: Vec<String>,
    pub track_count: usize,
    pub updated_ms: u64,
}

impl Summary {
    pub fn is_owner(&self) -> bool {
        self.role == Role::Owner
    }

    pub fn can_add(&self) -> bool {
        self.role == Role::Owner || (self.sharing && self.role == Role::Editor)
    }
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Detail {
    pub summary: Summary,
    pub members: Vec<Member>,
    pub tracks: Vec<Track>,
    pub activities: Vec<Activity>,
    pub invite_url: Option<String>,
}

impl Detail {
    /// the owner removes anything, a collaborator what they added
    pub fn can_remove(&self, me: Option<&Me>, track: &Track) -> bool {
        match self.summary.role {
            Role::Owner => true,
            Role::Editor => self.summary.sharing && (me.is_some_and(|m| track.contributor_id.as_deref() == Some(m.id.as_str())) || track.contributor_id.is_none()),
            Role::Viewer => false,
        }
    }
}

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
struct Stamp {
    user_id: String,
    name: String,
    avatar: Option<String>,
    added_ms: u64,
}

// what's kept between runs
#[derive(Debug, Default, Serialize, Deserialize)]
#[serde(default)]
struct Saved {
    version: u32,
    tracked: Vec<String>,
    invite_links: HashMap<String, String>,
    // "local:<library playlist id>" → the collaborative copy made of it
    converted: HashMap<String, String>,
    stopped: HashSet<String>,
    stamps: HashMap<String, Stamp>,
    activities: HashMap<String, Vec<Activity>>,
    playlists: Vec<Summary>,
    details: HashMap<String, Detail>,
}

struct PendingMeta {
    title: Option<String>,
    description: Option<String>,
    until: Instant,
}

#[derive(Default)]
struct State {
    saved: Saved,
    plain_checked: HashMap<String, Instant>,
    pending_meta: HashMap<String, PendingMeta>,
    pending_adds: HashMap<String, Vec<(Track, Instant)>>,
}

/// what became of the songs a create or convert carried over
#[derive(Debug, Default)]
struct Migration {
    accepted: HashSet<String>,
    rejected: Vec<SongItem>,
}

pub struct Collab {
    path: Option<PathBuf>,
    state: Mutex<State>,
}

impl Collab {
    /// the state kept at `path` (None keeps nothing, for tests)
    pub fn open(path: Option<PathBuf>) -> Self {
        let saved = path.as_ref().and_then(|p| std::fs::read(p).ok()).and_then(|b| serde_json::from_slice::<Saved>(&b).ok()).unwrap_or_default();
        Self { path, state: Mutex::new(State { saved, ..Default::default() }) }
    }

    fn save(&self) {
        let Some(path) = &self.path else { return };
        let bytes = {
            let state = self.state.lock().unwrap();
            serde_json::to_vec(&state.saved)
        };
        if let Ok(bytes) = bytes {
            if let Some(dir) = path.parent() {
                let _ = std::fs::create_dir_all(dir);
            }
            let tmp = path.with_extension("tmp");
            if std::fs::write(&tmp, bytes).is_ok() {
                let _ = std::fs::rename(&tmp, path);
            }
        }
    }

    /// the playlists as last read, for showing straight away
    pub fn cached_playlists(&self) -> Vec<Summary> {
        self.state.lock().unwrap().saved.playlists.clone()
    }

    pub fn cached_detail(&self, id: &str) -> Option<Detail> {
        self.state.lock().unwrap().saved.details.get(id).cloned()
    }

    /// forgets everything, when the account signs out or changes
    pub fn clear(&self) {
        self.state.lock().unwrap().saved = Saved::default();
        self.save();
    }

    fn record(&self, id: &str, me: &Me, summary: String) {
        let mut state = self.state.lock().unwrap();
        let list = state.saved.activities.entry(id.to_string()).or_default();
        list.insert(0, Activity { actor: me.name.clone(), avatar: me.avatar.clone(), summary, at_ms: now_ms() });
        list.truncate(50);
    }

    fn stamp(&self, id: &str, me: &Me, video_ids: impl IntoIterator<Item = String>) {
        let at = now_ms();
        let mut state = self.state.lock().unwrap();
        for vid in video_ids {
            state.saved.stamps.insert(format!("{id}:{vid}"), Stamp { user_id: me.id.clone(), name: me.name.clone(), avatar: me.avatar.clone(), added_ms: at });
        }
    }

    fn store(&self, detail: &Detail) {
        let mut state = self.state.lock().unwrap();
        let summary = detail.summary.clone();
        match state.saved.playlists.iter_mut().find(|p| p.id == summary.id) {
            Some(slot) => *slot = summary,
            None => state.saved.playlists.insert(0, summary),
        }
        state.saved.details.insert(detail.summary.id.clone(), detail.clone());
        if !state.saved.tracked.contains(&detail.summary.id) {
            state.saved.tracked.push(detail.summary.id.clone());
        }
    }

    fn forget(&self, id: &str) {
        let mut state = self.state.lock().unwrap();
        state.saved.playlists.retain(|p| p.id != id);
        state.saved.details.remove(id);
        state.saved.tracked.retain(|t| t != id);
        state.saved.invite_links.remove(id);
        state.saved.converted.retain(|_, v| v != id);
    }

    /// the collaborative playlists in the account's library: the ones this computer already knows, and any library
    /// playlist whose page says it's collaborative (one joined on the phone shows up here this way)
    pub async fn refresh(&self, it: &InnerTube, me: &Me) -> Result<Vec<Summary>, String> {
        let library = api::library_playlists(it).await.map_err(|e| e.message)?;
        let editable = api::editable_ids(it, None).await;
        let (tracked, candidates) = {
            let state = self.state.lock().unwrap();
            let tracked: HashSet<String> = state.saved.tracked.iter().cloned().collect();
            let mut candidates: Vec<String> = state.saved.tracked.clone();
            for (id, _) in &library {
                if !candidates.contains(id) {
                    candidates.push(id.clone());
                }
            }
            let fresh = |id: &String| tracked.contains(id) || state.plain_checked.get(id).is_none_or(|t| t.elapsed() > PLAIN_RECHECK);
            let candidates = candidates.into_iter().filter(fresh).take(MAX_CANDIDATES).collect::<Vec<_>>();
            (tracked, candidates)
        };
        let mut found = Vec::new();
        for batch in candidates.chunks(6) {
            let pages = futures_util::future::join_all(batch.iter().map(|id| async move { (id.clone(), api::browse(it, &format!("VL{id}"), None).await) })).await;
            for (id, page) in pages {
                let Ok(page) = page else { continue };
                let Some(header) = parse::header(&page, &id) else { continue };
                let known = tracked.contains(&id);
                if !header.collaborative && !known {
                    self.state.lock().unwrap().plain_checked.insert(id, Instant::now());
                    continue;
                }
                found.push(self.summary_from(&id, &header, &page, me, editable.contains(&id) || known));
            }
        }
        // a tracked playlist that's gone from youtube (deleted elsewhere) drops out; plain ones still in the library are
        // still counted, since they were looked at a while ago and found plain
        {
            let mut state = self.state.lock().unwrap();
            for s in &found {
                if !state.saved.tracked.contains(&s.id) {
                    state.saved.tracked.push(s.id.clone());
                }
            }
            state.saved.playlists = found.clone();
        }
        self.save();
        Ok(found)
    }

    fn summary_from(&self, id: &str, header: &parse::Header, page: &crate::youtube::json::Json, me: &Me, editor: bool) -> Summary {
        let state = self.state.lock().unwrap();
        let (rows, _) = parse::rows(page);
        let contributors = parse::track_contributors(page);
        let mut names: HashSet<String> = contributors.values().map(|c| c.name.to_lowercase()).collect();
        names.insert(header.owner_name.to_lowercase());
        let members = [1, header.facepile.len(), names.len(), summary_count(header.collaborator_summary.as_deref()), state.saved.details.get(id).map_or(1, |d| d.summary.member_count)]
            .into_iter()
            .max()
            .unwrap_or(1);
        Summary {
            id: id.to_string(),
            title: header.title.clone(),
            description: header.description.clone(),
            artwork: header.thumbnail.clone().or_else(|| rows.first().map(|r| r.song.thumbnail.clone())),
            owner_name: if header.owned { me.name.clone() } else { header.owner_name.clone() },
            owner_avatar: if header.owned { me.avatar.clone().or_else(|| header.facepile.first().cloned()) } else { header.facepile.first().cloned() },
            role: if header.owned {
                Role::Owner
            } else if editor {
                Role::Editor
            } else {
                Role::Viewer
            },
            sharing: !state.saved.stopped.contains(id),
            member_count: members,
            member_avatars: if header.facepile.is_empty() { me.avatar.iter().cloned().collect() } else { header.facepile.iter().take(5).cloned().collect() },
            track_count: rows.len().max(parse::header_track_count(page).unwrap_or(0)),
            updated_ms: now_ms(),
        }
    }

    /// reads a playlist afresh: every page, or with `all_pages` false only the head (what a refresh on a timer wants),
    /// keeping the rest as last read
    pub async fn detail(&self, it: &InnerTube, me: &Me, id: &str, all_pages: bool) -> Result<Detail, String> {
        let id = id.trim_start_matches("VL");
        let page = api::browse(it, &format!("VL{id}"), None).await.map_err(|e| e.message)?;
        let header = parse::header(&page, id).ok_or("YouTube Music didn't send this playlist's page.")?;
        let (rows, contributors, complete) = load_rows(it, &page, all_pages).await;
        let inline = parse::panel_members(&page, true);
        let fetched = if header.collaborative || header.panel_params.is_some() {
            api::collaborators_panel(it, header.panel_params.as_deref(), id).await.map(|p| parse::panel_members(&p, false)).unwrap_or_default()
        } else {
            Vec::new()
        };
        let mut panel: Vec<parse::PanelMember> = Vec::new();
        for m in fetched.into_iter().chain(inline) {
            if !panel.iter().any(|p| p.name.eq_ignore_ascii_case(&m.name)) {
                panel.push(m);
            }
        }
        let detail = self.assemble(id, &header, rows, &contributors, complete, panel, me);
        self.store(&detail);
        self.save();
        Ok(detail)
    }

    #[allow(clippy::too_many_arguments)]
    fn assemble(&self, id: &str, header: &parse::Header, rows: Vec<parse::Row>, contributors: &HashMap<String, parse::Contributor>, complete: bool, panel: Vec<parse::PanelMember>, me: &Me) -> Detail {
        let mut state = self.state.lock().unwrap();
        let prev = state.saved.details.get(id).cloned();
        let owned = header.owned;
        let owner_id = if owned { me.id.clone() } else { panel.first().map_or_else(|| format!("ytm:owner:{id}"), |m| m.id.clone()) };
        let owner_name = if owned { me.name.clone() } else { header.owner_name.clone() };
        let owner_avatar = if owned { me.avatar.clone().or_else(|| header.facepile.first().cloned()) } else { header.facepile.first().cloned() };

        let mut members: Vec<Member> = Vec::new();
        let add = |members: &mut Vec<Member>, id: String, role: Role, name: &str, avatar: Option<String>| {
            let name = if name.trim().is_empty() { "Collaborator".to_string() } else { name.trim().to_string() };
            if let Some(m) = members.iter_mut().find(|m| m.id == id || m.name.eq_ignore_ascii_case(&name)) {
                if m.avatar.is_none() {
                    m.avatar = avatar;
                }
                return;
            }
            members.push(Member { id, name, avatar, role });
        };
        if panel.is_empty() {
            add(&mut members, owner_id.clone(), Role::Owner, &owner_name, owner_avatar.clone());
        }
        for (i, m) in panel.iter().enumerate() {
            let is_me = m.name.eq_ignore_ascii_case(&me.name);
            let mid = if is_me {
                me.id.clone()
            } else if i == 0 && owned {
                owner_id.clone()
            } else {
                m.id.clone()
            };
            let avatar = m.avatar.clone().or_else(|| is_me.then(|| me.avatar.clone()).flatten());
            add(&mut members, mid, if i == 0 { Role::Owner } else { Role::Editor }, &m.name, avatar);
        }
        if !owned {
            add(&mut members, me.id.clone(), Role::Editor, &me.name, me.avatar.clone());
        }
        for c in contributors.values() {
            let is_me = c.name.eq_ignore_ascii_case(&me.name);
            let is_owner = c.name.eq_ignore_ascii_case(&owner_name);
            let cid = if is_me {
                me.id.clone()
            } else if is_owner {
                owner_id.clone()
            } else {
                c.channel_id.clone().unwrap_or_else(|| format!("ytm:{}", c.name.to_lowercase()))
            };
            add(&mut members, cid, if is_owner { Role::Owner } else { Role::Editor }, &c.name, c.avatar.clone());
        }
        // the header's facepile or "by Ana and 2 others" counts collaborators who haven't added anything yet
        let total = header.facepile.len().max(summary_count(header.collaborator_summary.as_deref()));
        if total > members.len() {
            let used: HashSet<String> = members.iter().filter_map(|m| m.avatar.clone()).collect();
            let spare: Vec<String> = header.facepile.iter().filter(|a| !used.contains(*a)).cloned().collect();
            for k in 0..total - members.len() {
                let n = members.len();
                members.push(Member { id: format!("ytm:facepile:{id}_{n}"), name: format!("Collaborator {n}"), avatar: spare.get(k).cloned(), role: Role::Editor });
            }
        }
        if let Some(prev) = &prev {
            let before: HashSet<String> = prev.members.iter().map(|m| m.name.to_lowercase()).collect();
            for m in members.iter().filter(|m| !before.contains(&m.name.to_lowercase())) {
                let list = state.saved.activities.entry(id.to_string()).or_default();
                list.insert(0, Activity { actor: m.name.clone(), avatar: m.avatar.clone(), summary: format!("{} joined", m.name), at_ms: now_ms() });
                list.truncate(50);
            }
        }

        let mut tracks: Vec<Track> = rows
            .into_iter()
            .map(|row| {
                let entry = row.set_video_id.clone().unwrap_or_else(|| row.song.id.clone());
                let from_page = contributors.get(&entry).or_else(|| contributors.get(&row.song.id));
                let stamp = state.saved.stamps.get(&format!("{id}:{entry}")).or_else(|| state.saved.stamps.get(&format!("{id}:{}", row.song.id)));
                let name = from_page.map(|c| c.name.clone()).or_else(|| stamp.map(|s| s.name.clone())).unwrap_or_else(|| owner_name.clone());
                let avatar = from_page.and_then(|c| c.avatar.clone()).or_else(|| stamp.and_then(|s| s.avatar.clone())).or_else(|| owner_avatar.clone());
                let contributor = if let Some(c) = from_page.and_then(|c| c.channel_id.clone()).filter(|_| !name.eq_ignore_ascii_case(&me.name)) {
                    c
                } else if let Some(s) = stamp {
                    s.user_id.clone()
                } else if name.eq_ignore_ascii_case(&me.name) {
                    me.id.clone()
                } else if name.eq_ignore_ascii_case(&owner_name) {
                    owner_id.clone()
                } else {
                    members.iter().find(|m| m.name.eq_ignore_ascii_case(&name)).map_or_else(|| format!("ytm:{name}"), |m| m.id.clone())
                };
                Track { entry_id: entry, song: row.song, contributor_id: Some(contributor), contributor_name: Some(name), contributor_avatar: avatar, added_ms: stamp.map_or(0, |s| s.added_ms) }
            })
            .collect();
        // a quick read covers the first page; a longer playlist's other rows are carried over from the last full read
        if !complete {
            if let Some(prev) = &prev {
                if prev.tracks.len() > tracks.len() {
                    let seen: HashSet<String> = tracks.iter().flat_map(|t| [t.entry_id.clone(), t.song.id.clone()]).collect();
                    tracks.extend(prev.tracks.iter().filter(|t| !seen.contains(&t.entry_id) && !seen.contains(&t.song.id)).cloned());
                }
            }
        }
        // rows this computer just added that the page doesn't list yet
        if let Some(pending) = state.pending_adds.get_mut(id) {
            pending.retain(|(_, until)| *until > Instant::now());
            let listed: HashSet<String> = tracks.iter().map(|t| t.song.id.clone()).collect();
            tracks.extend(pending.iter().filter(|(t, _)| !listed.contains(&t.song.id)).map(|(t, _)| t.clone()));
        }
        let meta = state.pending_meta.get(id).filter(|m| m.until > Instant::now());
        let title = meta.and_then(|m| m.title.clone()).unwrap_or_else(|| header.title.clone());
        let description = meta.and_then(|m| m.description.clone()).unwrap_or_else(|| header.description.clone());
        let summary = Summary {
            id: id.to_string(),
            title,
            description,
            artwork: header.thumbnail.clone().or_else(|| prev.as_ref().and_then(|p| p.summary.artwork.clone())).or_else(|| tracks.first().map(|t| t.song.thumbnail.clone())),
            owner_name,
            owner_avatar,
            role: if owned { Role::Owner } else { Role::Editor },
            sharing: !state.saved.stopped.contains(id),
            member_count: members.len().max(total).max(1),
            member_avatars: {
                let mut v: Vec<String> = header.facepile.clone();
                for a in members.iter().filter_map(|m| m.avatar.clone()) {
                    if !v.contains(&a) {
                        v.push(a);
                    }
                }
                v.truncate(5);
                v
            },
            track_count: tracks.len(),
            updated_ms: now_ms(),
        };
        Detail { summary, members, tracks, activities: state.saved.activities.get(id).cloned().unwrap_or_default(), invite_url: state.saved.invite_links.get(id).cloned() }
    }

    /// makes a new collaborative playlist with these songs in it. the second value says what couldn't be copied, if
    /// anything
    pub async fn create(&self, it: &InnerTube, me: &Me, title: &str, description: &str, songs: Vec<SongItem>) -> Result<(Detail, Option<String>), String> {
        let title = api::clean_title(title);
        let (resolved, unresolved) = resolve(it, songs).await;
        let (id, migration) = create_with_songs(it, &title, description, &resolved).await?;
        // one quick try for the invite link; a playlist seconds old usually refuses until it settles, which the invite
        // button waits out when it's pressed
        if let Ok(url) = api::enable_collaboration(it, &id, false, 1).await {
            self.state.lock().unwrap().saved.invite_links.insert(id.clone(), url);
        }
        {
            let mut state = self.state.lock().unwrap();
            state.saved.stopped.remove(&id);
            if !state.saved.tracked.contains(&id) {
                state.saved.tracked.push(id.clone());
            }
        }
        self.stamp(&id, me, resolved.iter().map(|s| s.id.clone()));
        self.record(&id, me, format!("{} made \"{title}\"", me.name));
        let notice = incomplete(&title, resolved.len(), &migration, &unresolved);
        let detail = self.detail(it, me, &id, true).await?;
        Ok((detail, notice))
    }

    /// a collaborative copy of one of this computer's playlists (the original is left alone). converting the same
    /// playlist again tops up the copy made before with whatever it's missing
    pub async fn convert(&self, it: &InnerTube, me: &Me, source_id: &str, title: &str, description: &str, songs: Vec<SongItem>) -> Result<(Detail, Option<String>), String> {
        let key = format!("local:{source_id}");
        let earlier = {
            let state = self.state.lock().unwrap();
            state.saved.converted.get(&key).filter(|id| !state.saved.stopped.contains(*id)).cloned()
        };
        if let Some(id) = earlier {
            if let Ok(existing) = self.detail(it, me, &id, true).await {
                // only songs named by their youtube id: one matched by search can match another video another day
                let present: HashSet<&str> = existing.tracks.iter().map(|t| t.song.id.as_str()).collect();
                let missing: Vec<SongItem> = songs.iter().filter(|s| s.source.is_none() && api::is_video_id(&s.id) && !present.contains(s.id.as_str())).cloned().collect();
                if missing.is_empty() || !existing.summary.can_add() {
                    return Ok((existing, None));
                }
                let migration = add_reliably(it, &id, &missing).await?;
                self.stamp(&id, me, migration.accepted.iter().cloned());
                let notice = incomplete(&existing.summary.title, missing.len(), &migration, &[]);
                return Ok((self.detail(it, me, &id, true).await?, notice));
            }
        }
        let (detail, notice) = self.create(it, me, title, description, songs).await?;
        self.state.lock().unwrap().saved.converted.insert(key, detail.summary.id.clone());
        self.save();
        Ok((detail, notice))
    }

    /// the invite link, made now if there isn't one (a just-made playlist can take twenty seconds to agree)
    pub async fn invite_link(&self, it: &InnerTube, id: &str, fresh: bool) -> Result<String, String> {
        if !fresh {
            if let Some(url) = self.state.lock().unwrap().saved.invite_links.get(id).filter(|u| u.contains("jct=")).cloned() {
                return Ok(url);
            }
        }
        let url = api::enable_collaboration(it, id, true, 14).await.map_err(|e| e.message)?;
        {
            let mut state = self.state.lock().unwrap();
            state.saved.invite_links.insert(id.to_string(), url.clone());
            state.saved.stopped.remove(id);
            if let Some(d) = state.saved.details.get_mut(id) {
                d.invite_url = Some(url.clone());
                d.summary.sharing = true;
            }
        }
        self.save();
        Ok(url)
    }

    /// joins from an invite link (or the text around one)
    pub async fn join(&self, it: &InnerTube, me: &Me, link: &str) -> Result<(Detail, Joined), String> {
        let invite = invite::parse(link).ok_or("That isn't a YouTube Music invite link. It looks like music.youtube.com/playlist?list=…&jct=…")?;
        let joined = api::join(it, &invite.playlist_id, &invite.token).await?;
        {
            let mut state = self.state.lock().unwrap();
            if !state.saved.tracked.contains(&invite.playlist_id) {
                state.saved.tracked.push(invite.playlist_id.clone());
            }
        }
        if joined == Joined::Joined {
            self.record(&invite.playlist_id, me, format!("{} joined", me.name));
        }
        let detail = self.detail(it, me, &invite.playlist_id, true).await?;
        Ok((detail, joined))
    }

    /// adds songs; the owner and collaborators can. rows the page doesn't list yet are shown anyway for a while
    pub async fn add(&self, it: &InnerTube, me: &Me, id: &str, songs: Vec<SongItem>) -> Result<(Detail, Option<String>), String> {
        let (resolved, unresolved) = resolve(it, songs).await;
        let ids: Vec<String> = resolved.iter().map(|s| s.id.clone()).collect();
        let landed = api::add_songs(it, id, &ids, true, true).await.map_err(|e| e.message)?;
        let until = Instant::now() + PENDING_ADD;
        let at = now_ms();
        {
            let mut state = self.state.lock().unwrap();
            let pending = state.pending_adds.entry(id.to_string()).or_default();
            for song in &resolved {
                let entry = landed.get(&song.id).cloned().unwrap_or_else(|| song.id.clone());
                pending.push((
                    Track { entry_id: entry, song: song.clone(), contributor_id: Some(me.id.clone()), contributor_name: Some(me.name.clone()), contributor_avatar: me.avatar.clone(), added_ms: at },
                    until,
                ));
            }
        }
        self.stamp(id, me, resolved.iter().map(|s| landed.get(&s.id).cloned().unwrap_or_else(|| s.id.clone())));
        let what = match resolved.as_slice() {
            [one] => format!("\"{}\"", one.title),
            many => format!("{} songs", many.len()),
        };
        self.record(id, me, format!("{} added {what}", me.name));
        let notice = (!unresolved.is_empty()).then(|| format!("Couldn't find {} on YouTube Music.", names(&unresolved)));
        Ok((self.detail(it, me, id, false).await?, notice))
    }

    pub async fn remove(&self, it: &InnerTube, me: &Me, id: &str, entry_id: &str) -> Result<Detail, String> {
        let track = self.cached_detail(id).and_then(|d| d.tracks.into_iter().find(|t| t.entry_id == entry_id)).ok_or("That song isn't in the playlist any more.")?;
        api::remove_songs(it, id, &[(track.entry_id.clone(), track.song.id.clone())]).await.map_err(|e| e.message)?;
        {
            let mut state = self.state.lock().unwrap();
            if let Some(p) = state.pending_adds.get_mut(id) {
                p.retain(|(t, _)| t.entry_id != entry_id);
            }
            if let Some(d) = state.saved.details.get_mut(id) {
                d.tracks.retain(|t| t.entry_id != entry_id);
                d.summary.track_count = d.tracks.len();
            }
        }
        self.record(id, me, format!("{} removed \"{}\"", me.name, track.song.title));
        self.detail(it, me, id, false).await
    }

    /// renames and redescribes (the owner only)
    pub async fn edit(&self, it: &InnerTube, me: &Me, id: &str, title: &str, description: &str) -> Result<Detail, String> {
        let before = self.cached_detail(id);
        let title = api::clean_title(title);
        if before.as_ref().is_none_or(|d| d.summary.title != title) {
            api::rename(it, id, &title).await.map_err(|e| e.message)?;
        }
        if before.as_ref().is_none_or(|d| d.summary.description != description.trim()) {
            api::set_description(it, id, description).await.map_err(|e| e.message)?;
        }
        self.state.lock().unwrap().pending_meta.insert(id.to_string(), PendingMeta { title: Some(title), description: Some(description.trim().to_string()), until: Instant::now() + PENDING_META });
        self.detail(it, me, id, false).await
    }

    /// closes the playlist to collaborators' additions and makes it private; the songs stay
    pub async fn stop_sharing(&self, it: &InnerTube, me: &Me, id: &str) -> Result<Detail, String> {
        api::close(it, id).await;
        {
            let mut state = self.state.lock().unwrap();
            state.saved.stopped.insert(id.to_string());
            state.saved.invite_links.remove(id);
        }
        self.record(id, me, format!("{} stopped sharing", me.name));
        self.detail(it, me, id, false).await
    }

    pub async fn leave(&self, it: &InnerTube, id: &str) {
        api::leave(it, id).await;
        self.forget(id);
        self.save();
    }

    pub async fn delete(&self, it: &InnerTube, id: &str) -> Result<(), String> {
        api::delete_playlist(it, id).await.map_err(|e| e.message)?;
        self.forget(id);
        self.save();
        Ok(())
    }
}

// "by Ana and 2 others" is three
fn summary_count(summary: Option<&str>) -> usize {
    let Some(text) = summary.map(str::trim).filter(|t| !t.is_empty()) else { return 0 };
    let lower = text.to_lowercase();
    if let Some(at) = lower.find(" and ") {
        let rest = &lower[at + 5..];
        let n: String = rest.chars().take_while(char::is_ascii_digit).collect();
        if let (Ok(n), true) = (n.parse::<usize>(), rest[n.len()..].trim_start().starts_with("other")) {
            return 1 + n;
        }
    }
    1
}

async fn load_rows(it: &InnerTube, first: &crate::youtube::json::Json, all_pages: bool) -> (Vec<parse::Row>, HashMap<String, parse::Contributor>, bool) {
    let (head, mut token) = parse::rows(first);
    let mut contributors = parse::track_contributors(first);
    if token.is_some() && head.len() < FIRST_PAGE_ROWS {
        token = None;
    }
    let mut seen: HashSet<String> = HashSet::new();
    let mut rows = Vec::new();
    let mut take = |batch: Vec<parse::Row>, rows: &mut Vec<parse::Row>| {
        for r in batch {
            if seen.insert(r.set_video_id.clone().unwrap_or_else(|| r.song.id.clone())) {
                rows.push(r);
            }
        }
    };
    take(head, &mut rows);
    let mut pages = 1;
    while all_pages && pages < MAX_PAGES {
        let Some(t) = token.take() else { break };
        pages += 1;
        let Ok(page) = api::browse_continuation(it, &t).await else { break };
        let (more, next) = parse::rows(&page);
        if more.is_empty() {
            break;
        }
        contributors.extend(parse::track_contributors(&page));
        take(more, &mut rows);
        token = next;
    }
    let complete = token.is_none();
    (rows, contributors, complete)
}

// songs with a youtube video id go as they are; a local file or an import that never matched is looked up by title and
// artist
async fn resolve(it: &InnerTube, songs: Vec<SongItem>) -> (Vec<SongItem>, Vec<SongItem>) {
    let mut found: Vec<SongItem> = Vec::new();
    let mut missing = Vec::new();
    for song in songs {
        if song.source.is_none() && api::is_video_id(&song.id) {
            if !found.iter().any(|f| f.id == song.id) {
                found.push(song);
            }
            continue;
        }
        let query = format!("{} {}", song.title, song.artist_names());
        let hit = it.search(query.trim(), "songs").await.ok().and_then(|r| r.items.into_iter().find_map(|i| i.song().filter(|s| api::is_video_id(&s.id)).cloned()));
        match hit {
            Some(mut s) if !found.iter().any(|f| f.id == s.id) => {
                if s.thumbnail.is_empty() {
                    s.thumbnail = song.thumbnail.clone();
                }
                found.push(s);
            }
            Some(_) => {}
            None => missing.push(song),
        }
    }
    (found, missing)
}

async fn create_with_songs(it: &InnerTube, title: &str, description: &str, songs: &[SongItem]) -> Result<(String, Migration), String> {
    let seed: Vec<String> = songs.iter().take(SEED).map(|s| s.id.clone()).collect();
    let (id, rest, seeded) = match api::create_playlist(it, title, "UNLISTED", description, &seed).await {
        Ok(id) => (id, &songs[seed.len()..], seed),
        Err(_) if !seed.is_empty() => {
            let id = api::create_playlist(it, title, "UNLISTED", description, &[]).await.map_err(|e| e.message)?;
            (id, songs, Vec::new())
        }
        Err(e) => return Err(e.message),
    };
    let mut migration = add_reliably(it, &id, rest).await?;
    migration.accepted.extend(seeded);
    Ok((id, migration))
}

// adds songs and accounts for every one: a refusal a playlist seconds old gives (409, 5xx) is waited out, and any other
// is narrowed down by halving, so one song youtube won't take costs that song and not the fifty sent with it
async fn add_reliably(it: &InnerTube, id: &str, songs: &[SongItem]) -> Result<Migration, String> {
    let mut migration = Migration::default();
    for chunk in songs.chunks(CHUNK) {
        let mut stack: Vec<(&[SongItem], bool)> = vec![(chunk, true)];
        while let Some((batch, settle)) = stack.pop() {
            if batch.is_empty() {
                continue;
            }
            let ids: Vec<String> = batch.iter().map(|s| s.id.clone()).collect();
            let mut result = api::add_songs(it, id, &ids, true, settle).await;
            let mut waits = 0;
            while settle && waits < SETTLE_WAITS && result.as_ref().err().is_some_and(|e| matches!(e.status, Some(409)) || e.status.is_some_and(|s| s >= 500) || e.message.contains("ABORTED")) {
                waits += 1;
                tokio::time::sleep(api::SETTLE).await;
                result = api::add_songs(it, id, &ids, true, false).await;
            }
            match result {
                Ok(_) => migration.accepted.extend(ids),
                // signed out or offline: no smaller batch would fare better
                Err(e) if e.status.is_none() || e.status == Some(401) => return Err(e.message),
                Err(_) if batch.len() == 1 => migration.rejected.push(batch[0].clone()),
                Err(_) => {
                    let mid = batch.len() / 2;
                    stack.push((&batch[mid..], false));
                    stack.push((&batch[..mid], false));
                }
            }
        }
    }
    Ok(migration)
}

fn names(songs: &[SongItem]) -> String {
    let first: Vec<&str> = songs.iter().take(3).map(|s| if s.title.is_empty() { s.id.as_str() } else { s.title.as_str() }).collect();
    let more = if songs.len() > 3 { format!(" and {} more", songs.len() - 3) } else { String::new() };
    format!("{}{more}", first.join(", "))
}

fn incomplete(title: &str, asked: usize, migration: &Migration, unresolved: &[SongItem]) -> Option<String> {
    let skipped: Vec<SongItem> = unresolved.iter().chain(&migration.rejected).cloned().collect();
    if skipped.is_empty() {
        return None;
    }
    let total = asked + unresolved.len();
    Some(format!("\"{title}\": {} of {total} songs were copied. Couldn't add {}.", total - skipped.len(), names(&skipped)))
}
