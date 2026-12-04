#include "../app/src/main/cpp/rpf_core.hpp"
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
    r.b[32]=1;r.b[34]=4;r.b[37]=1;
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
