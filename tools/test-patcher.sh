#!/usr/bin/env bash
# Tests mib2-patcher/patcher.sh against a fake unit: a v1 install with every patch,
# update from the card, the settings import, update again, a damaged jar, a different
# firmware, a card with two trains and uninstall. Needs sha1sum and dd on PATH.
#
# Usage: tools/test-patcher.sh [shell], e.g. tools/test-patcher.sh /bin/ksh
# The shell runs the card's patcher.sh; the script starts its other copies with /bin/sh.
set -uo pipefail

cd "$(dirname "$0")/.."
SH="${1:-/bin/sh}"
TRAIN="MHI2_ER_AU57x_K3663_1"
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
U="$T/unit"
APP="$U/net/mmx/mnt/app"
LSD="$APP/eso/hmi/lsd/lsd.sh"
JARS="$APP/eso/hmi/lsd/jars"
ENG="$APP/eso/hmi/engdefs"
P="$U/net/mmx/mnt/persist"
CARD="$U/net/mmx/fs/sda0/mib2-patcher"
failures=0

pass() { echo "  ok   $1"; }
fail() { echo "  FAIL $1"; failures=$((failures + 1)); }
check() { if eval "$2"; then pass "$1"; else fail "$1"; fi; }
setting() { grep -s "^$1=" "$P/mib2-patcher/settings.conf" | tail -n 1 | cut -d= -f2-; }
run() { MIB2PATCHER_TEST_UNIT="$U" "$SH" "$@" > "$T/out" 2>&1; }

# lsd.sh as the firmware has it, plus a v1 block per patch (every line carries its marker)
stock_lsd() {
    echo '#!/bin/sh'
    echo 'BOOTCLASSPATH=/ifs/lsd.jxe'
    echo 'BOOTCLASSPATH="$BOOTCLASSPATH:/eso/hmi/lsd/jars/diag.jar"'
    echo 'on -p 12 /ifs/jre/bin/j9 $VMOPTIONS -Xbootclasspath:$BOOTCLASSPATH -jxe:/ifs/lsd.jxe'
}

make_unit() {
    rm -rf "$U"
    mkdir -p "$JARS" "$ENG" "$P" "$U/net/mmx/ifs" "$U/net/rcc/dev/shmem" "$CARD"
    head -c 200 /dev/urandom > "$U/net/mmx/ifs/lsd.jxe"
    stock_lsd > "$T/stock.sh"
    {
        sed -n '1,3p' "$T/stock.sh"
        for name in JOKERBTN TEL2ACP TOUCHCURSOR NAVIGNORE MENUSCREEN; do
            echo "${name}_JAR=/eso/hmi/lsd/jars/$name.jar #$name"
            echo "[ -f \$${name}_JAR ] && BOOTCLASSPATH=\"\$BOOTCLASSPATH -Xbootclasspath/p:\$${name}_JAR\" #$name"
            echo "touch /mnt/persist/$(echo $name | tr A-Z a-z)_pending #$name"
            echo "$name.jar" > "$JARS/$name.jar"
            ln -s /nowhere "$ENG/z_0mib2patcher_$name.esd"
            touch "$P/$(echo $name | tr A-Z a-z)_pending"
            echo backup > "$LSD.$(echo $name | tr A-Z a-z).bak"
            mkdir -p "$P/mib2-patcher/$name/backup"
            echo backup > "$P/mib2-patcher/$name/backup/lsd.sh"
        done
        sed -n '4p' "$T/stock.sh"
    } > "$LSD"
    ln -s /nowhere "$ENG/z_0mib2patcher.esd"
    ln -s /nowhere "$ENG/z_0mib2patcher_JOKERBTN_INFO.esd"
    printf 'joker=next\ninfo=navinfo\nvoice=mute\n' > "$P/jokerbtn.conf"
    echo custom > "$P/tel2acp_mode"
    echo nowplaying > "$P/tel2acp_custom"
    echo on > "$P/tel2acp_key_nav"
    echo on > "$P/tel2acp_key_media"
    touch "$P/touchcursor_knob_reverse"
    echo log > "$P/readysound.log"
    echo log > "$P/menuscreen.log.old"
    # The v1 copy on the unit
    mkdir -p "$APP/eso/mib2-patcher/patches/$TRAIN/JOKERBTN"
    echo 'VERSION="1.4.0"' > "$APP/eso/mib2-patcher/patcher.sh"
    echo "$TRAIN" > "$APP/eso/mib2-patcher/train"

    # The card
    cp mib2-patcher/patcher.sh "$CARD/patcher.sh"
    mkdir -p "$CARD/trains/$TRAIN"
    head -c 64 "$U/net/mmx/ifs/lsd.jxe" > "$T/head"
    sha1sum "$T/head" | cut -d ' ' -f 1 > "$CARD/trains/$TRAIN/lsd.jxe.id"
    head -c 5000 /dev/urandom > "$CARD/trains/$TRAIN/MIB2PATCHER.jar"
    sha1sum "$CARD/trains/$TRAIN/MIB2PATCHER.jar" | cut -d ' ' -f 1 > "$CARD/trains/$TRAIN/MIB2PATCHER.jar.sha1"
}

echo "== version compare ($SH)"
sed -n '/^pre_rank()/,/^}/p; /^version_gt()/,/^}/p' mib2-patcher/patcher.sh > "$T/version.sh"
gt() {
    if "$SH" -c ". '$T/version.sh'; version_gt '$1' '$2'"; then got=newer; else got=not; fi
    check "$1 vs $2: $3" "[ $got = $3 ]"
}
gt 2.0.0 2.0.0-beta1 newer
gt 2.0.0-beta1 2.0.0 not
gt 2.0.0-beta2 2.0.0-beta1 newer
gt 2.0.0-beta10 2.0.0-beta9 newer
gt 2.0.0-rc1 2.0.0-beta3 newer
gt 2.0.0-beta1 2.0.0-alpha5 newer
gt 2.0.0-beta1 1.4.0 newer
gt 1.4.0 2.0.0-beta1 not
gt 2.0.0-beta1 2.0.0-beta1 not
gt 2.0.1-beta1 2.0.0 newer
gt 1.10.0 1.9.2 newer
gt 2.0.0 2.0.0 not

echo "== update a v1 unit from the card ($SH)"
make_unit
run "$CARD/patcher.sh" update
check "update finishes" "grep -q 'done, reboot the MMI' '$T/out'"
check "one MIB2PATCHER block before the J9 line" \
    "[ \"\$(grep -n '#MIB2PATCHER' '$LSD' | tail -n 1 | cut -d: -f1)\" -lt \"\$(grep -n '/j9 ' '$LSD' | cut -d: -f1)\" ]"
check "no v1 lines left" "! grep -q '#JOKERBTN\|#TEL2ACP\|#TOUCHCURSOR\|#NAVIGNORE\|#MENUSCREEN' '$LSD'"
check "stock lines kept" "[ \"\$(grep -v '#MIB2PATCHER' '$LSD')\" = \"\$(cat '$T/stock.sh')\" ]"
check "lsd.sh parses" "sh -n '$LSD'"
check "jar installed" "cmp -s '$JARS/MIB2PATCHER.jar' '$CARD/trains/$TRAIN/MIB2PATCHER.jar'"
check "no staged jar left" "[ ! -e '$JARS/MIB2PATCHER.jar.new' ]"
check "v1 jars removed" "! ls '$JARS' | grep -q -v MIB2PATCHER"
check "v1 GEM screens removed" "[ -z \"\$(ls '$ENG')\" ]"
check "v1 flags and settings removed" "! ls '$P' | grep -q 'pending\|jokerbtn\|tel2acp\|touchcursor'"
check "v1 lsd.sh backups removed" "! ls '$APP/eso/hmi/lsd' | grep -q '\\.bak$' && ! ls '$P/mib2-patcher' | grep -q '[A-Z]'"
check "v1 runtime logs removed" "[ ! -f '$P/readysound.log' ] && [ ! -f '$P/menuscreen.log.old' ]"
check "lsd.sh backed up with v1" "grep -q '#JOKERBTN' '$P/mib2-patcher/backup/lsd.sh'"
check "v2 copy on the unit" "grep -q 'VERSION=\"2' '$APP/eso/mib2-patcher/patcher.sh' && [ -f '$APP/eso/mib2-patcher/trains/$TRAIN/MIB2PATCHER.jar' ]"
check "train file" "[ \"\$(cat '$APP/eso/mib2-patcher/train')\" = '$TRAIN' ]"
check "imported joker=next" "[ \"\$(setting buttons.joker)\" = next ]"
check "imported info navinfo as stock" "[ \"\$(setting buttons.info)\" = stock ]"
check "imported voice=mute" "[ \"\$(setting buttons.voice)\" = mute ]"
check "imported tel=carplay" "[ \"\$(setting buttons.tel)\" = carplay ]"
check "imported custom tel_carplay" "[ \"\$(setting buttons.tel_carplay)\" = carplay_nowplaying ]"
check "imported nav and media keys" \
    "[ \"\$(setting buttons.nav_carplay)\" = carplay_maps ] && [ \"\$(setting buttons.media_carplay)\" = carplay_nowplaying ]"
check "radio key left as is" "[ -z \"\$(setting buttons.radio_carplay)\" ]"
check "imported knob" "[ \"\$(setting buttons.knob)\" = reversed_carplay ]"
check "modules on" "[ \"\$(setting touchcursor.enabled)\" = on ] && [ \"\$(setting navignore.enabled)\" = on ]"
check "readysound not imported" "[ -z \"\$(setting readysound.enabled)\" ]"
check "log on the card" "grep -q 'imported:' '$CARD/logs/patcher.log'"

echo "== update again"
cp "$P/mib2-patcher/settings.conf" "$T/settings.before"
run "$CARD/patcher.sh" update
check "same version is no update" "grep -q 'the card has the same version' '$T/out'"
jar_inode=$(ls -i "$JARS/MIB2PATCHER.jar" | awk '{print $1}')
run "$CARD/patcher.sh" update-force
check "update-force finishes" "grep -q 'done, reboot the MMI' '$T/out'"
check "jar renamed into place, not rewritten" "[ \"\$(ls -i '$JARS/MIB2PATCHER.jar' | awk '{print \$1}')\" != '$jar_inode' ]"
check "still one block" "[ \"\$(grep -c 'MIB2PATCHER_JAR=' '$LSD')\" = 1 ]"
check "settings unchanged" "cmp -s '$T/settings.before' '$P/mib2-patcher/settings.conf'"

echo "== same version, another build"
echo abc1234 > "$CARD/trains/$TRAIN/MIB2PATCHER.jar.commit"
run "$CARD/patcher.sh" update
check "another build updates" "grep -q 'another build (unknown -> abc1234)' '$T/out' && grep -q 'done, reboot the MMI' '$T/out'"
check "build on the unit" "[ \"\$(cat '$APP/eso/mib2-patcher/trains/$TRAIN/MIB2PATCHER.jar.commit')\" = abc1234 ]"
run "$CARD/patcher.sh" update
check "same build is no update" "grep -q 'the card has the same version' '$T/out' && grep -q 'on the unit: .* (abc1234)' '$T/out'"
echo def5678 > "$CARD/trains/$TRAIN/MIB2PATCHER.jar.commit"
run "$CARD/patcher.sh" update
check "newer build updates" "grep -q 'another build (abc1234 -> def5678)' '$T/out'"

echo "== install options"
printf '# comment\nmodules=touchcursor, navignore\r\nmenu=off\n' > "$CARD/install.conf"
run "$CARD/patcher.sh" update-force
check "options update finishes" "grep -q 'done, reboot the MMI' '$T/out'"
check "named modules on" "[ \"\$(setting touchcursor.enabled)\" = on ] && [ \"\$(setting navignore.enabled)\" = on ]"
check "other modules off" "[ \"\$(setting buttons.enabled)\" = off ] && [ \"\$(setting clustermedia.enabled)\" = off ]"
check "menu hidden" "[ \"\$(setting core.menu)\" = off ]"
check "one line per setting" "[ \"\$(grep -c '^buttons.enabled=' '$P/mib2-patcher/settings.conf')\" = 1 ]"
check "other settings kept" "[ \"\$(setting buttons.knob)\" = reversed_carplay ]"
check "options not copied to the unit" "[ ! -f '$APP/eso/mib2-patcher/install.conf' ]"
printf 'modules=none\nmenu=on\n' > "$CARD/install.conf"
run "$CARD/patcher.sh" update-force
check "no module on" "[ \"\$(setting touchcursor.enabled)\" = off ] && [ \"\$(setting navignore.enabled)\" = off ]"
check "menu shown again" "[ \"\$(setting core.menu)\" = on ]"
cp "$P/mib2-patcher/settings.conf" "$T/settings.before"
cp "$APP/eso/mib2-patcher/patcher.sh" "$T/unit.before"
echo 'modules=touchcursor radio' > "$CARD/install.conf"
run "$CARD/patcher.sh" update-force
check "unknown module refused" "grep -q 'unknown module radio' '$T/out' && cmp -s '$T/settings.before' '$P/mib2-patcher/settings.conf'"
echo 'menu=maybe' > "$CARD/install.conf"
run "$CARD/patcher.sh" update-force
check "unknown line refused" "grep -q \"can't read\" '$T/out' && cmp -s '$T/unit.before' '$APP/eso/mib2-patcher/patcher.sh'"
cp mib2-patcher/install.conf "$CARD/install.conf"
run "$CARD/patcher.sh" update-force
check "commented options change nothing" "grep -q 'done, reboot the MMI' '$T/out' && cmp -s '$T/settings.before' '$P/mib2-patcher/settings.conf'"
rm -f "$CARD/install.conf"

echo "== cancel"
touch "$P/mib2-patcher/cancel"
cp "$APP/eso/mib2-patcher/patcher.sh" "$T/unit-patcher.before"
run "$CARD/patcher.sh" update-force
code=$?
check "cancelled update exits 130" "[ $code = 130 ]"
check "cancelled update says so" "grep -q 'cancelled, nothing changed' '$T/out'"
check "cancel leaves the unit copy" "cmp -s '$T/unit-patcher.before' '$APP/eso/mib2-patcher/patcher.sh'"
check "cancel leaves no staged copy" "[ ! -e '$APP/eso/mib2-patcher.new' ]"
check "cancel file removed" "[ ! -e '$P/mib2-patcher/cancel' ]"
run "$CARD/patcher.sh" update-force
check "update works after a cancel" "grep -q 'done, reboot the MMI' '$T/out'"

echo "== status from the card"
run "$CARD/patcher.sh" status
check "status says patched and installed" "grep -q 'lsd.sh:     patched' '$T/out' && grep -q 'jar:        installed$' '$T/out'"
check "status knows the firmware" "grep -q 'firmware:   $TRAIN' '$T/out'"

echo "== menu choices win over v1 settings"
make_unit
mkdir -p "$P/mib2-patcher"
printf '# settings\nbuttons.tel=phone\nnavignore.enabled=off\n' > "$P/mib2-patcher/settings.conf"
run "$CARD/patcher.sh" update
check "tel kept" "[ \"\$(setting buttons.tel)\" = phone ] && [ \"\$(grep -c '^buttons.tel=' '$P/mib2-patcher/settings.conf')\" = 1 ]"
check "navignore kept off" "[ \"\$(setting navignore.enabled)\" = off ]"
check "others imported" "[ \"\$(setting buttons.joker)\" = next ]"

echo "== damaged jar on the card"
make_unit
echo x >> "$CARD/trains/$TRAIN/MIB2PATCHER.jar"
cp "$LSD" "$T/lsd.before"
run "$CARD/patcher.sh" update
check "refused" "grep -q 'damaged' '$T/out'"
check "lsd.sh unchanged" "cmp -s '$T/lsd.before' '$LSD'"
check "v1 copy kept" "grep -q 'VERSION=\"1.4.0\"' '$APP/eso/mib2-patcher/patcher.sh'"

echo "== other firmware"
make_unit
echo 0000 > "$CARD/trains/$TRAIN/lsd.jxe.id"
cp "$LSD" "$T/lsd.before"
run "$CARD/patcher.sh" update
check "refused" "grep -q 'no build for this firmware' '$T/out'"
check "lsd.sh unchanged" "cmp -s '$T/lsd.before' '$LSD'"

echo "== two trains on the card"
make_unit
OTHER="$CARD/trains/MHI2_AA_AU57x_K0000_1"
mkdir -p "$OTHER"
echo 0000 > "$OTHER/lsd.jxe.id"
head -c 5000 /dev/urandom > "$OTHER/MIB2PATCHER.jar"
sha1sum "$OTHER/MIB2PATCHER.jar" | cut -d ' ' -f 1 > "$OTHER/MIB2PATCHER.jar.sha1"
run "$CARD/patcher.sh" update
check "update finishes" "grep -q 'done, reboot the MMI' '$T/out'"
check "train of the firmware picked" "[ \"\$(cat '$APP/eso/mib2-patcher/train')\" = '$TRAIN' ]"
check "its jar installed" "cmp -s '$JARS/MIB2PATCHER.jar' '$CARD/trains/$TRAIN/MIB2PATCHER.jar'"

echo "== M.I.B. busy"
make_unit
touch "$U/net/rcc/dev/shmem/flash.mib"
run "$CARD/patcher.sh" update
check "refused" "grep -q 'M.I.B. flash is running' '$T/out'"

echo "== uninstall"
make_unit
run "$CARD/patcher.sh" update
run "$APP/eso/mib2-patcher/patcher.sh" uninstall
check "uninstall finishes" "grep -q 'removed from the unit' '$T/out'"
check "lsd.sh back to stock" "cmp -s '$T/stock.sh' '$LSD'"
check "jar removed" "[ ! -f '$JARS/MIB2PATCHER.jar' ]"
check "settings removed" "[ ! -f '$P/mib2-patcher/settings.conf' ]"
check "copy on the unit removed" "[ ! -d '$APP/eso/mib2-patcher' ]"
run "$CARD/patcher.sh" status
check "card needs update first" "grep -q 'not on the unit yet' '$T/out'"

echo
if [ $failures = 0 ]; then echo "all passed"; else echo "$failures failed"; exit 1; fi
