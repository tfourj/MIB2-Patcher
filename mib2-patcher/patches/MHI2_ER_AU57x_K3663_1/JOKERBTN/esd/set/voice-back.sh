#!/bin/sh
# GEM entry: JOKERBTN voice button -> BACK
# Runs on the RCC like the M.I.B. scripts do

on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh JOKERBTN set voice back

# GEM closes the output when the script ends, so leave time to read it
sleep 5
