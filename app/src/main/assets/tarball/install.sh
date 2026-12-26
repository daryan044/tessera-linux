#!/bin/sh
# Copyright (C) 2026 Daryan Kamaran Karim
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Unpacks an app that comes as a tar archive (.tar.gz, .tar.xz and so on) into /opt/apps/<SLUG>,
# as root in the container, from the install queue (#73). Many Linux programs are published
# this way, ready to run (Firefox, VS Code, Telegram): it only has to be unpacked, and the program
# that starts it found.
#
# Inputs (set by Tarballs.installScript before this text): STAGED, the archive's path; SLUG,
#   the folder's name. Leaves, for the launcher to read: .tessera-exec, the program's full path;
#   .tessera.desktop, the app's desktop file when it has one; .tessera-icon, its icon as base64
#   when it's a PNG.
set -e
d=/opt/apps/$SLUG
t=$d.new
fail() {
  echo "error: $1"
  cd /
  rm -rf "$t"
  exit 1
}
rm -rf "$t"
mkdir -p "$t"
echo 'Unpacking the archive'
# tar finds the compression itself. Not as the archive's owner: apps run as the user.
tar -xf "$STAGED" -C "$t" --no-same-owner 2>&1 | tail -n 3 || true
[ -n "$(ls -A "$t")" ] || fail "the archive couldn't be unpacked, or it's empty"

# Most archives hold one folder with the app in it.
r=$t
if [ "$(ls -A "$t" | wc -l)" -eq 1 ]; then
  only=$t/$(ls -A "$t")
  [ -d "$only" ] && [ ! -L "$only" ] && r=$only
fi

# A program (ELF), or a script that starts one.
elf() { [ "$(head -c 4 "$1" 2>/dev/null | od -An -tx1 | tr -d ' \n')" = 7f454c46 ]; }
runnable() {
  [ -f "$1" ] && [ -x "$1" ] || return 1
  case "$1" in *.so|*.so.*) return 1 ;; esac
  elf "$1" || [ "$(head -c 2 "$1")" = '#!' ]
}
# The processor a program is for: e_machine, two bytes at 18.
machine() { od -An -j 18 -N 2 -tx1 "$1" | tr -d ' \n'; }

# 1. What its desktop file starts, found by name inside the app.
desktop=$(find "$r" -maxdepth 4 -name '*.desktop' -type f 2>/dev/null | sort | head -n 1)
exe=
if [ -n "$desktop" ]; then
  name=$(sed -n 's/^Exec=//p' "$desktop" | head -n 1 | sed 's/^"//; s/[" ].*$//')
  name=${name##*/}
  if [ -n "$name" ]; then
    exe=$( { printf '%s\n' "$r/$name" "$r/bin/$name" "$r/usr/bin/$name"; find "$r" -maxdepth 3 -name "$name" -type f 2>/dev/null | sort; } \
      | while IFS= read -r c; do if runnable "$c"; then printf '%s\n' "$c"; break; fi; done)
  fi
fi
# 2. One named for the app, at the top or in bin/.
if [ -z "$exe" ]; then
  plain=$(echo "$SLUG" | tr -d '.-')
  for c in "$r"/* "$r"/bin/*; do
    n=$(basename "$c" | tr 'A-Z' 'a-z')
    case "$n" in "$SLUG"|"$plain"|"$SLUG.sh"|"$plain.sh") runnable "$c" && { exe=$c; break; } ;; esac
  done
fi
# 3. The only program at the top, else the only one in bin/.
if [ -z "$exe" ]; then
  for dir in "$r" "$r/bin"; do
    [ -d "$dir" ] || continue
    found=
    count=0
    for c in "$dir"/*; do
      if runnable "$c"; then found=$c; count=$((count + 1)); fi
    done
    if [ "$count" -eq 1 ]; then exe=$found; break; fi
  done
fi
[ -n "$exe" ] || fail "Tessera couldn't tell which program in this archive starts the app. If it's a program's source code, it has to be built first."

# A program for another processor can't run here; a script may start one that can.
check=$exe
if ! elf "$check"; then
  check=$(find "$r" -maxdepth 3 -type f -perm -u+x 2>/dev/null | while read -r f; do elf "$f" && { echo "$f"; break; }; done)
fi
if [ -n "$check" ]; then
  case "$(machine "$check")" in
    b700) ;;
    3e00) fail "this is a program for x86_64 computers, not this phone's processor. Look for an arm64 (aarch64) download." ;;
    0300) fail "this is a program for 32-bit x86 computers, not this phone's processor. Look for an arm64 (aarch64) download." ;;
    2800) fail "this is a program for 32-bit ARM (armhf), not this phone's 64-bit processor. Look for an arm64 (aarch64) download." ;;
    *) fail "this program is for another kind of processor. Look for an arm64 (aarch64) download." ;;
  esac
fi

rel=${exe#"$r"/}
[ -n "$desktop" ] && desktop_rel=${desktop#"$r"/} || desktop_rel=
rm -rf "$d"
mv "$r" "$d"
cd /
rm -rf "$t"
rm -f -- "$STAGED"
chmod -R a+rX "$d"
printf '%s\n' "$d/$rel" > "$d/.tessera-exec"
if [ -n "$desktop_rel" ]; then cp -L -- "$d/$desktop_rel" "$d/.tessera.desktop" 2>/dev/null || true; fi

png() {
  [ -f "$1" ] || return 1
  [ "$(head -c 4 "$1" | od -An -tx1 | tr -d ' \n')" = 89504e47 ] || return 1
  [ "$(wc -c < "$1")" -lt 1500000 ]
}
# Its desktop file's icon, else the biggest PNG named like an app's icon.
n=$(sed -n 's/^Icon=//p' "$d/.tessera.desktop" 2>/dev/null | head -n 1)
n=${n##*/}
n=${n%.png}
{
  [ -n "$n" ] && printf '%s\n' "$d/$n.png"
  { [ -n "$n" ] && find "$d" -maxdepth 7 -type f -name "$n.png"
    find "$d" -maxdepth 6 -type f \( -iname "$SLUG.png" -o -iname 'icon*.png' -o -iname '*logo*.png' -o -iname 'default128.png' -o -iname 'app.png' \)
  } 2>/dev/null | while IFS= read -r f; do printf '%s %s\n' "$(wc -c < "$f")" "$f"; done | sort -rn | cut -d' ' -f2-
} | while IFS= read -r c; do
  if png "$c"; then
    base64 "$c" | tr -d '\n' > "$d/.tessera-icon"
    break
  fi
done
echo 'Unpacked'
