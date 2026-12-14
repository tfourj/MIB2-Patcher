#!/bin/sh
# GEM entry: TOUCHCURSOR knob in CarPlay -> reverse
# Runs on the RCC like the M.I.B. scripts do

on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh TOUCHCURSOR knob reverse

# GEM closes the output when the script ends, so leave time to read it
sleep 5
