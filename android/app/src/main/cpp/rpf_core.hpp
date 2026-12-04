#pragma once
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace gtav {
struct Reader {
    virtual ~Reader() = default;
    virtual bool read(uint64_t offset, uint8_t* dest, size_t bytes) = 0;
};
struct FdReader final : Reader {
    explicit FdReader(int file_descriptor) : fd(file_descriptor) {}
    bool read(uint64_t offset, uint8_t* dest, size_t bytes) override;
    int fd;
};
struct Entry {
    uint32_t index = 0;
    std::string path;
    std::string kind;
    uint64_t offset = 0;
    uint64_t stored = 0;
    uint64_t unpacked = 0;
    uint32_t flags = 0;
    bool encrypted = false;
    bool compressed = false;
    std::string validation = "verified_structure";
};
struct Result {
    uint32_t declared = 0;
    uint32_t name_bytes = 0;
    std::string encryption;
    std::string status;
    uint32_t issues = 0;
    std::vector<Entry> entries;
};
// Exact RPF7 entry layout follows the MIT-licensed RatPrez/ragekit implementation.
// For unknown binary flags, preserve raw metadata but NEVER mark the archive verified.
Result inspect(Reader& reader, uint64_t archive_size, uint64_t archive_base = 0);
// Read stored bytes, not decompressed content. Restrict to validated plain entries.
bool read_plain_range(Reader& reader, const Entry& entry, uint64_t relative,
                      uint8_t* dst, size_t count);
std::string to_json(const Result& result);
}
