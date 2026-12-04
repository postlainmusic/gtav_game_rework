#pragma once
#include "rpf_core.hpp"
#include "stream_core.hpp"
#include <cstdint>
#include <string>
#include <vector>
namespace gtav {
struct ResourceHeader {
    std::string path,status,error;
    uint32_t index=0,version=0,system_flags=0,graphics_flags=0;
    uint64_t system_bytes=0,graphics_bytes=0;
};
ResourceHeader probe_rsc7(Reader& archive,uint64_t size,const Entry& entry);
std::vector<ResourceHeader> inspect_rsc7_headers(
    Reader& archive,uint64_t size,const Result& index,size_t limit=256);
std::string resource_headers_to_json(const std::vector<ResourceHeader>& headers);
struct ResourceDecodeStats {
  uint64_t inflated_bytes=0,zero_padded_bytes=0,total_bytes=0;
  uint32_t crc32=0,version=0;
};
// RSC7 body is raw-DEFLATE, followed by implicit zero-padded graphics pages.
// A successful result verifies the full stream and header-derived address budget;
// it does not prove typed YTD/YDR semantics.
ResourceDecodeStats decode_rsc7(Reader& archive,uint64_t archive_size,
    const Entry& entry,const ChunkSink& sink,
    uint64_t memory_budget=64ull*1024*1024);

}
