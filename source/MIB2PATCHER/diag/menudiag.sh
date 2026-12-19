#!/bin/sh
#
# MENUDIAG v0.1.0 - MIB2-Patcher v2 menu diagnostic: a MIB2-Patcher row in SETUP MMI,
# a MIB2-Patcher soft key on MENU and a test screen
# Audi MHI2, firmware MHI2_ER_AU57x_K3663_1 (MU1425), e.g. A6/A7 C7
# Experimental, not one of the MIB2-Patcher patches. See docs/V2/FINDINGS.md.
#
# Usage: menudiag.sh <command> [-force]
#   install     copy MENUDIAG.jar to the unit and add the boot guard block to lsd.sh
#               (also re-arms the diagnostic after the boot guard disabled it)
#   uninstall   remove the lsd.sh block, the jar and the flags
#   restore     put back the lsd.sh backup made on first install
#   status      show what is installed
#   -force      install even if the firmware fingerprint does not match
#
# Runs on the MMX over SSH from a folder with MENUDIAG.jar and MENUDIAG.jar.sha1
# next to it, e.g. /mnt/persist/menudiag (it must still be there for uninstall after
# a reboot, which clears /ramdisk). Reboot the MMI after install, uninstall and restore.
#
# While installed, the HMI logs to /mnt/persist/menudiag.log, and lsd.sh writes the SD and
# USB mount points it sees at boot to /mnt/persist/menudiag_boot.txt. A file
# mib2-patcher.disable on an SD card or USB stick keeps lsd.sh from loading the jar
# (test of the v2 kill switch).

VERSION="0.1.0"

export PATH=:/proc/boot:/sbin:/bin:/usr/bin:/usr/sbin:/net/mmx/bin:/net/mmx/usr/bin:/net/mmx/usr/sbin:/net/mmx/sbin:/net/mmx/mnt/app/armle/bin:/net/mmx/mnt/app/armle/sbin:/net/mmx/mnt/app/armle/usr/bin:/net/mmx/mnt/app/armle/usr/sbin
export LD_LIBRARY_PATH=/net/mmx/mnt/app/root/lib-target:/net/mmx/mnt/eso/lib:/net/mmx/eso/lib:/net/mmx/mnt/app/usr/lib:/net/mmx/mnt/app/armle/lib:/net/mmx/mnt/app/armle/lib/dll:/net/mmx/mnt/app/armle/usr/lib

# Folder this script and the jar are in
PKG=$(dirname "$0")
case "$PKG" in
	/*) ;;
	*) PKG="$(pwd)/$PKG" ;;
esac
DATA="$PKG"
LOG="$PKG/menudiag.log"

APP_MOUNT="/net/mmx/mnt/app"
HMI="$APP_MOUNT/eso/hmi"
LSD_SH="$HMI/lsd/lsd.sh"
# The HMI runs with -jxe:/ifs/lsd.jxe (the jxe is inside the MMX boot image)
LSD_JXE="/net/mmx/ifs/lsd.jxe"
LSD_BAK="$LSD_SH.menudiag.bak"
JARS="$HMI/lsd/jars"
JAR_NAME="MENUDIAG.jar"
MARKER="#MENUDIAG"

# Boot guard flags, seen by lsd.sh as /mnt/persist on the MMX
PERSIST="/net/mmx/mnt/persist"
FLAG_PENDING="$PERSIST/menudiag_pending"
FLAG_DISABLED="$PERSIST/menudiag_disabled"

# Firmware id (see jxe_id) of MHI2_ER_AU57x_K3663_1 (MU1425), the firmware the diagnostic was built from
SUPPORTED_JXE_ID="0b0340deda476160cd63d54ca2e36f316d08c068"

# M.I.B. lock files: do not run while M.I.B. is flashing, backing up or rebooting
SHMEM="/net/rcc/dev/shmem"

FORCE=0

if (print -r -- x) > /dev/null 2>&1; then
	out() { print -r -- "$1"; }
else
	out() { printf '%s\n' "$1"; }
fi

log() {
	echo "$*"
	{ echo "$*" >> "$LOG"; } 2> /dev/null
}

die() {
	log "ERROR: $*"
	exit 1
}

mount_rw() {
	mount -uw "$APP_MOUNT" 2> /dev/null || log "WARNING: could not remount $APP_MOUNT read-write"
}

mount_ro() {
	mount -ur "$APP_MOUNT" 2> /dev/null
}

sha1_of() {
	for tool in sha1sum /net/rcc/usr/bin/sha1sum /usr/bin/sha1sum; do
		sum=$("$tool" "$1" 2> /dev/null) || continue
		set -- $sum
		echo "$1"
		return 0
	done
	return 1
}

# Firmware id: the sha1 of the first 64 bytes of lsd.jxe, as in the patch installers
jxe_id() {
	for tmp in "/tmp/jxe_id.$$" "$DATA/jxe_id.$$"; do
		dd if="$1" of="$tmp" bs=64 count=1 2> /dev/null || continue
		id=$(sha1_of "$tmp")
		rm -f "$tmp"
		[ -n "$id" ] || continue
		echo "$id"
		return 0
	done
	return 1
}

# The lsd.sh line that starts the J9 VM. Other trains use $J9, MU1425 runs
# "on -p 12 /ifs/jre/bin/j9 $VMOPTIONS -Xbootclasspath:$BOOTCLASSPATH ..."
is_j9_line() {
	case "$1" in
		'#'*) return 1 ;;
		'$J9'*|*'/j9 '*'$BOOTCLASSPATH'*) return 0 ;;
	esac
	return 1
}

has_j9_line() {
	while IFS= read -r l || [ -n "$l" ]; do
		is_j9_line "$l" && return 0
	done < "$1"
	return 1
}

is_patched() {
	grep -q "$MARKER" "$LSD_SH" 2> /dev/null
}

check_not_busy() {
	for lock in backup reboot flash; do
		if [ -f "$SHMEM/$lock.mib" ]; then
			die "M.I.B. $lock is running, try again when it has finished"
		fi
	done
}

check_firmware() {
	[ -f "$LSD_JXE" ] || die "$LSD_JXE not found"
	sum=$(jxe_id "$LSD_JXE")
	if [ -z "$sum" ]; then
		[ $FORCE = 1 ] || die "no dd or sha1sum tool found to check the firmware (use -force to skip)"
		log "WARNING: firmware check skipped"
		return
	fi
	log "firmware id: $sum"
	if [ "$sum" != "$SUPPORTED_JXE_ID" ]; then
		[ $FORCE = 1 ] || die "unsupported firmware, MENUDIAG was built for MHI2_ER_AU57x_K3663_1 only"
		log "WARNING: unsupported firmware, continuing because of -force"
	fi
}

check_lsd_sh() {
	[ -f "$LSD_SH" ] || die "$LSD_SH not found"
	has_j9_line "$LSD_SH" || die "lsd.sh has no J9 start line, unknown layout"
	grep -q 'BOOTCLASSPATH' "$LSD_SH" || die "lsd.sh does not use BOOTCLASSPATH, unknown layout"
	if grep -v "$MARKER" "$LSD_SH" | grep -q 'Xbootclasspath/p:'; then
		log "lsd.sh already has another -Xbootclasspath/p: mod, MENUDIAG will add its jar to the same list"
	fi
}

check_jar() {
	expected=$(cat "$PKG/$JAR_NAME.sha1" 2> /dev/null)
	[ -n "$expected" ] || die "$PKG/$JAR_NAME.sha1 is missing next to menudiag.sh"
	sum=$(sha1_of "$1")
	if [ -z "$sum" ]; then
		[ $FORCE = 1 ] || die "no sha1sum tool found to check $1 (use -force to skip)"
		log "WARNING: jar check skipped"
		return 0
	fi
	[ "$sum" = "$expected" ]
}

check_persist() {
	[ -d "$PERSIST" ] || die "$PERSIST not found, the boot guard needs it"
	( : > "$PERSIST/menudiag_test" ) 2> /dev/null || die "$PERSIST is not writable, the boot guard needs it"
	rm -f "$PERSIST/menudiag_test"
}

clear_flags() {
	rm -f "$FLAG_PENDING" "$FLAG_DISABLED" 2> /dev/null
}

# The block added in front of the J9 start line in lsd.sh. It runs on the MMX
# at every HMI start. It logs the SD and USB mount points over the first minute,
# and skips the jar when an SD card or USB stick has mib2-patcher.disable. Like NAVIGNORE, the block leaves a pending flag and
# removes it after a minute in the background. A flag still there on the next
# start means the HMI or the unit restarted within that minute, so the
# diagnostic is disabled.
# If another mod already set -Xbootclasspath/p:, the jar joins that list so
# J9 only ever gets one /p: option.
patch_block() {
	m="$MARKER"
	out "# MENUDIAG boot guard, managed by menudiag.sh $m"
	out "MENUDIAG_JAR=/eso/hmi/lsd/jars/$JAR_NAME $m"
	out "MENUDIAG_FLAG=/mnt/persist/menudiag $m"
	out '( for t in 0 5 10 15 30; do sleep $t; echo "after $t s more"; ls -d /fs/sd* /fs/usb* 2>&1; done ) > ${MENUDIAG_FLAG}_boot.txt 2>&1 & '"$m"
	out 'MENUDIAG_OFF= '"$m"
	out 'for d in /fs/sda0 /fs/sdb0 /fs/usb0; do [ -f $d/mib2-patcher.disable ] && MENUDIAG_OFF=$d; done '"$m"
	out '[ -n "$MENUDIAG_OFF" ] && echo "kill switch on $MENUDIAG_OFF, jar not loaded" > ${MENUDIAG_FLAG}_killswitch.txt '"$m"
	out 'if [ -z "$MENUDIAG_OFF" ] && [ -f $MENUDIAG_JAR ] && [ ! -f ${MENUDIAG_FLAG}_disabled ]; then '"$m"
	out '	if [ -f ${MENUDIAG_FLAG}_pending ]; then '"$m"
	out '		( : > ${MENUDIAG_FLAG}_disabled ) 2> /dev/null '"$m"
	out '		rm -f ${MENUDIAG_FLAG}_pending '"$m"
	out '	elif ( : > ${MENUDIAG_FLAG}_pending ) 2> /dev/null; then '"$m"
	out '		( sleep 60; rm -f ${MENUDIAG_FLAG}_pending ) > /dev/null 2>&1 & '"$m"
	out '		case "$BOOTCLASSPATH" in '"$m"
	out '			*-Xbootclasspath/p:*) BOOTCLASSPATH="${BOOTCLASSPATH%%-Xbootclasspath/p:*}-Xbootclasspath/p:$MENUDIAG_JAR:${BOOTCLASSPATH#*-Xbootclasspath/p:}" ;; '"$m"
	out '			*) BOOTCLASSPATH="$BOOTCLASSPATH -Xbootclasspath/p:$MENUDIAG_JAR" ;; '"$m"
	out '		esac '"$m"
	out '	fi '"$m"
	out 'fi '"$m"
}

insert_patch_block() {
	tmp="$LSD_SH.menudiag.tmp"
	block=$(patch_block)
	inserted=0
	while IFS= read -r l || [ -n "$l" ]; do
		if [ $inserted = 0 ] && is_j9_line "$l"; then
			out "$block"
			inserted=1
		fi
		out "$l"
	done < "$LSD_SH" > "$tmp"
	if ! grep -q "$MARKER" "$tmp" || ! has_j9_line "$tmp"; then
		rm -f "$tmp"
		return 1
	fi
	cp "$tmp" "$LSD_SH" && rm -f "$tmp"
}

remove_patch_lines() {
	tmp="$LSD_SH.menudiag.tmp"
	while IFS= read -r l || [ -n "$l" ]; do
		case "$l" in
			*"$MARKER"*) ;;
			*) out "$l" ;;
		esac
	done < "$LSD_SH" > "$tmp"
	if grep -q "$MARKER" "$tmp" || ! has_j9_line "$tmp"; then
		rm -f "$tmp"
		return 1
	fi
	cp "$tmp" "$LSD_SH" && rm -f "$tmp"
}

do_install() {
	log "== install (MENUDIAG $VERSION)"
	check_not_busy
	[ -f "$PKG/$JAR_NAME" ] || die "$PKG/$JAR_NAME is missing next to menudiag.sh"
	check_jar "$PKG/$JAR_NAME" || die "$PKG/$JAR_NAME is damaged (checksum mismatch), copy it again"
	check_firmware
	check_lsd_sh
	check_persist

	mount_rw
	mkdir -p "$JARS" 2> /dev/null
	cp "$PKG/$JAR_NAME" "$JARS/$JAR_NAME" || die "could not copy $JAR_NAME to $JARS"
	if ! check_jar "$JARS/$JAR_NAME"; then
		rm -f "$JARS/$JAR_NAME"
		die "copied $JAR_NAME does not match the checksum, removed it again"
	fi
	log "copied $JAR_NAME to $JARS"

	if is_patched; then
		# Replace an older MENUDIAG block with the current one
		remove_patch_lines || die "could not update the lsd.sh block, use 'restore'"
	else
		if [ ! -f "$LSD_BAK" ]; then
			cp "$LSD_SH" "$LSD_BAK" || die "could not back up lsd.sh, nothing changed"
			log "lsd.sh backed up to $LSD_BAK"
		fi
		mkdir -p "$DATA/backup" 2> /dev/null
		[ -f "$DATA/backup/lsd.sh" ] || cp "$LSD_SH" "$DATA/backup/lsd.sh" 2> /dev/null
	fi
	insert_patch_block || die "could not patch lsd.sh, it was left unchanged"
	log "lsd.sh patched with boot guard"

	clear_flags
	mount_ro
	log "done, reboot the MMI to activate"
}

do_uninstall() {
	log "== uninstall"
	check_not_busy
	[ -f "$LSD_SH" ] || die "$LSD_SH not found"

	mount_rw
	if is_patched; then
		remove_patch_lines || die "could not clean lsd.sh, use 'restore' instead"
		log "lsd.sh block removed"
	else
		log "lsd.sh is not patched"
	fi
	if [ -f "$JARS/$JAR_NAME" ]; then
		rm -f "$JARS/$JAR_NAME" && log "$JAR_NAME removed"
	fi
	clear_flags
	mount_ro
	log "done, reboot the MMI to deactivate"
}

do_restore() {
	log "== restore"
	check_not_busy
	[ -f "$LSD_BAK" ] || die "no backup found at $LSD_BAK"

	mount_rw
	cp "$LSD_BAK" "$LSD_SH" || die "could not restore lsd.sh"
	log "lsd.sh restored from $LSD_BAK"
	rm -f "$JARS/$JAR_NAME"
	clear_flags
	mount_ro
	log "done, reboot the MMI"
}

do_status() {
	log "== status (MENUDIAG $VERSION)"
	if is_patched; then log "lsd.sh:     patched"; else log "lsd.sh:     not patched"; fi
	jar_sum=$(sha1_of "$JARS/$JAR_NAME")
	if [ ! -f "$JARS/$JAR_NAME" ]; then
		log "jar:        not installed"
	elif [ -z "$jar_sum" ]; then
		log "jar:        installed (not checked, no sha1sum tool)"
	elif [ "$jar_sum" = "$(cat "$PKG/$JAR_NAME.sha1" 2> /dev/null)" ]; then
		log "jar:        installed"
	else
		log "jar:        installed but different from the copy next to menudiag.sh, run install again"
	fi
	if [ -f "$FLAG_DISABLED" ]; then
		log "boot guard: DISABLED the patch after a failed start, run install to re-arm"
	elif [ -f "$FLAG_PENDING" ]; then
		log "boot guard: started less than a minute ago, or the last start failed"
	else
		log "boot guard: ok"
	fi
	if [ -f "$LSD_BAK" ]; then log "backup:     $LSD_BAK"; else log "backup:     none"; fi

	sum=$(jxe_id "$LSD_JXE")
	if [ -z "$sum" ]; then
		log "firmware:   unknown (no dd or sha1sum tool)"
	elif [ "$sum" = "$SUPPORTED_JXE_ID" ]; then
		log "firmware:   supported (MHI2_ER_AU57x_K3663_1)"
	else
		log "firmware:   NOT supported (firmware id $sum)"
	fi
}

cmd="$1"
[ "$2" = "-force" ] && FORCE=1

case "$cmd" in
	install) do_install ;;
	uninstall) do_uninstall ;;
	restore) do_restore ;;
	status) do_status ;;
	*)
		echo "MENUDIAG $VERSION"
		echo "Usage: $0 install [-force] | uninstall | restore | status"
		exit 1
		;;
esac
