#!/usr/bin/env bash
# TASK 18: production-integration test - the full matrix.
#
# Verified in a REAL browser, reading the browser's DOM KeyboardEvent
# properties (never Android logs alone).
#
#   T1  real letter 'A'          -> code='KeyA', inserted exactly ONCE
#   T2  tap Ctrl  -> WAITS       -> next 'A' has ctrlKey=true
#   T3  Ctrl + Shift + 'A'       -> ctrlKey=true AND shiftKey=true
#   T4  sticky consumed          -> the next 'A' is plain again
#   T5  tap Shift + 'A'          -> shiftKey=true, key='A' (upper case)
#   T6  tap Alt + 'A'            -> altKey=true
#   T7  Ctrl+Shift+Alt + 'A'     -> all three flags together
#   T8  HELD Ctrl + 2 chars      -> Ctrl applies to BOTH characters
#   T9  Ctrl + 'C' really copies -> the copy event fires with the text
#   T10 Ctrl + 'V' really pastes  -> the paste event fires with the text
#   T11 Ctrl + 'A' really selects -> the selection covers the text
#
# The key positions come from the app's own log (KEYPOS <label> <x> <y>,
# screen coordinates), because the keyboard's rows move depending on the
# height of the page above them.
#
# Usage: bash tools/task18-test.sh
set -u

A=/workspaces/android-sdk/platform-tools/adb
LOG=/tmp/opencode/kbtest/probe.log
URL=http://10.0.2.2:8765/probe?v=2
HERE=$(cd "$(dirname "$0")" && pwd)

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

# press and hold: a long press on a modifier key.
#
# `input swipe x y x y <ms>` sends a DOWN at (x,y), holds it for <ms>, then
# sends the UP at the same point - which is what a real finger does.
# (`input motionevent DOWN/UP` does NOT work: each command starts a new
#  pointer stream, so the UP never reaches the key that was pressed.)
hold() {
  local pos
  pos=$(keypos "$1")
  if [ -z "$pos" ]; then echo "   !! no KEYPOS for '$1'"; return 1; fi
  # A long swipe runs in the background so the finger stays down while
  # the other keys are tapped. 3000 ms is long enough for two taps and
  # short enough that the swipe has finished before the next test.
  $A shell "input swipe $pos $pos 3000" >/dev/null 2>&1 &
  sleep 1.2
}

release() {
  # The background swipe finishes on its own; wait for it, then give
  # the IME a moment to see the UP.
  wait 2>/dev/null
  sleep 1.5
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
  $A shell "am start -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d '$URL' org.mozilla.firefox" >/dev/null 2>&1
  sleep 9
  $A shell input tap 160 155
  sleep 3
  : > "$LOG"
}

banner() { echo; echo "=============== $* ==============="; }

banner "T1: real letter 'A'  -> code='KeyA', inserted ONCE"
fresh; sleep 2          # let the IME finish its first layout
tap A; sleep 2.5; show

banner "T2: tap Ctrl -> WAITS (no event), then 'A' -> ctrlKey=true"
fresh
echo "-- Ctrl alone (expect NO key event) --"; tap Ctrl; sleep 2; show
echo "-- then A --"; tap A; sleep 2.5; show

banner "T3: Ctrl + Shift + 'A' -> ctrl AND shift"
fresh; tap Ctrl; sleep 1.2; tap Shift; sleep 1.2; tap A; sleep 2.5; show

banner "T4: sticky consumed -> next 'A' plain again"
fresh; tap Ctrl; sleep 1.2; tap A; sleep 1.8; echo "-- plain A --"; tap A; sleep 2; show

banner "T5: Shift + 'A' -> shiftKey=true, key='A'"
fresh; tap Shift; sleep 1.5; tap A; sleep 2.5; show

banner "T6: Alt + 'A' -> altKey=true"
fresh; tap Alt; sleep 1.5; tap A; sleep 2.5; show

banner "T7: Ctrl+Shift+Alt + 'A' -> all three flags"
fresh; tap Ctrl; sleep 1.0; tap Shift; sleep 1.0; tap Alt; sleep 1.0; tap A; sleep 2.5; show

banner "T8: HELD Ctrl -> applies to TWO characters in a row"
fresh
hold Ctrl; sleep 1.0
echo "-- first char while Ctrl held --"; tap A; sleep 1.8; show
echo "-- second char while Ctrl still held --"; tap S; sleep 1.8; show
release Ctrl
echo "-- third char after Ctrl released --"; tap A; sleep 1.8; show

banner "T9/T10/T11: do the SHORTCUTS actually WORK?"
fresh
echo "-- type 'SELECTME' with the real keys --"
for k in S E L E C T M E; do tap $k; sleep 0.6; done
sleep 1
: > "$LOG"
echo "-- Ctrl+A (expect the selection to cover the whole field) --"
tap Ctrl; sleep 1; tap A; sleep 1.8; show
: > "$LOG"
echo "-- Ctrl+C (expect a copy event) --"
tap Ctrl; sleep 1; tap C; sleep 1.8; show
: > "$LOG"
echo "-- focus the destination field, then Ctrl+V --"
$A shell input tap 160 190; sleep 1.5
tap Ctrl; sleep 1; tap V; sleep 2; show

banner "logcat (service side)"
$A logcat -d -s DevKeyboard 2>/dev/null | grep -a -E "Key clicked|Modifier |sendCharacter|Committed" | tail -45
