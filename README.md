# Arizona Lua — standalone script manager prototype

This repository builds a small Android app for importing, listing, enabling/disabling, and running local Lua files.

## Important limitation
This is a standalone LuaJ script manager. It is **not integrated into Arizona Mobile** and its scripts cannot change gameplay, maps, player state, or the game client. That requires authorized access to the actual game client source code or a documented modding API. The APK/launcher previously examined did not provide that integration point.

## Target
- Android 6.0+ (minSdk 23)
- Java 17 / Gradle 8.9
- LuaJ 3.0.1 (Java implementation; no native ARM library required)
- Intended to install on 32-bit ARM Android devices, subject to normal device compatibility.

## Build
GitHub Actions builds a debug APK on pushes to `main`. Open **Actions → Build Arizona Lua APK → latest run → Artifacts**.

## Safety
Only import Lua scripts from sources you trust. Scripts run locally in a restricted Lua environment without Java, filesystem, shell, or network bindings.
