#!/bin/sh
# Builds the Mac installer DMG with a guided window: the app, a "Programme" link, a drag arrow and the two
# first-launch steps for Gatekeeper (the app is not notarized), with a "Sicherheit öffnen" link that opens
# System Settings at Datenschutz & Sicherheit, where "Dennoch öffnen" is further down. The volume shows the
# app's own icon.
#
# Usage: make-dmg.sh "path/to/Edels Gute App.app" path/to/Edels-Gute-App-Mac.dmg
# Needs: python3 with Pillow, and permission for the calling app to control Finder (window layout).
set -eu

app="$1"
out="$2"
here="$(cd "$(dirname "$0")" && pwd)"
name="Edels Gute App"
work="$(mktemp -d "${TMPDIR:-/tmp}/edels-dmg.XXXXXX")"
mount=""
cleanup() {
    if [ -n "$mount" ]; then hdiutil detach -quiet "$mount" 2>/dev/null || hdiutil detach -quiet -force "$mount" || true; fi
    rm -rf "$work"
}
trap cleanup EXIT

# Without the executable bit every player and the chat fail ("Wiedergabe derzeit nicht verfügbar").
if [ ! -x "$app/Contents/app/resources/edels-apple" ]; then
    echo "The native Mac helper in $app is missing or not executable." >&2
    exit 1
fi

# Window picture, @1x and @2x in one TIFF so Retina screens get the sharp one.
python3 "$here/make_background.py" "$work/art" >/dev/null
mkdir -p "$work/stage/.background"
tiffutil -cathidpicheck "$work/art/background.png" "$work/art/background@2x.png" -out "$work/stage/.background/background.tiff" 2>/dev/null

ditto "$app" "$work/stage/$name.app"
ln -s /Applications "$work/stage/Programme"
# The "Sicherheit öffnen" link is a Finder alias to the system's security pane: double-clicked, it opens System
# Settings at Datenschutz & Sicherheit. Finder makes it on the mounted volume below. (A .webloc with an
# x-apple.systempreferences URL does not open on macOS 26, a script would be blocked by Gatekeeper like the app,
# and a symlink cannot carry the icon.)
link="Sicherheit öffnen"

# Finder tells disks apart by name only: a mounted older installer would receive the layout instead.
if ls -d "/Volumes/$name"* >/dev/null 2>&1; then
    echo "Please eject the mounted \"$name\" installer volume(s) first: $(ls -d "/Volumes/$name"* | tr '\n' ' ')" >&2
    exit 1
fi

hdiutil create -quiet -volname "$name" -srcfolder "$work/stage" -fs HFS+ -format UDRW -ov "$work/rw.dmg"
mount="$(hdiutil attach -readwrite -noverify -noautoopen "$work/rw.dmg" | awk -F '\t' '/\/Volumes\// { print $NF }' | tail -n 1)"

# Finder writes the window layout into the volume's .DS_Store.
osascript - "$mount" "$name.app" "$link" <<'APPLESCRIPT'
on run argv
    set volumePath to item 1 of argv
    set appName to item 2 of argv
    set linkName to item 3 of argv
    tell application "Finder"
        set theDisk to (POSIX file volumePath as alias)
        set pane to make new alias file at theDisk to (POSIX file "/System/Library/PreferencePanes/Security.prefPane" as alias)
        set name of pane to linkName
        open theDisk
        delay 1
        set w to container window of theDisk
        set current view of w to icon view
        set toolbar visible of w to false
        set statusbar visible of w to false
        set bounds of w to {200, 90, 960, 778}
        set opts to icon view options of w
        set arrangement of opts to not arranged
        set icon size of opts to 88
        set text size of opts to 13
        set background picture of opts to (POSIX file (volumePath & "/.background/background.tiff") as alias)
        set position of item appName of theDisk to {190, 140}
        set position of item "Programme" of theDisk to {570, 140}
        set position of item linkName of theDisk to {470, 404}
        update theDisk without registering applications
        delay 2
        close w
    end tell
end run
APPLESCRIPT

# Icons go in last: hdiutil create leaves .VolumeIcon.icns out, and Finder's layout pass drops the custom-icon
# flag again. The link gets the hand of Datenschutz & Sicherheit, drawn by security-icon.js.
cp "$here/../icons/EdelsGuteApp.icns" "$mount/.VolumeIcon.icns"
SetFile -a C "$mount"
osascript -l JavaScript "$here/security-icon.js" "$work/art/security.png"
osascript -l JavaScript - "$work/art/security.png" "$mount/$link" <<'JXA'
function run(argv) {
    ObjC.import("AppKit");
    const image = $.NSImage.alloc.initWithContentsOfFile(argv[0]);
    if (!$.NSWorkspace.sharedWorkspace.setIconForFileOptions(image, argv[1], 0)) throw new Error("could not set the link icon");
}
JXA
chmod -Rf go-w "$mount" 2>/dev/null || true
sync
hdiutil detach -quiet "$mount"
mount=""

mkdir -p "$(dirname "$out")"
rm -f "$out"
# LZMA, the smallest format; macOS 10.15 and later open it, the app needs macOS 13.
hdiutil convert -quiet "$work/rw.dmg" -format ULMO -o "$out"
echo "wrote $out"
