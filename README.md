# The Android emulator stack for GitHub Codespaces

A **headless Android 14 emulator** running inside a GitHub Codespace, with a
live view of its screen and working touch input.

This repository is the **rig**, not an app: it is ready for whatever Android
app you want to run. Drop a project into `app/` (or point the scripts at one
that is already on the machine) and the stack installs it, launches it and
keeps it alive.

## Start here

**→ [`START-HERE.md`](START-HERE.md)** — how to rebuild everything from
nothing in a fresh Codespace, step by step, with the checks.

```bash
bash scripts/install-toolchain.sh   # SDK + emulator + AVD + JDK 17 + Flutter
bash scripts/install-stack.sh       # link this repo into /workspaces + install the extension
bash scripts/create-keystore.sh     # the release signing key
bash /workspaces/emu.sh             # start the emulator, print the public URL
```

## Bring your own app

```bash
export APP_DIR=/workspaces/my_app          # the project
export APP_PKG=com.example.my_app          # the package id

setsid nohup bash /workspaces/build.sh "$APP_DIR" \
  android-arm,android-arm64,android-x64 >/tmp/flutter-build.log 2>&1 </dev/null & disown

bash /workspaces/emu.sh                    # installs, launches, keeps it alive
```

> Build **before** the emulator starts — a 3-ABI Gradle build with the emulator
> running gets the daemon OOM-killed on this 2-vCPU box.

## The documents

| File | What it is |
|---|---|
| [`START-HERE.md`](START-HERE.md) | **the procedure** — build from scratch, run it, verify it, the traps |
| [`AGENTS.md`](AGENTS.md) | the full history: 34 sessions, every measurement, every dead end |
| [`TASK_17.md`](TASK_17.md) | the browser `KeyboardEvent` feasibility report |
| [`TASK_17_BASELINE.md`](TASK_17_BASELINE.md) | the preserved physical-keyboard baseline |
| [`TASK_18.md`](TASK_18.md) | the **production integration** — real keys, real modifiers |

## The Developer Keyboard Prototype (`app/`)

`app/` is a **native Kotlin** Android IME (`com.devkeyboard.prototype`) that
exists to answer one question: *can a standard Android IME make a browser's
JavaScript `KeyboardEvent` indistinguishable from a physical PC keyboard?*

**Answer: yes.** See [`TASK_17.md`](TASK_17.md) (the proof) and
[`TASK_18.md`](TASK_18.md) (the same mechanism moved onto the **real**
keys).

### What the production keyboard does

Every letter and digit goes out as a **hardware-style `KeyEvent`** with a
PC scan code, so the browser reports a real `code`:

| you press | the browser sees |
|---|---|
| `A` | `key="a" code="KeyA" keyCode=65` |
| `Ctrl`, then `A` | `code="KeyA"` **and** `ctrlKey=true` — and Ctrl+A really selects |
| `Ctrl`, `Shift`, then `A` | `ctrlKey=true` **and** `shiftKey=true` |
| `Shift`, then `A` | `key="A"` (upper case) |
| `Alt`, then `A` | `altKey=true` |

The modifiers **wait for a character**: tapping `Ctrl` sends nothing at
all — it only arms the modifier, exactly like a physical keyboard. The
next character carries it and consumes it.

`Ctrl+C` / `Ctrl+V` really copy and paste; `Tab`, `Enter`, the arrows
and `F1`–`F12` report their proper DOM `code` too.

### Install it on a real phone

```bash
adb install -r devkeyboard-release.apk
```

Or copy `devkeyboard-release.apk` to the phone and open it (you need
"install from unknown sources").

Then: **Settings → System → Languages & input → On-screen keyboard →
"Developer Keyboard Prototype" → Enable**, and make it the **current**
keyboard. It asks for **no permissions**.

A ready-to-install build:

| File | What |
|---|---|
| `devkeyboard-release.apk` | the release APK (pure Kotlin, every architecture) |
| `devkeyboard-release-<timestamp>.zip` | the APK plus `README-keyboard.txt` with the test instructions |

Rebuild it with:

```bash
cd app && ./gradlew --no-daemon :app:assembleRelease
bash scripts/package-keyboard.sh
```

### What to try on the phone

Open a page that shows key events — e.g. <https://keyjs.dev> — and try
the **normal** keys first:

| you press | expected |
|---|---|
| `A` | `key="a" code="KeyA" keyCode=65` |
| `Ctrl` then `A` | `ctrlKey=true`; the text gets selected |
| `Ctrl` `Shift` then `A` | `ctrlKey=true` **and** `shiftKey=true` |
| `Shift` then `A` | `key="A"` (upper case) |
| `Ctrl` `C` | the page's copy handler fires |
| `Ctrl` `V` | the page's paste handler fires |

> **Firefox fills `code` on key *release***, Chromium on keydown. That is
> a browser difference, not a bug — keyjs.dev's card view shows keydown
> only, so it will show `code=""` in Firefox. Read the keyup event.

The keyboard also has **three extra rows at the very bottom** labelled
`DiagA` … `DiagQ` (the TASK 17 diagnostics, isolated from the normal
keys). They are the reproducible evidence for the method:

| key | expected |
|---|---|
| `DiagH` | `key="p" code="KeyP" keyCode=80 ctrlKey=true` |
| `DiagA` | `key="a" code="KeyA" keyCode=65` |
| `DiagB` | `code=""` (the negative control) |
| `DiagL` | `shiftKey=true` |
| `DiagM` | `key="F1" code="F1" ctrlKey=true` |
| `DiagN/O/P` | Ctrl+A / Ctrl+C / Ctrl+V really select / copy / paste |

## What is in here

| Path | What |
|---|---|
| `scripts/` | every runtime script — `emu.sh` is the one command |
| `app/` | the Developer Keyboard Prototype IME (Kotlin) + the `:observer` diagnostic app |
| `extension.js`, `media/`, `package.json` | the VS Code extension that renders the emulator in a tab |
| `avd/testavd.config.ini` | the tuned AVD configuration |
| `.vscode/`, `.devcontainer/` | auto-start on folder open / on container start |

## Day to day

```bash
bash /workspaces/emu.sh            # start everything (idempotent)
bash /workspaces/emu.sh status     # health check
bash /workspaces/emu.sh stop       # stop everything
bash /workspaces/emu.sh url        # the public URL
bash /workspaces/verify.sh         # the eight health checkpoints
```
