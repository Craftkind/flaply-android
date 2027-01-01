//! Low-RAM core engine for Flaply.
//!
//! Host builds (`cargo test`) have zero external dependencies. Android builds
//! automatically compile the thin `jni_bridge` module exposing packed,
//! allocation-free JNI entry points to `com.flaply.focus.nativecore.FlaplyNative`.

pub mod audio;
pub mod calendar;
pub mod ffi;
pub mod formatter;
pub mod model;
pub mod palette;
pub mod particle;
pub mod scheduler;

#[cfg(target_os = "android")]
mod jni_bridge;
