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
| M1 | `cdylib` + `android-activity` `NativeActivity`, wgpu surface on Vulkan/GLES, one frame on a device/emulator, APK signed by CI | App launches, clears to a colour, no crash |
| M2 | Resources (prepared 26.3 assets): bundle in the APK or download on first run, `--resources`/`HORIZON_*` | Game reaches the main menu with textures |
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

## Known blockers to prove at M0 (name the file)
- `crates/horizon-client/src/game.rs` window creation (~line 17045, Wayland app id, desktop window attributes)
- `crates/horizon-client/src/game.rs` `raise_open_file_limit` (~line 288, unix/macOS caps)
- `crates/horizon-client/Cargo.toml:85-109` target sections
- `open` / `rustix` / `fs4` usage
- `third_party/wgpu-hal` patch

## Out of scope
- Online-mode servers still need a Microsoft account.
- The launcher stays desktop.