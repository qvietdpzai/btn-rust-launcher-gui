# Android port plan (game only)

## Goal
Run `horizon-client` (wgpu) on Android aarch64. The GPUI launcher is desktop-only and is not ported.

## What already helps
- `wgpu` 30.0.1 is built with `vulkan` + `gles` on non-macOS (`crates/horizon-client/Cargo.toml:47,106-109`).
- `winit` 0.30.13 has an Android backend.
- `--no-default-features` drops audio, controllers, discord, friends, heartbeat.
- `.github/workflows/android-game.yml` cross-compiles as a report-only job.

## Steps (each with an acceptance check)

| Step | Description | Acceptance check |
|------|-------------|------------------|
| M0 ✅ | Cross-compile green | `cargo build -p horizon-client --target aarch64-linux-android --no-default-features` succeeds (2026-12-05, run 47479492723: `Finished dev profile … in 2m 32s`) |
| M1 | `cdylib` + `android-activity` `NativeActivity`, wgpu surface on Vulkan/GLES, one frame on a device/emulator, APK signed by CI | Code and APK build green in CI (run 48003899766, artifact `horizon-android-apk`, 2.3 MB); **not yet run on a device** — the acceptance check is still open |
| M2 | Resources (prepared 26.3 assets): bundle in the APK or download on first run, `--resources`/`HORIZON_*` | Game reaches the main menu with textures |

M2 part 1 (host) is green in CI: `crates/horizon-android-game` builds `horizon-client` for
`aarch64-linux-android` and signs an APK (run 48225364699, artifact `horizon-android-game-apk`,
32.9 MB). Not run on a device yet. Resources (part 2) are open, so the app should show the game's
"missing resources" screen rather than the main menu.
| M3 | Touch + gamepad + on-screen keyboard (`osk.rs`), menus without a mouse | Can navigate menus, type in chat, play with touch/gamepad |
| M4 | Saves, audio, performance | World saves persist, audio plays, 30 fps+ on mid-range device |

## M0: what it took

Three changes, each found from the previous run's log:

1. `.github/workflows/android-game.yml`: `AR`/`RANLIB` at the NDK's `llvm-ar` and `llvm-ranlib`. NDK r27 has no
   `aarch64-linux-android-ar`, so `ring`'s build script failed.
2. `crates/horizon-client/Cargo.toml`: winit's `android-native-activity` feature. `android-activity` refuses to
   build without one of its two entry points.
3. `crates/horizon-client-input`: arboard (no Android backend) is a non-Android dependency now, and
   `learn_layout` is a no-op there (`key_without_modifiers` is a desktop-only winit extension).

The cross-compile step is still `continue-on-error` and report-only; it can gate main once M1 lands.

## M1: the host crate, and what is still open

`crates/horizon-android` is a `cdylib` for `aarch64-linux-android` with no Java or Kotlin:

- `android_main(app: AndroidApp)` is the entry `android-activity`'s NativeActivity glue calls by
  symbol; the event loop is built with `with_android_app(app)`.
- `Gpu::new` opens a wgpu instance for the winit window, picks an adapter with a compatible
  surface (Vulkan, then GLES through wgpu's `vulkan`/`gles` features), configures an sRGB surface
  (`present_mode: Fifo`) and draws one frame cleared to a green.
- `crates/horizon-android/AndroidManifest.xml` runs `android.app.NativeActivity` with
  `android.app.lib_name = horizon_android` (the `.so`'s name), min SDK 24.
- `.github/workflows/android-game.yml`'s `apk` job builds the crate, links the manifest with
  `aapt2`, adds `lib/arm64-v8a/libhorizon_android.so`, `zipalign`s, signs with
  `android/keystore/btn-release.p12` and keeps `horizon-android.apk` + its SHA-256 as artifacts.

CI status (2026-12-08): the `apk` job is green on commit 6b9d063 (run 48003899766) and uploads
`horizon-android-apk` (2.3 MB, signed with `btn-release.p12`). Two compile fixes and one packaging
fix (lib/arm64-v8a layout) got it there.

Still open on M1: nobody has installed that APK on a device or emulator, so "launches, clears to a
colour, no crash" is unproven. `adb install -r horizon-android.apk` and `adb logcat` would settle
it; the host prints its adapter and any surface/adapter/device error on stderr, which Android
DROPS unless it is turned into logcat lines, so `android_logger` is a TODO for the first device
test.

## M2: the game host, and what is still open

`crates/horizon-android-game` is a second `cdylib`, the same NativeActivity glue as M1, but its
`android_main` calls `horizon_client::entry::main_android(app)` instead of the test renderer:

- `crates/horizon-client/src/game.rs` keeps the `AndroidApp` in a static `Mutex<Option<_>>`
  (`set_android_app`) and `make_event_loop` takes it and builds the loop with
  `with_android_app`; desktop targets take the plain `EventLoop::new()` path.
- `entry::main_android` stores the app, then runs `entry::main()`, so the game starts with the
  same arguments and logging as on desktop.
- The workflow's `apk-game` job links `crates/horizon-android-game/AndroidManifest.xml`
  (`android.app.lib_name = horizon_android_game`) and uploads `horizon-android-game.apk`.

The game starts in its "no resources" screen until a prepared 26.3 resource folder is on the
device. Bundling it in the APK or downloading it on first run (with `--resources` or the
`HORIZON_*` variables) is the next part.

Still open: nobody has installed `horizon-android-game.apk` on a device or emulator.

## Known blockers to prove at M0 (name the file)
- `crates/horizon-client/src/game.rs` window creation (~line 17045, Wayland app id, desktop window attributes)
- `crates/horizon-client/src/game.rs` `raise_open_file_limit` (~line 288, unix/macOS caps)
- `crates/horizon-client/Cargo.toml:85-109` target sections
- `open` / `rustix` / `fs4` usage
- `third_party/wgpu-hal` patch

## Out of scope
- Online-mode servers still need a Microsoft account.
- The launcher stays desktop.