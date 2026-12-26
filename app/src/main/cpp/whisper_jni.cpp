#include <jni.h>
#include <android/log.h>
#include <string>
#include <sstream>
#include <vector>
#include <cstring>
#include "whisper.h"

#define TAG "WhisperJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::string escape_json(const char* input) {
    if (!input) return "";
    std::ostringstream oss;
    for (const char* p = input; *p != '\0'; ++p) {
        unsigned char c = static_cast<unsigned char>(*p);
        switch (c) {
            case '"':  oss << "\\\""; break;
            case '\\': oss << "\\\\"; break;
            case '\b': oss << "\\b";  break;
            case '\f': oss << "\\f";  break;
            case '\n': oss << "\\n";  break;
            case '\r': oss << "\\r";  break;
            case '\t': oss << "\\t";  break;
            default:
                if (c < 0x20) {
                    char buf[8];
                    snprintf(buf, sizeof(buf), "\\u%04x", c);
                    oss << buf;
                } else {
                    oss << static_cast<char>(c);
                }
        }
    }
    return oss.str();
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_samir_aivideostudio_whisper_WhisperNative_initContext(
        JNIEnv* env,
        jobject /* thiz */,
        jstring modelPathStr) {
    const char* modelPath = env->GetStringUTFChars(modelPathStr, nullptr);
    if (!modelPath) return 0;

    LOGI("Loading whisper model from: %s", modelPath);
    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    struct whisper_context* ctx = whisper_init_from_file_with_params(modelPath, cparams);
    env->ReleaseStringUTFChars(modelPathStr, modelPath);

    if (!ctx) {
        LOGE("Failed to initialize whisper context");
        return 0;
    }
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
Java_com_samir_aivideostudio_whisper_WhisperNative_freeContext(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong contextPtr) {
    if (contextPtr != 0) {
        auto* ctx = reinterpret_cast<struct whisper_context*>(contextPtr);
        whisper_free(ctx);
        LOGI("Freed whisper context");
    }
}

JNIEXPORT jstring JNICALL
Java_com_samir_aivideostudio_whisper_WhisperNative_getSystemInfo(
        JNIEnv* env,
        jobject /* thiz */) {
    const char* info = whisper_print_system_info();
    return env->NewStringUTF(info ? info : "whisper.cpp");
}

JNIEXPORT jstring JNICALL
Java_com_samir_aivideostudio_whisper_WhisperNative_fullTranscribe(
        JNIEnv* env,
        jobject /* thiz */,
        jlong contextPtr,
        jint numThreads,
        jfloatArray audioData,
        jstring languageStr) {
    if (contextPtr == 0 || audioData == nullptr) {
        return env->NewStringUTF("{\"error\":\"invalid_context_or_audio\",\"segments\":[]}");
    }

    auto* ctx = reinterpret_cast<struct whisper_context*>(contextPtr);
    jsize audioLen = env->GetArrayLength(audioData);
    jfloat* audioElements = env->GetFloatArrayElements(audioData, nullptr);

    const char* langC = languageStr ? env->GetStringUTFChars(languageStr, nullptr) : nullptr;
    std::string lang = (langC && strlen(langC) > 0) ? std::string(langC) : "auto";
    if (langC) env->ReleaseStringUTFChars(languageStr, langC);

    struct whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = numThreads > 0 ? numThreads : 4;
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = true;
    params.print_special = false;
    params.translate = false;
    params.token_timestamps = true;
    params.max_len = 0;
    params.split_on_word = true;

    if (lang == "auto") {
        params.language = nullptr;
        params.detect_language = false;
    } else {
        params.language = lang.c_str();
    }

    LOGI("Running whisper_full with %d samples, %d threads, lang=%s",
         audioLen, params.n_threads, lang.c_str());

    int rc = whisper_full(ctx, params, audioElements, audioLen);
    env->ReleaseFloatArrayElements(audioData, audioElements, JNI_ABORT);

    if (rc != 0) {
        LOGE("whisper_full failed with code %d", rc);
        return env->NewStringUTF("{\"error\":\"transcribe_failed\",\"segments\":[]}");
    }

    int langId = whisper_full_lang_id(ctx);
    const char* detectedLang = (langId >= 0) ? whisper_lang_str(langId) : lang.c_str();

    std::ostringstream json;
    json << "{\"language\":\"" << escape_json(detectedLang ? detectedLang : "ar") << "\",\"segments\":[";

    int nSegments = whisper_full_n_segments(ctx);
    for (int i = 0; i < nSegments; ++i) {
        if (i > 0) json << ",";
        int64_t t0 = whisper_full_get_segment_t0(ctx, i) * 10; // ms
        int64_t t1 = whisper_full_get_segment_t1(ctx, i) * 10; // ms
        const char* segText = whisper_full_get_segment_text(ctx, i);

        json << "{\"startMs\":" << t0
             << ",\"endMs\":" << t1
             << ",\"text\":\"" << escape_json(segText) << "\",\"tokens\":[";

        int nTokens = whisper_full_n_tokens(ctx, i);
        bool firstTok = true;
        for (int j = 0; j < nTokens; ++j) {
            whisper_token_data tok = whisper_full_get_token_data(ctx, i, j);
            const char* tokText = whisper_full_get_token_text(ctx, i, j);
            if (!tokText || tokText[0] == '[' || tokText[0] == '<') continue;
            if (!firstTok) json << ",";
            firstTok = false;
            json << "{\"text\":\"" << escape_json(tokText)
                 << "\",\"startMs\":" << (tok.t0 * 10)
                 << ",\"endMs\":" << (tok.t1 * 10)
                 << ",\"p\":" << tok.p << "}";
        }
        json << "]}";
    }
    json << "]}";

    return env->NewStringUTF(json.str().c_str());
}

} // extern "C"
