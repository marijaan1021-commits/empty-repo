#!/usr/bin/env bash
# TASK 18: the same matrix, in the SECOND engine (Chromium WebView 113).
#
# Chromium resolves the DOM `code` on key-DOWN (Firefox resolves it on
# key-UP), so the keydown row is the interesting one here.
#
# Usage: bash tools/task18-test-chromium.sh
set -u

A=/workspaces/android-sdk/platform-tools/adb
LOG=/tmp/opencode/kbtest/probe.log
URL=http://10.0.2.2:8765/probe?v=3
PKG=org.chromium.webview_shell

keypos() {
  $A logcat -d -s DevKeyboard 2>/dev/null \
    | sed 's/.*KEYPOS //' | awk -v l="$1" '$1==l {print $2" "$3; exit}'
}

tap() {
  local pos
  pos=$(keypos "$1")
  if [ -z "$pos" ]; then echo "   !! no KEYPOS for '$1'"; return 1; fi
  $A shell input tap $pos
}

hold() {
  local pos
  pos=$(keypos "$1")
  [ -z "$pos" ] && { echo "   !! no KEYPOS for '$1'"; return 1; }
  $A shell "input swipe $pos $pos 3000" >/dev/null 2>&1 &
  sleep 1.2
}

show() {
  grep -a "^EV " "$LOG" | python3 -c "
import sys,json
for l in sys.stdin:
    l=l.strip()
    if not l.startswith('EV '): continue
    try: e=json.loads(l[3:])
    except: continue
    k=e.get('kind')
    if k in ('page_loaded','event'): continue
    if k=='field': print(f'   [field] {e.get(\"srcVal\")!r}')
    elif k in ('copy','cut','paste'):
        print(f'   >>> {k.upper()} FIRED  data={e.get(\"data\")!r}')
    else:
        print(f'   {k:8s} key={e.get(\"key\")!r:8s} code={e.get(\"code\")!r:12s} ctrl={e.get(\"ctrlKey\")} shift={e.get(\"shiftKey\")} alt={e.get(\"altKey\")} trusted={e.get(\"isTrusted\")} sel={e.get(\"selStart\")}-{e.get(\"selEnd\")}')
"
}

fresh() {
  $A shell "am start -a android.intent.action.VIEW -d '$URL' $PKG" >/dev/null 2>&1
  sleep 6
  $A shell input tap 160 155
  sleep 2.5
  : > "$LOG"
}

banner() { echo; echo "=============== $* ==============="; }

banner "C1: real letter 'A' -> code='KeyA' on keyDOWN, inserted ONCE"
fresh; sleep 2; tap A; sleep 2.5; show

banner "C2: tap Ctrl -> WAITS, then 'A' -> ctrlKey=true"
fresh
echo "-- Ctrl alone (expect NO event) --"; tap Ctrl; sleep 2; show
echo "-- then A --"; tap A; sleep 2.5; show

banner "C3: Ctrl + Shift + 'A' -> both flags"
fresh; tap Ctrl; sleep 1.2; tap Shift; sleep 1.2; tap A; sleep 2.5; show

banner "C4: sticky consumed -> next 'A' plain"
fresh; tap Ctrl; sleep 1.2; tap A; sleep 1.8; echo "-- plain A --"; tap A; sleep 2; show

banner "C5: Shift + 'A' -> shiftKey=true, upper case"
fresh; tap Shift; sleep 1.5; tap A; sleep 2.5; show

banner "C6: Alt + 'A' -> altKey=true"
fresh; tap Alt; sleep 1.5; tap A; sleep 2.5; show

banner "C7: Ctrl+Shift+Alt + 'A' -> all three"
fresh; tap Ctrl; sleep 1; tap Shift; sleep 1; tap Alt; sleep 1; tap A; sleep 2.5; show

banner "C8: HELD Ctrl -> two characters in a row"
fresh
hold Ctrl; sleep 1
echo "-- char 1 (Ctrl held) --"; tap A; sleep 1.8; show
echo "-- char 2 (Ctrl still held) --"; tap S; sleep 1.8; show
wait 2>/dev/null; sleep 1.5
echo "-- char 3 (Ctrl released) --"; tap A; sleep 1.8; show

banner "C9/C10/C11: do the SHORTCUTS really WORK?"
fresh
echo "-- type 'SELECTME' with the real keys --"
for k in S E L E C T M E; do tap $k; sleep 0.6; done
sleep 1; : > "$LOG"
echo "-- Ctrl+A --"; tap Ctrl; sleep 1; tap A; sleep 1.8; show
: > "$LOG"
echo "-- Ctrl+C --"; tap Ctrl; sleep 1; tap C; sleep 1.8; show
: > "$LOG"
echo "-- focus the destination field, then Ctrl+V --"
$A shell input tap 160 190; sleep 1.5
tap Ctrl; sleep 1; tap V; sleep 2; show
