mod crypto;
mod parsers;

use jni::objects::{JByteArray, JClass, JObjectArray, JString};
use jni::sys::{jboolean, jbyteArray, jint, jobjectArray, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use zeroize::Zeroizing;

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeSha256Hex(
    env: JNIEnv,
    _class: JClass,
    data: JByteArray,
) -> jstring {
    let bytes = match env.convert_byte_array(data) {
        Ok(b) => b,
        Err(_) => return std::ptr::null_mut(),
    };
    let digest = crypto::sha256_hex(&bytes);
    env.new_string(digest)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeHmacSha256(
    env: JNIEnv,
    _class: JClass,
    key: JByteArray,
    data: JByteArray,
) -> jbyteArray {
    let key_bytes = match env.convert_byte_array(key) {
        Ok(b) => Zeroizing::new(b),
        Err(_) => return std::ptr::null_mut(),
    };
    let data_bytes = match env.convert_byte_array(data) {
        Ok(b) => b,
        Err(_) => return std::ptr::null_mut(),
    };
    match crypto::hmac_sha256(&key_bytes, &data_bytes) {
        Ok(out) => env
            .byte_array_from_slice(&out)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativePbkdf2Sha256(
    env: JNIEnv,
    _class: JClass,
    password: JByteArray,
    salt: JByteArray,
    iterations: jint,
    key_len: jint,
) -> jbyteArray {
    if iterations <= 0 || key_len <= 0 || key_len > 4096 {
        return std::ptr::null_mut();
    }
    let pw = match env.convert_byte_array(password) {
        Ok(b) => Zeroizing::new(b),
        Err(_) => return std::ptr::null_mut(),
    };
    let salt_bytes = match env.convert_byte_array(salt) {
        Ok(b) => b,
        Err(_) => return std::ptr::null_mut(),
    };
    match crypto::pbkdf2_hmac_sha256(&pw, &salt_bytes, iterations as u32, key_len as usize) {
        Ok(derived) => env
            .byte_array_from_slice(&derived)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeVerifyPinPbkdf2(
    mut env: JNIEnv,
    _class: JClass,
    pin: JByteArray,
    salt: JByteArray,
    iterations: jint,
    expected_hex: JString,
) -> jboolean {
    if iterations <= 0 {
        return JNI_FALSE;
    }
    let pw = match env.convert_byte_array(pin) {
        Ok(b) => Zeroizing::new(b),
        Err(_) => return JNI_FALSE,
    };
    let salt_bytes = match env.convert_byte_array(salt) {
        Ok(b) => b,
        Err(_) => return JNI_FALSE,
    };
    let expected: String = match env.get_string(&expected_hex) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    if crypto::verify_pin_pbkdf2(&pw, &salt_bytes, iterations as u32, &expected) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeConstantTimeEquals(
    env: JNIEnv,
    _class: JClass,
    a: JByteArray,
    b: JByteArray,
) -> jboolean {
    let ab = match env.convert_byte_array(a) {
        Ok(v) => Zeroizing::new(v),
        Err(_) => return JNI_FALSE,
    };
    let bb = match env.convert_byte_array(b) {
        Ok(v) => Zeroizing::new(v),
        Err(_) => return JNI_FALSE,
    };
    if crypto::constant_time_eq(&ab, &bb) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeParseOpenGraphHtml(
    mut env: JNIEnv,
    _class: JClass,
    html_bytes: JByteArray,
) -> jobjectArray {
    let raw = match env.convert_byte_array(html_bytes) {
        Ok(v) => v,
        Err(_) => return std::ptr::null_mut(),
    };
    let (title, desc, img) = parsers::parse_open_graph_html(&raw);
    let Ok(str_cls) = env.find_class("java/lang/String") else {
        return std::ptr::null_mut();
    };
    let Ok(empty) = env.new_string("") else {
        return std::ptr::null_mut();
    };
    let Ok(arr): Result<JObjectArray, _> = env.new_object_array(3, str_cls, empty) else {
        return std::ptr::null_mut();
    };
    for (idx, val) in [title, desc, img].into_iter().enumerate() {
        if let Ok(js) = env.new_string(val) {
            let _ = env.set_object_array_element(&arr, idx as i32, js);
        }
    }
    arr.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeIsDisallowedHost(
    mut env: JNIEnv,
    _class: JClass,
    host: JString,
) -> jboolean {
    let s: String = match env.get_string(&host) {
        Ok(v) => v.into(),
        Err(_) => return JNI_TRUE,
    };
    if parsers::is_disallowed_host(&s) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeSanitizeFilename(
    mut env: JNIEnv,
    _class: JClass,
    raw: JString,
    max_len: jint,
) -> jstring {
    let s: String = match env.get_string(&raw) {
        Ok(v) => v.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let cleaned = parsers::sanitize_filename(&s, max_len.max(1) as usize);
    env.new_string(cleaned)
        .map(|j| j.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_heimdall_nfcc_security_NativeRustBridge_nativeGunzipBounded(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    max_output_bytes: jint,
) -> jbyteArray {
    if max_output_bytes <= 0 {
        return std::ptr::null_mut();
    }
    let raw = match env.convert_byte_array(input) {
        Ok(v) => v,
        Err(_) => return std::ptr::null_mut(),
    };
    match parsers::gunzip_bounded(&raw, max_output_bytes as usize) {
        Ok(out) => env
            .byte_array_from_slice(&out)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        Err(_) => std::ptr::null_mut(),
    }
}
