// replay: what has been listened to, kept in monthly buckets so a summary can be asked for this month, this year or
// all time. a port of sonara's DesktopListeningStats (and android's ListeningStats): per month the songs heard with
// their time and plays, the hour-of-day spread, and the per-day totals that name the busiest day

use std::collections::{BTreeMap, HashMap};

use chrono::{DateTime, Datelike, Local, NaiveDate, TimeZone, Timelike};
use serde::{Deserialize, Serialize};

use crate::youtube::models::SongItem;

/// the bucket listening from before replay existed goes in: counted for all time, never for a month or year
pub const EARLIER: &str = "earlier";

/// a listen this long counts as a play, as does one past half a shorter song
const PLAY_MS: i64 = 30_000;

#[derive(Clone, Debug, Default, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct TrackTime {
    pub listened_ms: i64,
    pub plays: u32,
}

#[derive(Clone, Debug, Default, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct MonthBucket {
    /// `2026-12`, or [EARLIER]
    pub month: String,
    #[serde(default)]
    pub tracks: BTreeMap<String, TrackTime>,
    #[serde(default)]
    pub hours: Vec<i64>,
    /// `2026-12-07` to the time heard that day
    #[serde(default)]
    pub days: BTreeMap<String, i64>,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Period {
    ThisMonth,
    ThisYear,
    AllTime,
}

impl Period {
    pub const ALL: [Period; 3] = [Period::ThisMonth, Period::ThisYear, Period::AllTime];

    pub fn chip(self) -> &'static str {
        match self {
            Period::ThisMonth => "This month",
            Period::ThisYear => "This year",
            Period::AllTime => "All time",
        }
    }

    fn covers(self, month: &str, today: NaiveDate) -> bool {
        match self {
            Period::ThisMonth => month == format!("{:04}-{:02}", today.year(), today.month()),
            Period::ThisYear => month.starts_with(&format!("{:04}-", today.year())),
            Period::AllTime => true,
        }
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct ReplaySong {
    pub song: SongItem,
    pub listened_ms: i64,
    pub plays: u32,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Ranked {
    pub name: String,
    /// the artist's or album's browse id, when a song carried one
    pub id: Option<String>,
    pub artwork: Option<String>,
    pub listened_ms: i64,
    pub plays: u32,
}

#[derive(Clone, Debug, PartialEq)]
pub struct ReplaySummary {
    pub period: Period,
    pub label: String,
    pub total_ms: i64,
    pub total_plays: u32,
    pub songs: Vec<ReplaySong>,
    pub artists: Vec<Ranked>,
    pub albums: Vec<Ranked>,
    pub hour_of_day: [i64; 24],
    pub busiest_day: Option<(NaiveDate, i64)>,
    /// the first month anything was recorded, `2026-12`
    pub since: Option<String>,
}

impl ReplaySummary {
    pub fn is_empty(&self) -> bool {
        self.songs.is_empty()
    }

    pub fn minutes(&self) -> i64 {
        self.total_ms / 60_000
    }

    /// "December 2026", for the first month anything was counted
    pub fn since_label(&self) -> Option<String> {
        let d = NaiveDate::parse_from_str(&format!("{}-01", self.since.as_deref()?), "%Y-%m-%d").ok()?;
        Some(d.format("%B %Y").to_string())
    }

    /// "Sun 7 Dec", for the busiest day
    pub fn busiest_label(&self) -> Option<(String, i64)> {
        self.busiest_day.map(|(d, ms)| (d.format("%a %-d %b").to_string(), ms))
    }

    /// the hour most was heard in, none before anything was
    pub fn peak_hour(&self) -> Option<usize> {
        let (hour, ms) = self.hour_of_day.iter().enumerate().max_by_key(|(_, ms)| **ms)?;
        (*ms > 0).then_some(hour)
    }
}

/// whether a listen this long counts as a play of this song
pub fn counts_as_play(song: &SongItem, listened_ms: i64) -> bool {
    let duration_ms = song.duration.unwrap_or(0) * 1000;
    listened_ms >= PLAY_MS || (duration_ms > 0 && listened_ms * 2 >= duration_ms)
}

/// adds a finished listen to its month, hour and day, at the local time it started
pub fn record(buckets: &mut Vec<MonthBucket>, song_id: &str, started_at: DateTime<Local>, listened_ms: i64, play: bool) {
    if listened_ms <= 0 {
        return;
    }
    let month = format!("{:04}-{:02}", started_at.year(), started_at.month());
    let bucket = match buckets.iter().position(|b| b.month == month) {
        Some(i) => &mut buckets[i],
        None => {
            buckets.push(MonthBucket { month, hours: vec![0; 24], ..Default::default() });
            buckets.last_mut().unwrap()
        }
    };
    let t = bucket.tracks.entry(song_id.to_string()).or_default();
    t.listened_ms += listened_ms;
    if play {
        t.plays += 1;
    }
    if bucket.hours.len() != 24 {
        bucket.hours.resize(24, 0);
    }
    bucket.hours[started_at.hour() as usize] += listened_ms;
    *bucket.days.entry(started_at.format("%Y-%m-%d").to_string()).or_insert(0) += listened_ms;
}

/// a bucket holding everything heard before replay kept months, from the songs' own totals
pub fn earlier_bucket(totals: impl Iterator<Item = (String, i64, u32)>) -> Option<MonthBucket> {
    let tracks: BTreeMap<String, TrackTime> = totals
        .filter(|(_, ms, plays)| *ms > 0 || *plays > 0)
        .map(|(id, listened_ms, plays)| (id, TrackTime { listened_ms, plays }))
        .collect();
    (!tracks.is_empty()).then(|| MonthBucket { month: EARLIER.into(), tracks, hours: vec![0; 24], days: BTreeMap::new() })
}

/// the summary of a period, songs looked up by id; songs no longer known are left out
pub fn summarise(buckets: &[MonthBucket], period: Period, today: NaiveDate, song: impl Fn(&str) -> Option<SongItem>) -> ReplaySummary {
    let in_period: Vec<&MonthBucket> = buckets.iter().filter(|b| period.covers(&b.month, today)).collect();

    let mut totals: HashMap<&str, TrackTime> = HashMap::new();
    for b in &in_period {
        for (id, t) in &b.tracks {
            let e = totals.entry(id.as_str()).or_default();
            e.listened_ms += t.listened_ms;
            e.plays += t.plays;
        }
    }
    let mut songs: Vec<ReplaySong> = totals
        .into_iter()
        .filter(|(_, t)| t.listened_ms > 0 || t.plays > 0)
        .filter_map(|(id, t)| Some(ReplaySong { song: song(id)?, listened_ms: t.listened_ms, plays: t.plays }))
        .collect();
    songs.sort_by(|a, b| b.listened_ms.cmp(&a.listened_ms).then(b.plays.cmp(&a.plays)).then(a.song.title.cmp(&b.song.title)));

    let mut hour_of_day = [0i64; 24];
    let mut days: BTreeMap<&str, i64> = BTreeMap::new();
    for b in &in_period {
        for (h, ms) in b.hours.iter().enumerate().take(24) {
            hour_of_day[h] += ms;
        }
        for (d, ms) in &b.days {
            *days.entry(d.as_str()).or_insert(0) += ms;
        }
    }
    let busiest_day = days
        .iter()
        .max_by(|a, b| a.1.cmp(b.1).then(b.0.cmp(a.0)))
        .and_then(|(d, ms)| Some((NaiveDate::parse_from_str(d, "%Y-%m-%d").ok()?, *ms)));

    let artists = rank(&songs, |s| {
        let lead = s.song.artists.first()?;
        Some((primary_artist(&lead.name), lead.id.clone()))
    });
    let albums = rank(&songs, |s| {
        let album = s.song.album.as_ref()?;
        (!album.name.trim().is_empty()).then(|| (album.name.trim().to_string(), Some(album.id.clone()).filter(|id| !id.is_empty())))
    });

    ReplaySummary {
        period,
        label: label_for(period, today),
        total_ms: songs.iter().map(|s| s.listened_ms).sum(),
        total_plays: songs.iter().map(|s| s.plays).sum(),
        songs,
        artists,
        albums,
        hour_of_day,
        busiest_day,
        since: buckets.iter().map(|b| b.month.as_str()).filter(|m| *m != EARLIER).min().map(str::to_string),
    }
}

/// the lead of a credit, not the whole billing: a guest verse isn't a chart entry
pub fn primary_artist(credit: &str) -> String {
    let mut lead = credit;
    for sep in [",", "&", " feat.", " ft.", " x ", " × "] {
        if let Some(i) = lead.find(sep) {
            lead = &lead[..i];
        }
    }
    let lead = lead.trim();
    if lead.is_empty() { credit.trim().to_string() } else { lead.to_string() }
}

fn rank(songs: &[ReplaySong], by: impl Fn(&ReplaySong) -> Option<(String, Option<String>)>) -> Vec<Ranked> {
    let mut groups: Vec<Ranked> = Vec::new();
    let mut lead_ms: Vec<i64> = Vec::new();
    for s in songs {
        let Some((name, id)) = by(s) else { continue };
        let i = match groups.iter().position(|g| g.name.eq_ignore_ascii_case(&name)) {
            Some(i) => i,
            None => {
                groups.push(Ranked { name, id: None, artwork: None, listened_ms: 0, plays: 0 });
                lead_ms.push(-1);
                groups.len() - 1
            }
        };
        let g = &mut groups[i];
        g.listened_ms += s.listened_ms;
        g.plays += s.plays;
        if g.id.is_none() {
            g.id = id;
        }
        // the group's picture is its most heard song's cover
        if s.listened_ms > lead_ms[i] && !s.song.thumbnail.is_empty() {
            lead_ms[i] = s.listened_ms;
            g.artwork = Some(s.song.thumbnail.clone());
        }
    }
    groups.sort_by(|a, b| b.listened_ms.cmp(&a.listened_ms).then(a.name.cmp(&b.name)));
    groups
}

fn label_for(period: Period, today: NaiveDate) -> String {
    match period {
        Period::ThisMonth => today.format("%B").to_string(),
        Period::ThisYear => today.year().to_string(),
        Period::AllTime => "All time".into(),
    }
}

/// a local time from unix milliseconds, now when it can't be read
pub fn local_at(ms: i64) -> DateTime<Local> {
    Local.timestamp_millis_opt(ms).single().unwrap_or_else(Local::now)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::youtube::models::{AlbumRef, ArtistRef};

    fn song(id: &str, artist: &str, album: &str) -> SongItem {
        SongItem {
            id: id.into(),
            title: id.to_uppercase(),
            artists: vec![ArtistRef { name: artist.into(), id: Some(format!("UC{artist}")) }],
            album: Some(AlbumRef { name: album.into(), id: format!("MPRE{album}") }),
            thumbnail: format!("https://img/{id}"),
            duration: Some(200),
            explicit: false,
            music_video_type: None,
            source: None,
        }
    }

    fn at(y: i32, m: u32, d: u32, h: u32) -> DateTime<Local> {
        Local.with_ymd_and_hms(y, m, d, h, 0, 0).single().unwrap()
    }

    #[test]
    fn listens_land_in_their_month_hour_and_day() {
        let mut b = Vec::new();
        record(&mut b, "a", at(2026, 12, 7, 21), 120_000, true);
        record(&mut b, "a", at(2026, 12, 7, 21), 60_000, true);
        record(&mut b, "b", at(2026, 11, 2, 8), 30_000, false);
        assert_eq!(b.len(), 2);
        let dec = b.iter().find(|x| x.month == "2026-12").unwrap();
        assert_eq!(dec.tracks["a"], TrackTime { listened_ms: 180_000, plays: 2 });
        assert_eq!(dec.hours[21], 180_000);
        assert_eq!(dec.days["2026-12-07"], 180_000);
    }

    #[test]
    fn periods_pick_their_months_and_earlier_counts_only_for_all_time() {
        let mut b = Vec::new();
        record(&mut b, "a", at(2026, 12, 7, 21), 120_000, true);
        record(&mut b, "b", at(2026, 3, 2, 8), 60_000, true);
        record(&mut b, "c", at(2025, 6, 1, 12), 90_000, true);
        b.push(earlier_bucket([("d".to_string(), 600_000, 4)].into_iter()).unwrap());
        let lookup = |id: &str| Some(song(id, "Artist", "Album"));
        let today = NaiveDate::from_ymd_opt(2026, 12, 7).unwrap();

        let month = summarise(&b, Period::ThisMonth, today, lookup);
        assert_eq!(month.songs.len(), 1);
        assert_eq!(month.total_ms, 120_000);
        assert_eq!(month.label, "December");

        let year = summarise(&b, Period::ThisYear, today, lookup);
        assert_eq!(year.songs.iter().map(|s| s.song.id.as_str()).collect::<Vec<_>>(), vec!["a", "b"]);
        assert_eq!(year.label, "2026");

        let all = summarise(&b, Period::AllTime, today, lookup);
        assert_eq!(all.songs.first().map(|s| s.song.id.as_str()), Some("d"));
        assert_eq!(all.total_plays, 7);
        assert_eq!(all.since.as_deref(), Some("2025-06"));
        assert_eq!(all.since_label().as_deref(), Some("June 2025"));
    }

    #[test]
    fn artists_and_albums_rank_by_time_with_their_top_songs_cover() {
        let mut b = Vec::new();
        record(&mut b, "a", at(2026, 12, 1, 9), 100_000, true);
        record(&mut b, "b", at(2026, 12, 1, 9), 300_000, true);
        record(&mut b, "c", at(2026, 12, 2, 23), 250_000, true);
        let lookup = |id: &str| match id {
            "a" => Some(song("a", "Mitski & Friends", "Be")),
            "b" => Some(song("b", "Mitski", "Be")),
            _ => Some(song("c", "Lorde", "Melodrama")),
        };
        let s = summarise(&b, Period::AllTime, NaiveDate::from_ymd_opt(2026, 12, 7).unwrap(), lookup);
        assert_eq!(s.artists[0].name, "Mitski");
        assert_eq!(s.artists[0].listened_ms, 400_000);
        assert_eq!(s.artists[0].artwork.as_deref(), Some("https://img/b"));
        assert_eq!(s.albums[0].name, "Be");
        assert_eq!(s.peak_hour(), Some(9));
        assert_eq!(s.busiest_day, Some((NaiveDate::from_ymd_opt(2026, 12, 1).unwrap(), 400_000)));
    }

    #[test]
    fn songs_no_longer_known_are_left_out() {
        let mut b = Vec::new();
        record(&mut b, "gone", at(2026, 12, 1, 9), 100_000, true);
        let s = summarise(&b, Period::AllTime, NaiveDate::from_ymd_opt(2026, 12, 7).unwrap(), |_| None);
        assert!(s.is_empty());
        assert_eq!(s.peak_hour(), Some(9));
    }

    #[test]
    fn a_play_is_thirty_seconds_or_half_a_short_song() {
        let mut s = song("a", "x", "y");
        assert!(counts_as_play(&s, 30_000));
        assert!(!counts_as_play(&s, 29_000));
        s.duration = Some(40);
        assert!(counts_as_play(&s, 20_000));
        assert_eq!(primary_artist("Drake feat. Rihanna"), "Drake");
        assert_eq!(primary_artist("Simon & Garfunkel"), "Simon");
    }
}
