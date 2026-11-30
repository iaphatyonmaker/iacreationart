#include <jni.h>
#include <android/log.h>

#include <atomic>
#include <cstdint>
#include <string>
#include <vector>

#include "llama.h"

#define TAG "llama-android"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static void app_log_callback(ggml_log_level level, const char * text, void * /*user_data*/) {
    if (level == GGML_LOG_LEVEL_ERROR) {
        LOGE("%s", text);
    } else {
        LOGI("%s", text);
    }
}

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    llama_sampler * smpl = nullptr;
    std::atomic<bool> stop{false};
};

static size_t utf8_complete_len(const std::string & s) {
    if (s.empty()) return 0;
    size_t i = s.size();
    int cont = 0;
    while (i > 0 && (static_cast<unsigned char>(s[i - 1]) & 0xC0) == 0x80) {
        --i;
        ++cont;
        if (cont >= 3) break;
    }
    if (i == 0) return s.size();
    const unsigned char lead = static_cast<unsigned char>(s[i - 1]);
    if ((lead & 0x80) == 0x00) return s.size();
    int need;
    if ((lead & 0xE0) == 0xC0) need = 1;
    else if ((lead & 0xF0) == 0xE0) need = 2;
    else if ((lead & 0xF8) == 0xF0) need = 3;
    else return s.size();
    if (cont < need) return i - 1;
    return s.size();
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_iacreationart_deepseeklocal_engine_Llm_loadModel(
        JNIEnv * env, jobject /*thiz*/, jstring model_path, jint n_ctx, jint n_threads) {
    llama_log_set(app_log_callback, nullptr);

    const char * path = env->GetStringUTFChars(model_path, nullptr);
    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    llama_model * model = llama_model_load_from_file(path, mparams);
    env->ReleaseStringUTFChars(model_path, path);

    if (!model) {
        LOGE("No se pudo cargar el modelo");
        return 0;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = (uint32_t) n_ctx;
    cparams.n_batch = 512;
    cparams.n_ubatch = 512;
    cparams.n_threads = (int32_t) n_threads;
    cparams.n_threads_batch = (int32_t) n_threads;
    cparams.type_k = GGML_TYPE_F16;
    cparams.type_v = GGML_TYPE_F16;

    llama_context * ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        llama_model_free(model);
        LOGE("No se pudo crear el contexto");
        return 0;
    }

    llama_sampler_chain_params sparams = llama_sampler_chain_default_params();
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(50));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.95f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    auto * handle = new LlamaHandle{model, ctx, smpl, {}};
    LOGI("Modelo cargado, contexto=%d, hilos=%d", n_ctx, n_threads);
    return (jlong)(intptr_t) handle;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_iacreationart_deepseeklocal_engine_Llm_sendPrompt(
        JNIEnv * env, jobject /*thiz*/, jlong handle_ptr, jstring prompt, jobject callback) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->model || !handle->ctx) return JNI_FALSE;
    handle->stop = false;

    const llama_vocab * vocab = llama_model_get_vocab(handle->model);

    const char * text = env->GetStringUTFChars(prompt, nullptr);
    std::string prompt_text(text);
    env->ReleaseStringUTFChars(prompt, text);

    std::vector<llama_token> tokens(prompt_text.size() + 8);
    int32_t n_prompt = llama_tokenize(vocab, prompt_text.data(),
            (int32_t) prompt_text.size(), tokens.data(), (int32_t) tokens.size(), false, true);
    if (n_prompt < 0) {
        tokens.resize((size_t)(-n_prompt));
        n_prompt = llama_tokenize(vocab, prompt_text.data(),
                (int32_t) prompt_text.size(), tokens.data(), (int32_t) tokens.size(), false, true);
    }
    if (n_prompt <= 0) {
        LOGE("No se pudo tokenizar el prompt");
        return JNI_FALSE;
    }

    const uint32_t n_ctx = llama_n_ctx(handle->ctx);
    if (n_prompt > (int32_t) n_ctx - 32) {
        int32_t drop = n_prompt - (int32_t) n_ctx + 512;
        tokens.erase(tokens.begin(), tokens.begin() + drop);
        n_prompt -= drop;
        LOGI("Prompt truncado a %d tokens", n_prompt);
    }

    jmethodID on_token = env->GetMethodID(env->GetObjectClass(callback), "onToken",
            "(Ljava/lang/String;)V");

    llama_memory_clear(llama_get_memory(handle->ctx), true);
    llama_sampler_reset(handle->smpl);

    std::vector<llama_token> generated;
    std::string emitted;

    llama_batch batch = llama_batch_get_one(tokens.data(), n_prompt);

    while (!handle->stop) {
        const int rc = llama_decode(handle->ctx, batch);
        if (rc != 0) {
            LOGE("llama_decode rc=%d", rc);
            return JNI_FALSE;
        }

        const llama_token id = llama_sampler_sample(handle->smpl, handle->ctx, -1);
        if (llama_vocab_is_eog(vocab, id)) break;

        generated.push_back(id);

        std::vector<char> buf(generated.size() * 8 + 512);
        const int32_t n = llama_detokenize(vocab, generated.data(),
                (int32_t) generated.size(), buf.data(), (int32_t) buf.size());
        if (n > 0) {
            std::string cur(buf.data(), (size_t) n);
            if (cur.size() > emitted.size()) {
                const size_t ok = utf8_complete_len(cur);
                if (ok > emitted.size()) {
                    const std::string piece = cur.substr(emitted.size(), ok - emitted.size());
                    emitted = cur.substr(0, ok);
                    if (!piece.empty()) {
                        jstring jpiece = env->NewStringUTF(piece.c_str());
                        env->CallVoidMethod(callback, on_token, jpiece);
                        env->DeleteLocalRef(jpiece);
                    }
                }
            }
        }

        if (n_prompt + (int32_t) generated.size() >= (int32_t) n_ctx - 8) break;
        batch = llama_batch_get_one(&id, 1);
    }

    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_iacreationart_deepseeklocal_engine_Llm_stopGeneration(
        JNIEnv * /*env*/, jobject /*thiz*/, jlong handle_ptr) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (handle) handle->stop = true;
}

extern "C" JNIEXPORT void JNICALL
Java_com_iacreationart_deepseeklocal_engine_Llm_freeModel(
        JNIEnv * /*env*/, jobject /*thiz*/, jlong handle_ptr) {
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle) return;
    handle->stop = true;
    if (handle->ctx) llama_free(handle->ctx);
    if (handle->smpl) llama_sampler_free(handle->smpl);
    if (handle->model) llama_model_free(handle->model);
    delete handle;
}
