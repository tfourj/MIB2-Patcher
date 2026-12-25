#!/usr/bin/env bash
# Builds build/<train>/MIB2PATCHER.jar (the MIB2-Patcher v2 core and its modules) for one firmware train from src,
# plus trains/<train>/src for the firmware classes that differ between trains, against the compile-only stubs.
# The version comes from the VERSION="..." line of mib2-patcher/patcher.sh and the commit from git; both go into a
# generated BuildInfo class. The commit ends in -dirty when tracked files differ from it, apart from the jars in
# mib2-patcher/trains that this script writes.
# Then checks the jar against the train's lsd.jxe if there is one, and copies it to mib2-patcher/trains/<train>,
# where the SD card installer takes it from.
# Needs a JDK 8 (newer JDKs cannot target the old class format the MMI's J9 VM expects).
# Set JAVA_HOME to a JDK 8 if javac on PATH is newer.
# The lsd.jxe is JXE if set, else build/fw/<train>/lsd.jxe or build/fw/lsd.jxe in the repo, whichever has the firmware
# id in mib2-patcher/trains/<train>/lsd.jxe.id. Without one the check is skipped, or the build fails if REQUIRE_JXE=1.
#
# Usage: ./build.sh <train>, e.g. ./build.sh MHI2_ER_AU57x_K3663_1
set -euo pipefail

cd "$(dirname "$0")"

TRAIN="${1:-}"
if [ -z "$TRAIN" ] || [ ! -d "trains/$TRAIN/src" ]; then
    echo "error: unknown train '$TRAIN', available:" >&2
    for d in trains/*/; do
        d="${d%/}"
        echo "  ${d#trains/}" >&2
    done
    exit 1
fi

BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
JAVAC="${BIN}javac"
JAR="${BIN}jar"

if ! "$JAVAC" -version 2>&1 | grep -q '1\.8\.'; then
    echo "error: JDK 8 javac required, got: $("$JAVAC" -version 2>&1)" >&2
    echo "set JAVA_HOME to a JDK 8 install" >&2
    exit 1
fi

REPO="$(cd ../../.. && pwd)"
PYTHON="$(command -v python3 || command -v python)"
VERSION="$(sed -n 's/^VERSION="\(.*\)"$/\1/p' "$REPO/mib2-patcher/patcher.sh" | head -n 1)"
[ -n "$VERSION" ] || { echo "error: no VERSION in mib2-patcher/patcher.sh" >&2; exit 1; }
COMMIT="$(git -C "$REPO" rev-parse --short=7 HEAD 2>/dev/null || echo unknown)"
if [ "$COMMIT" != unknown ] \
        && [ -n "$(git -C "$REPO" status --porcelain --untracked-files=no -- . ':(exclude)mib2-patcher/trains')" ]; then
    COMMIT="$COMMIT-dirty"
fi

# The card folder the installer copies from, with the firmware id the installer matches the unit against
CARD_TRAIN="$REPO/mib2-patcher/trains/$TRAIN"
ID_FILE="$CARD_TRAIN/lsd.jxe.id"
[ -f "$ID_FILE" ] || { echo "error: mib2-patcher/trains/$TRAIN/lsd.jxe.id is missing" >&2; exit 1; }
ID="$(cat "$ID_FILE")"

# The firmware id of an lsd.jxe: the sha1 of its first 64 bytes, as patcher.sh computes it
jxe_id() {
    head -c 64 "$1" | sha1sum | cut -d ' ' -f 1
}

if [ -n "${JXE:-}" ]; then
    [ "$(jxe_id "$JXE")" = "$ID" ] || { echo "error: $JXE is not the $TRAIN firmware" >&2; exit 1; }
else
    for f in "$REPO/build/fw/$TRAIN/lsd.jxe" "$REPO/build/fw/lsd.jxe"; do
        if [ -f "$f" ] && [ "$(jxe_id "$f")" = "$ID" ]; then
            JXE="$f"
            break
        fi
    done
fi

if [ -z "${JXE:-}" ] && [ "${REQUIRE_JXE:-0}" = 1 ]; then
    echo "error: no $TRAIN lsd.jxe in build/fw/$TRAIN to check the jar against" >&2
    exit 1
fi

OUT="build/$TRAIN"
rm -rf "$OUT"
mkdir -p "$OUT/stubs" "$OUT/classes" "$OUT/gen/mib2patcher"

cat > "$OUT/gen/mib2patcher/BuildInfo.java" <<JAVA
package mib2patcher;

/** Written by build.sh, not checked in. */
final class BuildInfo {

    static final String VERSION = "$VERSION";

    static final String COMMIT = "$COMMIT";

    private BuildInfo() {
    }
}
JAVA

# Stubs are only used to resolve firmware types and never go into the jar
"$JAVAC" -nowarn -source 1.3 -target 1.2 -d "$OUT/stubs" $(find stubs -name '*.java')
"$JAVAC" -nowarn -source 1.3 -target 1.2 -cp "$OUT/stubs" -d "$OUT/classes" \
    $(find src "trains/$TRAIN/src" "$OUT/gen" -name '*.java')

"$JAR" cf "$OUT/MIB2PATCHER.jar" -C "$OUT/classes" .

# The installer compares this against the jar it copies
sha1sum "$OUT/MIB2PATCHER.jar" | cut -d ' ' -f 1 > "$OUT/MIB2PATCHER.jar.sha1"
# Update compares this when the versions match, so a new build of the same version still updates
echo "$COMMIT" > "$OUT/MIB2PATCHER.jar.commit"
echo "built $OUT/MIB2PATCHER.jar $VERSION ($COMMIT), sha1 $(cat "$OUT/MIB2PATCHER.jar.sha1")"

if [ -n "${JXE:-}" ]; then
    "$PYTHON" "$REPO/tools/jxe/checkrefs.py" "$JXE" "$OUT/MIB2PATCHER.jar"
else
    echo "no $TRAIN lsd.jxe in build/fw, the jar was not checked against the firmware"
fi

# Only reached when the checks above passed
cp "$OUT/MIB2PATCHER.jar" "$OUT/MIB2PATCHER.jar.sha1" "$OUT/MIB2PATCHER.jar.commit" "$CARD_TRAIN/"
echo "copied to mib2-patcher/trains/$TRAIN"
