#!/bin/sh
# GEM entry: READYSOUND status
# Runs on the RCC like the M.I.B. scripts do

on -f rcc /net/mmx/mnt/app/eso/mib2-patcher/patcher.sh READYSOUND status

# GEM closes the output when the script ends, so leave time to read it
sleep 10
