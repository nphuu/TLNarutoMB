#include <jni.h>
#include <android/bitmap.h>
#include <mutex>
#include <string>

#include "core_engine.hpp"

namespace {

std::mutex gMutex;
naruto::FrameChangeDetector gDetector;
naruto::TranslatorEngine gTranslator(160);

std::string bytesToString(JNIEnv* env, jbyteArray arr) {
    if (!arr) return {};
    const jsize len = env->GetArrayLength(arr);
    if (len <= 0) return {};
    std::string out(static_cast<size_t>(len), '\0');
    env->GetByteArrayRegion(arr, 0, len, reinterpret_cast<jbyte*>(&out[0]));
    return out;
}

jbyteArray stringToBytes(JNIEnv* env, const std::string& s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    if (!arr) return nullptr;
    if (!s.empty()) {
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
    }
    return arr;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_narutotrans_app_NativeEngine_nativeShouldTrigger(
    JNIEnv* env,
    jclass /*clazz*/,
    jobject planeBuffer,
    jint bufW,
    jint bufH,
    jint rowStride,
    jint pixelStride,
    jint cropX,
    jint cropY,
    jint cropW,
    jint cropH
) {
    if (!planeBuffer) return JNI_FALSE;
    const auto* src = static_cast<const uint8_t*>(env->GetDirectBufferAddress(planeBuffer));
    const jlong cap = env->GetDirectBufferCapacity(planeBuffer);
    if (!src || cap <= 0) return JNI_FALSE;

    std::lock_guard<std::mutex> lock(gMutex);
    const naruto::Rect crop{cropX, cropY, cropW, cropH};
    return gDetector.shouldTriggerOcr(
        src, static_cast<size_t>(cap), bufW, bufH, rowStride, pixelStride, crop
    ) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_narutotrans_app_NativeEngine_nativeCropIntoBitmap(
    JNIEnv* env,
    jclass /*clazz*/,
    jobject planeBuffer,
    jint bufW,
    jint bufH,
    jint rowStride,
    jint pixelStride,
    jint cropX,
    jint cropY,
    jobject outBitmap
) {
    if (!planeBuffer || !outBitmap) return JNI_FALSE;
    const auto* src = static_cast<const uint8_t*>(env->GetDirectBufferAddress(planeBuffer));
    const jlong cap = env->GetDirectBufferCapacity(planeBuffer);
    if (!src || cap <= 0) return JNI_FALSE;

    AndroidBitmapInfo info{};
    if (AndroidBitmap_getInfo(env, outBitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || info.width == 0 || info.height == 0) {
        return JNI_FALSE;
    }

    void* dstPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, outBitmap, &dstPixels) != ANDROID_BITMAP_RESULT_SUCCESS || !dstPixels) {
        return JNI_FALSE;
    }

    const naruto::Rect crop{
        cropX,
        cropY,
        static_cast<int>(info.width),
        static_cast<int>(info.height)
    };
    const bool ok = naruto::cropRgbaBuffer(
        src,
        static_cast<size_t>(cap),
        bufW,
        bufH,
        rowStride,
        pixelStride,
        crop,
        static_cast<uint8_t*>(dstPixels),
        static_cast<int>(info.stride)
    );

    AndroidBitmap_unlockPixels(env, outBitmap);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_narutotrans_app_NativeEngine_nativeForceTrigger(JNIEnv* /*env*/, jclass /*clazz*/) {
    std::lock_guard<std::mutex> lock(gMutex);
    gDetector.forceNext();
}

JNIEXPORT void JNICALL
Java_com_narutotrans_app_NativeEngine_nativeReset(JNIEnv* /*env*/, jclass /*clazz*/) {
    std::lock_guard<std::mutex> lock(gMutex);
    gDetector.reset();
    gTranslator.clearContext();
}

JNIEXPORT jobjectArray JNICALL
Java_com_narutotrans_app_NativeEngine_nativePrepareTranslation(
    JNIEnv* env,
    jclass /*clazz*/,
    jbyteArray ocrUtf8,
    jbyteArray modelUtf8,
    jboolean force
) {
    const std::string rawOcr = bytesToString(env, ocrUtf8);
    const std::string model = bytesToString(env, modelUtf8);

    naruto::TranslatePlan plan;
    {
        std::lock_guard<std::mutex> lock(gMutex);
        plan = gTranslator.prepare(rawOcr, model, force == JNI_TRUE);
    }

    jclass byteArrCls = env->FindClass("[B");
    jobjectArray result = env->NewObjectArray(3, byteArrCls, nullptr);
    if (!result) return nullptr;

    std::string actionStr(1, static_cast<char>(static_cast<int>(plan.action)));
    const std::string& third = (plan.action == naruto::PlanAction::HIT_LOCAL) ? plan.localVi : plan.requestJson;

    env->SetObjectArrayElement(result, 0, stringToBytes(env, actionStr));
    env->SetObjectArrayElement(result, 1, stringToBytes(env, plan.normalizedZh));
    env->SetObjectArrayElement(result, 2, stringToBytes(env, third));
    return result;
}

JNIEXPORT jbyteArray JNICALL
Java_com_narutotrans_app_NativeEngine_nativeCommitApiResponse(
    JNIEnv* env,
    jclass /*clazz*/,
    jbyteArray normalizedZhUtf8,
    jint httpCode,
    jbyteArray responseUtf8
) {
    const std::string zh = bytesToString(env, normalizedZhUtf8);
    const std::string body = bytesToString(env, responseUtf8);

    bool ok = false;
    std::string vi;
    {
        std::lock_guard<std::mutex> lock(gMutex);
        vi = gTranslator.commitApiResponse(zh, static_cast<int>(httpCode), body, ok);
    }

    std::string packed;
    packed.reserve(vi.size() + 1);
    packed.push_back(ok ? '\x01' : '\x00');
    packed += vi;
    return stringToBytes(env, packed);
}

} // extern "C"
