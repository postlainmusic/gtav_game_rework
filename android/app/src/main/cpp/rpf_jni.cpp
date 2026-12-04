#include "rpf_core.hpp"
#include "stream_core.hpp"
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
        std::string json = gtav::to_json(result);
        if (result.status == "indexed" || result.status == "partial_unverified") {
            auto nested = gtav::inspect_nested(reader, static_cast<uint64_t>(bytes), result);
            json.pop_back();
            json += ",\"nested_archives\":" + gtav::nested_to_json(nested) + "}";
        }
        return env->NewStringUTF(json.c_str());
    } catch (const std::exception& ex) {
        jclass io = env->FindClass("java/io/IOException");
        env->ThrowNew(io, ex.what());
        return nullptr;
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_postlain_gtavintelligence_NativeRpf_verifyEntryFd(
        JNIEnv* env,jclass,jint fd,jlong bytes,jint entry_index) {
  if(fd<0||bytes<0||entry_index<0) {
    env->ThrowNew(env->FindClass("java/io/IOException"),"Invalid native verification inputs");
    return nullptr;
  }
  try {
    gtav::FdReader r(fd);
    auto info=gtav::inspect(r,static_cast<uint64_t>(bytes));
    const gtav::Entry* selected=nullptr;
    for(const auto& e:info.entries)if(e.index==static_cast<uint32_t>(entry_index)){
      selected=&e;break;
    }
    if(!selected)throw std::runtime_error("Archive entry missing");
    auto result=gtav::decode_binary(r,static_cast<uint64_t>(bytes),*selected,gtav::ChunkSink{});
    std::string json="{\"validation\":\"decoded_crc32\",\"decoded_bytes\":"+
      std::to_string(result.bytes)+",\"crc32\":"+std::to_string(result.crc32)+
      ",\"compressed\":"+(result.compressed?"true":"false")+"}";
    return env->NewStringUTF(json.c_str());
  }catch(const std::exception& e){
    env->ThrowNew(env->FindClass("java/io/IOException"),e.what());return nullptr;
  }
}
