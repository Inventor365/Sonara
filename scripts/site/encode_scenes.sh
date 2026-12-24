#!/usr/bin/env bash
# Turns the looks' rendered scene frames into the website's hero loops.
#
#   ./gradlew :desktopApp:test --tests '*EncoreScreenshotRenderer*' -Dbitchord.renderScenes=/tmp/scenes
#   scripts/site/encode_scenes.sh /tmp/scenes [look ...]
#
# Each look has 13 s of frames at 24 fps. The last second is dissolved into the first, so the
# 12 s that remain loop without a jump. Writes docs/assets/scenes/<look>.{webm,mp4,jpg}.
set -euo pipefail
frames=$1; shift
out="$(cd "$(dirname "$0")/../.." && pwd)/docs/assets/scenes"
mkdir -p "$out"
# The frame each look's still is taken from: a moment with something happening in it.
declare -A still=([christmas]=0132 [vice]=0060 [doom]=0100 [winter]=0060 [space]=0060)
[ $# -gt 0 ] || set -- christmas vice doom winter space
for look in "$@"; do
  # Body: 1 s to 12 s. Tail: 12 s to 13 s, fading into the head, 0 s to 1 s.
  graph="[0:v]split=3[a][b][c];
    [a]trim=1:12,setpts=PTS-STARTPTS[body];
    [b]trim=12:13,setpts=PTS-STARTPTS[tail];
    [c]trim=0:1,setpts=PTS-STARTPTS[head];
    [tail][head]blend=all_expr='A*(1-T)+B*T'[join];
    [body][join]concat=n=2,scale=1280:720:flags=lanczos,format=yuv420p[v]"
  ffmpeg -y -v error -framerate 24 -i "$frames/$look/%04d.jpg" -filter_complex "$graph" -map '[v]' \
    -c:v libvpx-vp9 -b:v 0 -crf 38 -g 96 -row-mt 1 -cpu-used 2 -an "$out/$look.webm"
  ffmpeg -y -v error -framerate 24 -i "$frames/$look/%04d.jpg" -filter_complex "$graph" -map '[v]' \
    -c:v libx264 -preset slow -crf 27 -movflags +faststart -an "$out/$look.mp4"
  ffmpeg -y -v error -i "$frames/$look/${still[$look]}.jpg" -q:v 4 "$out/$look.jpg"
done
ls -l "$out"
