#include <jni.h>
#include <llama.h>

#include <algorithm>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace {
constexpr int context_size = 2048;
constexpr int batch_size = 64;
constexpr int output_limit = 128;
std::once_flag backend_initialized;
// OfflineModel serializes generation and release. Only weights are shared.
std::unique_ptr<llama_model, decltype(&llama_model_free)> model(nullptr, llama_model_free);

std::string from_bytes(JNIEnv * env, jbyteArray bytes) {
    std::string result(env->GetArrayLength(bytes), '\0');
    env->GetByteArrayRegion(bytes, 0, result.size(), reinterpret_cast<jbyte *>(result.data()));
    return result;
}

jbyteArray to_bytes(JNIEnv * env, const std::string & text) {
    jbyteArray result = env->NewByteArray(text.size());
    if (result != nullptr) {
        env->SetByteArrayRegion(result, 0, text.size(), reinterpret_cast<const jbyte *>(text.data()));
    }
    return result;
}

std::string generate(
    JNIEnv * env, jobject thread, const std::string & path, const std::string & system,
    const std::string & request, const std::string & grammar, int threads
) {
    const jclass thread_class = env->GetObjectClass(thread);
    const jmethodID is_interrupted = env->GetMethodID(thread_class, "isInterrupted", "()Z");
    if (is_interrupted == nullptr) return {};
    const auto cancelled = [&] { return env->CallBooleanMethod(thread, is_interrupted) == JNI_TRUE; };
    if (cancelled()) return {};

    std::call_once(backend_initialized, [] { llama_backend_init(); });
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    if (!model) model.reset(llama_model_load_from_file(path.c_str(), model_params));
    if (!model || cancelled()) return {};

    const char * chat_template = llama_model_chat_template(model.get(), nullptr);
    const llama_chat_message messages[] = {{"system", system.c_str()}, {"user", request.c_str()}};
    const int prompt_bytes = llama_chat_apply_template(chat_template, messages, 2, true, nullptr, 0);
    if (prompt_bytes <= 0) return {};
    std::vector<char> prompt(prompt_bytes + 1);
    if (llama_chat_apply_template(chat_template, messages, 2, true, prompt.data(), prompt.size()) != prompt_bytes) {
        return {};
    }

    const llama_vocab * vocab = llama_model_get_vocab(model.get());
    const int token_count = -llama_tokenize(vocab, prompt.data(), prompt_bytes, nullptr, 0, true, true);
    if (token_count <= 0 || token_count + output_limit > context_size) return {};
    std::vector<llama_token> tokens(token_count);
    if (llama_tokenize(vocab, prompt.data(), prompt_bytes, tokens.data(), tokens.size(), true, true) != token_count) {
        return {};
    }

    llama_context_params params = llama_context_default_params();
    params.n_ctx = context_size;
    params.n_batch = batch_size;
    params.n_ubatch = batch_size;
    params.n_threads = threads;
    params.n_threads_batch = threads;
    std::unique_ptr<llama_context, decltype(&llama_free)> context(
        llama_init_from_model(model.get(), params), llama_free
    );
    if (!context || cancelled()) return {};

    std::unique_ptr<llama_batch_ext, decltype(&llama_batch_ext_free)> batch(
        llama_batch_ext_init(context.get()), llama_batch_ext_free
    );
    if (!batch) return {};
    auto decode = [&](const llama_token * input, int count, llama_pos start, bool output) {
        llama_batch_ext_clear(batch.get());
        for (int i = 0; i < count; ++i) {
            const int index = llama_batch_ext_add_token(batch.get(), 0, input[i]);
            if (index < 0) return false;
            const llama_pos position = start + i;
            llama_batch_ext_set_pos(batch.get(), index, &position);
        }
        llama_batch_ext_set_output_logits(batch.get(), count - 1, output);
        return llama_process(context.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get()) == 0;
    };

    for (int start = 0; start < token_count; start += batch_size) {
        const int count = std::min(batch_size, token_count - start);
        if (cancelled() || !decode(tokens.data() + start, count, start, start + count == token_count)) {
            return {};
        }
    }

    std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(
        llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free
    );
    if (!sampler) return {};
    if (!grammar.empty()) {
        auto * constraint = llama_sampler_init_grammar(vocab, grammar.c_str(), "root");
        if (constraint == nullptr) return {};
        llama_sampler_chain_add(sampler.get(), constraint);
    }
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());

    std::string response;
    std::vector<char> piece(64);
    for (int i = 0; i < output_limit; ++i) {
        if (cancelled()) return {};
        const llama_token token = llama_sampler_sample(sampler.get(), context.get(), -1);
        if (token < 0) return {};
        if (llama_vocab_is_eog(vocab, token)) break;
        int length = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
        if (length < 0) {
            piece.resize(-length);
            length = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
        }
        if (length < 0) return {};
        response.append(piece.data(), length);
        if (i + 1 < output_limit && !decode(&token, 1, token_count + i, true)) return {};
    }
    return response;
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_askquill_app_ai_NativeInference_release(JNIEnv *, jobject) {
    model.reset();
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_askquill_app_ai_NativeInference_generate(
    JNIEnv * env, jobject, jbyteArray path, jbyteArray system, jbyteArray request,
    jbyteArray grammar, jint threads, jobject thread
) {
    try {
        const auto result = generate(
            env, thread, from_bytes(env, path), from_bytes(env, system), from_bytes(env, request),
            from_bytes(env, grammar), threads
        );
        return result.empty() ? nullptr : to_bytes(env, result);
    } catch (const std::exception &) {
        return nullptr;
    }
}
