#include "rpf_core.hpp"
#include <algorithm>
#include <cerrno>
#include <cstring>
#include <limits>
#include <sstream>
#include <stdexcept>
#include <unistd.h>
#include <vector>

namespace gtav {
namespace {
uint32_t u32(const uint8_t* b) {
    return uint32_t(b[0]) | (uint32_t(b[1]) << 8) |
           (uint32_t(b[2]) << 16) | (uint32_t(b[3]) << 24);
}
uint64_t u24(const uint8_t* b) {
    return uint64_t(b[0]) | (uint64_t(b[1]) << 8) | (uint64_t(b[2]) << 16);
}
void require(bool ok, const char* message) {
    if (!ok) throw std::runtime_error(message);
}
void read_checked(Reader& src, uint64_t pos, uint8_t* dest, size_t n,
                  uint64_t source_bytes) {
    require(pos <= source_bytes && uint64_t(n) <= source_bytes - pos,
            "Read range outside source archive");
    require(src.read(pos, dest, n), "Short random-access read");
}
std::string name_at(const std::vector<uint8_t>& names, uint32_t start) {
    require(start < names.size(), "RPF name offset out of bounds");
    size_t end = start;
    while (end < names.size() && names[end] != 0) {
        require(end - start < 256, "RPF name exceeds 256 bytes");
        ++end;
    }
    require(end < names.size(), "Unterminated RPF name");
    return std::string(reinterpret_cast<const char*>(names.data() + start), end - start);
}
void quote(std::ostringstream& os, const std::string& s) {
    const char* hex = "0123456789abcdef";
    os << '"';
    for (unsigned char c : s) {
        switch(c) {
            case '"': os << "\\\""; break;
            case '\\': os << "\\\\"; break;
            case '\n': os << "\\n"; break;
            case '\r': os << "\\r"; break;
            case '\t': os << "\\t"; break;
            default:
                if (c < 32) { os << "\\u00" << hex[c >> 4] << hex[c & 15]; }
                else os << char(c);
        }
    }
    os << '"';
}
}
bool FdReader::read(uint64_t offset, uint8_t* dest, size_t bytes) {
    if (offset > uint64_t(std::numeric_limits<off_t>::max())) return false;
    size_t done = 0;
    while (done < bytes) {
        if (offset + done < offset ||
            offset + done > uint64_t(std::numeric_limits<off_t>::max())) return false;
        ssize_t n = pread(fd, dest + done, bytes - done, off_t(offset + done));
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) return false;
        done += size_t(n);
    }
    return true;
}
Result inspect(Reader& reader, uint64_t archive_size, uint64_t archive_base) {
    require(archive_size >= 16, "Archive shorter than RPF header");
    require(archive_base <= std::numeric_limits<uint64_t>::max() - archive_size,
            "Archive source offset overflow");
    const uint64_t end = archive_base + archive_size;
    uint8_t header[16];
    read_checked(reader, archive_base, header, 16, end);
    require(u32(header) == 0x52504637u, "Not a little-endian RPF7 archive");
    Result result;
    result.declared = u32(header + 4);
    result.name_bytes = u32(header + 8);
    const uint32_t encryption = u32(header + 12);
    switch (encryption) {
        case 0: result.encryption = "NONE"; break;
        case 0x4e45504fu: result.encryption = "OPEN"; break;
        case 0x0fefffffu: result.encryption = "NG"; break;
        case 0x0ffffff9u: result.encryption = "AES"; break;
        default: result.encryption = "OTHER"; break;
    }
    uint64_t table_bytes = uint64_t(result.declared) * 16u + result.name_bytes;
    require(result.declared > 0 && result.declared <= 150000 &&
            table_bytes <= 8u * 1024u * 1024u &&
            table_bytes <= archive_size - 16, "Invalid or oversized archive table");
    if (result.encryption != "OPEN" && result.encryption != "NONE") {
        result.status = "encrypted_or_unsupported";
        return result;
    }
    std::vector<uint8_t> table(size_t(result.declared) * 16u);
    std::vector<uint8_t> names(result.name_bytes);
    read_checked(reader, archive_base + 16, table.data(), table.size(), end);
    read_checked(reader, archive_base + 16 + table.size(), names.data(), names.size(), end);
    const size_t count = result.declared;
    std::vector<Entry> entries(count);
    std::vector<std::string> labels(count);
    std::vector<uint32_t> starts(count, 0), lengths(count, 0);
    for (size_t i = 0; i < count; ++i) {
        const uint8_t* p = table.data() + 16 * i;
        uint32_t x = u32(p + 4);
        uint32_t name_offset;
        Entry& entry = entries[i];
        entry.index = uint32_t(i);
        if (x == 0x7fffff00u) {
            entry.kind = "directory";
            name_offset = u32(p);
            starts[i] = u32(p + 8);
            lengths[i] = u32(p + 12);
            require(starts[i] <= count && lengths[i] <= count - starts[i],
                    "Invalid directory child range");
        } else {
            entry.kind = (x & 0x80000000u) ? "resource" : "binary";
            name_offset = uint32_t(p[0]) | (uint32_t(p[1]) << 8);
            entry.stored = u24(p + 2);
            const bool raw_stored_nonzero = entry.stored != 0;
            uint32_t blocks = uint32_t(u24(p + 5));
            if (entry.kind == "resource") blocks &= 0x7fffffu;
            entry.offset = uint64_t(blocks) * 512u;
            if (entry.kind == "binary") {
                entry.unpacked = u32(p + 8);
                entry.compressed = raw_stored_nonzero;
                entry.flags = u32(p + 12);
                if (entry.stored == 0) entry.stored = entry.unpacked;
                if (entry.flags == 1) entry.encrypted = true;
                else if (entry.flags > 1) {
                    entry.validation = "unknown_binary_flags";
                    ++result.issues;
                }
            } else {
                entry.flags = u32(p + 8);
                entry.unpacked = 0; // Resource size requires RSC page flags interpretation.
                if (entry.stored == 0xffffffu) {
                    // RageKit RPF7 resource sentinel. Scrambled length is in the RSC header.
                    if (entry.offset <= archive_size && archive_size - entry.offset >= 16) {
                        uint8_t rsc[16];
                        read_checked(reader, archive_base + entry.offset, rsc, 16, end);
                        entry.stored = uint32_t(rsc[7]) | (uint32_t(rsc[14]) << 8) |
                                       (uint32_t(rsc[5]) << 16) | (uint32_t(rsc[2]) << 24);
                    } else {
                        entry.validation = "resource_size_unresolved";
                        ++result.issues;
                    }
                }
            }
            if (entry.offset > archive_size || entry.stored > archive_size - std::min(entry.offset, archive_size)) {
                entry.validation = "invalid_data_range";
                ++result.issues;
            }
        }
        labels[i] = name_at(names, name_offset);
    }
    require(entries[0].kind == "directory", "No root directory");
    std::vector<uint8_t> visited(count, 0);
    std::vector<size_t> queue;
    queue.reserve(count);
    queue.push_back(0);
    visited[0] = 1;
    size_t head = 0;
    while (head < queue.size()) {
        size_t parent = queue[head++];
        for (uint64_t child = starts[parent]; child < uint64_t(starts[parent]) + lengths[parent]; ++child) {
            require(!visited[size_t(child)], "Repeated or cyclic directory edge");
            visited[size_t(child)] = 1;
            Entry& e = entries[size_t(child)];
            e.path = entries[parent].path.empty() ? labels[size_t(child)] :
                     entries[parent].path + "/" + labels[size_t(child)];
            if (e.path.find("../") != std::string::npos || e.path == ".." ||
                e.path.find('\\') != std::string::npos) {
                e.validation = "unsafe_entry_path";
                ++result.issues;
            }
            if (e.kind == "directory") queue.push_back(size_t(child));
        }
    }
    result.entries.reserve(count - 1);
    for (size_t i = 1; i < count; ++i) {
        require(visited[i], "Unreachable RPF directory entry");
        result.entries.push_back(std::move(entries[i]));
    }
    result.status = result.issues ? "partial_unverified" : "indexed";
    return result;
}
bool read_plain_range(Reader& reader, const Entry& entry, uint64_t relative,
                      uint8_t* dst, size_t count) {
    if (entry.kind != "binary" || entry.flags != 0 || entry.compressed ||
        entry.validation != "verified_structure" ||
        (entry.unpacked != 0 && entry.unpacked != entry.stored) ||
        relative > entry.stored || uint64_t(count) > entry.stored - relative ||
        entry.offset + relative < entry.offset) return false;
    return reader.read(entry.offset + relative, dst, count);
}
std::string to_json(const Result& r) {
    std::ostringstream os;
    os << "{\"entry_count\":" << r.declared
       << ",\"names_bytes\":" << r.name_bytes
       << ",\"encryption\":"; quote(os, r.encryption);
    os << ",\"status\":"; quote(os, r.status);
    os << ",\"issues\":" << r.issues << ",\"entries\":[";
    bool first = true;
    for (const auto& e : r.entries) {
        if (!first) os << ',';
        first = false;
        os << "{\"index\":" << e.index << ",\"path\":";
        quote(os, e.path);
        os << ",\"kind\":"; quote(os, e.kind);
        os << ",\"offset_bytes\":" << e.offset
           << ",\"stored_bytes\":" << e.stored
           << ",\"uncompressed_bytes\":" << e.unpacked
           << ",\"flags\":" << e.flags
           << ",\"encrypted\":" << (e.encrypted ? "true" : "false")
           << ",\"compressed\":" << (e.compressed ? "true" : "false")
           << ",\"validation\":";
        quote(os, e.validation);
        os << '}';
    }
    os << "]}";
    return os.str();
}
}
