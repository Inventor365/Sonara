/*
 * The Rust desktop's door into the AutoMix analyzer (native/analyzer/), the
 * same C++ the phones run, so a track is judged the same on every device.
 * Adapted from app/src/main/cpp/jni/analysis_jni.cpp: the JSON is that file's,
 * field for field, with plain C entry points in place of JNI.
 *
 * Copyright (C) 2026 SFG545 (original Orchard implementation)
 * Copyright (C) 2026 Kushagra Singh (BitChord adaptation)
 *
 * Orchard's original source is licensed under the GNU Affero General Public
 * License, version 3 or later. Per AGPLv3 section 13, this file is combined
 * here into BitChord -- a work licensed under the GNU General Public
 * License, version 3 or later -- and remains itself governed by the AGPLv3
 * as part of that combination.
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero
 * General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#include "audio_analysis.h"
#include "resampler.h"

namespace {

void AppendString(std::string& out, const std::string& value) {
  out += '"';
  for (const char character : value) {
    if (character >= 32 && character < 127 && character != '"' && character != '\\') {
      out += character;
    }
  }
  out += '"';
}

void AppendNumber(std::string& out, double value) {
  if (!(value == value) || value > 1e308 || value < -1e308) {
    out += "null";
    return;
  }
  char buffer[32];
  snprintf(buffer, sizeof(buffer), "%.6g", value);
  out += buffer;
}

void AppendDoubles(std::string& out, const std::vector<double>& values) {
  out += '[';
  for (size_t index = 0; index < values.size(); ++index) {
    if (index > 0) out += ',';
    AppendNumber(out, values[index]);
  }
  out += ']';
}

void AppendEnergyCurve(std::string& out, const std::vector<bitchord::smart::EnergyPoint>& points) {
  out += '[';
  for (size_t index = 0; index < points.size(); ++index) {
    if (index > 0) out += ',';
    out += "{\"t\":";
    AppendNumber(out, points[index].time);
    out += ",\"e\":";
    AppendNumber(out, points[index].energy);
    out += '}';
  }
  out += ']';
}

void AppendCuePoints(std::string& out, const std::vector<bitchord::smart::MixCuePoint>& points) {
  out += '[';
  for (size_t index = 0; index < points.size(); ++index) {
    if (index > 0) out += ',';
    out += "{\"t\":";
    AppendNumber(out, points[index].time);
    out += ",\"s\":";
    AppendNumber(out, points[index].score);
    out += ",\"y\":";
    AppendString(out, points[index].type);
    out += '}';
  }
  out += ']';
}

void AppendField(std::string& out, const char* name, double value, bool first = false) {
  if (!first) out += ',';
  out += '"';
  out += name;
  out += "\":";
  AppendNumber(out, value);
}

char* Copy(const std::string& text) {
  char* out = static_cast<char*>(std::malloc(text.size() + 1));
  if (out == nullptr) return nullptr;
  std::memcpy(out, text.c_str(), text.size() + 1);
  return out;
}

}  // namespace

extern "C" {

// the analysis of mono float pcm at 11025 Hz as json, to be freed with sonara_analysis_free; null on failure
char* sonara_analyze(const float* samples, size_t count, double sample_rate, double duration) {
  if (samples == nullptr || count == 0) return nullptr;
  try {
    std::vector<float> input(samples, samples + count);
    const bitchord::smart::AnalysisResult result = bitchord::smart::AnalyzeAudio(input, sample_rate, duration);
    std::string json;
    json.reserve(8192 + result.energy_curve.size() * 24);
    json += '{';
    AppendField(json, "duration", result.duration, true);
    AppendField(json, "bpm", result.bpm);
    AppendField(json, "beatInterval", result.beat_interval);
    AppendField(json, "firstBeat", result.first_beat);
    AppendField(json, "beatConfidence", result.beat_confidence);
    AppendField(json, "keyConfidence", result.key_confidence);
    AppendField(json, "audibleStartTime", result.audible_start_time);
    AppendField(json, "pickupTime", result.pickup_time);
    AppendField(json, "introEndTime", result.intro_end_time);
    AppendField(json, "outroStartTime", result.outro_start_time);
    AppendField(json, "contentEndTime", result.content_end_time);
    AppendField(json, "mixInTime", result.mix_in_time);
    AppendField(json, "mixOutTime", result.mix_out_time);
    AppendField(json, "vocalProbability", result.vocal_probability);
    json += ",\"key\":";
    AppendString(json, result.key);
    json += ",\"downbeats\":";
    AppendDoubles(json, result.downbeats);
    json += ",\"phraseBoundaries\":";
    AppendDoubles(json, result.phrase_boundaries);
    json += ",\"vocalActivityMask\":";
    AppendDoubles(json, result.vocal_activity_mask);
    json += ",\"energyCurve\":";
    AppendEnergyCurve(json, result.energy_curve);
    json += ",\"lowEnergyCurve\":";
    AppendEnergyCurve(json, result.low_energy_curve);
    json += ",\"mixInCandidates\":";
    AppendCuePoints(json, result.mix_in_candidates);
    json += ",\"mixOutCandidates\":";
    AppendCuePoints(json, result.mix_out_candidates);
    json += '}';
    return Copy(json);
  } catch (...) {
    return nullptr;
  }
}

void sonara_analysis_free(char* json) { std::free(json); }

// mono float pcm from one rate to another through the analyzer's windowed-sinc filter; the result is written to
// *out (to be freed with sonara_samples_free) and its length returned, 0 on failure
size_t sonara_resample(const float* samples, size_t count, double input_rate, double output_rate, float** out) {
  *out = nullptr;
  if (samples == nullptr || count == 0 || !(input_rate > 0) || !(output_rate > 0)) return 0;
  try {
    std::vector<float> input(samples, samples + count);
    std::vector<float> result = bitchord::smart::Resample(input, input_rate, output_rate);
    if (result.empty()) return 0;
    float* buffer = static_cast<float*>(std::malloc(result.size() * sizeof(float)));
    if (buffer == nullptr) return 0;
    std::memcpy(buffer, result.data(), result.size() * sizeof(float));
    *out = buffer;
    return result.size();
  } catch (...) {
    return 0;
  }
}

void sonara_samples_free(float* samples) { std::free(samples); }

}  // extern "C"
