#pragma once
#include "rpf_core.hpp"
#include <functional>
#include <string>
#include <vector>
namespace gtav {
struct SliceReader final : Reader {
  SliceReader(Reader& source,uint64_t start,uint64_t size):src(source),base(start),length(size){}
  bool read(uint64_t pos,uint8_t* dst,size_t count) override;
  Reader& src;uint64_t base,length;
};
struct DecodeStats {uint64_t bytes=0;uint32_t crc32=0;bool compressed=false;};
using ChunkSink=std::function<bool(const uint8_t*,size_t)>;
DecodeStats decode_binary(Reader& r,uint64_t archive_size,const Entry& e,
                          const ChunkSink& sink,uint64_t limit=256ull*1024*1024);
struct NestedInfo {
  std::string path,status,encryption,error;
  uint32_t depth=0,entry_count=0,issues=0;
};
std::vector<NestedInfo> inspect_nested(Reader& r,uint64_t bytes,const Result& root,
                           uint32_t max_depth=3,uint64_t compressed_limit=16ull*1024*1024,
                           size_t max_archives=128);
std::string nested_to_json(const std::vector<NestedInfo>& records);
}
