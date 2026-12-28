//! JNI entry points for the Android shell. The engine runs on its own thread.

use super::boot;
use super::hub::{self, AppEntry, Cmd, MediaNow};
use jni::objects::{JByteArray, JClass, JFloatArray, JIntArray, JObject, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring};
use jni::JNIEnv;
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};

static RUNNING: AtomicBool = AtomicBool::new(false);

fn text(env: &mut JNIEnv, value: &JString) -> String {
    env.get_string(value).map(|s| s.into()).unwrap_or_default()
}

fn bytes(env: &mut JNIEnv, value: &JByteArray) -> Vec<u8> {
    env.convert_byte_array(value).unwrap_or_default()
}

fn start_engine(files: String, locale: String, width: i32, height: i32, density: f32) {
    hub::set_screen(width, height, density);
    if RUNNING.swap(true, Relaxed) {
        hub::push(Cmd::Screen { width, height, density });
        return;
    }
    hub::mark_started();
    std::thread::Builder::new()
        .name("skylight".into())
        .spawn(move || {
            boot::prepare(&files, &locale);
            let _ = boot::main();
        })
        .ok();
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_start(
    mut env: JNIEnv, _: JClass, files: JString, locale: JString, width: jint, height: jint, density: jfloat,
) {
    start_engine(text(&mut env, &files), text(&mut env, &locale), width, height, density);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_screen(_: JNIEnv, _: JClass, width: jint, height: jint, density: jfloat) {
    hub::push(Cmd::Screen { width, height, density });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_pointer(
    _: JNIEnv, _: JClass, settings: jboolean, kind: jint, x: jfloat, y: jfloat,
) {
    hub::push(Cmd::Pointer { settings: settings != 0, kind: kind as u8, x, y });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_wheel(
    _: JNIEnv, _: JClass, settings: jboolean, delta: jfloat, sideways: jboolean,
) {
    hub::push(Cmd::Wheel { settings: settings != 0, delta, sideways: sideways != 0 });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_text(_: JNIEnv, _: JClass, settings: jboolean, unit: jint) {
    hub::push(Cmd::Text { settings: settings != 0, unit: unit as u16 });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_key(_: JNIEnv, _: JClass, settings: jboolean, key: jint) {
    hub::push(Cmd::Key { settings: settings != 0, key: key as u32 });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_openSettings(_: JNIEnv, _: JClass) {
    hub::push(Cmd::OpenSettings);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_closeSettings(_: JNIEnv, _: JClass) {
    hub::push(Cmd::CloseSettings);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_frame(env: JNIEnv, _: JClass, settings: jboolean) -> jni::sys::jbyteArray {
    let frame = hub::frame(settings != 0);
    env.byte_array_from_slice(&frame.pixels).map(|a| a.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_pause(_: JNIEnv, _: JClass, on: jboolean) {
    hub::set_paused(on != 0);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_insets(_: JNIEnv, _: JClass, top: jint, bottom: jint) {
    hub::set_insets(top, bottom);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_phone(_: JNIEnv, _: JClass, overlay: jboolean, island: jboolean) {
    hub::set_phone(overlay != 0, island != 0);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_updateNote(mut env: JNIEnv, _: JClass, note: JString) {
    hub::set_update_note(text(&mut env, &note));
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_frameSize(env: JNIEnv, _: JClass, settings: jboolean) -> jni::sys::jintArray {
    let (width, height, gen) = hub::frame_meta(settings != 0);
    let out = env.new_int_array(3).unwrap();
    let _ = env.set_int_array_region(&out, 0, &[width as i32, height as i32, gen as i32]);
    out.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_frameGen(_: JNIEnv, _: JClass, settings: jboolean) -> jlong {
    hub::frame_meta(settings != 0).2 as jlong
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_blit(env: JNIEnv, _: JClass, settings: jboolean, bitmap: JObject) -> jlong {
    crate::android::bitmap::blit(&env, settings != 0, bitmap)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_settingsView(_: JNIEnv, _: JClass, width: jint, height: jint) {
    hub::push(Cmd::SettingsView { width, height });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_back(_: JNIEnv, _: JClass) {
    hub::push(Cmd::Back);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_hit(env: JNIEnv, _: JClass) -> jni::sys::jintArray {
    let (x, y, w, h) = hub::hit();
    let out = env.new_int_array(4).unwrap();
    let _ = env.set_int_array_region(&out, 0, &[x, y, w, h]);
    out.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_typing(_: JNIEnv, _: JClass) -> jboolean {
    hub::typing() as jboolean
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_settingsOpen(_: JNIEnv, _: JClass) -> jboolean {
    hub::settings_open() as jboolean
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_shown(_: JNIEnv, _: JClass) -> jboolean {
    hub::shown() as jboolean
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_actions(env: JNIEnv, _: JClass) -> jstring {
    env.new_string(hub::take_actions()).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_phoneActions(env: JNIEnv, _: JClass) -> jstring {
    env.new_string(hub::take_phone()).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setMedia(
    mut env: JNIEnv, _: JClass, title: JString, artist: JString, app: JString, playing: jboolean, position: jfloat,
    length: jfloat, art: JByteArray, width: jint, height: jint, live: jboolean,
) {
    let pixels = if art.is_null() { vec![] } else { bytes(&mut env, &art) };
    let art = crate::sources::media::from_rgba(pixels, width.max(0) as u32, height.max(0) as u32, 128);
    hub::set_media(MediaNow {
        title: text(&mut env, &title),
        artist: text(&mut env, &artist),
        app: text(&mut env, &app),
        playing: playing != 0,
        position: position as f64,
        length: length as f64,
        art,
        live: live != 0,
    });
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setApps(mut env: JNIEnv, _: JClass, ids: JString, names: JString) {
    let ids = text(&mut env, &ids);
    let names = text(&mut env, &names);
    let apps = ids
        .lines()
        .zip(names.lines())
        .filter(|(id, name)| !id.is_empty() && !name.is_empty())
        .map(|(id, name)| AppEntry { id: id.into(), name: name.into(), icon: hub::app_icon_png(id).unwrap_or_default() })
        .collect();
    hub::set_apps(apps);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setAppIcon(mut env: JNIEnv, _: JClass, id: JString, png: JByteArray) {
    let id = text(&mut env, &id);
    let png = bytes(&mut env, &png);
    let mut apps = hub::apps();
    if let Some(app) = apps.iter_mut().find(|a| a.id == id) {
        app.icon = png;
        hub::set_apps(apps);
    } else {
        let mut apps = apps;
        apps.push(AppEntry { id, name: String::new(), icon: png });
        hub::set_apps(apps);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setBattery(_: JNIEnv, _: JClass, plugged: jboolean, percent: jint, saver: jboolean) {
    hub::set_battery(plugged != 0, percent.clamp(0, 100) as u8, saver != 0);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setVolume(_: JNIEnv, _: JClass, level: jfloat) {
    hub::set_volume(level);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setClipboard(mut env: JNIEnv, _: JClass, text_value: JString) {
    hub::set_clipboard(text(&mut env, &text_value));
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_setCalendar(env: JNIEnv, _: JClass, marks: JIntArray) {
    let len = env.get_array_length(&marks).unwrap_or(0).max(0) as usize;
    let mut raw = vec![0i32; len];
    let _ = env.get_int_array_region(&marks, 0, &mut raw);
    let days = raw.chunks_exact(3).map(|c| (c[0], c[1] as u32, c[2] as u32)).collect();
    hub::set_calendar(days);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_notice(
    mut env: JNIEnv, _: JClass, id: JString, title: JString, body: JString, icon: JByteArray, width: jint, height: jint,
) {
    let pixels = if icon.is_null() { vec![] } else { bytes(&mut env, &icon) };
    let art = crate::sources::media::from_rgba(pixels, width.max(0) as u32, height.max(0) as u32, 64).map(|a| (*a).clone());
    hub::post_notice(text(&mut env, &id), text(&mut env, &title), text(&mut env, &body), art);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_device(mut env: JNIEnv, _: JClass, name: JString, on: jboolean, percent: jint) {
    let level = (percent >= 0).then_some(percent.clamp(0, 100) as u8);
    hub::post_device(text(&mut env, &name), on != 0, level);
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_shelf(mut env: JNIEnv, _: JClass, text_value: JString) {
    hub::post_shelf(text(&mut env, &text_value));
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_Engine_picture(mut env: JNIEnv, _: JClass, path: JString) {
    let path = text(&mut env, &path);
    hub::set_picture((!path.is_empty()).then(|| path.into()));
}

#[allow(dead_code)]
fn _keep(_: JFloatArray) {}
