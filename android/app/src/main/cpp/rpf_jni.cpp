#include "rpf_core.hpp"
#include <jni.h>
#include <stdexcept>

extern "C" JNIEXPORT jstring JNICALL
Java_com_postlain_gtavintelligence_NativeRpf_inspectFd(
        JNIEnv* env, jclass, jint fd, jlong bytes) {
    if (fd < 0 || bytes < 0) {
        jclass io = env->FindClass("java/io/IOException");
        env->ThrowNew(io, "Invalid SAF file descriptor or size");
        return nullptr;
    }
    try {
        gtav::FdReader reader(fd);
        auto result = gtav::inspect(reader, static_cast<uint64_t>(bytes));
        const std::string json = gtav::to_json(result);
        return env->NewStringUTF(json.c_str());
    } catch (const std::exception& ex) {
        jclass io = env->FindClass("java/io/IOException");
        env->ThrowNew(io, ex.what());
        return nullptr;
    }
}
