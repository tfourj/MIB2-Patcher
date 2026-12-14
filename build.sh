#!/usr/bin/env bash
# Builds the MIB2-Patcher core jar of a train and copies it to mib2-patcher/trains/<train>,
# where the SD card installer takes it from. Runs source/<train>/MIB2PATCHER/core/build.sh.
# Needs a JDK 8 (newer JDKs cannot target the old class format the MMI's J9 VM expects).
# Set JAVA_HOME to a JDK 8 if javac on PATH is newer. Set JXE to check the jar against a
# different lsd.jxe than build/fw/lsd.jxe.
#
# Usage: ./build.sh [train], e.g. ./build.sh MHI2_ER_AU57x_K3663_1 (the default)
set -euo pipefail

cd "$(dirname "$0")"

TRAIN="${1:-MHI2_ER_AU57x_K3663_1}"
CORE="source/$TRAIN/MIB2PATCHER/core"

if [ ! -f "$CORE/build.sh" ]; then
    echo "error: $CORE/build.sh not found" >&2
    echo "available:" >&2
    for d in source/*/MIB2PATCHER/core/; do
        d="${d#source/}"
        echo "  ${d%%/*}" >&2
    done
    exit 1
fi

bash "$CORE/build.sh"
