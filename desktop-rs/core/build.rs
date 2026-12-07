// compiles the automix analyzer: the same c++ as the phones (native/analyzer, agpl-3.0 from orchard), behind a plain
// c door (analyzer/ffi.cpp)
fn main() {
    let manifest = std::path::PathBuf::from(std::env::var("CARGO_MANIFEST_DIR").unwrap());
    let shared = manifest.join("../../native/analyzer");
    let sources = [shared.join("audio_analysis.cpp"), shared.join("tempo_analysis.cpp"), shared.join("resampler.cpp"), manifest.join("analyzer/ffi.cpp")];
    for file in &sources {
        println!("cargo:rerun-if-changed={}", file.display());
    }
    for header in ["audio_analysis.h", "resampler.h"] {
        println!("cargo:rerun-if-changed={}", shared.join(header).display());
    }
    cc::Build::new()
        .cpp(true)
        .std("c++17")
        .include(&shared)
        .files(&sources)
        // a whole track goes through it, so it's built for speed even in a debug build
        .opt_level(3)
        .debug(false)
        .warnings(false)
        .compile("sonara_analyzer");
}
