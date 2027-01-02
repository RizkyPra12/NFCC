#include <jni.h>
#include <android/bitmap.h>

#include <cstdint>
#include <limits>

#include "../../../../native/cpp/nfcc_media_core.hpp"

namespace {

inline bool isValidBitmapInfo(const AndroidBitmapInfo& info) {
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        info.width == 0 || info.height == 0 ||
        info.width > static_cast<uint32_t>(std::numeric_limits<int>::max()) ||
        info.height > static_cast<uint32_t>(std::numeric_limits<int>::max()) ||
        info.stride > static_cast<uint32_t>(std::numeric_limits<int>::max())) {
        return false;
    }
    return static_cast<uint64_t>(info.stride) >= static_cast<uint64_t>(info.width) * 4u;
}

} // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_heimdall_nfcc_core_NativeMediaBridge_nativeResizeRgbaBitmap(
    JNIEnv* env, jclass, jobject srcBitmap, jobject dstBitmap
) {
    if (!srcBitmap || !dstBitmap) return JNI_FALSE;
    AndroidBitmapInfo srcInfo{}, dstInfo{};
    if (AndroidBitmap_getInfo(env, srcBitmap, &srcInfo) != ANDROID_BITMAP_RESULT_SUCCESS ||
        AndroidBitmap_getInfo(env, dstBitmap, &dstInfo) != ANDROID_BITMAP_RESULT_SUCCESS) return JNI_FALSE;
    if (!isValidBitmapInfo(srcInfo) || !isValidBitmapInfo(dstInfo)) return JNI_FALSE;

    void* srcPixels = nullptr;
    void* dstPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, srcBitmap, &srcPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !srcPixels) return JNI_FALSE;
    if (AndroidBitmap_lockPixels(env, dstBitmap, &dstPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !dstPixels) {
        AndroidBitmap_unlockPixels(env, srcBitmap);
        return JNI_FALSE;
    }

    nfcc::media::resizeRgbaHighQuality(
        static_cast<const uint8_t*>(srcPixels),
        static_cast<int>(srcInfo.width),
        static_cast<int>(srcInfo.height),
        static_cast<int>(srcInfo.stride),
        static_cast<uint8_t*>(dstPixels),
        static_cast<int>(dstInfo.width),
        static_cast<int>(dstInfo.height),
        static_cast<int>(dstInfo.stride)
    );

    AndroidBitmap_unlockPixels(env, dstBitmap);
    AndroidBitmap_unlockPixels(env, srcBitmap);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_heimdall_nfcc_core_NativeMediaBridge_nativeCropResizeRgbaBitmap(
    JNIEnv* env, jclass, jobject srcBitmap, jobject dstBitmap,
    jint srcX, jint srcY, jint srcW, jint srcH
) {
    if (!srcBitmap || !dstBitmap || srcW <= 0 || srcH <= 0) return JNI_FALSE;
    AndroidBitmapInfo srcInfo{}, dstInfo{};
    if (AndroidBitmap_getInfo(env, srcBitmap, &srcInfo) != ANDROID_BITMAP_RESULT_SUCCESS ||
        AndroidBitmap_getInfo(env, dstBitmap, &dstInfo) != ANDROID_BITMAP_RESULT_SUCCESS) return JNI_FALSE;
    if (!isValidBitmapInfo(srcInfo) || !isValidBitmapInfo(dstInfo)) return JNI_FALSE;

    void* srcPixels = nullptr;
    void* dstPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, srcBitmap, &srcPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !srcPixels) return JNI_FALSE;
    if (AndroidBitmap_lockPixels(env, dstBitmap, &dstPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !dstPixels) {
        AndroidBitmap_unlockPixels(env, srcBitmap);
        return JNI_FALSE;
    }

    const bool ok = nfcc::media::cropResizeRgba(
        static_cast<const uint8_t*>(srcPixels),
        static_cast<int>(srcInfo.width),
        static_cast<int>(srcInfo.height),
        static_cast<int>(srcInfo.stride),
        static_cast<uint8_t*>(dstPixels),
        static_cast<int>(dstInfo.width),
        static_cast<int>(dstInfo.height),
        static_cast<int>(dstInfo.stride),
        static_cast<int>(srcX),
        static_cast<int>(srcY),
        static_cast<int>(srcW),
        static_cast<int>(srcH)
    );

    AndroidBitmap_unlockPixels(env, dstBitmap);
    AndroidBitmap_unlockPixels(env, srcBitmap);
    return ok ? JNI_TRUE : JNI_FALSE;
}
