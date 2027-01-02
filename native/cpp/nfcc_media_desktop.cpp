#include <jni.h>

#include <cstdint>

#include "nfcc_media_core.hpp"

namespace {

inline bool hasSufficientBytes(jsize len, int width, int height, int stride) {
    if (len < 0 || !nfcc::media::isValidRgbaParams(width, height, stride)) return false;
    const uint64_t required = static_cast<uint64_t>(height) * static_cast<uint64_t>(stride);
    return static_cast<uint64_t>(len) >= required;
}

} // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_heimdall_nfcc_core_NativeMediaBridge_nativeResizeRgbaBuffer(
    JNIEnv* env, jclass,
    jbyteArray srcArray, jint srcW, jint srcH, jint srcStride,
    jbyteArray dstArray, jint dstW, jint dstH, jint dstStride
) {
    if (!srcArray || !dstArray) return JNI_FALSE;
    const jsize srcLen = env->GetArrayLength(srcArray);
    const jsize dstLen = env->GetArrayLength(dstArray);
    if (!hasSufficientBytes(srcLen, srcW, srcH, srcStride) ||
        !hasSufficientBytes(dstLen, dstW, dstH, dstStride)) {
        return JNI_FALSE;
    }

    jbyte* srcBytes = env->GetByteArrayElements(srcArray, nullptr);
    if (!srcBytes) return JNI_FALSE;
    jbyte* dstBytes = env->GetByteArrayElements(dstArray, nullptr);
    if (!dstBytes) {
        env->ReleaseByteArrayElements(srcArray, srcBytes, JNI_ABORT);
        return JNI_FALSE;
    }

    nfcc::media::resizeRgbaHighQuality(
        reinterpret_cast<const uint8_t*>(srcBytes), srcW, srcH, srcStride,
        reinterpret_cast<uint8_t*>(dstBytes), dstW, dstH, dstStride
    );

    env->ReleaseByteArrayElements(dstArray, dstBytes, 0);
    env->ReleaseByteArrayElements(srcArray, srcBytes, JNI_ABORT);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_heimdall_nfcc_core_NativeMediaBridge_nativeCropResizeRgbaBuffer(
    JNIEnv* env, jclass,
    jbyteArray srcArray, jint imgW, jint imgH, jint srcStride,
    jbyteArray dstArray, jint dstW, jint dstH, jint dstStride,
    jint srcX, jint srcY, jint srcW, jint srcH
) {
    if (!srcArray || !dstArray) return JNI_FALSE;
    const jsize srcLen = env->GetArrayLength(srcArray);
    const jsize dstLen = env->GetArrayLength(dstArray);
    if (!hasSufficientBytes(srcLen, imgW, imgH, srcStride) ||
        !hasSufficientBytes(dstLen, dstW, dstH, dstStride)) {
        return JNI_FALSE;
    }

    jbyte* srcBytes = env->GetByteArrayElements(srcArray, nullptr);
    if (!srcBytes) return JNI_FALSE;
    jbyte* dstBytes = env->GetByteArrayElements(dstArray, nullptr);
    if (!dstBytes) {
        env->ReleaseByteArrayElements(srcArray, srcBytes, JNI_ABORT);
        return JNI_FALSE;
    }

    const bool ok = nfcc::media::cropResizeRgba(
        reinterpret_cast<const uint8_t*>(srcBytes), imgW, imgH, srcStride,
        reinterpret_cast<uint8_t*>(dstBytes), dstW, dstH, dstStride,
        srcX, srcY, srcW, srcH
    );

    env->ReleaseByteArrayElements(dstArray, dstBytes, ok ? 0 : JNI_ABORT);
    env->ReleaseByteArrayElements(srcArray, srcBytes, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}
