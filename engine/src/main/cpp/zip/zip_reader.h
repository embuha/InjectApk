#pragma once

#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

namespace engine {

struct ZipEntry {
    std::string name;
    uint16_t method = 0;
    uint32_t compressedSize = 0;
    uint32_t uncompressedSize = 0;
    uint32_t localOffset = 0;
};

/**
 * Minimal ZIP central-directory reader. Reads only what the analyzer needs:
 * entry list, stored/deflated payloads. No ZIP64 support on purpose — APKs
 * produced by AGP are always ZIP32.
 */
class ZipReader {
public:
    ZipReader() = default;
    ~ZipReader();

    ZipReader(const ZipReader&) = delete;
    ZipReader& operator=(const ZipReader&) = delete;

    bool open(const std::string& path);
    const std::vector<ZipEntry>& entries() const { return entries_; }
    const std::string& error() const { return error_; }
    const ZipEntry* find(const std::string& name) const;

    bool read(const ZipEntry& entry, std::vector<uint8_t>& out);

private:
    bool readAt(uint64_t offset, void* buffer, size_t size);

    std::FILE* file_ = nullptr;
    std::vector<ZipEntry> entries_;
    std::string error_;
};

}  // namespace engine
