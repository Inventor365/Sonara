// listen together: a party of up to five devices hearing the same song at the same moment, on the same server and
// wire format as sonara on phones (backend/README.md is the contract). a port of sonara's ListenTogether client,
// ServerClock, PartyQueueReading and the desktop's seek rules
//
// the server holds a position and the server time it was true at; each device measures its offset from the server's
// clock and works out where it should be now, so a late frame still lands it in the right place

use std::collections::VecDeque;
use std::sync::{Arc, Mutex, OnceLock};
use std::time::{Duration, Instant};

use futures_util::{SinkExt, StreamExt};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use tokio::sync::mpsc;

/// the party server this build points at: `LISTEN_TOGETHER_SERVER` at build time, as on the phones, or the public one
pub const DEFAULT_SERVER: &str = match option_env!("LISTEN_TOGETHER_SERVER") {
    // an unset ci secret arrives as an empty string
    Some(s) if !s.is_empty() => s,
    _ => "https://bitchord-listen-together.onrender.com",
};
/// invite links the phones make and open
pub const INVITE_ORIGIN: &str = "https://bitchord.kushagrasingh.in";
pub const CODE_LENGTH: usize = 6;
pub const MAX_UPCOMING: usize = 25;

// ── wire format ─────────────────────────────────────────────────────────────────────────────────

/// a song as the party knows it: which track, never how each device gets its audio
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartyTrack {
    pub video_id: String,
    pub title: String,
    pub artist: String,
    pub thumbnail_url: Option<String>,
    pub duration_ms: Option<i64>,
    pub from_autoplay: bool,
}

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartyMember {
    pub member_id: String,
    pub user_id: String,
    pub display_name: String,
    pub avatar_url: Option<String>,
    pub is_host: bool,
    pub connected: bool,
    pub joined_at_ms: i64,
    pub last_seen_ms: i64,
}

/// where the party is as of a server instant; position_ms is only current once the time since anchor_ms is added
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartyPlayback {
    pub seq: i64,
    pub track: Option<PartyTrack>,
    pub queue_seq: i64,
    pub queue_length: i64,
    pub queue_index: i64,
    pub is_playing: bool,
    pub position_ms: i64,
    pub anchor_ms: i64,
    pub effective_position_ms: i64,
    pub updated_by: Option<String>,
    pub started_by: Option<String>,
    pub started_by_name: Option<String>,
    pub autoplay_enabled: bool,
    pub updated_at_ms: i64,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartyQueue {
    pub seq: i64,
    pub index: i64,
    pub items: Vec<PartyTrack>,
}

impl Default for PartyQueue {
    fn default() -> Self {
        Self { seq: 0, index: -1, items: Vec::new() }
    }
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartySnapshot {
    pub code: String,
    pub created_at_ms: i64,
    pub max_members: i64,
    pub host_only_control: bool,
    pub members: Vec<PartyMember>,
    pub playback: PartyPlayback,
    pub queue: PartyQueue,
    pub server_ms: i64,
}

impl Default for PartySnapshot {
    fn default() -> Self {
        Self { code: String::new(), created_at_ms: 0, max_members: 5, host_only_control: false, members: Vec::new(), playback: PartyPlayback::default(), queue: PartyQueue::default(), server_ms: 0 }
    }
}

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PartyPreview {
    pub code: String,
    pub host_name: String,
    pub member_count: i64,
    pub max_members: i64,
    pub is_full: bool,
}

#[derive(Clone, Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PartyMembership {
    pub code: String,
    pub token: String,
    pub you: PartyMember,
    #[serde(default)]
    pub party: PartySnapshot,
}

/// who this device joins as
#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Identity {
    pub user_id: String,
    pub device_id: String,
    pub display_name: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub avatar_url: Option<String>,
}

impl Identity {
    /// who an account joins as: a hash of the account, so the server never sees it, this installation's id, and the
    /// name others see
    pub fn new(account_key: &str, device_id: &str, name: &str, avatar_url: Option<String>) -> Self {
        let digest = ring::digest::digest(&ring::digest::SHA256, account_key.as_bytes());
        let hex: String = digest.as_ref().iter().map(|b| format!("{b:02x}")).collect();
        Self { user_id: hex[..32].to_string(), device_id: device_id.to_string(), display_name: name.trim().chars().take(80).collect(), avatar_url: avatar_url.filter(|a| a.starts_with("http")) }
    }
}

// ── codes and links ─────────────────────────────────────────────────────────────────────────────

/// a party code from what was typed or pasted: the code itself, or an invite link
pub fn clean_code(input: &str) -> Option<String> {
    let text = input.trim();
    let prefix = format!("{INVITE_ORIGIN}/invite/");
    let raw = if text.len() >= prefix.len() && text[..prefix.len()].eq_ignore_ascii_case(&prefix) {
        text[prefix.len()..].split(['?', '#']).next().unwrap_or("")
    } else if let Some(at) = text.to_ascii_lowercase().find("/invite/") {
        text[at + 8..].split(['?', '#']).next().unwrap_or("")
    } else {
        text
    };
    let code: String = raw.chars().filter(|c| c.is_ascii_alphanumeric()).map(|c| c.to_ascii_uppercase()).collect();
    (code.len() == CODE_LENGTH).then_some(code)
}

pub fn invite_url(server: &str, code: &str) -> String {
    if server.trim_end_matches('/') == DEFAULT_SERVER.trim_end_matches('/') {
        format!("{INVITE_ORIGIN}/invite/{}", code.to_uppercase())
    } else {
        format!("{}/invite/{}", server.trim_end_matches('/'), code.to_uppercase())
    }
}

/// a server address as typed, with https assumed and the path taken off
pub fn normalize_server(input: &str) -> Option<String> {
    let t = input.trim().trim_end_matches('/');
    if t.is_empty() {
        return None;
    }
    let with_scheme = if t.contains("://") { t.to_string() } else { format!("https://{t}") };
    let url = url::Url::parse(&with_scheme).ok()?;
    if !matches!(url.scheme(), "http" | "https") || url.host_str().is_none() {
        return None;
    }
    let port = url.port().map(|p| format!(":{p}")).unwrap_or_default();
    Some(format!("{}://{}{}", url.scheme(), url.host_str()?, port))
}

// ── the server's clock ──────────────────────────────────────────────────────────────────────────

fn monotonic_ms() -> i64 {
    static START: OnceLock<Instant> = OnceLock::new();
    START.get_or_init(Instant::now).elapsed().as_millis() as i64
}

/// this device's offset from the server's clock, from the ping with the shortest round trip in the last two minutes
#[derive(Debug, Default)]
pub struct ServerClock {
    samples: VecDeque<(i64, i64, i64)>,
    pub offset_ms: Option<i64>,
    pub round_trip_ms: i64,
}

impl ServerClock {
    const WINDOW: usize = 12;
    const SAMPLE_TTL_MS: i64 = 120_000;

    pub fn record(&mut self, sent_at: i64, server_ms: i64, received_at: i64) {
        let round_trip = (received_at - sent_at).max(0);
        self.samples.push_back((server_ms - (sent_at + round_trip / 2), round_trip, received_at));
        while self.samples.len() > Self::WINDOW {
            self.samples.pop_front();
        }
        let cutoff = received_at - Self::SAMPLE_TTL_MS;
        let best = self.samples.iter().filter(|s| s.2 >= cutoff).min_by_key(|s| s.1).or_else(|| self.samples.iter().min_by_key(|s| s.1)).copied();
        if let Some((offset, rtt, _)) = best {
            self.offset_ms = Some(offset);
            self.round_trip_ms = rtt;
        }
    }

    pub fn server_now_ms(&self) -> Option<i64> {
        self.offset_ms.map(|o| monotonic_ms() + o)
    }

    pub fn reset(&mut self) {
        *self = Self::default();
    }
}

// ── state ───────────────────────────────────────────────────────────────────────────────────────

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub enum Connection {
    #[default]
    Connecting,
    Live,
}

/// everything the app shows and syncs from, updated by the socket task
#[derive(Clone, Debug, Default)]
pub struct PartyState {
    pub server: String,
    pub code: String,
    pub you: Option<PartyMember>,
    pub members: Vec<PartyMember>,
    pub max_members: i64,
    pub host_only_control: bool,
    pub playback: PartyPlayback,
    pub queue: PartyQueue,
    pub connection: Connection,
    pub clock_synced: bool,
    pub round_trip_ms: i64,
    pub error: Option<String>,
    /// why the party ended for this device (left, kicked, the party gone); the app drops the handle when it sees it
    pub ended: Option<String>,
}

impl PartyState {
    pub fn is_host(&self) -> bool {
        self.you.as_ref().is_some_and(|y| y.is_host)
    }

    /// whether the host has kept the music to themselves and this isn't the host
    pub fn controls_locked(&self) -> bool {
        self.host_only_control && !self.is_host()
    }
}

// ── the client ──────────────────────────────────────────────────────────────────────────────────

#[derive(Debug)]
pub struct PartyError {
    pub code: String,
    pub message: String,
}

impl std::fmt::Display for PartyError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.message)
    }
}

const UNREACHABLE: &str = "Couldn't reach the party server. Check your connection and try again.";

async fn answer<T: serde::de::DeserializeOwned>(resp: Result<reqwest::Response, reqwest::Error>) -> Result<T, PartyError> {
    let resp = resp.map_err(|_| PartyError { code: "unreachable".into(), message: UNREACHABLE.into() })?;
    let status = resp.status().as_u16();
    let body = resp.text().await.unwrap_or_default();
    if !(200..300).contains(&status) {
        let parsed: Value = serde_json::from_str(&body).unwrap_or(Value::Null);
        let code = parsed.get("error").and_then(Value::as_str).filter(|s| !s.is_empty()).map(str::to_string).unwrap_or_else(|| format!("http_{status}"));
        let message = parsed.get("message").and_then(Value::as_str).filter(|s| !s.is_empty()).map(str::to_string).unwrap_or_else(|| {
            if status == 422 { "This account can't be used to listen together.".into() } else { format!("The party server said {status}.") }
        });
        return Err(PartyError { code, message });
    }
    serde_json::from_str(&body).map_err(|_| PartyError { code: "bad_answer".into(), message: "The party server answered with something unreadable.".into() })
}

const HTTP_TIMEOUT: Duration = Duration::from_secs(45);

/// starts a party with this device as host
pub async fn create(http: &reqwest::Client, server: &str, who: &Identity, autoplay: bool) -> Result<PartyMembership, PartyError> {
    let mut body = serde_json::to_value(who).unwrap_or(Value::Null);
    body["maxMembers"] = json!(5);
    body["autoplayEnabled"] = json!(autoplay);
    answer(http.post(format!("{server}/api/parties")).json(&body).timeout(HTTP_TIMEOUT).send().await).await
}

pub async fn join(http: &reqwest::Client, server: &str, code: &str, who: &Identity) -> Result<PartyMembership, PartyError> {
    answer(http.post(format!("{server}/api/parties/{code}/join")).json(who).timeout(HTTP_TIMEOUT).send().await).await
}

/// who's in a party, before joining it
pub async fn preview(http: &reqwest::Client, server: &str, code: &str) -> Result<PartyPreview, PartyError> {
    answer(http.get(format!("{server}/api/parties/{code}/preview")).timeout(HTTP_TIMEOUT).send().await).await
}

pub async fn leave(http: &reqwest::Client, server: &str, code: &str, token: &str) {
    let _ = http.post(format!("{server}/api/parties/{code}/leave")).bearer_auth(token).timeout(Duration::from_secs(10)).send().await;
}

/// a live party: its state, the clock to read it by, and a way to send controls
pub struct PartyHandle {
    pub state: Arc<Mutex<PartyState>>,
    pub clock: Arc<Mutex<ServerClock>>,
    outgoing: mpsc::UnboundedSender<Value>,
    task: tokio::task::JoinHandle<()>,
    http: reqwest::Client,
    token: String,
}

impl PartyHandle {
    /// connects to the party just created or joined, and keeps reconnecting until it's left; wake is called when
    /// something changed
    pub fn start(http: reqwest::Client, server: String, membership: PartyMembership, wake: Arc<dyn Fn() + Send + Sync>) -> Self {
        let state = Arc::new(Mutex::new(PartyState {
            server: server.clone(),
            code: membership.code.clone(),
            you: Some(membership.you.clone()),
            members: membership.party.members.clone(),
            max_members: membership.party.max_members,
            host_only_control: membership.party.host_only_control,
            playback: membership.party.playback.clone(),
            queue: membership.party.queue.clone(),
            ..PartyState::default()
        }));
        let clock = Arc::new(Mutex::new(ServerClock::default()));
        let (tx, rx) = mpsc::unbounded_channel();
        let task = tokio::spawn(socket_loop(server, membership.code, membership.token.clone(), state.clone(), clock.clone(), rx, wake));
        Self { state, clock, outgoing: tx, task, http, token: membership.token }
    }

    pub fn snapshot(&self) -> PartyState {
        self.state.lock().unwrap().clone()
    }

    /// where the party's playhead is right now, or None with nothing playing
    pub fn position_ms(&self) -> Option<i64> {
        let playback = self.state.lock().unwrap().playback.clone();
        let server_now = self.clock.lock().unwrap().server_now_ms();
        party_position(&playback, server_now)
    }

    /// how long until a play scheduled slightly ahead starts
    pub fn ms_until_start(&self) -> i64 {
        let playback = self.state.lock().unwrap().playback.clone();
        match (playback.is_playing, self.clock.lock().unwrap().server_now_ms()) {
            (true, Some(now)) => (playback.anchor_ms - now).max(0),
            _ => 0,
        }
    }

    pub fn control(&self, action: &str, extra: Value) {
        let mut frame = json!({ "type": "control", "action": action });
        if let (Some(f), Value::Object(m)) = (frame.as_object_mut(), extra) {
            f.extend(m);
        }
        let _ = self.outgoing.send(frame);
    }

    /// gives up this device's place and stops
    pub async fn leave(self) {
        let (server, code) = {
            let s = self.state.lock().unwrap();
            (s.server.clone(), s.code.clone())
        };
        self.task.abort();
        leave(&self.http, &server, &code, &self.token).await;
    }
}

impl Drop for PartyHandle {
    fn drop(&mut self) {
        self.task.abort();
    }
}

pub fn party_position(playback: &PartyPlayback, server_now: Option<i64>) -> Option<i64> {
    let track = playback.track.as_ref()?;
    if !playback.is_playing {
        return Some(playback.position_ms);
    }
    let Some(now) = server_now else { return Some(playback.effective_position_ms) };
    let position = playback.position_ms + (now - playback.anchor_ms).max(0);
    Some(match track.duration_ms {
        Some(d) if d > 0 => position.min(d),
        _ => position,
    })
}

async fn socket_loop(
    server: String,
    code: String,
    token: String,
    state: Arc<Mutex<PartyState>>,
    clock: Arc<Mutex<ServerClock>>,
    mut outgoing: mpsc::UnboundedReceiver<Value>,
    wake: Arc<dyn Fn() + Send + Sync>,
) {
    use tokio_tungstenite::tungstenite::{client::IntoClientRequest, Message};
    let mut backoff = Duration::from_secs(1);
    let ws_url = format!("{}/ws/parties/{code}", server.replacen("https://", "wss://", 1).replacen("http://", "ws://", 1));
    loop {
        state.lock().unwrap().connection = Connection::Connecting;
        wake();
        let request = ws_url.as_str().into_client_request().map(|mut r| {
            if let Ok(v) = format!("Bearer {token}").parse() {
                r.headers_mut().insert("Authorization", v);
            }
            r
        });
        if let Ok(request) = request {
            if let Ok(Ok((socket, _))) = tokio::time::timeout(Duration::from_secs(45), tokio_tungstenite::connect_async(request)).await {
                backoff = Duration::from_secs(1);
                {
                    let mut s = state.lock().unwrap();
                    s.connection = Connection::Live;
                    s.error = None;
                }
                wake();
                let (mut sink, mut stream) = socket.split();
                // a burst of pings on connect settles the offset quickly, then one every 15 s keeps it honest
                let mut pings_left_in_burst = 4;
                let mut next_ping = tokio::time::Instant::now();
                loop {
                    tokio::select! {
                        _ = tokio::time::sleep_until(next_ping) => {
                            let frame = json!({"type": "ping", "clientMs": monotonic_ms()});
                            if sink.send(Message::Text(frame.to_string().into())).await.is_err() { break; }
                            next_ping = tokio::time::Instant::now() + if pings_left_in_burst > 0 { pings_left_in_burst -= 1; Duration::from_millis(300) } else { Duration::from_secs(15) };
                        }
                        frame = outgoing.recv() => {
                            let Some(frame) = frame else { return };
                            if sink.send(Message::Text(frame.to_string().into())).await.is_err() { break; }
                        }
                        message = stream.next() => {
                            match message {
                                Some(Ok(Message::Text(text))) => {
                                    let reply = on_frame(&text, &state, &clock);
                                    wake();
                                    if let Some(reply) = reply {
                                        let _ = sink.send(Message::Text(reply.to_string().into())).await;
                                    }
                                    if state.lock().unwrap().ended.is_some() { return; }
                                }
                                Some(Ok(Message::Ping(p))) => { let _ = sink.send(Message::Pong(p)).await; }
                                Some(Ok(Message::Close(_))) | None | Some(Err(_)) => break,
                                _ => {}
                            }
                        }
                    }
                }
            }
        }
        clock.lock().unwrap().reset();
        {
            let mut s = state.lock().unwrap();
            s.connection = Connection::Connecting;
            s.clock_synced = false;
        }
        wake();
        // jittered, so every device that lost the server in one outage doesn't come back at the same instant
        let jitter = Duration::from_millis((monotonic_ms() as u64 * 7919) % (backoff.as_millis() as u64 + 1));
        tokio::time::sleep(backoff / 2 + jitter).await;
        backoff = (backoff * 2).min(Duration::from_secs(30));
    }
}

// applies one frame, giving back a frame to send in answer if there is one
pub(crate) fn on_frame(text: &str, state: &Mutex<PartyState>, clock: &Mutex<ServerClock>) -> Option<Value> {
    let received = monotonic_ms();
    let frame: Value = serde_json::from_str(text).ok()?;
    let parse = |key: &str| frame.get(key).cloned();
    let mut s = state.lock().unwrap();
    match frame.get("type")?.as_str()? {
        "welcome" => {
            let party: PartySnapshot = serde_json::from_value(parse("party")?).ok()?;
            if let Some(you) = parse("you").and_then(|v| serde_json::from_value(v).ok()) {
                s.you = Some(you);
            }
            s.code = party.code;
            s.members = party.members;
            s.max_members = party.max_members;
            s.host_only_control = party.host_only_control;
            s.playback = party.playback;
            s.queue = party.queue;
            s.connection = Connection::Live;
            s.error = None;
        }
        "pong" => {
            let sent = frame.get("clientMs")?.as_i64()?;
            let server_ms = frame.get("serverMs")?.as_i64()?;
            let mut c = clock.lock().unwrap();
            c.record(sent, server_ms, received);
            s.clock_synced = c.offset_ms.is_some();
            s.round_trip_ms = c.round_trip_ms;
        }
        "state" => {
            let playback: PartyPlayback = serde_json::from_value(parse("playback")?).ok()?;
            // an out-of-order frame is older news than what's held
            if playback.seq < s.playback.seq {
                return None;
            }
            let stale_queue = playback.queue_seq != s.queue.seq;
            s.playback = playback;
            if stale_queue {
                return Some(json!({"type": "syncQueue"}));
            }
        }
        "queue" => {
            let queue: PartyQueue = serde_json::from_value(parse("queue")?).ok()?;
            if queue.seq >= s.queue.seq {
                s.queue = queue;
            }
        }
        "members" => {
            let members: Vec<PartyMember> = serde_json::from_value(parse("members")?).ok()?;
            if let Some(m) = frame.get("maxMembers").and_then(Value::as_i64) {
                s.max_members = m;
            }
            if let Some(h) = frame.get("hostOnlyControl").and_then(Value::as_bool) {
                s.host_only_control = h;
            }
            if let Some(mine) = s.you.as_ref().and_then(|y| members.iter().find(|m| m.member_id == y.member_id)).cloned() {
                s.you = Some(mine);
            }
            s.members = members;
        }
        "error" => {
            let reason = frame.get("error").and_then(Value::as_str).unwrap_or("");
            s.error = frame.get("message").and_then(Value::as_str).map(str::to_string);
            if reason == "bad_token" || reason == "no_such_party" {
                s.ended = Some("The party has ended.".into());
            }
        }
        "bye" => {
            s.ended = Some(match frame.get("reason").and_then(Value::as_str) {
                Some("kicked") => "The host removed you from the party.".into(),
                _ => "You left the party.".into(),
            });
        }
        _ => {}
    }
    None
}

// ── reading the queue, and when to correct ──────────────────────────────────────────────────────

/// where the playing song sits in the party's queue: the index the party names when it's that song, otherwise the
/// nearest copy, ahead preferred
pub fn queue_index_of(queue: &PartyQueue, playback: &PartyPlayback, video_id: &str) -> Option<usize> {
    let hint = if playback.queue_seq == queue.seq { playback.queue_index } else { queue.index };
    if hint >= 0 && (hint as usize) < queue.items.len() && queue.items[hint as usize].video_id == video_id {
        return Some(hint as usize);
    }
    queue
        .items
        .iter()
        .enumerate()
        .filter(|(_, t)| t.video_id == video_id)
        .min_by_key(|(i, _)| {
            let i = *i as i64;
            if i >= hint { i - hint } else { (hint - i) * 2 + 1 }
        })
        .map(|(i, _)| i)
}

pub const ALIGN_TOLERANCE_MS: i64 = 120;
pub const PAUSED_TOLERANCE_MS: i64 = 400;

/// keeps a playing device on the party after it has landed on the latest control: past 180 ms, seen twice, it seeks,
/// aimed ahead by how late its own seeks have been landing. a port of sonara's PartyDriftCorrector without the speed
/// nudges, which the desktop's player can't make without a sound (canNudge = false)
#[derive(Clone, Debug)]
pub struct DriftCorrector {
    pub seek_lead_ms: i64,
    settled_since: Option<i64>,
    strikes: u32,
    cooldown_until: i64,
    awaiting_seek_result: bool,
    recent_seeks: VecDeque<i64>,
}

impl Default for DriftCorrector {
    fn default() -> Self {
        Self { seek_lead_ms: Self::INITIAL_SEEK_LEAD_MS, settled_since: None, strikes: 0, cooldown_until: 0, awaiting_seek_result: false, recent_seeks: VecDeque::new() }
    }
}

impl DriftCorrector {
    const SETTLE_MS: i64 = 500;
    const SEEK_THRESHOLD_MS: i64 = 180;
    const STRIKES: u32 = 2;
    const SEEK_COOLDOWN_MS: i64 = 3_000;
    const MAX_SEEKS_PER_MINUTE: usize = 4;
    const INITIAL_SEEK_LEAD_MS: i64 = 200;
    const MAX_SEEK_LEAD_MS: i64 = 3_000;
    const LEAD_LEARNING: f64 = 0.8;

    /// where to seek to, if anywhere, given how far ahead (positive) this device is of the party
    pub fn decide(&mut self, drift_ms: i64, party_ms: i64, now_ms: i64, settled: bool) -> Option<i64> {
        if !settled {
            self.settled_since = None;
            self.strikes = 0;
            return None;
        }
        let since = *self.settled_since.get_or_insert(now_ms);
        if now_ms - since < Self::SETTLE_MS {
            return None;
        }
        // the first settled reading after a seek says how far off it landed, and the next is aimed that much better
        if self.awaiting_seek_result {
            self.awaiting_seek_result = false;
            self.seek_lead_ms = (self.seek_lead_ms - (drift_ms as f64 * Self::LEAD_LEARNING) as i64).clamp(0, Self::MAX_SEEK_LEAD_MS);
        }
        if drift_ms.abs() <= Self::SEEK_THRESHOLD_MS {
            self.strikes = 0;
            return None;
        }
        if now_ms < self.cooldown_until {
            return None;
        }
        while self.recent_seeks.front().is_some_and(|t| now_ms - t > 60_000) {
            self.recent_seeks.pop_front();
        }
        if self.recent_seeks.len() >= Self::MAX_SEEKS_PER_MINUTE {
            return None;
        }
        self.strikes += 1;
        if self.strikes < Self::STRIKES {
            return None;
        }
        self.strikes = 0;
        self.cooldown_until = now_ms + Self::SEEK_COOLDOWN_MS;
        Some(self.seek_target(party_ms, now_ms, false))
    }

    /// starts over for a new song, keeping the lead it has learned
    pub fn reset(&mut self) {
        *self = Self { seek_lead_ms: self.seek_lead_ms, ..Self::default() };
    }

    /// where a seek onto the party should aim: a stream that has to buffer again comes in late by the learned lead
    pub fn seek_target(&mut self, party_ms: i64, now_ms: i64, buffered: bool) -> i64 {
        self.recent_seeks.push_back(now_ms);
        self.awaiting_seek_result = true;
        self.settled_since = None;
        if buffered { party_ms } else { party_ms + self.seek_lead_ms }
    }
}

/// a fresh id for this installation, kept in settings so a reconnect is the same member
pub fn new_device_id() -> String {
    uuid::Uuid::new_v4().to_string()
}

pub fn now_ms() -> i64 {
    monotonic_ms()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn track(id: &str) -> PartyTrack {
        PartyTrack { video_id: id.into(), ..PartyTrack::default() }
    }

    #[test]
    fn codes_and_links_read() {
        assert_eq!(clean_code("abc 123").as_deref(), Some("ABC123"));
        assert_eq!(clean_code("https://bitchord.kushagrasingh.in/invite/k7q2mz?x=1").as_deref(), Some("K7Q2MZ"));
        assert_eq!(clean_code("https://my.server/invite/K7Q2MZ").as_deref(), Some("K7Q2MZ"));
        assert_eq!(clean_code("ABC12"), None);
        assert_eq!(normalize_server("party.example.com/").as_deref(), Some("https://party.example.com"));
        assert_eq!(normalize_server("http://10.0.0.2:8080/x").as_deref(), Some("http://10.0.0.2:8080"));
        assert_eq!(invite_url(DEFAULT_SERVER, "k7q2mz"), "https://bitchord.kushagrasingh.in/invite/K7Q2MZ");
    }

    #[test]
    fn the_clock_keeps_the_shortest_round_trip() {
        let mut c = ServerClock::default();
        c.record(1_000, 50_100, 1_200); // rtt 200, offset 50_100 - 1_100
        c.record(2_000, 51_030, 2_040); // rtt 40, offset 51_030 - 2_020
        assert_eq!((c.offset_ms, c.round_trip_ms), (Some(49_010), 40));
        c.record(3_000, 52_500, 3_400);
        assert_eq!(c.offset_ms, Some(49_010));
    }

    #[test]
    fn the_playhead_runs_from_its_anchor() {
        let pb = PartyPlayback { track: Some(PartyTrack { duration_ms: Some(200_000), ..track("a") }), is_playing: true, position_ms: 42_000, anchor_ms: 10_000, ..PartyPlayback::default() };
        assert_eq!(party_position(&pb, Some(13_000)), Some(45_000));
        // a play scheduled ahead holds rather than running backwards
        assert_eq!(party_position(&pb, Some(9_500)), Some(42_000));
        assert_eq!(party_position(&pb, Some(500_000)), Some(200_000));
        let paused = PartyPlayback { is_playing: false, ..pb };
        assert_eq!(party_position(&paused, Some(13_000)), Some(42_000));
    }

    #[test]
    fn frames_apply_in_order() {
        let state = Mutex::new(PartyState::default());
        let clock = Mutex::new(ServerClock::default());
        on_frame(r#"{"type":"state","playback":{"seq":5,"queueSeq":0,"isPlaying":true,"track":{"videoId":"a"}}}"#, &state, &clock);
        assert_eq!(state.lock().unwrap().playback.seq, 5);
        // older news is dropped
        on_frame(r#"{"type":"state","playback":{"seq":4,"isPlaying":false}}"#, &state, &clock);
        assert!(state.lock().unwrap().playback.is_playing);
        // a state naming a newer queue asks for it
        let ask = on_frame(r#"{"type":"state","playback":{"seq":6,"queueSeq":3}}"#, &state, &clock);
        assert_eq!(ask, Some(json!({"type": "syncQueue"})));
        on_frame(r#"{"type":"bye","reason":"kicked"}"#, &state, &clock);
        assert!(state.lock().unwrap().ended.as_deref().unwrap().contains("removed"));
    }

    #[test]
    fn the_queue_finds_the_nearest_copy() {
        let q = PartyQueue { seq: 2, index: 1, items: vec![track("a"), track("b"), track("c"), track("a")] };
        let pb = PartyPlayback { queue_seq: 2, queue_index: 1, ..PartyPlayback::default() };
        assert_eq!(queue_index_of(&q, &pb, "b"), Some(1));
        assert_eq!(queue_index_of(&q, &pb, "a"), Some(3));
        assert_eq!(queue_index_of(&q, &pb, "z"), None);
    }

    #[test]
    fn the_corrector_seeks_on_real_drift_and_learns_its_lead() {
        let mut c = DriftCorrector::default();
        // not settled yet, then settling
        assert_eq!(c.decide(500, 10_000, 0, false), None);
        assert_eq!(c.decide(500, 10_000, 100, true), None);
        // past 500 ms settled: a first strike, then a seek aimed 200 ms ahead
        assert_eq!(c.decide(500, 10_000, 700, true), None);
        assert_eq!(c.decide(500, 10_000, 1_400, true), Some(10_200));
        // it landed 250 ms behind, so the lead grows by 0.8 of that
        assert_eq!(c.decide(-250, 12_000, 1_500, true), None);
        assert_eq!(c.decide(-250, 12_000, 2_000, true), None);
        assert_eq!(c.seek_lead_ms, 400);
        // small drift is left alone
        let mut d = DriftCorrector::default();
        for t in 0..10 {
            assert_eq!(d.decide(150, 0, t * 700, true), None);
        }
    }

    // talks to the real party server, so only run by hand: cargo test live_party -- --ignored --nocapture
    #[tokio::test]
    #[ignore]
    async fn live_party() {
        let http = reqwest::Client::new();
        let host = Identity { user_id: "sonara-test-host".into(), device_id: uuid::Uuid::new_v4().to_string(), display_name: "Sonara test".into(), avatar_url: None };
        let made = create(&http, DEFAULT_SERVER, &host, false).await.expect("create");
        println!("made {}", made.code);
        let peek = preview(&http, DEFAULT_SERVER, &made.code).await.expect("preview");
        assert_eq!(peek.member_count, 1);
        let woken = Arc::new(std::sync::atomic::AtomicUsize::new(0));
        let w = woken.clone();
        let party = PartyHandle::start(http.clone(), DEFAULT_SERVER.into(), made, Arc::new(move || {
            w.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
        }));
        tokio::time::sleep(Duration::from_secs(3)).await;
        let s = party.snapshot();
        println!("connection={:?} synced={} rtt={}ms members={}", s.connection, s.clock_synced, s.round_trip_ms, s.members.len());
        assert_eq!(s.connection, Connection::Live);
        assert!(s.clock_synced);
        party.control("setTrack", json!({"track": {"videoId": "4NRXx6U8ABQ", "title": "Blinding Lights", "artist": "The Weeknd", "durationMs": 200000}, "positionMs": 0, "isPlaying": true}));
        tokio::time::sleep(Duration::from_secs(2)).await;
        let s = party.snapshot();
        println!("track={:?} playing={} position={:?}", s.playback.track.as_ref().map(|t| &t.title), s.playback.is_playing, party.position_ms());
        assert_eq!(s.playback.track.as_ref().map(|t| t.video_id.as_str()), Some("4NRXx6U8ABQ"));
        party.leave().await;
    }

    // holds a party open with a song playing, for another device to join: PARTY_CODE_FILE gets the code, and it
    // pauses at PARTY_PAUSE_AT seconds if set, then leaves after PARTY_HOLD_SECS
    #[tokio::test]
    #[ignore]
    async fn live_party_host() {
        let http = reqwest::Client::new();
        let host = Identity::new("sonara-test-host", &new_device_id(), "Test host", None);
        let made = create(&http, DEFAULT_SERVER, &host, false).await.expect("create");
        let code = made.code.clone();
        let party = PartyHandle::start(http.clone(), DEFAULT_SERVER.into(), made, Arc::new(|| {}));
        tokio::time::sleep(Duration::from_secs(2)).await;
        let queue = json!([
            {"videoId": "4NRXx6U8ABQ", "title": "Blinding Lights", "artist": "The Weeknd", "durationMs": 200000},
            {"videoId": "fHI8X4OXluQ", "title": "Save Your Tears", "artist": "The Weeknd", "durationMs": 215000}
        ]);
        party.control("setQueue", json!({"queue": queue, "queueIndex": 0}));
        party.control("setTrack", json!({"track": queue[0], "positionMs": 30000, "isPlaying": true}));
        if let Ok(f) = std::env::var("PARTY_CODE_FILE") {
            std::fs::write(f, &code).unwrap();
        }
        println!("hosting {code}");
        let hold: u64 = std::env::var("PARTY_HOLD_SECS").ok().and_then(|v| v.parse().ok()).unwrap_or(60);
        let pause_at: Option<u64> = std::env::var("PARTY_PAUSE_AT").ok().and_then(|v| v.parse().ok());
        for second in 0..hold {
            if Some(second) == pause_at {
                let at = party.position_ms().unwrap_or(0);
                party.control("pause", json!({"positionMs": at}));
                println!("paused at {at}");
            }
            tokio::time::sleep(Duration::from_secs(1)).await;
            if second % 5 == 4 {
                let s = party.snapshot();
                println!("t={} members={:?} playing={} at {:?}", second + 1, s.members.iter().map(|m| (&m.display_name, m.connected)).collect::<Vec<_>>(), s.playback.is_playing, party.position_ms());
            }
        }
        party.leave().await;
    }
}
