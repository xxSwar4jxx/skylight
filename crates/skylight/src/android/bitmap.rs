//! Copy a published frame straight into an Android Bitmap.

use super::hub;
use jni::objects::JObject;
use jni::sys::{jint, JNIEnv as RawEnv};
use jni::JNIEnv;

#[repr(C)]
struct Info {
    width: u32,
    height: u32,
    stride: u32,
    format: i32,
    flags: u32,
}

#[link(name = "jnigraphics")]
extern "C" {
    fn AndroidBitmap_getInfo(env: *mut RawEnv, bitmap: jni::sys::jobject, info: *mut Info) -> i32;
    fn AndroidBitmap_lockPixels(env: *mut RawEnv, bitmap: jni::sys::jobject, pixels: *mut *mut u8) -> i32;
    fn AndroidBitmap_unlockPixels(env: *mut RawEnv, bitmap: jni::sys::jobject) -> i32;
}

/// Writes the latest frame into `bitmap`. Returns the frame generation, or 0.
pub fn blit(env: &JNIEnv, settings: bool, bitmap: JObject) -> i64 {
    let (width, height, gen) = hub::frame_meta(settings);
    if width == 0 || height == 0 || bitmap.is_null() {
        return 0;
    }
    let raw = env.get_native_interface();
    let obj = bitmap.as_raw();
    let mut info = Info { width: 0, height: 0, stride: 0, format: 0, flags: 0 };
    if unsafe { AndroidBitmap_getInfo(raw, obj, &mut info) } != 0 {
        return 0;
    }
    if info.width != width as u32 || info.height != height as u32 {
        return 0;
    }
    let mut pixels = std::ptr::null_mut();
    if unsafe { AndroidBitmap_lockPixels(raw, obj, &mut pixels) } != 0 || pixels.is_null() {
        return 0;
    }
    let src_stride = width as usize * 4;
    let dst_stride = info.stride as usize;
    hub::with_pixels(settings, |_, _, bytes| unsafe {
        for y in 0..height as usize {
            let src = bytes.get(y * src_stride..(y + 1) * src_stride);
            let dst = pixels.add(y * dst_stride);
            if let Some(src) = src {
                // Same byte order StageView used with copyPixelsFromBuffer.
                std::ptr::copy_nonoverlapping(src.as_ptr(), dst, src_stride.min(dst_stride));
            }
        }
    });
    unsafe { AndroidBitmap_unlockPixels(raw, obj) };
    gen as i64
}

#[allow(dead_code)]
fn _keep(_: jint) {}
