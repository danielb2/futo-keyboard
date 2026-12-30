#include <algorithm>
#include <atomic>
#include <cctype>
#include <cstring>
#include <fstream>
#include <string>
#include <vector>
#include <unistd.h>
#include <jni.h>
#include "tinyasr.h"
#include "tinylid.h"
#include "defines.h"
#include "jni_common.h"
#include "jni_utils.h"
#include "org_futo_voiceinput_TinyASR.h"

struct TinyASRModelState {
    tinyasr_models *models = nullptr;
    TinylidModel *lid = nullptr;
    std::atomic<int> cancel_flag{0};
};

struct TinyASRWord {
    std::string text;
    bool join = false;
};

static std::string last_error;

static bool readFile(const char *path, std::vector<uint8_t> &output) {
    std::ifstream input(path, std::ios::binary);
    if (!input) return false;
    output.assign(std::istreambuf_iterator<char>(input), std::istreambuf_iterator<char>());
    return !output.empty();
}

static std::string lowercase(std::string value) {
    std::transform(value.begin(), value.end(), value.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    std::replace(value.begin(), value.end(), '_', '-');
    return value;
}

static std::string baseLanguage(const std::string &language) {
    return lowercase(language).substr(0, lowercase(language).find('-'));
}

static bool languageMatches(const std::string &modelLanguage, const std::string &requested) {
    const std::string model = lowercase(modelLanguage);
    const std::string requestedNormalized = lowercase(requested);
    return model == requestedNormalized || baseLanguage(model) == baseLanguage(requestedNormalized);
}

static std::vector<std::string> stringArray(JNIEnv *env, jobjectArray array) {
    std::vector<std::string> result;
    if (array == nullptr) return result;

    const jsize count = env->GetArrayLength(array);
    for (jsize i = 0; i < count; i++) {
        auto *value = static_cast<jstring>(env->GetObjectArrayElement(array, i));
        if (value != nullptr) {
            result.push_back(jstring2string(env, value));
            env->DeleteLocalRef(value);
        }
    }
    return result;
}

static std::vector<std::string> modelLanguages(tinyasr_models *models) {
    std::vector<std::string> result;
    const uint32_t count = tinyasr_lang_count(models);
    for (uint32_t i = 0; i < count; i++) {
        const char *language = tinyasr_lang(models, i);
        if (language != nullptr) result.emplace_back(language);
    }
    return result;
}

static std::string selectLanguage(
        TinyASRModelState *state,
        const float *samples,
        size_t sampleCount,
        const std::vector<std::string> &requested,
        const std::string &preferred) {
    const auto available = modelLanguages(state->models);
    if (available.empty()) return preferred;

    std::vector<std::string> candidates;
    if (requested.size() == 1 && languageMatches(preferred, requested.front())) {
        for (const auto &language : available) {
            if (lowercase(language) == lowercase(preferred)) {
                return language;
            }
        }
    }

    for (const auto &language : available) {
        bool allowed = requested.empty();
        for (const auto &request : requested) {
            if (languageMatches(language, request)) {
                allowed = true;
                break;
            }
        }
        if (allowed) candidates.push_back(language);
    }

    if (candidates.empty()) {
        for (const auto &language : available) {
            if (languageMatches(language, preferred)) {
                candidates.push_back(language);
                break;
            }
        }
    }
    if (candidates.empty()) candidates = available;
    if (candidates.size() == 1) return candidates.front();

    std::string candidateList;
    for (const auto &language : candidates) {
        if (!candidateList.empty()) candidateList += ',';
        candidateList += language;
    }

    if (state->lid != nullptr) {
        char detected[32] = {0};
        float probability = 0.0f;
        if (tinylid_detect(state->lid, samples, sampleCount, candidateList.c_str(), detected,
                           sizeof(detected), &probability) == 1 && detected[0] != '\0') {
            return detected;
        }
    }

    for (const auto &language : available) {
        if (languageMatches(language, preferred)) return language;
    }
    return candidates.front();
}

static bool isBailLanguage(const std::vector<std::string> &bailLanguages, const std::string &language) {
    for (const auto &bail : bailLanguages) {
        if (languageMatches(language, bail)) return true;
    }
    return false;
}

static void appendUtf8(std::string &output, uint32_t codePoint) {
    if (codePoint <= 0x7f) {
        output.push_back(static_cast<char>(codePoint));
    } else if (codePoint <= 0x7ff) {
        output.push_back(static_cast<char>(0xc0 | (codePoint >> 6)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
    } else if (codePoint <= 0xffff) {
        output.push_back(static_cast<char>(0xe0 | (codePoint >> 12)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3f)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
    } else if (codePoint <= 0x10ffff) {
        output.push_back(static_cast<char>(0xf0 | (codePoint >> 18)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 12) & 0x3f)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3f)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
    }
}

static int hexDigit(char c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return c - 'a' + 10;
    if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    return -1;
}

static std::string parseJsonString(const char *&cursor) {
    if (*cursor != '"') return "";
    cursor++;
    std::string output;
    while (*cursor != '\0' && *cursor != '"') {
        if (*cursor != '\\') {
            output.push_back(*cursor++);
            continue;
        }

        cursor++;
        switch (*cursor) {
            case '"': output.push_back('"'); cursor++; break;
            case '\\': output.push_back('\\'); cursor++; break;
            case '/': output.push_back('/'); cursor++; break;
            case 'b': output.push_back('\b'); cursor++; break;
            case 'f': output.push_back('\f'); cursor++; break;
            case 'n': output.push_back('\n'); cursor++; break;
            case 'r': output.push_back('\r'); cursor++; break;
            case 't': output.push_back('\t'); cursor++; break;
            case 'u': {
                uint32_t codePoint = 0;
                for (int i = 0; i < 4; i++) {
                    cursor++;
                    const int digit = hexDigit(*cursor);
                    if (digit < 0) return output;
                    codePoint = (codePoint << 4) | static_cast<uint32_t>(digit);
                }
                cursor++;
                appendUtf8(output, codePoint);
                break;
            }
            default:
                output.push_back(*cursor);
                if (*cursor != '\0') cursor++;
                break;
        }
    }
    if (*cursor == '"') cursor++;
    return output;
}

static std::vector<TinyASRWord> parseWords(const char *json) {
    std::vector<TinyASRWord> words;
    if (json == nullptr) return words;

    const char *cursor = json;
    const char prefix[] = "{\"text\":";
    while (true) {
        const char *start = std::strstr(cursor, prefix);
        if (start == nullptr) break;
        const char *next = std::strstr(start + 1, prefix);
        const char *objectEnd = next != nullptr ? next : start + std::strlen(start);
        const std::string object(start, objectEnd);

        const char *textCursor = start + std::strlen(prefix);
        TinyASRWord word;
        word.text = parseJsonString(textCursor);
        word.join = object.find("\"join\":true") != std::string::npos;
        words.push_back(word);
        cursor = next != nullptr ? next : start + std::strlen(start);
    }
    return words;
}

static void appendWords(std::string &output, const std::vector<TinyASRWord> &words) {
    for (const auto &word : words) {
        if (!output.empty() && !word.join) output.push_back(' ');
        output += word.text;
    }
}

static jlong TinyASR_open(JNIEnv *env, jclass clazz, jstring modelPath, jstring vadPath, jstring lidPath) {
    const std::string asr = jstring2string(env, modelPath);
    const std::string vad = jstring2string(env, vadPath);
    const std::string lid = jstring2string(env, lidPath);
    auto *state = new TinyASRModelState();
    char error[512] = {0};
    last_error.clear();

    state->models = tinyasr_load_file(asr.c_str(), vad.c_str(), error, sizeof(error));
    if (state->models == nullptr) {
        last_error = error[0] == '\0' ? "Could not load TinyASR model" : error;
        AKLOGE("tinyasr_load_file failed: %s", last_error.c_str());
        delete state;
        return 0;
    }

    std::vector<uint8_t> lidBytes;
    std::vector<uint8_t> vadBytes;
    if (!readFile(lid.c_str(), lidBytes) || !readFile(vad.c_str(), vadBytes)) {
        last_error = "Could not read TinyASR language/VAD files";
        AKLOGE("%s", last_error.c_str());
        tinyasr_free(state->models);
        delete state;
        return 0;
    }

    state->lid = tinylid_load(lidBytes.data(), lidBytes.size());
    if (state->lid == nullptr || tinylid_set_vad(state->lid, vadBytes.data(), vadBytes.size()) != 0) {
        last_error = "Could not initialize TinyASR language identification";
        AKLOGE("%s", last_error.c_str());
        if (state->lid != nullptr) tinylid_free(state->lid);
        tinyasr_free(state->models);
        delete state;
        return 0;
    }

    long processors = sysconf(_SC_NPROCESSORS_ONLN);
    uint32_t threads = processors > 0 ? static_cast<uint32_t>(std::min(processors, 4L)) : 1;
    if (threads == 0) threads = 1;
    tinyasr_set_threads(state->models, threads);
    tinylid_set_threads(state->lid, threads);
    return reinterpret_cast<jlong>(state);
}

static jstring TinyASR_infer(
        JNIEnv *env,
        jobject instance,
        jlong handle,
        jfloatArray samplesArray,
        jobjectArray languages,
        jobjectArray bailLanguages,
        jstring preferredLanguage,
        jboolean beamSearch) {
    auto *state = reinterpret_cast<TinyASRModelState *>(handle);
    if (state == nullptr || samplesArray == nullptr) return nullptr;
    state->cancel_flag = 0;

    const jsize sampleCount = env->GetArrayLength(samplesArray);
    jfloat *samples = env->GetFloatArrayElements(samplesArray, nullptr);
    if (samples == nullptr) return nullptr;

    const auto requested = stringArray(env, languages);
    const auto bail = stringArray(env, bailLanguages);
    const std::string preferred = jstring2string(env, preferredLanguage);
    const std::string language = selectLanguage(state, samples, sampleCount, requested, preferred);

    if (isBailLanguage(bail, language)) {
        env->ReleaseFloatArrayElements(samplesArray, samples, JNI_ABORT);
        const std::string result = "<>CANCELLED<> lang=" + language;
        return string2jstring(env, result.c_str());
    }

    char error[512] = {0};
    tinyasr_file *file = tinyasr_file_new(state->models, language.c_str(), beamSearch ? 4 : 1,
                                          error, sizeof(error));
    if (file == nullptr) {
        AKLOGE("tinyasr_file_new failed: %s", error);
        env->ReleaseFloatArrayElements(samplesArray, samples, JNI_ABORT);
        return string2jstring(env, error);
    }

    std::string output;
    const size_t chunkSize = 16000;
    for (size_t offset = 0; offset < static_cast<size_t>(sampleCount); offset += chunkSize) {
        if (state->cancel_flag.load()) break;
        const size_t count = std::min(chunkSize, static_cast<size_t>(sampleCount) - offset);
        tinyasr_file_push(file, samples + offset, count);

        const char *piece;
        while ((piece = tinyasr_file_next(file)) != nullptr) {
            appendWords(output, parseWords(piece));
        }
    }

    if (!state->cancel_flag.load()) {
        tinyasr_file_finish(file);
        const char *piece;
        while ((piece = tinyasr_file_next(file)) != nullptr) {
            appendWords(output, parseWords(piece));
        }
    }

    tinyasr_file_free(file);
    env->ReleaseFloatArrayElements(samplesArray, samples, JNI_ABORT);

    if (state->cancel_flag.load()) output = "<>CANCELLED<> flag";
    return string2jstring(env, output.c_str());
}

static jstring TinyASR_error(JNIEnv *env, jclass clazz) {
    return string2jstring(env, last_error.c_str());
}

static void TinyASR_close(JNIEnv *env, jclass clazz, jlong handle) {
    auto *state = reinterpret_cast<TinyASRModelState *>(handle);
    if (state == nullptr) return;
    if (state->lid != nullptr) tinylid_free(state->lid);
    if (state->models != nullptr) tinyasr_free(state->models);
    delete state;
}

static void TinyASR_cancel(JNIEnv *env, jclass clazz, jlong handle) {
    auto *state = reinterpret_cast<TinyASRModelState *>(handle);
    if (state != nullptr) state->cancel_flag = 1;
}

static const JNINativeMethod sMethods[] = {
        {"openNative", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)J",
         reinterpret_cast<void *>(TinyASR_open)},
        {"inferNative", "(J[F[Ljava/lang/String;[Ljava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;",
         reinterpret_cast<void *>(TinyASR_infer)},
        {"cancelNative", "(J)V", reinterpret_cast<void *>(TinyASR_cancel)},
        {"closeNative", "(J)V", reinterpret_cast<void *>(TinyASR_close)},
        {"errorNative", "()Ljava/lang/String;", reinterpret_cast<void *>(TinyASR_error)}
};

namespace voiceinput {
    int register_TinyASR(JNIEnv *env) {
        const char *const classPath = "org/futo/voiceinput/shared/tinyasr/TinyASR";
        return latinime::registerNativeMethods(env, classPath, sMethods, NELEMS(sMethods));
    }
}
