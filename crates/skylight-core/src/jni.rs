//! JNI for the Android shell. Every call takes the engine pointer from `create`.

use crate::cards::Need;
use crate::engine::Engine;
use crate::layout::Screen;
use crate::power::Reading;
use crate::state::Kind;
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring};
use jni::JNIEnv;
use std::ptr;

fn engine<'a>(ptr: jlong) -> Option<&'a mut Engine> {
    if ptr == 0 {
        None
    } else {
        Some(unsafe { &mut *(ptr as *mut Engine) })
    }
}

fn text(env: &mut JNIEnv, value: impl AsRef<str>) -> jstring {
    env.new_string(value.as_ref()).map(|s| s.into_raw()).unwrap_or(ptr::null_mut())
}

fn rust_string(env: &mut JNIEnv, value: JString) -> String {
    env.get_string(&value).map(|s| s.into()).unwrap_or_default()
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_create(_env: JNIEnv, _class: JClass) -> jlong {
    Box::into_raw(Box::new(Engine::new())) as jlong
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_destroy(_env: JNIEnv, _class: JClass, ptr: jlong) {
    if ptr != 0 {
        unsafe {
            drop(Box::from_raw(ptr as *mut Engine));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setScreen(
    _env: JNIEnv, _class: JClass, ptr: jlong, width: jfloat, height: jfloat, cut_l: jfloat, cut_t: jfloat,
    cut_r: jfloat, cut_b: jfloat, tablet: jboolean,
) {
    if let Some(e) = engine(ptr) {
        e.set_screen(Screen {
            width, height, cutout_left: cut_l, cutout_top: cut_t, cutout_right: cut_r, cutout_bottom: cut_b,
            tablet: tablet != 0,
        });
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setCardHeight(_env: JNIEnv, _class: JClass, ptr: jlong, height: jfloat) {
    if let Some(e) = engine(ptr) {
        e.set_card_height(height);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_viewForm(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.view().form()).unwrap_or(1)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_viewMain(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).and_then(|e| e.view().main()).map(Kind::as_i).unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_viewBubble(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).and_then(|e| e.view().bubble()).map(Kind::as_i).unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_frameX(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.frame().x).unwrap_or(0.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_frameY(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.frame().y).unwrap_or(0.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_frameW(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.frame().width).unwrap_or(0.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_frameH(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.frame().height).unwrap_or(0.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_applyTheme(_env: JNIEnv, _class: JClass, ptr: jlong, preset: jint) {
    if let Some(e) = engine(ptr) {
        e.apply_theme(preset.max(0) as usize);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeIndex(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.theme.preset as i32).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeName(mut env: JNIEnv, _class: JClass, preset: jint) -> jstring {
    let name = crate::theme::PRESETS.get(preset.max(0) as usize).map(|p| p.name).unwrap_or("Black");
    text(&mut env, name)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeCount(_env: JNIEnv, _class: JClass) -> jint {
    crate::theme::PRESETS.len() as i32
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeFill(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.theme.fill_argb() as i32).unwrap_or(0xFF000000u32 as i32)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeLine(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.theme.line_argb() as i32).unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeInk(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.theme.ink_argb() as i32).unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeRound(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.theme.round as f32).unwrap_or(42.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeCorner(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr)
        .map(|e| match e.theme.corner {
            crate::theme::Corner::Round => 0,
            crate::theme::Corner::Cut => 1,
            crate::theme::Corner::Slash => 2,
        })
        .unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themePen(_env: JNIEnv, _class: JClass, ptr: jlong) -> jfloat {
    engine(ptr).map(|e| e.theme.pen as f32).unwrap_or(1.0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themePaper(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.theme.paper() as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themePicture(mut env: JNIEnv, _class: JClass, ptr: jlong) -> jstring {
    let name = engine(ptr).and_then(|e| e.theme.picture()).unwrap_or("");
    text(&mut env, name)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeSnow(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.theme.snow as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeRibbon(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.theme.ribbon as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_themeAngel(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.theme.angel as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setMusicLive(_env: JNIEnv, _class: JClass, ptr: jlong, live: jboolean) {
    if let Some(e) = engine(ptr) {
        e.set_music_live(live != 0);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setNoticeLive(_env: JNIEnv, _class: JClass, ptr: jlong, live: jboolean) {
    if let Some(e) = engine(ptr) {
        e.set_notice_live(live != 0);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_battery(
    _env: JNIEnv, _class: JClass, ptr: jlong, plugged: jboolean, percent: jint, low: jint,
) -> jint {
    engine(ptr)
        .and_then(|e| e.battery(Reading { plugged: plugged != 0, percent: percent.clamp(0, 100) as u8 }, low.clamp(1, 50) as u8))
        .map(|c| match c {
            crate::power::Change::Plugged(_) => 1,
            crate::power::Change::Unplugged(_) => 2,
            crate::power::Change::Low(_) => 3,
        })
        .unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_deviceAlert(_env: JNIEnv, _class: JClass, ptr: jlong) {
    if let Some(e) = engine(ptr) {
        e.device_alert();
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_alertOver(_env: JNIEnv, _class: JClass, ptr: jlong) {
    if let Some(e) = engine(ptr) {
        e.alert_over();
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setScreenOn(_env: JNIEnv, _class: JClass, ptr: jlong, on: jboolean) {
    if let Some(e) = engine(ptr) {
        e.set_screen_on(on != 0);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_shouldDraw(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.pace().draw as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_pollMs(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.poll().as_millis() as i32).unwrap_or(2000)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_pointerDown(
    _env: JNIEnv, _class: JClass, ptr: jlong, x: jfloat, y: jfloat, now: jlong,
) {
    if let Some(e) = engine(ptr) {
        e.pointer_down(x, y, now as u64);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_pointerMove(_env: JNIEnv, _class: JClass, ptr: jlong, x: jfloat, y: jfloat) {
    if let Some(e) = engine(ptr) {
        e.pointer_move(x, y);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_pointerHold(_env: JNIEnv, _class: JClass, ptr: jlong, now: jlong) -> jint {
    engine(ptr).map(|e| action_i(e.pointer_hold(now as u64))).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_pointerUp(
    _env: JNIEnv, _class: JClass, ptr: jlong, x: jfloat, y: jfloat, under: jint,
) -> jint {
    engine(ptr)
        .map(|e| action_i(e.pointer_up(x, y, Kind::from_i(under))))
        .unwrap_or(0)
}

fn action_i(action: crate::gesture::Action) -> i32 {
    match action {
        crate::gesture::Action::None => 0,
        crate::gesture::Action::Tap => 1,
        crate::gesture::Action::SwipeLeft => 2,
        crate::gesture::Action::SwipeRight => 3,
        crate::gesture::Action::SwipeDown => 4,
        crate::gesture::Action::LongPress => 5,
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_open(_env: JNIEnv, _class: JClass, ptr: jlong, kind: jint) {
    if let (Some(e), Some(kind)) = (engine(ptr), Kind::from_i(kind)) {
        e.state.open(kind);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_close(_env: JNIEnv, _class: JClass, ptr: jlong) {
    if let Some(e) = engine(ptr) {
        e.close();
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusToggle(_env: JNIEnv, _class: JClass, ptr: jlong, now: jlong) {
    if let Some(e) = engine(ptr) {
        e.focus_toggle(now);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusStop(_env: JNIEnv, _class: JClass, ptr: jlong) {
    if let Some(e) = engine(ptr) {
        e.focus_stop();
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusSkip(_env: JNIEnv, _class: JClass, ptr: jlong, now: jlong) {
    if let Some(e) = engine(ptr) {
        e.focus_skip(now);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusTick(_env: JNIEnv, _class: JClass, ptr: jlong, now: jlong) -> jint {
    engine(ptr)
        .and_then(|e| e.focus_tick(now))
        .map(|c| match c {
            crate::focus::Change::Work => 1,
            crate::focus::Change::Break => 2,
        })
        .unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusLeft(_env: JNIEnv, _class: JClass, ptr: jlong, now: jlong) -> jint {
    engine(ptr).map(|e| e.focus.left(now) as i32).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusLive(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.focus.live() as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusResting(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.focus.resting() as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoAdd(mut env: JNIEnv, _class: JClass, ptr: jlong, text_in: JString) -> jboolean {
    let value = rust_string(&mut env, text_in);
    engine(ptr).map(|e| e.todo_add(&value) as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoTick(_env: JNIEnv, _class: JClass, ptr: jlong, at: jint) {
    if let Some(e) = engine(ptr) {
        e.todo_tick(at.max(0) as usize);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoCount(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.todo.tasks.len() as i32).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoLeft(_env: JNIEnv, _class: JClass, ptr: jlong) -> jint {
    engine(ptr).map(|e| e.todo.left() as i32).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoText(mut env: JNIEnv, _class: JClass, ptr: jlong, at: jint) -> jstring {
    let value = engine(ptr)
        .and_then(|e| e.todo.tasks.get(at.max(0) as usize).map(|t| t.text.clone()))
        .unwrap_or_default();
    text(&mut env, value)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoDone(_env: JNIEnv, _class: JClass, ptr: jlong, at: jint) -> jboolean {
    engine(ptr).and_then(|e| e.todo.tasks.get(at.max(0) as usize).map(|t| t.done as jboolean)).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_loadTodo(mut env: JNIEnv, _class: JClass, ptr: jlong, file: JString, today: JString) {
    let file = rust_string(&mut env, file);
    let today = rust_string(&mut env, today);
    if let Some(e) = engine(ptr) {
        e.load_todo(&file, &today);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_saveTodo(mut env: JNIEnv, _class: JClass, ptr: jlong) -> jstring {
    let value = engine(ptr).map(|e| e.save_todo()).unwrap_or_default();
    text(&mut env, value)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setFocusCard(_env: JNIEnv, _class: JClass, ptr: jlong, on: jboolean) {
    if let Some(e) = engine(ptr) {
        e.set_focus_card(on != 0);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_setTodoCard(_env: JNIEnv, _class: JClass, ptr: jlong, on: jboolean) {
    if let Some(e) = engine(ptr) {
        e.set_todo_card(on != 0);
    }
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_focusCardOn(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.focus_card as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_todoCardOn(_env: JNIEnv, _class: JClass, ptr: jlong) -> jboolean {
    engine(ptr).map(|e| e.todo_card as jboolean).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_app_skylight_NativeCore_needFor(_env: JNIEnv, _class: JClass, kind: jint) -> jint {
    Kind::from_i(kind).and_then(crate::cards::need).map(Need::as_i).unwrap_or(-1)
}
