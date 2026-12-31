#include <jni.h>
#include <string>
#include <fstream>
#include <cstdint>
#include <android/log.h>

#ifdef HAS_SD_CPP
#include "stable-diffusion.h"
#endif

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "GGUFStudio", __VA_ARGS__)

static bool verify_gguf_header(const char* path, uint32_t& out_version, uint64_t& out_tensors) {
    std::ifstream f(path, std::ios::binary);
    if (!f.is_open()) return false;
    char magic[4] = {0};
    f.read(magic, 4);
    if (magic[0] != 'G' || magic[1] != 'G' || magic[2] != 'U' || magic[3] != 'F') {
        return false;
    }
    f.read(reinterpret_cast<char*>(&out_version), 4);
    f.read(reinterpret_cast<char*>(&out_tensors), 8);
    return f.good();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_skincode_ggufstudio_GgufEngine_nativeInspectGguf(
        JNIEnv* env, jobject /* thiz */, jstring jpath) {
    const char* path = env->GetStringUTFChars(jpath, nullptr);
    uint32_t ver = 0;
    uint64_t tensors = 0;
    bool ok = verify_gguf_header(path, ver, tensors);
    env->ReleaseStringUTFChars(jpath, path);

    if (!ok) {
        return env->NewStringUTF("INVALID: Header bukan file GGUF yang valid.");
    }
    std::string msg = "VALID GGUF v" + std::to_string(ver) + " | tensors: " + std::to_string(tensors);
#ifdef HAS_SD_CPP
    msg += " | Engine: stable-diffusion.cpp AKTIF";
#else
    msg += " | Engine: STUB (clone stable-diffusion.cpp ke third_party/ lalu rebuild)";
#endif
    return env->NewStringUTF(msg.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_skincode_ggufstudio_GgufEngine_nativeGenerateImage(
        JNIEnv* env, jobject /* thiz */,
        jstring jmodelPath,
        jstring jprompt,
        jstring joutPath,
        jint width,
        jint height,
        jint steps,
        jboolean lowRamVae) {
    const char* modelPath = env->GetStringUTFChars(jmodelPath, nullptr);
    const char* prompt = env->GetStringUTFChars(jprompt, nullptr);
    const char* outPath = env->GetStringUTFChars(joutPath, nullptr);

    std::string result;
#ifdef HAS_SD_CPP
    LOGI("Loading GGUF: %s (%dx%d, steps=%d, lowRamVae=%d)", modelPath, width, height, steps, lowRamVae);
    sd_ctx_params_t ctx_params;
    sd_ctx_params_init(&ctx_params);
    ctx_params.model_path = modelPath;
    ctx_params.vae_tiling = (lowRamVae == JNI_TRUE);
    ctx_params.n_threads = 4;

    sd_ctx_t* ctx = new_sd_ctx(&ctx_params);
    if (!ctx) {
        result = "ERROR: Gagal memuat model GGUF (cek RAM perangkat & kompatibilitas file).";
    } else {
        sd_img_gen_params_t gen_params;
        sd_img_gen_params_init(&gen_params);
        gen_params.prompt = prompt;
        gen_params.width = width;
        gen_params.height = height;
        gen_params.sample_params.sample_steps = steps;
        gen_params.sample_params.guidance.txt_cfg = 1.0f;

        sd_image_t* imgs = generate_image(ctx, &gen_params);
        if (imgs && imgs[0].data) {
            // Simpan raw RGB ke path output (stbi_write_png dihandle di project jika tersedia)
            std::ofstream out(outPath, std::ios::binary);
            out.write(reinterpret_cast<const char*>(imgs[0].data),
                      static_cast<std::streamsize>(imgs[0].width) * imgs[0].height * imgs[0].channel);
            free(imgs[0].data);
            free(imgs);
            result = "OK:" + std::string(outPath);
        } else {
            result = "ERROR: Inferensi gagal mengembalikan gambar.";
        }
        free_sd_ctx(ctx);
    }
#else
    (void)modelPath; (void)prompt; (void)outPath; (void)width; (void)height; (void)steps; (void)lowRamVae;
    result = "STUB: Engine native stable-diffusion.cpp belum disertakan. Lihat BUILD_GUIDE.md untuk mengaktifkan inferensi nyata.";
#endif

    env->ReleaseStringUTFChars(jmodelPath, modelPath);
    env->ReleaseStringUTFChars(jprompt, prompt);
    env->ReleaseStringUTFChars(joutPath, outPath);
    return env->NewStringUTF(result.c_str());
}
