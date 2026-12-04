#include "rpf_core.hpp"
#include "stream_core.hpp"
#include "resource_core.hpp"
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
            json += ",\"nested_archives\":" + gtav::nested_to_json(nested);
            auto resource_headers = gtav::inspect_rsc7_headers(reader, static_cast<uint64_t>(bytes), result);
            size_t resource_total = 0;
            for (const auto& entry : result.entries) if(entry.kind=="resource") ++resource_total;
            json += ",\"resource_total\":" + std::to_string(resource_total);
            json += ",\"resource_probe_limited\":" + std::string(resource_total>resource_headers.size()?"true":"false");
            json += ",\"resource_headers\":" + gtav::resource_headers_to_json(resource_headers) + "}";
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
        JNIEnv* env,jclass,jint fd,jlong bytes,jint entry_index,jobject digest) {
  if(fd<0||bytes<0||entry_index<0||digest==nullptr) {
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
    jclass digest_class=env->GetObjectClass(digest);
    if(!digest_class)throw std::runtime_error("Digest class unavailable");
    jmethodID update=env->GetMethodID(digest_class,"update","([BII)V");
    if(!update)throw std::runtime_error("Digest update method unavailable");
    jbyteArray buffer=env->NewByteArray(65536);
    if(!buffer)throw std::runtime_error("Digest block allocation failed");
    auto result=gtav::decode_binary(r,static_cast<uint64_t>(bytes),*selected,
      [&](const uint8_t* p,size_t n){
        if(n>65536)return false;
        env->SetByteArrayRegion(buffer,0,static_cast<jsize>(n),
                                reinterpret_cast<const jbyte*>(p));
        if(env->ExceptionCheck())return false;
        env->CallVoidMethod(digest,update,buffer,0,static_cast<jint>(n));
        return !env->ExceptionCheck();
      });
    env->DeleteLocalRef(buffer);env->DeleteLocalRef(digest_class);
    std::string json="{\"validation\":\"decoded_crc32\",\"decoded_bytes\":"+
      std::to_string(result.bytes)+",\"crc32\":"+std::to_string(result.crc32)+
      ",\"compressed\":"+(result.compressed?"true":"false")+"}";
    return env->NewStringUTF(json.c_str());
  }catch(const std::exception& e){
    env->ThrowNew(env->FindClass("java/io/IOException"),e.what());return nullptr;
  }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_postlain_gtavintelligence_NativeRpf_verifyResourceFd(
        JNIEnv* env,jclass,jint fd,jlong bytes,jint entry_index,jobject digest){
  if(fd<0||bytes<0||entry_index<0||digest==nullptr){
    env->ThrowNew(env->FindClass("java/io/IOException"),"Invalid resource verification request");
    return nullptr;
  }
  try{
    gtav::FdReader reader(fd);
    auto meta=gtav::inspect(reader,static_cast<uint64_t>(bytes));
    const gtav::Entry* found=nullptr;
    for(const auto& e:meta.entries)if(e.index==static_cast<uint32_t>(entry_index)){
      found=&e;break;
    }
    if(!found)throw std::runtime_error("Resource member not found");
    jclass cls=env->GetObjectClass(digest);
    if(!cls)throw std::runtime_error("Missing SHA-256 digest");
    jmethodID update=env->GetMethodID(cls,"update","([BII)V");
    if(!update)throw std::runtime_error("Missing digest update");
    jbyteArray block=env->NewByteArray(65536);
    if(!block)throw std::runtime_error("Unable to allocate SHA block");
    auto result=gtav::decode_rsc7(reader,static_cast<uint64_t>(bytes),*found,
      [&](const uint8_t* b,size_t n){
        if(n>65536)return false;
        env->SetByteArrayRegion(block,0,static_cast<jsize>(n),
                                reinterpret_cast<const jbyte*>(b));
        if(env->ExceptionCheck())return false;
        env->CallVoidMethod(digest,update,block,0,static_cast<jint>(n));
        return !env->ExceptionCheck();
      });
    env->DeleteLocalRef(block);env->DeleteLocalRef(cls);
    std::string out="{\"validation\":\"rsc7_page_stream_decoded\",\"version\":"+
      std::to_string(result.version)+",\"decoded_bytes\":"+
      std::to_string(result.inflated_bytes)+",\"zero_padded_bytes\":"+
      std::to_string(result.zero_padded_bytes)+",\"total_bytes\":"+
      std::to_string(result.total_bytes)+",\"crc32\":"+
      std::to_string(result.crc32)+"}";
    return env->NewStringUTF(out.c_str());
  }catch(const std::exception& e){
    env->ThrowNew(env->FindClass("java/io/IOException"),e.what());return nullptr;
  }
}
