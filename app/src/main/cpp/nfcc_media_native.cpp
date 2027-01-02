#include <jni.h>
#include <android/bitmap.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <limits>
#include <memory>
#include <new>
#include <utility>

namespace {

constexpr size_t kMaxIntermediateBytes = 64u * 1024u * 1024u;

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

inline uint8_t clampByte(float v) {
    return static_cast<uint8_t>(std::max(0.0f, std::min(255.0f, v + 0.5f)));
}

void resizeRgbaArea(
    const uint8_t* src, int srcW, int srcH, int srcStride,
    uint8_t* dst, int dstW, int dstH, int dstStride
) {
    const float scaleX = static_cast<float>(srcW) / static_cast<float>(dstW);
    const float scaleY = static_cast<float>(srcH) / static_cast<float>(dstH);

    for (int y = 0; y < dstH; ++y) {
        const float srcY0 = y * scaleY;
        const float srcY1 = (y + 1) * scaleY;
        const int yStart = std::max(0, static_cast<int>(std::floor(srcY0)));
        const int yEnd = std::min(srcH, static_cast<int>(std::ceil(srcY1)));

        uint8_t* dstRow = dst + static_cast<size_t>(y) * static_cast<size_t>(dstStride);
        for (int x = 0; x < dstW; ++x) {
            const float srcX0 = x * scaleX;
            const float srcX1 = (x + 1) * scaleX;
            const int xStart = std::max(0, static_cast<int>(std::floor(srcX0)));
            const int xEnd = std::min(srcW, static_cast<int>(std::ceil(srcX1)));

            float accR = 0.0f, accG = 0.0f, accB = 0.0f, accA = 0.0f, weightSum = 0.0f;
            for (int sy = yStart; sy < yEnd; ++sy) {
                const float wy = std::min(srcY1, static_cast<float>(sy + 1)) -
                                 std::max(srcY0, static_cast<float>(sy));
                if (wy <= 0.0f) continue;
                const uint8_t* srcRow = src + static_cast<size_t>(sy) * static_cast<size_t>(srcStride);
                for (int sx = xStart; sx < xEnd; ++sx) {
                    const float wx = std::min(srcX1, static_cast<float>(sx + 1)) -
                                     std::max(srcX0, static_cast<float>(sx));
                    if (wx <= 0.0f) continue;
                    const float w = wx * wy;
                    const uint8_t* p = srcRow + sx * 4;
                    accR += p[0] * w;
                    accG += p[1] * w;
                    accB += p[2] * w;
                    accA += p[3] * w;
                    weightSum += w;
                }
            }

            uint8_t* out = dstRow + x * 4;
            if (weightSum > 0.0f) {
                const float invW = 1.0f / weightSum;
                out[0] = clampByte(accR * invW);
                out[1] = clampByte(accG * invW);
                out[2] = clampByte(accB * invW);
                out[3] = clampByte(accA * invW);
            } else {
                out[0] = 0; out[1] = 0; out[2] = 0; out[3] = 255;
            }
        }
    }
}

void resizeRgbaBilinear(
    const uint8_t* src, int srcW, int srcH, int srcStride,
    uint8_t* dst, int dstW, int dstH, int dstStride
) {
    const float scaleX = static_cast<float>(srcW) / static_cast<float>(dstW);
    const float scaleY = static_cast<float>(srcH) / static_cast<float>(dstH);

    for (int y = 0; y < dstH; ++y) {
        const float gy = std::max(0.0f, std::min(static_cast<float>(srcH - 1), (y + 0.5f) * scaleY - 0.5f));
        const int y0 = static_cast<int>(std::floor(gy));
        const int y1 = std::min(y0 + 1, srcH - 1);
        const float fy = gy - y0;
        const float iy = 1.0f - fy;

        const uint8_t* row0 = src + static_cast<size_t>(y0) * static_cast<size_t>(srcStride);
        const uint8_t* row1 = src + static_cast<size_t>(y1) * static_cast<size_t>(srcStride);
        uint8_t* dstRow = dst + static_cast<size_t>(y) * static_cast<size_t>(dstStride);

        for (int x = 0; x < dstW; ++x) {
            const float gx = std::max(0.0f, std::min(static_cast<float>(srcW - 1), (x + 0.5f) * scaleX - 0.5f));
            const int x0 = static_cast<int>(std::floor(gx));
            const int x1 = std::min(x0 + 1, srcW - 1);
            const float fx = gx - x0;
            const float ix = 1.0f - fx;

            const uint8_t* p00 = row0 + x0 * 4;
            const uint8_t* p10 = row0 + x1 * 4;
            const uint8_t* p01 = row1 + x0 * 4;
            const uint8_t* p11 = row1 + x1 * 4;

            uint8_t* out = dstRow + x * 4;
            for (int c = 0; c < 4; ++c) {
                const float top = p00[c] * ix + p10[c] * fx;
                const float bot = p01[c] * ix + p11[c] * fx;
                out[c] = clampByte(top * iy + bot * fy);
            }
        }
    }
}

// Iteratively halve with exact area averaging until within 2x of target, then finish with bilinear.
void resizeRgbaHighQuality(
    const uint8_t* src, int srcW, int srcH, int srcStride,
    uint8_t* dst, int dstW, int dstH, int dstStride
) {
    if (srcW == dstW && srcH == dstH) {
        const size_t rowBytes = static_cast<size_t>(dstW) * 4u;
        for (int y = 0; y < dstH; ++y) {
            std::memcpy(dst + static_cast<size_t>(y) * static_cast<size_t>(dstStride),
                        src + static_cast<size_t>(y) * static_cast<size_t>(srcStride),
                        rowBytes);
        }
        return;
    }

    const uint8_t* curPtr = src;
    int curW = srcW;
    int curH = srcH;
    int curStride = srcStride;
    std::unique_ptr<uint8_t[]> curBuf;

    while (curW > dstW * 2 || curH > dstH * 2) {
        const int nextW = (curW > dstW * 2) ? std::max(dstW, curW / 2) : curW;
        const int nextH = (curH > dstH * 2) ? std::max(dstH, curH / 2) : curH;
        const uint64_t nextRowBytes = static_cast<uint64_t>(nextW) * 4u;
        const uint64_t nextTotalBytes = nextRowBytes * static_cast<uint64_t>(nextH);
        if (nextTotalBytes == 0 ||
            nextTotalBytes > kMaxIntermediateBytes ||
            nextRowBytes > static_cast<uint64_t>(std::numeric_limits<int>::max())) {
            break;
        }

        std::unique_ptr<uint8_t[]> nextBuf(new (std::nothrow) uint8_t[static_cast<size_t>(nextTotalBytes)]);
        if (!nextBuf) break;

        const int nextStride = static_cast<int>(nextRowBytes);
        resizeRgbaArea(curPtr, curW, curH, curStride, nextBuf.get(), nextW, nextH, nextStride);
        curBuf = std::move(nextBuf);
        curPtr = curBuf.get();
        curW = nextW;
        curH = nextH;
        curStride = nextStride;
    }

    if (curW > dstW * 2 && curH > dstH * 2) {
        // Fallback when intermediate buffer cap/OOM prevented full halving.
        resizeRgbaArea(curPtr, curW, curH, curStride, dst, dstW, dstH, dstStride);
    } else {
        resizeRgbaBilinear(curPtr, curW, curH, curStride, dst, dstW, dstH, dstStride);
    }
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

    resizeRgbaHighQuality(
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

    const int imgW = static_cast<int>(srcInfo.width), imgH = static_cast<int>(srcInfo.height);
    const int cropX = std::max(0, std::min(static_cast<int>(srcX), imgW - 1));
    const int cropY = std::max(0, std::min(static_cast<int>(srcY), imgH - 1));
    const int cropW = std::min(static_cast<int>(srcW), imgW - cropX);
    const int cropH = std::min(static_cast<int>(srcH), imgH - cropY);
    if (cropW <= 0 || cropH <= 0) return JNI_FALSE;

    void* srcPixels = nullptr;
    void* dstPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, srcBitmap, &srcPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !srcPixels) return JNI_FALSE;
    if (AndroidBitmap_lockPixels(env, dstBitmap, &dstPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !dstPixels) {
        AndroidBitmap_unlockPixels(env, srcBitmap);
        return JNI_FALSE;
    }

    const int dstW = static_cast<int>(dstInfo.width), dstH = static_cast<int>(dstInfo.height);
    const int srcStride = static_cast<int>(srcInfo.stride), dstStride = static_cast<int>(dstInfo.stride);
    const uint8_t* cropOrigin = static_cast<const uint8_t*>(srcPixels) +
                                static_cast<size_t>(cropY) * static_cast<size_t>(srcStride) +
                                static_cast<size_t>(cropX) * 4u;

    resizeRgbaHighQuality(
        cropOrigin, cropW, cropH, srcStride,
        static_cast<uint8_t*>(dstPixels), dstW, dstH, dstStride
    );

    AndroidBitmap_unlockPixels(env, dstBitmap);
    AndroidBitmap_unlockPixels(env, srcBitmap);
    return JNI_TRUE;
}
