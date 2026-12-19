#!/usr/bin/env bash
# Builds the MIB2-Patcher core jar of every train, or of the trains given, and copies each to
# mib2-patcher/trains/<train>, where the SD card installer takes it from.
# Runs source/MHI2_ER_AU57x_K3663_1/MIB2PATCHER/core/build.sh <train>: the core is shared, and
# core/trains/<train>/src holds the firmware classes that differ between trains.
# Needs a JDK 8 (newer JDKs cannot target the old class format the MMI's J9 VM expects).
# Set JAVA_HOME to a JDK 8 if javac on PATH is newer. Put each train's lsd.jxe in
# build/fw/<train>/lsd.jxe to check its jar against the firmware.
#
# Usage: ./build.sh [train...], e.g. ./build.sh MHI2_US_AU57x_K3341_1
set -euo pipefail

cd "$(dirname "$0")"

CORE="source/MHI2_ER_AU57x_K3663_1/MIB2PATCHER/core"

if [ $# = 0 ]; then
    for d in "$CORE"/trains/*/; do
        d="${d%/}"
        set -- "$@" "${d##*/}"
    done
fi

for train in "$@"; do
    bash "$CORE/build.sh" "$train"
done
