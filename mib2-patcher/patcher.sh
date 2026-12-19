#!/bin/sh
#
# MIB2-Patcher v2.0.0 - installs the MIB2-Patcher core: one jar with every module,
# set up from SETUP MMI -> MIB2-Patcher
# The jar lives in trains/<train> for each firmware it was built for. "update"
# copies the patcher and the unit's train from the SD card to /mnt/app/eso/mib2-patcher,
# then installs the jar from there with one #MIB2PATCHER block in lsd.sh.
# Installing also removes the v1 patches (JOKERBTN, TEL2ACP, TOUCHCURSOR, NAVIGNORE,
# READYSOUND, MENUSCREEN) and takes over their settings.
#
# Usage: patcher.sh [-force] <action> [<action>...]
#   update        copy MIB2-Patcher to the unit if the card has a newer version, then install it
#   update-force  the same, also when the card has the same or an older version
#                 (update also runs for the same version when the card's jar is another build)
#   install       install the jar from the copy on the unit (removes the v1 patches first)
#   uninstall     remove the jar, the lsd.sh block, the settings and the copy on the unit
#   status        show the version, the firmware and what is installed
#   logs          copy the logs to mib2-patcher/logs on the SD card (with a card in,
#                 the patcher log is written there already)
#   train         show the train
#   -force        install even if the firmware fingerprint or the jar checksum can't be
#                 checked, and use the only train folder when the firmware matches none
#
# Runs on the MMI (QNX). The first update needs the M.I.B. launcher hook
# (mod/command.sh) or SSH. After that, SETUP MMI -> MIB2-Patcher -> Update / Uninstall
# runs it. Run from the card, every action except update and update-force is passed
# on to the copy on the unit. The menu's Cancel stops an update while it still copies
# (exit code 130, nothing changed).
#
# The kill switch: an mib2-patcher.disable file on an SD card or USB stick keeps
# lsd.sh from loading the jar at the next MMI start.
#
# install.conf next to this script picks the modules and hides the menu, at every
# update from the card (see docs/INSTALL-OPTIONS.md).

VERSION="2.0.0-rc1"

export PATH=:/proc/boot:/sbin:/bin:/usr/bin:/usr/sbin:/net/mmx/bin:/net/mmx/usr/bin:/net/mmx/usr/sbin:/net/mmx/sbin:/net/mmx/mnt/app/armle/bin:/net/mmx/mnt/app/armle/sbin:/net/mmx/mnt/app/armle/usr/bin:/net/mmx/mnt/app/armle/usr/sbin
export LD_LIBRARY_PATH=/net/mmx/mnt/app/root/lib-target:/net/mmx/mnt/eso/lib:/net/mmx/eso/lib:/net/mmx/mnt/app/usr/lib:/net/mmx/mnt/app/armle/lib:/net/mmx/mnt/app/armle/lib/dll:/net/mmx/mnt/app/armle/usr/lib
# Started from the menu, the script inherits the HMI's environment, where printf and tr
# could not start ("cannot execute"). M.I.B.'s GEM scripts drop LD_PRELOAD the same way
unset LD_PRELOAD

# Folder this script lives in: the copy on the unit, or mib2-patcher on the SD card
ROOT=$(dirname "$0")
case "$ROOT" in
	/*) ;;
	*) ROOT="$(pwd)/$ROOT" ;;
esac

# Prefix for every path of the unit. Empty on the unit; tools/test-patcher.sh points
# it at a fake unit
UNIT="${MIB2PATCHER_TEST_UNIT:-}"

# The menu runs on the MMX and starts this script as /mnt/app/... or /fs/sda0/...
# Every path here is the /net/mmx one, which works on the MMX and the RCC alike
case "$ROOT" in
	/mnt/*|/fs/*) [ -z "$UNIT" ] && [ -d "/net/mmx$ROOT" ] && ROOT="/net/mmx$ROOT" ;;
esac
SD_ROOT="${ROOT%/*}"

APP_MOUNT="$UNIT/net/mmx/mnt/app"
ENGDEFS="$APP_MOUNT/eso/hmi/engdefs"
LSD_SH="$APP_MOUNT/eso/hmi/lsd/lsd.sh"
JARS="$APP_MOUNT/eso/hmi/lsd/jars"
# The HMI runs with -jxe:/ifs/lsd.jxe (the jxe is inside the MMX boot image)
LSD_JXE="$UNIT/net/mmx/ifs/lsd.jxe"

# The copy on the unit. The previous version stays in mib2-patcher.old until the next update
UNIT_DIR="$APP_MOUNT/eso/mib2-patcher"
TRAINS_DIR="trains"

# Where update looks for a mib2-patcher folder: SD1, SD2, USB (the same order as M.I.B.)
CARDS="$UNIT/net/mmx/fs/sda0 $UNIT/net/mmx/fs/sdb0 $UNIT/net/mmx/fs/usb0_0"

# Seen by the HMI as /mnt/persist on the MMX. The core keeps its settings, its log and
# lsd.txt (what the lsd.sh block did at the last MMI start) in $DATA
PERSIST="$UNIT/net/mmx/mnt/persist"
DATA="$PERSIST/mib2-patcher"
SETTINGS="$DATA/settings.conf"
# lsd.sh as it was before MIB2-Patcher v2 changed it the first time
LSD_BACKUP="$DATA/backup/lsd.sh"
# Logs of the patcher. pick_logs moves them to the SD card when one with a
# mib2-patcher folder is in, otherwise they stay in $DATA
LOGS="$DATA"
LOG="$LOGS/patcher.log"
# Logs on the unit bigger than this are moved to <log>.old, so they can't fill /mnt/persist
LOG_MAX=65536

JAR_NAME="MIB2PATCHER.jar"
MARKER="#MIB2PATCHER"
# What the lsd.sh block loads, as the MMX sees it
JAR_ON_MMX="/eso/hmi/lsd/jars/$JAR_NAME"

# The v1 patches, and MENUDIAG (the v2 menu test), which install removes. Each marks
# its lsd.sh lines with #<NAME>
V1_PATCHES="JOKERBTN TEL2ACP TOUCHCURSOR NAVIGNORE READYSOUND MENUSCREEN MENUDIAG"

# M.I.B. lock files: do not run while M.I.B. is flashing, backing up or rebooting
SHMEM="$UNIT/net/rcc/dev/shmem"

FORCE=0
TRAIN=""
CR=$(printf '\r' 2> /dev/null)
[ -n "$CR" ] || CR=$(print -n '\r' 2> /dev/null)

mkdir -p "$DATA" 2> /dev/null

# GEM scripts see the SD card read-only, the M.I.B. launcher remounts it the same way
case "$ROOT" in
	"$UNIT_DIR") ;;
	*) mount -uw "$SD_ROOT" 2> /dev/null ;;
esac

if (print -r -- x) > /dev/null 2>&1; then
	out() { print -r -- "$1"; }
else
	out() { printf '%s\n' "$1"; }
fi

# Lower case with tr, or with the shell's typeset -l where tr can't run
lower_case() {
	lc=$(echo "$1" | tr 'A-Z' 'a-z' 2> /dev/null)
	[ -n "$lc" ] || { typeset -l lc="$1"; } 2> /dev/null
	echo "${lc:-$1}"
}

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
	for tool in sha1sum "$UNIT/net/rcc/usr/bin/sha1sum" /usr/bin/sha1sum "$SD_ROOT/apps/sbin/sha1sum"; do
		sum=$("$tool" "$1" 2> /dev/null) || continue
		set -- $sum
		echo "$1"
		return 0
	done
	return 1
}

# Firmware id: the sha1 of the first 64 bytes of lsd.jxe. They are the zip header
# with the CRC-32 and size of rom.classes, so each firmware build has its own id,
# and reading them takes no time (the sha1 of the whole 45 MB file took a minute)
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

check_not_busy() {
	for lock in backup reboot flash; do
		if [ -f "$SHMEM/$lock.mib" ]; then
			die "M.I.B. $lock is running, try again when it has finished"
		fi
	done
}

rotate_logs() {
	for f in "$DATA"/*.log "$DATA"/*/*.log; do
		[ -f "$f" ] || continue
		set -- $(ls -l "$f" 2> /dev/null)
		if [ "${5:-0}" -gt $LOG_MAX ] 2> /dev/null; then
			mv -f "$f" "$f.old" 2> /dev/null
		fi
	done
}

# Prints the VERSION="..." of a patcher.sh, nothing if there is none
# The commit a copy's jar was built from (trains/<train>/MIB2PATCHER.jar.commit), empty if it has none
read_build() {
	[ -n "$2" ] && cat "$1/$TRAINS_DIR/$2/$JAR_NAME.commit" 2> /dev/null
}

read_version() {
	[ -f "$1" ] || return 1
	while IFS= read -r l || [ -n "$l" ]; do
		case "$l" in
			'VERSION="'*'"')
				l="${l#VERSION=\"}"
				echo "${l%\"}"
				return 0
				;;
		esac
	done < "$1"
	return 1
}

# The order of pre-release suffix $1: alpha 1, beta 2, rc 3, anything else 0
pre_rank() {
	case "$1" in
		alpha*) echo 1 ;;
		beta*) echo 2 ;;
		rc*) echo 3 ;;
		*) echo 0 ;;
	esac
}

# True if version $1 is newer than $2. The dotted numbers decide first (1.10.0 > 1.9.2).
# With the same numbers, a release is newer than its pre-releases (2.0.0 > 2.0.0-beta1),
# rc > beta > alpha, then the suffix number (beta2 > beta1). The menu compares the same way
version_gt() {
	a="${1%%-*}"
	b="${2%%-*}"
	while [ -n "$a$b" ]; do
		x="${a%%.*}"
		y="${b%%.*}"
		case "$a" in *.*) a="${a#*.}" ;; *) a="" ;; esac
		case "$b" in *.*) b="${b#*.}" ;; *) b="" ;; esac
		[ "${x:-0}" -gt "${y:-0}" ] 2> /dev/null && return 0
		[ "${x:-0}" -lt "${y:-0}" ] 2> /dev/null && return 1
	done
	sa=""
	sb=""
	case "$1" in *-*) sa="${1#*-}" ;; esac
	case "$2" in *-*) sb="${2#*-}" ;; esac
	if [ -z "$sa" ] || [ -z "$sb" ]; then
		[ -z "$sa" ] && [ -n "$sb" ]
		return
	fi
	ra=$(pre_rank "$sa")
	rb=$(pre_rank "$sb")
	[ "$ra" != "$rb" ] && { [ "$ra" -gt "$rb" ]; return; }
	na="${sa##*[!0-9]}"
	nb="${sb##*[!0-9]}"
	[ "${na:-0}" -gt "${nb:-0}" ] 2> /dev/null
}

# The first mib2-patcher folder on a card or stick
find_card() {
	for c in $CARDS; do
		if [ -f "$c/mib2-patcher/patcher.sh" ]; then
			echo "$c/mib2-patcher"
			return 0
		fi
	done
	return 1
}

# Logs to mib2-patcher/logs on the card when it can be written. Cards without a
# mib2-patcher folder (navigation or music cards) are left alone
pick_logs() {
	if [ "$ROOT" = "$UNIT_DIR" ]; then
		card=$(find_card) || return 0
	else
		card="$ROOT"
	fi
	mount -uw "${card%/*}" 2> /dev/null
	mkdir -p "$card/logs" 2> /dev/null
	{ : >> "$card/logs/patcher.log"; } 2> /dev/null || return 0
	LOGS="$card/logs"
	LOG="$LOGS/patcher.log"
	move_unit_logs
}

# Appends the patcher logs written on the unit while there was no card to the card's
# logs. The core's own logs stay on the unit, Debug -> Save logs copies them
move_unit_logs() {
	for part in "$DATA/patcher.log.old" "$DATA/patcher.log"; do
		[ -f "$part" ] || continue
		{ cat "$part" >> "$LOG" && rm -f "$part"; } 2> /dev/null
	done
}

# Picks the folder in $1/trains whose lsd.jxe.id matches the unit
detect_train() {
	[ -f "$LSD_JXE" ] || die "$LSD_JXE not found"
	sum=$(jxe_id "$LSD_JXE")
	if [ -n "$sum" ]; then
		log "firmware id: $sum"
		for d in "$1/$TRAINS_DIR"/*; do
			if [ "$(cat "$d/lsd.jxe.id" 2> /dev/null)" = "$sum" ]; then
				TRAIN="${d##*/}"
				log "train:      $TRAIN"
				return 0
			fi
		done
	fi
	[ $FORCE = 1 ] || die "MIB2-Patcher has no build for this firmware in $1/$TRAINS_DIR (use -force to try the only one)"
	count=0
	for d in "$1/$TRAINS_DIR"/*; do
		[ -d "$d" ] && { count=$((count + 1)); TRAIN="${d##*/}"; }
	done
	[ $count = 1 ] || die "firmware not recognised and $count train folders found, can't pick one"
	log "WARNING: firmware not recognised, using $TRAIN because of -force"
}

# Checks that the firmware still is the installed train. With "warn" a mismatch is only reported
verify_firmware() {
	sum=$(jxe_id "$LSD_JXE")
	if [ -z "$sum" ]; then
		[ "$1" = warn ] && { log "firmware:   not checked (no dd or sha1sum tool)"; return 0; }
		[ $FORCE = 1 ] || die "no dd or sha1sum tool found to check the firmware (use -force to skip)"
		log "WARNING: firmware check skipped"
		return 0
	fi
	if [ "$sum" = "$(cat "$UNIT_DIR/$TRAINS_DIR/$TRAIN/lsd.jxe.id" 2> /dev/null)" ]; then
		log "firmware:   $TRAIN"
		return 0
	fi
	if [ "$1" = warn ]; then
		log "firmware:   NOT $TRAIN any more (firmware id $sum), run update-force from a card"
		return 0
	fi
	[ $FORCE = 1 ] || die "the firmware is not $TRAIN any more (firmware id $sum), run update-force from a card"
	log "WARNING: the firmware is not $TRAIN any more, continuing because of -force"
}

# True if jar $1 matches the checksum in $2
jar_matches() {
	expected=$(cat "$2" 2> /dev/null)
	[ -n "$expected" ] || return 1
	sum=$(sha1_of "$1")
	if [ -z "$sum" ]; then
		[ $FORCE = 1 ] || die "no sha1sum tool found to check $1 (use -force to skip)"
		log "WARNING: jar check skipped"
		return 0
	fi
	[ "$sum" = "$expected" ]
}

# --- lsd.sh ---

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

is_installed() {
	grep -q "$MARKER" "$LSD_SH" 2> /dev/null
}

# True if lsd.sh has lines of v1 patch $1
has_v1_patch() {
	grep -q "#$1" "$LSD_SH" 2> /dev/null
}

# The v1 patches and MENUDIAG in lsd.sh, one name per line
v1_installed() {
	for name in $V1_PATCHES; do
		has_v1_patch "$name" && echo "$name"
	done
}

# True if line $1 belongs to MIB2-Patcher (v2, the v1 patches or MENUDIAG)
is_our_line() {
	case "$1" in
		*"$MARKER"*) return 0 ;;
	esac
	for name in $V1_PATCHES; do
		case "$1" in
			*"#$name"*) return 0 ;;
		esac
	done
	return 1
}

# The block added in front of the J9 start line in lsd.sh. It runs on the MMX
# at every HMI start. SD cards and USB sticks mount a few seconds after this
# point, so it waits up to 5 s for one, then skips the jar when one has
# mib2-patcher.disable (the kill switch). With core.sdcard=on in settings.conf
# (Run MIB2-Patcher only when SD card inserted) it waits for an SD card only
# and skips the jar when neither slot has one. The core checks both again once
# the HMI runs. lsd.txt in /mnt/persist/mib2-patcher says what the block did.
# If another mod already set -Xbootclasspath/p:, the jar joins that list so
# J9 only ever gets one /p: option.
patch_block() {
	m="$MARKER"
	out "# MIB2-Patcher $VERSION, managed by mib2-patcher/patcher.sh $m"
	out "MIB2PATCHER_JAR=$JAR_ON_MMX $m"
	out "MIB2PATCHER_LOG=/mnt/persist/mib2-patcher/lsd.txt $m"
	out "MIB2PATCHER_SETTINGS=/mnt/persist/mib2-patcher/settings.conf $m"
	out 'MIB2PATCHER_OFF= '"$m"
	out 'MIB2PATCHER_SD= '"$m"
	out '[ -f $MIB2PATCHER_SETTINGS ] && while read -r MIB2PATCHER_L; do [ "$MIB2PATCHER_L" = core.sdcard=on ] && MIB2PATCHER_SD=1; done < $MIB2PATCHER_SETTINGS '"$m"
	out 'MIB2PATCHER_USB="/fs/usb0 /fs/usb0_0" '"$m"
	out '[ -n "$MIB2PATCHER_SD" ] && MIB2PATCHER_USB= '"$m"
	out 'for t in 1 2 3 4 5; do for d in /fs/sda0 /fs/sdb0 $MIB2PATCHER_USB; do [ -d $d ] && break 2; done; sleep 1; done '"$m"
	out 'for d in /fs/sda0 /fs/sdb0 /fs/usb0 /fs/usb0_0; do [ -f $d/mib2-patcher.disable ] && MIB2PATCHER_OFF=$d; done '"$m"
	out 'if [ -n "$MIB2PATCHER_OFF" ]; then '"$m"
	out '	echo "kill switch on $MIB2PATCHER_OFF, jar not loaded" > $MIB2PATCHER_LOG 2> /dev/null '"$m"
	out 'elif [ -n "$MIB2PATCHER_SD" ] && [ ! -d /fs/sda0 ] && [ ! -d /fs/sdb0 ]; then '"$m"
	out '	echo "no sd card, jar not loaded" > $MIB2PATCHER_LOG 2> /dev/null '"$m"
	out 'elif [ -f $MIB2PATCHER_JAR ]; then '"$m"
	out '	echo "jar loaded" > $MIB2PATCHER_LOG 2> /dev/null '"$m"
	out '	case "$BOOTCLASSPATH" in '"$m"
	out '		*-Xbootclasspath/p:*) BOOTCLASSPATH="${BOOTCLASSPATH%%-Xbootclasspath/p:*}-Xbootclasspath/p:$MIB2PATCHER_JAR:${BOOTCLASSPATH#*-Xbootclasspath/p:}" ;; '"$m"
	out '		*) BOOTCLASSPATH="$BOOTCLASSPATH -Xbootclasspath/p:$MIB2PATCHER_JAR" ;; '"$m"
	out '	esac '"$m"
	out 'fi '"$m"
}

# Rewrites lsd.sh in one go: drops every line of the v1 patches, MENUDIAG and an
# older MIB2PATCHER block, then with $1 = add puts the current block in front of
# the J9 start line. lsd.sh only changes if the result checks out
rewrite_lsd() {
	tmp="$DATA/lsd.sh.new"
	block=""
	[ "$1" = add ] && block=$(patch_block)
	added=0
	while IFS= read -r l || [ -n "$l" ]; do
		is_our_line "$l" && continue
		if [ -n "$block" ] && [ $added = 0 ] && is_j9_line "$l"; then
			out "$block"
			added=1
		fi
		out "$l"
	done < "$LSD_SH" > "$tmp" || { rm -f "$tmp"; return 1; }
	if ! has_j9_line "$tmp"; then
		rm -f "$tmp"
		return 1
	fi
	for name in $V1_PATCHES; do
		grep -q "#$name" "$tmp" && { rm -f "$tmp"; return 1; }
	done
	if [ "$1" = add ]; then
		grep -q "$MARKER" "$tmp" || { rm -f "$tmp"; return 1; }
	else
		grep -q "$MARKER" "$tmp" && { rm -f "$tmp"; return 1; }
	fi
	{ cp "$tmp" "$LSD_SH" || on -f mmx cp "$tmp" "$LSD_SH"; } 2> /dev/null || { rm -f "$tmp"; return 1; }
	rm -f "$tmp"
}

backup_lsd() {
	[ -f "$LSD_BACKUP" ] && return 0
	mkdir -p "${LSD_BACKUP%/*}" 2> /dev/null
	cp "$LSD_SH" "$LSD_BACKUP" 2> /dev/null || die "could not back up lsd.sh to $LSD_BACKUP, nothing changed"
	log "lsd.sh backed up to $LSD_BACKUP"
}

remove_file() {
	if [ -L "$1" ] || [ -f "$1" ]; then
		rm -f "$1" 2> /dev/null || on -f mmx rm -f "$1" 2> /dev/null
		log "removed ${1#$UNIT}"
	fi
}

# --- v1 ---

# Jars, settings files, boot guard flags, GEM screens, lsd.sh backups and logs of the v1 patches.
# Removed for every v1 patch, installed or not
remove_v1_files() {
	for name in $V1_PATCHES; do
		lower=$(lower_case "$name")
		remove_file "$JARS/$name.jar"
		for f in "$PERSIST/${lower}_pending" "$PERSIST/${lower}_loaded" "$PERSIST/${lower}_disabled" \
			"$PERSIST/${lower}_failed"; do
			rm -f "$f" 2> /dev/null
		done
		for link in "$ENGDEFS/z_$name.esd" "$ENGDEFS/z_$name"_*.esd "$ENGDEFS/z_0mib2patcher_$name.esd" \
			"$ENGDEFS/z_0mib2patcher_$name"_*.esd; do
			remove_file "$link"
		done
		# Its lsd.sh backups, its installer logs on the unit and its runtime log
		remove_file "$LSD_SH.$lower.bak"
		if [ -d "$DATA/$name" ]; then
			rm -rf "$DATA/$name" 2> /dev/null && log "removed ${DATA#$UNIT}/$name"
		fi
		remove_file "$PERSIST/$lower.log"
		remove_file "$PERSIST/$lower.log.old"
	done
	# The MIB2_Patcher GEM screen of v1 (z_mib2patcher*.esd up to 1.2.3)
	for link in "$ENGDEFS/z_0mib2patcher.esd" "$ENGDEFS"/z_0mib2patcher_*.esd "$ENGDEFS"/z_mib2patcher*.esd; do
		remove_file "$link"
	done
	for f in "$PERSIST/jokerbtn.conf" "$PERSIST/tel2acp_mode" "$PERSIST/tel2acp_custom" "$PERSIST/tel2acp_key_nav" \
		"$PERSIST/tel2acp_key_radio" "$PERSIST/tel2acp_key_media" "$PERSIST/touchcursor_knob_reverse" \
		"$PERSIST/menuscreen.conf"; do
		rm -f "$f" 2> /dev/null
	done
}

# Prints the value of key $2 in settings file $1, nothing if it has none
setting_of() {
	[ -f "$1" ] || return 1
	v=""
	found=1
	while IFS= read -r l || [ -n "$l" ]; do
		l="${l%$CR}"
		case "$l" in
			"$2="*) v="${l#*=}"; found=0 ;;
		esac
	done < "$1"
	[ $found = 0 ] && echo "$v"
	return $found
}

# Adds key $1 with value $2 to settings.conf unless it has a value already: the
# menu's choices win over the v1 settings
import_setting() {
	[ -n "$2" ] || return 0
	setting_of "$SETTINGS" "$1" > /dev/null && return 0
	if [ ! -f "$SETTINGS" ]; then
		echo "# MIB2-Patcher $VERSION settings, changed from the MMI menu" > "$SETTINGS" 2> /dev/null ||
			die "could not write $SETTINGS"
	fi
	echo "$1=$2" >> "$SETTINGS" 2> /dev/null || die "could not write $SETTINGS"
	log "imported:   $1=$2"
}

# The button function of v1 JOKERBTN value $1 as the menu stores it, nothing for an unknown one
v1_function() {
	case "$1" in
		stock|prev|next|mute|radio|media|phone|nav|menu|navinfo|back) echo "$1" ;;
	esac
}

# Turns on the modules of the v1 patches in $* and takes over their settings
import_v1() {
	for name in "$@"; do
		case "$name" in
			JOKERBTN)
				import_setting buttons.enabled on
				for button in joker info voice; do
					fn=$(v1_function "$(setting_of "$PERSIST/jokerbtn.conf" "$button")")
					# A nav announcement is what the INFO button does anyway
					[ "$button" = info ] && [ "$fn" = navinfo ] && fn=stock
					import_setting "buttons.$button" "$fn"
				done
				;;
			TEL2ACP)
				import_setting buttons.enabled on
				import_setting buttons.tel carplay
				import_setting buttons.carplay_separate on
				# TEL again while CarPlay shows: the phone menu, nothing or a CarPlay screen
				case "$(cat "$PERSIST/tel2acp_mode" 2> /dev/null)" in
					carplay) import_setting buttons.tel_carplay nothing ;;
					custom|phone)
						case "$(cat "$PERSIST/tel2acp_custom" 2> /dev/null)" in
							home) import_setting buttons.tel_carplay carplay_home ;;
							maps) import_setting buttons.tel_carplay carplay_maps ;;
							music) import_setting buttons.tel_carplay carplay_music ;;
							nowplaying) import_setting buttons.tel_carplay carplay_nowplaying ;;
							*) import_setting buttons.tel_carplay carplay_phone ;;
						esac
						;;
					*) import_setting buttons.tel_carplay stock ;;
				esac
				[ "$(cat "$PERSIST/tel2acp_key_nav" 2> /dev/null)" = on ] &&
					import_setting buttons.nav_carplay carplay_maps
				[ "$(cat "$PERSIST/tel2acp_key_radio" 2> /dev/null)" = on ] &&
					import_setting buttons.radio_carplay carplay_music
				[ "$(cat "$PERSIST/tel2acp_key_media" 2> /dev/null)" = on ] &&
					import_setting buttons.media_carplay carplay_nowplaying
				;;
			TOUCHCURSOR)
				import_setting touchcursor.enabled on
				if [ -f "$PERSIST/touchcursor_knob_reverse" ]; then
					import_setting buttons.enabled on
					import_setting buttons.knob reversed_carplay
				fi
				;;
			NAVIGNORE) import_setting navignore.enabled on ;;
			READYSOUND) import_setting readysound.enabled on ;;
		esac
	done
	return 0
}

# --- install options ---

# The module ids, as the core names their settings (<id>.enabled)
MODULE_IDS="buttons touchcursor navignore clustermedia readysound"
OPT_MODULES=""
OPT_MENU=""

# Reads install.conf in folder $1: modules= (ids, "none" for no module) and menu= (on, off).
# A line it doesn't know stops the update before anything changes
read_options() {
	opt_file="$1/install.conf"
	[ -f "$opt_file" ] || return 0
	while IFS= read -r l || [ -n "$l" ]; do
		l="${l%$CR}"
		case "$l" in
			''|'#'*) ;;
			modules=*)
				OPT_MODULES=""
				old_ifs=$IFS
				IFS=', '
				for m in ${l#modules=}; do
					case " $MODULE_IDS none " in
						*" $m "*) OPT_MODULES="$OPT_MODULES $m" ;;
						*) IFS=$old_ifs; die "install.conf: unknown module $m, the modules are $MODULE_IDS" ;;
					esac
				done
				IFS=$old_ifs
				;;
			menu=on|menu=off) OPT_MENU="${l#menu=}" ;;
			*) die "install.conf: can't read \"$l\", nothing changed" ;;
		esac
	done < "$opt_file"
	[ -z "$OPT_MODULES$OPT_MENU" ] && return 0
	log "install.conf:${OPT_MODULES:+ modules$OPT_MODULES}${OPT_MENU:+ menu $OPT_MENU}"
}

# Sets key $1 to $2 in settings.conf, over the value it has
put_setting() {
	{
		if [ -f "$SETTINGS" ]; then
			while IFS= read -r l || [ -n "$l" ]; do
				case "${l%$CR}" in
					"$1="*) ;;
					*) echo "$l" ;;
				esac
			done < "$SETTINGS"
		else
			echo "# MIB2-Patcher $VERSION settings, changed from the MMI menu"
		fi
		echo "$1=$2"
	} > "$SETTINGS.tmp" 2> /dev/null && mv -f "$SETTINGS.tmp" "$SETTINGS" 2> /dev/null ||
		die "could not write $SETTINGS"
}

# Turns the modules install.conf names on and every other one off, and shows or hides the menu
apply_options() {
	if [ -n "$OPT_MODULES" ]; then
		for id in $MODULE_IDS; do
			case " $OPT_MODULES " in
				*" $id "*) put_setting "$id.enabled" on ;;
				*) put_setting "$id.enabled" off ;;
			esac
		done
		log "modules:    ${OPT_MODULES# } on, the others off"
	fi
	if [ -n "$OPT_MENU" ]; then
		put_setting core.menu "$OPT_MENU"
		log "menu:       $OPT_MENU"
	fi
	return 0
}

# --- update ---

# Runs one step of an update and logs its error output when it fails
update_step() {
	err=$("$@" 2>&1) && return 0
	log "failed:     $* (${err:-no error output})"
	return 1
}

# Writes to /mnt/app over qnet can fail from the RCC (the menu and GEM run scripts
# there), so a failed step is tried again on the MMX itself
mmx_step() {
	update_step "$@" || update_step on -f mmx "$@"
}

# Copies the patcher and the train folder from the card ($1) to $stage. With "mmx"
# as $2, every step runs on the MMX
stage_copy() {
	run_on=""
	[ "$2" = mmx ] && run_on="on -f mmx"
	update_step $run_on rm -rf "$stage" &&
		update_step $run_on mkdir -p "$stage/$TRAINS_DIR" &&
		update_step $run_on cp "$1/patcher.sh" "$stage/patcher.sh" &&
		copy_tree "$1/$TRAINS_DIR/$TRAIN" "$stage/$TRAINS_DIR/$TRAIN" &&
		update_step $run_on /bin/sh -c 'echo "$1" > "$2/train"' sh "$TRAIN" "$stage"
}

# The menu's Cancel writes this file. The update checks it while it copies to the unit and
# before it swaps anything in, so a cancelled update changes nothing. Once the swap starts,
# the update finishes
CANCEL_FILE="$DATA/cancel"
EXIT_CANCELLED=130
CANCELLED=0

cancelled() {
	[ "$CANCELLED" = 1 ] && return 0
	[ -f "$CANCEL_FILE" ] || return 1
	CANCELLED=1
}

# Ends a cancelled update: removes the staged copy, the unit is as it was
stop_cancelled() {
	rm -rf "$stage" 2> /dev/null || on -f mmx rm -rf "$stage" 2> /dev/null
	rm -f "$CANCEL_FILE" 2> /dev/null
	mount_ro
	log "cancelled, nothing changed"
	exit $EXIT_CANCELLED
}

# Copies folder $1 to $2 file by file, on $run_on. The glob skips hidden files, like
# the ._ files macOS writes next to every file on a FAT card, which cp -r can't read
copy_tree() {
	update_step $run_on mkdir -p "$2" || return 1
	for f in "$1"/*; do
		cancelled && return 1
		if [ -d "$f" ]; then
			copy_tree "$f" "$2/${f##*/}" || return 1
		elif [ -f "$f" ]; then
			update_step $run_on cp "$f" "$2/${f##*/}" || return 1
		fi
	done
}

# Copies the patcher and the unit's train from the card to the unit ($1 = 1 also
# when the card is not newer), then installs the new copy
do_update() {
	force="$1"
	if [ "$ROOT" = "$UNIT_DIR" ]; then
		src=$(find_card) || die "no mib2-patcher folder found on the SD card (SD1, SD2) or a USB stick"
	else
		src="$ROOT"
	fi
	log "== update from ${src#$UNIT}"
	new=$(read_version "$src/patcher.sh")
	old=$(read_version "$UNIT_DIR/patcher.sh")
	[ -n "$new" ] || die "$src/patcher.sh has no version"
	unit_train=$(cat "$UNIT_DIR/train" 2> /dev/null)
	old_build=$(read_build "$UNIT_DIR" "$unit_train")
	new_build=$(read_build "$src" "$unit_train")
	log "on the unit: ${old:-none}${old_build:+ ($old_build)}"
	log "on the card: $new${new_build:+ ($new_build)}"
	if [ -n "$old" ] && [ "$force" != 1 ]; then
		if version_gt "$old" "$new"; then
			log "no update, the card has an older version. Use Force update to install it anyway"
			return 0
		fi
		if ! version_gt "$new" "$old"; then
			if [ -z "$new_build" ] || [ "$new_build" = "$old_build" ]; then
				log "no update, the card has the same version. Use Force update to install it anyway"
				return 0
			fi
			log "the card has the same version, another build (${old_build:-unknown} -> $new_build)"
		fi
	fi
	check_not_busy

	# The card's patcher does the copy, so no file of this copy is in use while it is replaced
	if [ "$ROOT" = "$UNIT_DIR" ]; then
		log "continuing with ${src#$UNIT}/patcher.sh"
		action=update
		[ "$force" = 1 ] && action=update-force
		[ $FORCE = 1 ] && exec /bin/sh "$src/patcher.sh" -force "$action" < /dev/null
		exec /bin/sh "$src/patcher.sh" "$action" < /dev/null
	fi

	detect_train "$src"
	[ -f "$src/$TRAINS_DIR/$TRAIN/$JAR_NAME" ] || die "the card has no $JAR_NAME for $TRAIN"
	jar_matches "$src/$TRAINS_DIR/$TRAIN/$JAR_NAME" "$src/$TRAINS_DIR/$TRAIN/$JAR_NAME.sha1" ||
		die "$JAR_NAME on the card is damaged (checksum mismatch), copy the mib2-patcher folder again"
	read_options "$src"

	stage="$UNIT_DIR.new"
	mount_rw
	if ! mmx_step rm -rf "$stage" "$UNIT_DIR.old"; then
		mount_ro
		die "could not remove the leftovers of the last update, nothing changed"
	fi
	copied=0
	stage_copy "$src" && copied=1
	if [ $copied = 0 ] && ! cancelled; then
		log "copying again on the MMX"
		stage_copy "$src" mmx && copied=1
	fi
	cancelled && stop_cancelled
	if [ $copied = 0 ]; then
		rm -rf "$stage" 2> /dev/null || on -f mmx rm -rf "$stage" 2> /dev/null
		mount_ro
		die "could not copy MIB2-Patcher to the unit, nothing changed"
	fi
	if [ -d "$UNIT_DIR" ]; then
		if ! mmx_step mv "$UNIT_DIR" "$UNIT_DIR.old"; then
			mmx_step rm -rf "$stage"
			mount_ro
			die "could not replace ${UNIT_DIR#$UNIT}, nothing changed"
		fi
	fi
	if ! mmx_step mv "$stage" "$UNIT_DIR"; then
		[ -d "$UNIT_DIR.old" ] && mmx_step mv "$UNIT_DIR.old" "$UNIT_DIR"
		mount_ro
		die "could not move the new version in place, kept ${old:-nothing}"
	fi
	mount_ro
	log "copied MIB2-Patcher $new to ${UNIT_DIR#$UNIT}"

	installed=0
	if [ $FORCE = 1 ]; then
		/bin/sh "$UNIT_DIR/patcher.sh" -force install < /dev/null || installed=$?
	else
		/bin/sh "$UNIT_DIR/patcher.sh" install < /dev/null || installed=$?
	fi
	[ $installed = 0 ] && apply_options
	return $installed
}

# --- install, uninstall ---

check_lsd_sh() {
	[ -f "$LSD_SH" ] || die "$LSD_SH not found"
	has_j9_line "$LSD_SH" || die "lsd.sh has no J9 start line, unknown layout"
	grep -q 'BOOTCLASSPATH' "$LSD_SH" || die "lsd.sh does not use BOOTCLASSPATH, unknown layout"
	while IFS= read -r l || [ -n "$l" ]; do
		is_our_line "$l" && continue
		case "$l" in
			*'Xbootclasspath/p:'*)
				log "lsd.sh already has another -Xbootclasspath/p: mod, MIB2PATCHER adds its jar to the same list"
				return 0
				;;
		esac
	done < "$LSD_SH"
}

check_persist() {
	[ -d "$PERSIST" ] || die "$PERSIST not found, the core keeps its settings there"
	mkdir -p "$DATA" 2> /dev/null
	( : > "$DATA/write_test" ) 2> /dev/null || die "$PERSIST is not writable, the core keeps its settings there"
	rm -f "$DATA/write_test"
}

do_install() {
	log "== install (MIB2-Patcher $VERSION, $TRAIN)"
	check_not_busy
	src_jar="$UNIT_DIR/$TRAINS_DIR/$TRAIN/$JAR_NAME"
	[ -f "$src_jar" ] || die "${src_jar#$UNIT} is missing, run update-force from a card"
	jar_matches "$src_jar" "$src_jar.sha1" ||
		die "${src_jar#$UNIT} is damaged (checksum mismatch), run update-force from a card"
	verify_firmware
	check_lsd_sh
	check_persist

	found=$(v1_installed)
	[ -n "$found" ] && log "v1:         $(echo $found) installed, replacing them"
	import_v1 $found

	mount_rw
	mkdir -p "$JARS" 2> /dev/null
	# Copied next to the jar, checked, then renamed over it. The running HMI keeps reading the
	# old file. Copied over it in place, the HMI read the new bytes and the menu never saw the end
	new_jar="$JARS/$JAR_NAME.new"
	{ cp "$src_jar" "$new_jar" || on -f mmx cp "$src_jar" "$new_jar"; } 2> /dev/null ||
		{ rm -f "$new_jar" 2> /dev/null; mount_ro; die "could not copy $JAR_NAME to ${JARS#$UNIT}"; }
	if ! jar_matches "$new_jar" "$src_jar.sha1"; then
		rm -f "$new_jar"
		mount_ro
		die "the copied $JAR_NAME does not match the checksum, removed it again"
	fi
	{ mv -f "$new_jar" "$JARS/$JAR_NAME" || on -f mmx mv -f "$new_jar" "$JARS/$JAR_NAME"; } 2> /dev/null ||
		{ rm -f "$new_jar" 2> /dev/null; mount_ro; die "could not move $JAR_NAME in place, kept the old one"; }
	log "copied $JAR_NAME to ${JARS#$UNIT}"

	backup_lsd
	rewrite_lsd add || { mount_ro; die "could not patch lsd.sh, it was left unchanged"; }
	log "lsd.sh patched"
	remove_v1_files
	mount_ro
	log "done, reboot the MMI to activate"
}

do_uninstall() {
	log "== uninstall (MIB2-Patcher $VERSION)"
	check_not_busy
	[ -f "$LSD_SH" ] || die "$LSD_SH not found"

	mount_rw
	if is_installed || [ -n "$(v1_installed)" ]; then
		rewrite_lsd remove || { mount_ro; die "could not clean lsd.sh, it was left unchanged"; }
		log "lsd.sh block removed"
	else
		log "lsd.sh is not patched"
	fi
	remove_file "$JARS/$JAR_NAME"
	remove_v1_files
	rm -f "$SETTINGS" "$SETTINGS.tmp" "$DATA/lsd.txt" 2> /dev/null && log "settings removed"
	# This script may be in $UNIT_DIR: the shell keeps it open, so it runs to the end
	rm -rf "$UNIT_DIR" "$UNIT_DIR.old" "$UNIT_DIR.new" 2> /dev/null ||
		on -f mmx rm -rf "$UNIT_DIR" "$UNIT_DIR.old" "$UNIT_DIR.new" 2> /dev/null
	mount_ro
	log "MIB2-Patcher removed from the unit, the logs stay in ${DATA#$UNIT}. Reboot the MMI"
}

do_status() {
	log "== status (MIB2-Patcher $VERSION, $TRAIN)"
	verify_firmware warn
	if is_installed; then log "lsd.sh:     patched"; else log "lsd.sh:     not patched"; fi
	src_jar="$UNIT_DIR/$TRAINS_DIR/$TRAIN/$JAR_NAME"
	if [ ! -f "$JARS/$JAR_NAME" ]; then
		log "jar:        not installed"
	elif [ -z "$(sha1_of "$JARS/$JAR_NAME")" ]; then
		log "jar:        installed (not checked, no sha1sum tool)"
	elif [ "$(sha1_of "$JARS/$JAR_NAME")" = "$(cat "$src_jar.sha1" 2> /dev/null)" ]; then
		log "jar:        installed"
	else
		log "jar:        installed, but not the one of $VERSION, run install"
	fi
	if [ -f "$DATA/lsd.txt" ]; then
		log "last start: $(cat "$DATA/lsd.txt")"
	fi
	found=$(v1_installed)
	[ -n "$found" ] && log "v1:         $(echo $found) still installed, run install to replace them"
	if src=$(find_card); then
		new=$(read_version "$src/patcher.sh")
		if version_gt "$new" "$VERSION"; then
			log "update:     $new on ${src%/*}, run Update"
		else
			log "update:     none ($new on ${src%/*})"
		fi
	fi
}

do_logs() {
	log "== logs"
	card=""
	for c in $CARDS; do
		if [ -d "$c" ]; then card="$c"; break; fi
	done
	[ -n "$card" ] || die "no SD card or USB stick found"
	mount -uw "$card" 2> /dev/null
	mkdir -p "$card/mib2-patcher/logs" 2> /dev/null
	for f in "$DATA"/*.log "$DATA"/*.log.old "$DATA"/*.txt; do
		[ -f "$f" ] || continue
		cp "$f" "$card/mib2-patcher/logs/" 2> /dev/null || die "could not copy the logs to $card/mib2-patcher/logs"
	done
	log "logs copied to ${card#$UNIT}/mib2-patcher/logs"
}

if [ "$1" = "-force" ]; then
	FORCE=1
	shift
fi

if [ -z "$1" ]; then
	echo "MIB2-Patcher $VERSION"
	echo "Usage: $0 [-force] update | update-force | install | uninstall | status | logs | train"
	exit 1
fi

pick_logs
rotate_logs

# From the card, only update runs here. Everything else goes to the copy on the unit
if [ "$ROOT" != "$UNIT_DIR" ]; then
	case "$1" in
		update|update-force) ;;
		*)
			[ -f "$UNIT_DIR/patcher.sh" ] || die "MIB2-Patcher is not on the unit yet, run update first"
			[ $FORCE = 1 ] && set -- -force "$@"
			exec /bin/sh "$UNIT_DIR/patcher.sh" "$@"
			;;
	esac
else
	TRAIN=$(cat "$UNIT_DIR/train" 2> /dev/null)
	[ -n "$TRAIN" ] || die "${UNIT_DIR#$UNIT}/train is missing, run update-force from a card"
fi

for action in "$@"; do
	case "$action" in
		update) do_update 0 ;;
		update-force) do_update 1 ;;
		*)
			# Actions after an update from the card run on the new copy on the unit
			if [ "$ROOT" != "$UNIT_DIR" ]; then
				if [ $FORCE = 1 ]; then
					/bin/sh "$UNIT_DIR/patcher.sh" -force "$action" < /dev/null
				else
					/bin/sh "$UNIT_DIR/patcher.sh" "$action" < /dev/null
				fi
				continue
			fi
			case "$action" in
				train) log "train:      $TRAIN" ;;
				status) do_status ;;
				install) do_install ;;
				uninstall) do_uninstall ;;
				logs) do_logs ;;
				*) die "unknown action '$action'" ;;
			esac
			;;
	esac
done
