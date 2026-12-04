#include "../app/src/main/cpp/rpf_core.hpp"
#include "../app/src/main/cpp/stream_core.hpp"
#include "../app/src/main/cpp/resource_core.hpp"
#include <zlib.h>
#include <cassert>
#include <cstdint>
#include <cstring>
#include <iostream>
#include <stdexcept>
#include <vector>
using namespace gtav;
struct MemoryReader : Reader {
    std::vector<uint8_t> b;
    explicit MemoryReader(size_t n) : b(n) {}
    bool read(uint64_t pos,uint8_t* out,size_t count) override {
        if(pos>b.size() || count>b.size()-size_t(pos)) return false;
        std::memcpy(out,b.data()+pos,count);return true;
    }
};
void u32(std::vector<uint8_t>& b,size_t at,uint32_t x) {
    for(int k=0;k<4;k++)b.at(at+k)=uint8_t(x>>(8*k));
}
MemoryReader fixture(uint32_t flags=0) {
    MemoryReader r(1024);
    r.b[0]='7';r.b[1]='F';r.b[2]='P';r.b[3]='R';
    u32(r.b,4,2);u32(r.b,8,7);u32(r.b,12,0x4e45504f);
    u32(r.b,20,0x7fffff00);
    u32(r.b,24,1);u32(r.b,28,1);
    r.b[32]=1;r.b[34]=0;r.b[37]=1;
    u32(r.b,40,4);u32(r.b,44,flags);
    const char names[]={0,'a','.','t','x','t',0};
    std::memcpy(r.b.data()+48,names,7);
    r.b[512]='T';r.b[513]='E';r.b[514]='S';r.b[515]='T';
    return r;
}
int main() {
    auto r=fixture();
    auto v=inspect(r,r.b.size());
    assert(v.status=="indexed" && v.entries.size()==1);
    assert(v.entries[0].path=="a.txt" && v.entries[0].stored==4);
    uint8_t bytes[4];
    assert(read_plain_range(r,v.entries[0],0,bytes,4));
    assert(std::memcmp(bytes,"TEST",4)==0);
    auto ds=decode_binary(r,r.b.size(),v.entries[0],ChunkSink{});
    assert(ds.bytes==4 && ds.crc32==crc32(0L,(const Bytef*)"TEST",4));
    std::vector<uint8_t> payload(4096,'z');
    std::vector<uint8_t> packed(compressBound(payload.size())+64);
    z_stream z{};
    assert(deflateInit2(&z,Z_BEST_COMPRESSION,Z_DEFLATED,-MAX_WBITS,8,Z_DEFAULT_STRATEGY)==Z_OK);
    z.next_in=payload.data();z.avail_in=static_cast<uInt>(payload.size());
    z.next_out=packed.data();z.avail_out=static_cast<uInt>(packed.size());
    assert(deflate(&z,Z_FINISH)==Z_STREAM_END);
    size_t packed_n=z.total_out;deflateEnd(&z);
    MemoryReader cr(512+packed_n);
    cr.b=r.b;cr.b.resize(512+packed_n);
    std::memcpy(cr.b.data()+512,packed.data(),packed_n);
    cr.b[34]=uint8_t(packed_n);cr.b[35]=uint8_t(packed_n>>8);
    cr.b[36]=uint8_t(packed_n>>16);u32(cr.b,40,4096);
    auto idx=inspect(cr,cr.b.size());
    assert(idx.entries[0].compressed);
    assert(!read_plain_range(cr,idx.entries[0],0,bytes,4));
    std::vector<uint8_t> output;
    auto got=decode_binary(cr,cr.b.size(),idx.entries[0],
      [&](const uint8_t* p,size_t n){output.insert(output.end(),p,p+n);return true;});
    assert(output==payload && got.bytes==4096);
    try{decode_binary(cr,cr.b.size(),idx.entries[0],ChunkSink{},64);assert(false);}
    catch(const std::runtime_error&){}
    auto cut=cr;cut.b.resize(cut.b.size()-1);
    try{decode_binary(cut,cut.b.size(),idx.entries[0],ChunkSink{});assert(false);}
    catch(const std::runtime_error&){}
    auto trailing=cr;trailing.b.push_back(0);
    trailing.b[34]=uint8_t(packed_n+1);
    auto td=inspect(trailing,trailing.b.size());
    try{decode_binary(trailing,trailing.b.size(),td.entries[0],ChunkSink{});assert(false);}
    catch(const std::runtime_error&){}
    MemoryReader parent(2048);parent.b=r.b;parent.b.resize(2048);
    std::memcpy(parent.b.data()+1024,r.b.data(),1024);
    const char nested_name[]={0,'a','.','r','p','f',0};
    std::memcpy(parent.b.data()+48,nested_name,7);
    parent.b[37]=2;u32(parent.b,40,1024);
    auto pr=inspect(parent,parent.b.size());
    auto nested=inspect_nested(parent,parent.b.size(),pr);
    assert(nested.size()==1 && nested[0].status=="indexed");
    // Valid standalone RSC7 resource header in a synthetic resource member.
    auto resource=fixture();
    resource.b[39]=0x80; // resource flag at high bit of entry offset word
    resource.b[34]=16; // stored header size
    u32(resource.b,40,0);
    resource.b[512]='R';resource.b[513]='S';resource.b[514]='C';resource.b[515]='7';
    u32(resource.b,516,13);
    u32(resource.b,520,0x10); // one 128 KiB system page
    u32(resource.b,524,0x0);
    auto ri=inspect(resource,resource.b.size());
    assert(ri.entries[0].kind=="resource");
    auto rh=probe_rsc7(resource,resource.b.size(),ri.entries[0]);
    assert(rh.status=="rsc7_header_verified" && rh.version==13);
    assert(rh.system_bytes==131072 && rh.graphics_bytes==0);
    // RSC7 streamed resource body: 128 KiB system segment and no graphics pages.
    std::vector<uint8_t> body(131072,'X');
    std::vector<uint8_t> deflated(compressBound(body.size())+64);
    z_stream rz{};
    assert(deflateInit2(&rz,Z_BEST_COMPRESSION,Z_DEFLATED,-MAX_WBITS,8,Z_DEFAULT_STRATEGY)==Z_OK);
    rz.next_in=body.data();rz.avail_in=static_cast<uInt>(body.size());
    rz.next_out=deflated.data();rz.avail_out=static_cast<uInt>(deflated.size());
    assert(deflate(&rz,Z_FINISH)==Z_STREAM_END);
    size_t rlen=rz.total_out;deflateEnd(&rz);
    resource.b.resize(512+16+rlen);
    std::memcpy(resource.b.data()+528,deflated.data(),rlen);
    resource.b[34]=uint8_t(16+rlen);
    resource.b[35]=uint8_t((16+rlen)>>8);
    resource.b[36]=uint8_t((16+rlen)>>16);
    auto revised=inspect(resource,resource.b.size());
    std::vector<uint8_t> extracted;
    auto result_rsc=decode_rsc7(resource,resource.b.size(),revised.entries[0],
      [&](const uint8_t* p,size_t n){extracted.insert(extracted.end(),p,p+n);return true;});
    assert(extracted==body && result_rsc.inflated_bytes==body.size());
    auto cut_rsc=resource;cut_rsc.b.resize(cut_rsc.b.size()-1);
    try{decode_rsc7(cut_rsc,cut_rsc.b.size(),revised.entries[0],ChunkSink{});assert(false);}
    catch(const std::runtime_error&){}
    auto bad_rsc=resource;bad_rsc.b[512]=0;
    auto badh=probe_rsc7(bad_rsc,bad_rsc.b.size(),ri.entries[0]);
    assert(badh.status=="unverified");
    auto flagged=fixture(0x12345678);
    auto f=inspect(flagged,flagged.b.size());
    assert(f.status=="partial_unverified" && f.issues==1);
    assert(f.entries[0].flags==0x12345678 && f.entries[0].validation=="unknown_binary_flags");
    assert(!read_plain_range(flagged,f.entries[0],0,bytes,4));
    auto ng=fixture();
    u32(ng.b,12,0x0fefffff);
    assert(inspect(ng,ng.b.size()).status=="encrypted_or_unsupported");
    auto bad=fixture();
    u32(bad.b,8,0xffffffff);
    try {inspect(bad,bad.b.size()); assert(false);}catch(const std::runtime_error&){}
    auto broken=fixture();
    u32(broken.b,24,3);
    try {inspect(broken,broken.b.size());assert(false);}catch(const std::runtime_error&){}
    std::cout << "Native RPF core tests PASS" << std::endl;
}
