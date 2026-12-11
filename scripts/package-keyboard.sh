#!/usr/bin/env bash
# Package the Developer Keyboard Prototype release APK for a real phone.
#
#   bash scripts/package-keyboard.sh
#
# Produces a timestamped APK + ZIP in the repository root so that no build
# ever overwrites another one, and keeps a stable copy under
# devkeyboard-release.apk / .zip for the paths used in the docs.
set -u

SELF=$(readlink -f "$0")
REPO=$(dirname "$(dirname "$SELF")")

BUILT_APK="$REPO/app/app/build/outputs/apk/release/app-release.apk"
STAMP=$(date +%Y%m%d-%H%M%S)
NAME=devkeyboard
OUT_APK="$REPO/$NAME-release-$STAMP.apk"
OUT_ZIP="$REPO/$NAME-release-$STAMP.zip"
README="$REPO/README-keyboard.txt"

say() { echo "== $*"; }

if [ ! -f "$BUILT_APK" ]; then
  echo "FAIL  no APK at $BUILT_APK - build it first:"
  echo "        cd $REPO/app && ./gradlew --no-daemon :app:assembleRelease"
  exit 1
fi

say "packaging"
cp "$BUILT_APK" "$OUT_APK"

SHA256=$(sha256sum "$OUT_APK" | cut -d' ' -f1)
SIZE=$(stat -c %s "$OUT_APK")

BT=/workspaces/android-sdk/build-tools/34.0.0
ABIS=$($BT/aapt2 dump badging "$OUT_APK" 2>/dev/null | grep -o "native-code:.*" | head -1)
DN=$($BT/apksigner verify --print-certs "$OUT_APK" 2>/dev/null \
      | grep -m1 "Signer #1 certificate DN" | sed 's/.*DN: //')
LABEL=$($BT/aapt2 dump badging "$OUT_APK" 2>/dev/null | grep -m1 "application-label:" | sed "s/.*application-label:'//;s/'$//")

cat >"$README" <<EOF
Developer Keyboard Prototype - release $STAMP

$NAME-release-$STAMP.apk
  size   : $SIZE bytes
  sha256 : $SHA256
  label  : $LABEL
  abis   : ${ABIS:-none - pure Kotlin, installs on every architecture}
  signer : $DN
  package: com.devkeyboard.prototype
  minSdk : 23 (Android 6.0)

Install
-------
  adb install -r $NAME-release-$STAMP.apk

or copy the APK to the phone and open it with a file manager. You will need
"install from unknown sources" for whichever app you use to open it.

There are NO permissions to grant - an InputMethodService needs none.

First start
-----------
1. Settings -> System -> Languages & input -> On-screen keyboard
   (or Settings -> System -> Languages & input -> Current keyboard)
   -> "Enable" / "Set up" the keyboard called
   "Developer Keyboard Prototype".

   Some Android versions put this under:
     Settings -> Apps -> Default apps -> Keyboard

2. Choose it as the CURRENT keyboard.

3. Open any app with a text field (a browser is best - see below) and tap
   the field. The keyboard appears at the bottom.

If the keyboard does not appear, the IME was installed but not selected.
Go back to step 1.

What to try
-----------
Open a page that shows key events. Either:

  * a local probe page (if you run one), or
  * keyjs.dev  - https://keyjs.dev

Tap the text field first, so the keyboard comes up.

THE NORMAL KEYS
---------------
Every letter and digit is sent as a real hardware-style key event with a
PC scan code, so the browser sees a genuine keyboard event
(event.isTrusted is true) with a proper DOM "code":

  A                 -> key="a" code="KeyA" keyCode=65
  1                 -> key="1" code="Digit1" keyCode=49
  Tab / Enter / <-  -> code="Tab" / "Enter" / "ArrowLeft"

THE MODIFIER KEYS
-----------------
Ctrl, Shift and Alt are real modifiers. They WAIT for a character:

  tap Ctrl         -> nothing is sent; the browser sees no event at all
  then tap A       -> code="KeyA" and ctrlKey=true, and Ctrl+A really
                      selects the text in the field
  tap Ctrl, Shift, then A
                   -> ctrlKey=true AND shiftKey=true
  Shift then A     -> key="A" (upper case)
  Alt then A       -> altKey=true
  Ctrl then C      -> the page's copy handler fires
  Ctrl then V      -> the page's paste handler fires

A tapped (sticky) modifier applies to exactly ONE character - the next
one is plain again. A HELD modifier (keep your finger down) applies to
every character until you let go.

Firefox fills "code" on key RELEASE (keyup), Chromium fills it on
keydown. That is a browser difference, not a bug in the keyboard.

THE DIAGNOSTIC ROWS
--------------------
At the very bottom there are three extra rows labelled DiagA ... DiagQ.
Those are the TASK 17 diagnostic keys; they are separate from the normal
keys so they cannot interfere with ordinary use. They are the evidence
that the method works:

  DiagH   -> should report key="p", code="KeyP", keyCode=80, ctrlKey=true
  DiagA   -> should report key="a", code="KeyA", keyCode=65
  DiagB   -> should report code=""   (the negative control)
  DiagL   -> should report shiftKey=true
  DiagM   -> should report key="F1", code="F1", ctrlKey=true
  DiagN   -> Ctrl+A  - selects all the text in the field
  DiagO   -> Ctrl+C  - copies the selection
  DiagP   -> Ctrl+V  - pastes into the field

Notes
-----
- The keyboard sends real KeyEvents with PC scan codes, so the browser
  sees genuine keyboard events (event.isTrusted is true).
- In a browser the character is inserted by the BROWSER, from the key
  event. In a normal app (a chat app, a note app) the keyboard also
  commits the text, so the character appears there too - exactly once
  either way.
EOF

rm -f "$REPO/$NAME-release.zip"
(cd "$REPO" && zip -q -X "$OUT_ZIP" "$NAME-release-$STAMP.apk" README-keyboard.txt)

cp "$OUT_APK" "$REPO/$NAME-release.apk"

say "done"
echo
echo "  APK : $OUT_APK"
echo "        sha256 $SHA256"
echo "  ZIP : $OUT_ZIP"
echo
echo "  Also at: $NAME-release.apk"
