#!/usr/bin/env bash
# Builds build/MIB2PATCHER.jar (the MIB2-Patcher v2 core and its modules) from src against the compile-only stubs.
# Then copies it to mib2-patcher/trains/<train>, where the SD card installer takes it from.
# Needs a JDK 8 (newer JDKs cannot target the old class format the MMI's J9 VM expects).
# Set JAVA_HOME to a JDK 8 if javac on PATH is newer. Set JXE to check the jar against the firmware
# (defaults to build/fw/lsd.jxe in the repo when it exists).
#
# Usage: ./build.sh
set -euo pipefail

cd "$(dirname "$0")"

BIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
JAVAC="${BIN}javac"
JAR="${BIN}jar"

if ! "$JAVAC" -version 2>&1 | grep -q '1\.8\.'; then
    echo "error: JDK 8 javac required, got: $("$JAVAC" -version 2>&1)" >&2
    echo "set JAVA_HOME to a JDK 8 install" >&2
    exit 1
fi

rm -rf build
mkdir -p build/stubs build/classes

# Stubs are only used to resolve firmware types and never go into the jar
"$JAVAC" -nowarn -source 1.3 -target 1.2 -d build/stubs $(find stubs -name '*.java')
"$JAVAC" -nowarn -source 1.3 -target 1.2 -cp build/stubs -d build/classes $(find src -name '*.java')

"$JAR" cf build/MIB2PATCHER.jar -C build/classes .

# The installer compares this against the jar it copies
sha1sum build/MIB2PATCHER.jar | cut -d ' ' -f 1 > build/MIB2PATCHER.jar.sha1
echo "built build/MIB2PATCHER.jar ($(cat build/MIB2PATCHER.jar.sha1))"

JXE="${JXE:-../../../../build/fw/lsd.jxe}"
if [ -f "$JXE" ]; then
    PYTHON="$(command -v python3 || command -v python)"
    "$PYTHON" ../../../../tools/jxe/checkrefs.py "$JXE" build/MIB2PATCHER.jar
fi

# The card folder the installer copies from: mib2-patcher/trains/<train>, the train being
# the folder above MIB2PATCHER. Only reached when the checks above passed
TRAIN="$(basename "$(cd ../.. && pwd)")"
CARD_TRAIN="../../../../mib2-patcher/trains/$TRAIN"
mkdir -p "$CARD_TRAIN"
cp build/MIB2PATCHER.jar build/MIB2PATCHER.jar.sha1 "$CARD_TRAIN/"
echo "copied to mib2-patcher/trains/$TRAIN"
