// automix's ears: each song is decoded and measured once its download is whole, on a thread of its own, and the result
// is kept on disk so a song is only ever measured once. like the kotlin desktop's DesktopTrackAnalyzer, minus its
// beat-tracking model, so the grid here is the c++ analyzer's own

use crate::audio::stream::StreamBuffer;
use crate::backend::Wake;
use sonara_core::automix::analysis::{self, TrackAnalysis};
use std::collections::{HashMap, HashSet};
use std::path::PathBuf;
use std::sync::mpsc::{self, Sender};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

// a song that couldn't be measured is left alone this long before it's tried again
const RETRY_AFTER: Duration = Duration::from_secs(60);

// how far along a song is, for the player's automix line
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum AnalysisState {
    Waiting,
    Analysing,
    Ready,
    Failed,
}

struct Job {
    id: String,
    buffer: Arc<StreamBuffer>,
}

#[derive(Default)]
struct Found {
    results: HashMap<String, Arc<TrackAnalysis>>,
    running: HashSet<String>,
    // measured and found nothing usable, or couldn't be read, and when
    failed: HashMap<String, Instant>,
}

pub(crate) struct Analyzer {
    found: Arc<Mutex<Found>>,
    // asked for, waiting on the rest of their download
    waiting: Vec<Job>,
    jobs: Option<Sender<Job>>,
    wake: Wake,
    dir: PathBuf,
}

impl Analyzer {
    pub fn new(wake: Wake) -> Self {
        Self { found: Arc::default(), waiting: Vec::new(), jobs: None, wake, dir: sonara_core::profiles::base_dir().join("automix") }
    }

    /// measures this song once its bytes are all here, unless it's known already
    pub fn request(&mut self, id: &str, buffer: Arc<StreamBuffer>) {
        if id.is_empty() || self.get(id).is_some() || self.waiting.iter().any(|j| j.id == id) {
            return;
        }
        if let Ok(f) = self.found.lock() {
            if f.running.contains(id) || f.failed.get(id).is_some_and(|at| at.elapsed() < RETRY_AFTER) {
                return;
            }
        }
        self.waiting.push(Job { id: id.to_string(), buffer });
    }

    /// hands whole downloads to the worker and lets go of ones nobody wants
    pub fn tick(&mut self) {
        if self.waiting.is_empty() {
            return;
        }
        let mut keep = Vec::new();
        for job in std::mem::take(&mut self.waiting) {
            if job.buffer.dropped() || job.buffer.failed() {
                continue;
            }
            if !job.buffer.has_enough(usize::MAX) {
                keep.push(job);
                continue;
            }
            if let Ok(mut f) = self.found.lock() {
                f.running.insert(job.id.clone());
            }
            let _ = self.worker().send(job);
        }
        self.waiting = keep;
    }

    fn worker(&mut self) -> &Sender<Job> {
        if self.jobs.is_none() {
            let (send, receive) = mpsc::channel::<Job>();
            let (found, wake, dir) = (self.found.clone(), self.wake.clone(), self.dir.clone());
            let _ = std::thread::Builder::new().name("sonara-automix".into()).spawn(move || {
                for job in receive {
                    let started = Instant::now();
                    let result = crate::audio::decode_mono_buffer(job.buffer.clone()).and_then(|(mono, rate)| analysis::analyze(&job.id, &mono, rate, mono.len() as f64 / rate));
                    // a song skipped while it was being read is let go, not marked as unmeasurable
                    let abandoned = job.buffer.dropped();
                    let Ok(mut f) = found.lock() else { return };
                    f.running.remove(&job.id);
                    match result.filter(|a| a.is_usable()) {
                        Some(a) => {
                            eprintln!("automix: measured {} in {:.1}s, {:.1} bpm (confidence {:.2}), key {}", job.id, started.elapsed().as_secs_f32(), a.bpm, a.beat_confidence, if a.key.is_empty() { "unknown" } else { &a.key });
                            save(&dir, &job.id, &a);
                            f.results.insert(job.id, Arc::new(a));
                        }
                        None if abandoned => {}
                        None => {
                            eprintln!("automix: couldn't measure {}", job.id);
                            f.failed.insert(job.id, Instant::now());
                        }
                    }
                    drop(f);
                    wake();
                }
            });
            self.jobs = Some(send);
        }
        self.jobs.as_ref().expect("just made")
    }

    /// what's known about a song, from memory or from an earlier run
    pub fn get(&self, id: &str) -> Option<Arc<TrackAnalysis>> {
        let mut f = self.found.lock().ok()?;
        if let Some(a) = f.results.get(id) {
            return Some(a.clone());
        }
        let a = Arc::new(load(&self.dir, id)?);
        f.results.insert(id.to_string(), a.clone());
        Some(a)
    }

    pub fn state(&self, id: &str) -> AnalysisState {
        if id.is_empty() {
            return AnalysisState::Waiting;
        }
        if self.get(id).is_some() {
            return AnalysisState::Ready;
        }
        let Ok(f) = self.found.lock() else { return AnalysisState::Failed };
        if f.running.contains(id) || self.waiting.iter().any(|j| j.id == id) {
            AnalysisState::Analysing
        } else if f.failed.contains_key(id) {
            AnalysisState::Failed
        } else {
            AnalysisState::Waiting
        }
    }

}

// an id as a file name: kept as it is when it's plain, a hash of it otherwise
fn file_for(dir: &std::path::Path, id: &str) -> PathBuf {
    let plain = id.len() <= 64 && id.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_');
    let name = if plain {
        id.to_string()
    } else {
        // fnv-1a, steady across runs and platforms
        let hash = id.bytes().fold(0xcbf29ce484222325u64, |h, b| (h ^ b as u64).wrapping_mul(0x100000001b3));
        format!("h{hash:016x}")
    };
    dir.join(format!("{name}.json"))
}

fn save(dir: &std::path::Path, id: &str, analysis: &TrackAnalysis) {
    if std::fs::create_dir_all(dir).is_err() {
        return;
    }
    if let Ok(json) = serde_json::to_vec(analysis) {
        let path = file_for(dir, id);
        let temp = path.with_extension("tmp");
        if std::fs::write(&temp, json).is_ok() {
            let _ = std::fs::rename(temp, path);
        }
    }
}

fn load(dir: &std::path::Path, id: &str) -> Option<TrackAnalysis> {
    let bytes = std::fs::read(file_for(dir, id)).ok()?;
    let a: TrackAnalysis = serde_json::from_slice(&bytes).ok()?;
    // a file for a different song (a hash collision) or an old unusable result is measured again
    (a.track_id == id && a.is_usable()).then_some(a)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_measurement_survives_a_restart() {
        let dir = std::env::temp_dir().join(format!("sonara-automix-test-{}", std::process::id()));
        let a = TrackAnalysis { status: analysis::STATUS_READY.into(), track_id: "local:/music/a b.flac".into(), bpm: 120.0, ..Default::default() };
        save(&dir, &a.track_id, &a);
        assert_eq!(load(&dir, &a.track_id), Some(a.clone()));
        assert_eq!(load(&dir, "something else"), None);
        assert!(file_for(&dir, &a.track_id).file_name().unwrap().to_str().unwrap().starts_with('h'));
        assert!(file_for(&dir, "dQw4w9WgXcQ").ends_with("dQw4w9WgXcQ.json"));
        let _ = std::fs::remove_dir_all(dir);
    }
}
