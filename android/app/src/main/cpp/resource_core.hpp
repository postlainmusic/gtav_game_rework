#pragma once
#include "rpf_core.hpp"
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
}
