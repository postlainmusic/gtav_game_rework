#include "stream_core.hpp"
#include <algorithm>
#include <array>
#include <cctype>
#include <cstring>
#include <limits>
#include <sstream>
#include <stdexcept>
#include <vector>
#include <zlib.h>
namespace gtav {
namespace {
void check(bool good,const char* reason){if(!good)throw std::runtime_error(reason);}
bool rpf_name(const std::string& s) {
  size_t n=s.size();
  return n>=4&&s[n-4]=='.'&&
    std::tolower(static_cast<unsigned char>(s[n-3]))=='r'&&
    std::tolower(static_cast<unsigned char>(s[n-2]))=='p'&&
    std::tolower(static_cast<unsigned char>(s[n-1]))=='f';
}
void quoted(std::ostringstream& o,const std::string& s){
  const char* hex="0123456789abcdef";o<<'"';
  for(unsigned char c:s){
    if(c=='"'||c=='\\')o<<'\\'<<char(c);
    else if(c<32)o<<"\\u00"<<hex[c>>4]<<hex[c&15];
    else o<<char(c);
  }
  o<<'"';
}
struct VectorReader final:Reader {
  explicit VectorReader(const std::vector<uint8_t>& b):data(b){}
  bool read(uint64_t off,uint8_t* dst,size_t n) override{
    if(off>data.size()||n>data.size()-size_t(off))return false;
    if(n)std::memcpy(dst,data.data()+size_t(off),n);
    return true;
  }
  const std::vector<uint8_t>& data;
};
}
bool SliceReader::read(uint64_t off,uint8_t* dst,size_t n) {
  if(off>length||uint64_t(n)>length-off||
     off>std::numeric_limits<uint64_t>::max()-base)return false;
  return src.read(base+off,dst,n);
}
DecodeStats decode_binary(Reader& r,uint64_t archive_size,const Entry& e,
                          const ChunkSink& sink,uint64_t limit){
  check(e.kind=="binary"&&e.validation=="verified_structure",
        "Entry is not a verified binary");
  check(e.flags==0&&!e.encrypted,"Unknown flags or encrypted binary");
  check(e.offset<=archive_size&&e.stored<=archive_size-e.offset,
        "Entry outside parent archive");
  check(e.unpacked<=limit,"Output exceeds decode budget");
  constexpr size_t block=65536;
  std::array<uint8_t,block> in{},out{};
  DecodeStats result;result.compressed=e.compressed;
  uLong crc=crc32(0L,Z_NULL,0);
  auto emit=[&](const uint8_t* p,size_t n){
    check(result.bytes<=e.unpacked&&uint64_t(n)<=e.unpacked-result.bytes,
          "Uncompressed size exceeded");
    check(!sink||sink(p,n),"Sink rejected decoded block");
    crc=crc32(crc,p,static_cast<uInt>(n));result.bytes+=n;
  };
  if(!e.compressed){
    check(e.stored==e.unpacked,"Plain size mismatch");
    for(uint64_t pos=0;pos<e.stored;){
      size_t count=size_t(std::min<uint64_t>(block,e.stored-pos));
      check(r.read(e.offset+pos,in.data(),count),"Plain stream short read");
      emit(in.data(),count);pos+=count;
    }
  }else{
    z_stream z{};
    check(inflateInit2(&z,-MAX_WBITS)==Z_OK,"Unable to start zlib");
    struct Guard {z_stream& z;~Guard(){inflateEnd(&z);}} guard{z};
    uint64_t supplied=0;
    for(;;){
      if(!z.avail_in&&supplied<e.stored){
        size_t count=size_t(std::min<uint64_t>(block,e.stored-supplied));
        check(r.read(e.offset+supplied,in.data(),count),"DEFLATE short read");
        supplied+=count;z.next_in=in.data();z.avail_in=static_cast<uInt>(count);
      }
      z.next_out=out.data();z.avail_out=static_cast<uInt>(block);
      int rc=inflate(&z,Z_NO_FLUSH);
      size_t produced=block-z.avail_out;
      if(produced)emit(out.data(),produced);
      if(rc==Z_STREAM_END){
        check(!z.avail_in&&supplied==e.stored,"Trailing DEFLATE bytes");
        break;
      }
      check(rc==Z_OK,"Invalid/truncated raw DEFLATE");
      check(z.avail_in||supplied<e.stored||produced,
            "Truncated DEFLATE stream");
    }
  }
  check(result.bytes==e.unpacked,"Decoded byte count mismatch");
  result.crc32=static_cast<uint32_t>(crc);return result;
}
std::vector<NestedInfo> inspect_nested(Reader& reader,uint64_t size,const Result& top,
    uint32_t depth_limit,uint64_t bytes_limit,size_t max_archives){
  std::vector<NestedInfo> found;
  std::function<void(Reader&,uint64_t,const Result&,const std::string&,uint32_t)> walk;
  walk=[&](Reader& r,uint64_t n,const Result& parent,const std::string& prefix,uint32_t depth){
    if(depth>depth_limit)return;
    for(const Entry& e:parent.entries){
      if(found.size()>=max_archives)break;
      if(e.kind!="binary"||!rpf_name(e.path))continue;
      NestedInfo item;
      item.path=prefix.empty()?e.path:prefix+"!/"+e.path;
      item.depth=depth;
      if(e.validation!="verified_structure"||e.flags!=0){
        item.status="blocked_metadata_or_crypto";found.push_back(item);continue;
      }
      try{
        if(!e.compressed){
          check(e.offset<=n&&e.stored<=n-e.offset,"Bad nested slice");
          SliceReader sub(r,e.offset,e.stored);
          Result inner=inspect(sub,e.stored);
          item.status=inner.status;item.encryption=inner.encryption;
          item.entry_count=inner.declared;item.issues=inner.issues;
          found.push_back(item);
          if(inner.status=="indexed"||inner.status=="partial_unverified")
            walk(sub,e.stored,inner,item.path,depth+1);
        }else{
          check(e.unpacked<=bytes_limit,"Compressed nested archive exceeds budget");
          std::vector<uint8_t> decoded;decoded.reserve(size_t(e.unpacked));
          decode_binary(r,n,e,[&](const uint8_t* p,size_t count){
            decoded.insert(decoded.end(),p,p+count);return true;
          },bytes_limit);
          VectorReader sub(decoded);
          Result inner=inspect(sub,decoded.size());
          item.status=inner.status;item.encryption=inner.encryption;
          item.entry_count=inner.declared;item.issues=inner.issues;
          found.push_back(item);
          if(inner.status=="indexed"||inner.status=="partial_unverified")
            walk(sub,decoded.size(),inner,item.path,depth+1);
        }
      }catch(const std::exception& ex){
        item.status="unverified";item.error=ex.what();found.push_back(item);
      }
    }
  };
  if(depth_limit&&max_archives)walk(reader,size,top,"",1);
  return found;
}
std::string nested_to_json(const std::vector<NestedInfo>& values){
  std::ostringstream o;o<<'[';bool first=true;
  for(const auto& n:values){
    if(!first)o<<',';first=false;
    o<<"{\"path\":";quoted(o,n.path);
    o<<",\"depth\":"<<n.depth<<",\"status\":";quoted(o,n.status);
    o<<",\"encryption\":";quoted(o,n.encryption);
    o<<",\"entry_count\":"<<n.entry_count<<",\"issues\":"<<n.issues;
    if(!n.error.empty()){o<<",\"error\":";quoted(o,n.error);}
    o<<'}';
  }
  o<<']';return o.str();
}
}
