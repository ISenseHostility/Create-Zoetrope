#!/usr/bin/env bash
# Plays the real game: builds a few Zoetropes, uses the mouse and keyboard like a player, takes screenshots, and
# prints "ok" or "FAILED" for each check. Look at the screenshots yourself as well.
#
#   tools/client_test/run.sh fabric-26.3          everything
#   tools/client_test/run.sh fabric-26.3 bench    the frame rate in front of ten turning Zoetropes
#   tools/client_test/run.sh fabric-26.3 light    only where a lens can aim, and the color of its light
#   tools/client_test/run.sh fabric-26.3 screen   only the Projection Screen
#   tools/client_test/run.sh fabric-26.3 ponder   only the tooltips and the Ponder scenes
#
# Names: fabric-26.3 (and the others in versions/), neoforge-1.21.1, forge-1.20.1, neoforge-1.20.1, fabric-1.20.1.
# The last four use the worktrees ../zoetrope-1.21.1 and ../zoetrope-1.20.1, like test_jars.py. To test another copy
# of the code, such as the last release, give its folder in SOURCE. To play with other mods, give a folder with their jars
# in MODS. That doesn't work on 1.20.1, where the game has other names inside while it is being developed.
#
# It doesn't need a screen, but it does need Xvfb, ffmpeg and xdotool. The screenshots go in build/client-test/<name>.
# Run one at a time: the clicks have to arrive in time.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(dirname "$(dirname "$here")")"
name="${1:?Give a name, like fabric-26.3}"
export CLIENT_TEST_MODE="${2:-all}"
gradle=()

case "$name" in
    *-26*)
        label="${name#fabric-}"
        file="$(grep -l "^minecraft_label=${label}$" "$root"/versions/*.properties)"
        source="$root" java=25 family=26 loader=fabric task=runClientTest
        gradle+=("-Pmc=$(basename "$file" .properties)") ;;
    neoforge-1.21.1) source="$root/../zoetrope-1.21.1" java=21 family=1.21.1 loader=neoforge task=runClientTest ;;
    fabric-1.20.1) source="$root/../zoetrope-1.20.1" java=21 family=1.20.1 loader=fabric task=:fabric:runClientTest ;;
    forge-1.20.1) source="$root/../zoetrope-1.20.1" java=21 family=1.20.1 loader=forge task=:forge:runClientTest ;;
    neoforge-1.20.1) source="$root/../zoetrope-1.20.1" java=21 family=1.20.1 loader=forge task=:forge:runClientTest
        gradle+=("-Pneoforge") ;;
    *) echo "Unknown name: $name" >&2; exit 2 ;;
esac

source="${SOURCE:-$source}"
if [ "$java" = 25 ]; then home="${JAVA25_HOME:-}"; else home="${JAVA21_HOME:-}"; fi
for dir in /usr/lib/jvm/*"$java"*; do
    if [ -z "$home" ] && [ -x "$dir/bin/javac" ]; then home="$dir"; fi
done
[ -n "$home" ] || { echo "Java $java is missing: install it, or set JAVA${java}_HOME" >&2; exit 2; }
export JAVA_HOME="$home"

export CLIENT_TEST_HERE="$here" CLIENT_TEST_FAMILY="$family" CLIENT_TEST_LOADER="$loader"
export CLIENT_TEST_OUT="$root/build/client-test/$name"
[ "$CLIENT_TEST_MODE" = all ] || CLIENT_TEST_OUT="$CLIENT_TEST_OUT-$CLIENT_TEST_MODE"
[ -z "${MODS:-}" ] || CLIENT_TEST_OUT="$CLIENT_TEST_OUT-with-$(basename "$MODS")"
mkdir -p "$root/build/client-test"
exec 9> "$root/build/client-test/lock"
flock -n 9 || { echo "Another client test is still running" >&2; exit 2; }
rm -rf "$CLIENT_TEST_OUT"
mkdir -p "$CLIENT_TEST_OUT/game/config"
if [ -n "${MODS:-}" ]; then
    mkdir "$CLIENT_TEST_OUT/game/mods"
    cp "$MODS"/*.jar "$CLIENT_TEST_OUT/game/mods"
fi

# No questions, sounds or tutorials, and the same size for the buttons everywhere
cat > "$CLIENT_TEST_OUT/game/options.txt" <<OPTIONS
guiScale:2
fullscreen:false
pauseOnLostFocus:false
onboardAccessibility:false
tutorialStep:none
skipMultiplayerWarning:true
joinedFirstServer:true
narrator:0
renderDistance:6
simulationDistance:5
enableVsync:false
maxFps:$([ "$CLIENT_TEST_MODE" = bench ] && echo 260 || echo 60)
soundCategory_master:0.0
OPTIONS
# Without a real graphics card, Create Fly for 26.1.2 loses its own shafts at some angles, with or without this mod
if [ "$name" = fabric-26.1.2 ]; then
    echo '{"backend": {"value": "OFF"}}' > "$CLIENT_TEST_OUT/game/config/flywheel-client.json"
fi

# Minecraft 26.3 opens its window with SDL, which only finds the software renderer this way
runtime="$(mktemp -d)"
chmod 700 "$runtime"
trap 'rm -rf "$runtime"' EXIT
export SDL_VIDEO_FORCE_EGL=1 XDG_RUNTIME_DIR="$runtime"

log="$CLIENT_TEST_OUT/log.txt"
status=0
(cd "$source" && xvfb-run -a -s "-screen 0 1280x720x24" timeout "${CLIENT_TEST_TIMEOUT:-1500}" \
    ./gradlew "$task" "${gradle[@]}" -I "$here/helper.gradle" --console=plain) > "$log" 2>&1 || status=$?

grep -ohE '\[client-test\] .*' "$log" | sed 's/^\[client-test\] //' || true
if ! grep -q '\[client-test\] finished' "$log"; then
    tail -40 "$log"
    echo "FAILED: $name did not get to the end (exit $status), see $log"
    exit 1
fi
if grep -q '\[client-test\] FAILED' "$log"; then
    echo "FAILED: $name, see $log and the pictures in $CLIENT_TEST_OUT"
    exit 1
fi
echo "All checks of $name passed. Now look at the pictures in $CLIENT_TEST_OUT"
