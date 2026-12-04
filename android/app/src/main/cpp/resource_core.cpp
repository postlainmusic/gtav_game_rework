#include "resource_core.hpp"
#include <algorithm>
#include <array>
#include <zlib.h>
#include <sstream>
#include <stdexcept>
namespace gtav {
namespace {
uint32_t u32(const uint8_t* b) {
  return uint32_t(b[0]) | (uint32_t(b[1])<<8) |
         (uint32_t(b[2])<<16) | (uint32_t(b[3])<<24);
}
uint64_t page_total(uint32_t flags) {
  constexpr uint8_t shifts[]={4,5,7,11,17,24,25,26,27};
  constexpr uint8_t widths[]={1,2,4,6,7,1,1,1,1};
  uint64_t base=uint64_t(512)<<(flags&15);
  uint64_t total=0;
  for(int i=0;i<9;i++){
    uint32_t count=(flags>>shifts[i])&((1u<<widths[i])-1);
    total+=uint64_t(count)*(base<<(8-i));
  }
  return total;
}
void quoted(std::ostringstream& o,const std::string& s) {
  const char* hex="0123456789abcdef";o<<'"';
  for(unsigned char c:s){
    if(c=='"'||c=='\\')o<<'\\'<<char(c);
    else if(c<32)o<<"\\u00"<<hex[c>>4]<<hex[c&15];
    else o<<char(c);
  }
  o<<'"';
}
}
ResourceHeader probe_rsc7(Reader& r,uint64_t size,const Entry& e){
  ResourceHeader h;h.index=e.index;h.path=e.path;
  if(e.kind!="resource"){h.status="not_resource";return h;}
  if(e.validation!="verified_structure"){h.status="unverified_entry";return h;}
  if(e.offset>size||size-e.offset<16){
    h.status="unverified";h.error="Resource header beyond archive";return h;
  }
  uint8_t b[16]{};
  if(!r.read(e.offset,b,16)){
    h.status="unverified";h.error="Resource header read failed";return h;
  }
  if(u32(b)!=0x37435352u){
    h.status="unverified";h.error="RSC7 magic not present";return h;
  }
  h.version=u32(b+4);h.system_flags=u32(b+8);h.graphics_flags=u32(b+12);
  h.system_bytes=page_total(h.system_flags);
  h.graphics_bytes=page_total(h.graphics_flags);
  if(h.system_bytes>0x10000000ull||h.graphics_bytes>0x10000000ull){
    h.status="unverified";h.error="RSC segment exceeds addressable size";
  } else h.status="rsc7_header_verified";
  return h;
}
std::vector<ResourceHeader> inspect_rsc7_headers(
    Reader& r,uint64_t size,const Result& index,size_t limit){
  std::vector<ResourceHeader> result;
  for(const auto& e:index.entries){
    if(e.kind!="resource")continue;
    if(result.size()>=limit)break;
    result.push_back(probe_rsc7(r,size,e));
  }
  return result;
}
ResourceDecodeStats decode_rsc7(Reader& reader,uint64_t archive_size,
    const Entry& entry,const ChunkSink& sink,uint64_t limit){
  const ResourceHeader header=probe_rsc7(reader,archive_size,entry);
  if(header.status!="rsc7_header_verified")
    throw std::runtime_error("RSC7 header not verified: "+header.error);
  if(entry.offset>archive_size||entry.stored<16||
     entry.stored>archive_size-entry.offset)
    throw std::runtime_error("RSC7 payload exceeds archive");
  const uint64_t expected=header.system_bytes+header.graphics_bytes;
  if(expected>limit||expected==0)
    throw std::runtime_error("RSC7 inflated page layout outside budget");
  constexpr size_t chunk=65536;
  std::array<uint8_t,chunk> input{},output{},zero{};
  z_stream z{};
  if(inflateInit2(&z,-MAX_WBITS)!=Z_OK)
    throw std::runtime_error("RSC7 inflate initialization failed");
  struct Guard {z_stream& s;~Guard(){inflateEnd(&s);}} guard{z};
  ResourceDecodeStats stats;stats.version=header.version;
  stats.total_bytes=expected;
  uLong checksum=crc32(0L,Z_NULL,0);
  auto emit=[&](const uint8_t* bytes,size_t size){
    if(!sink||sink(bytes,size)){
      checksum=crc32(checksum,bytes,static_cast<uInt>(size));
      return;
    }
    throw std::runtime_error("RSC7 stream sink rejected chunk");
  };
  const uint64_t packed=entry.stored-16;
  uint64_t supplied=0;
  for(;;){
    if(!z.avail_in&&supplied<packed){
      size_t n=size_t(std::min<uint64_t>(chunk,packed-supplied));
      if(!reader.read(entry.offset+16+supplied,input.data(),n))
        throw std::runtime_error("Short RSC7 payload read");
      supplied+=n;z.avail_in=static_cast<uInt>(n);z.next_in=input.data();
    }
    z.next_out=output.data();z.avail_out=static_cast<uInt>(chunk);
    int status=inflate(&z,Z_NO_FLUSH);
    size_t made=chunk-z.avail_out;
    if(uint64_t(made)>expected-stats.inflated_bytes)
      throw std::runtime_error("RSC7 pages exceeded");
    if(made){emit(output.data(),made);stats.inflated_bytes+=made;}
    if(status==Z_STREAM_END){
      if(z.avail_in||supplied!=packed)
        throw std::runtime_error("Trailing RSC7 DEFLATE data");
      break;
    }
    if(status!=Z_OK||(z.avail_in==0&&supplied==packed&&made==0))
      throw std::runtime_error("Invalid or truncated RSC7 DEFLATE");
  }
  if(stats.inflated_bytes<header.system_bytes)
    throw std::runtime_error("RSC7 stream truncated inside system pages");
  stats.zero_padded_bytes=expected-stats.inflated_bytes;
  for(uint64_t left=stats.zero_padded_bytes;left;){
    size_t n=size_t(std::min<uint64_t>(chunk,left));
    emit(zero.data(),n);left-=n;
  }
  stats.crc32=static_cast<uint32_t>(checksum);
  return stats;
}
std::string resource_headers_to_json(const std::vector<ResourceHeader>& headers){
  std::ostringstream o;o<<'[';bool first=true;
  for(const auto& e:headers){
    if(!first)o<<',';first=false;
    o<<"{\"index\":"<<e.index<<",\"path\":";quoted(o,e.path);
    o<<",\"status\":";quoted(o,e.status);
    o<<",\"version\":"<<e.version
      <<",\"system_flags\":"<<e.system_flags
      <<",\"graphics_flags\":"<<e.graphics_flags
      <<",\"system_bytes\":"<<e.system_bytes
      <<",\"graphics_bytes\":"<<e.graphics_bytes;
    if(!e.error.empty()){o<<",\"error\":";quoted(o,e.error);}
    o<<'}';
  }
  o<<']';return o.str();
}
}
