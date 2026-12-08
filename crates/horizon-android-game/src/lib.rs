//! Android host for the Horizon game (`docs/android-port.md`, M2).
//!
//! A `cdylib` for `aarch64-linux-android`: `android-activity`'s NativeActivity glue calls
//! `android_main`, which hands the `AndroidApp` to `horizon_client::entry::main_android` and runs
//! the game. Resources are still unresolved (M2 open): the game shows its "missing resources"
//! screen until a prepared 26.3 resource folder is supplied on the device.

#![allow(unsafe_code)]

#[cfg(target_os = "android")]
mod host {
    use winit::platform::android::activity::AndroidApp;

    #[unsafe(no_mangle)]
    pub fn android_main(app: AndroidApp) {
        horizon_client::entry::main_android(app);
    }
}

#[cfg(target_os = "android")]
pub use host::android_main;
