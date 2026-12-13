#include "zip/zip_reader.h"

#include <zlib.h>

#include <algorithm>
#include <cstring>

namespace engine {
namespace {

constexpr uint32_t kEocdSignature = 0x06054b50;
constexpr uint32_t kCentralSignature = 0x02014b50;
constexpr uint32_t kLocalSignature = 0x04034b50;

uint16_t read16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0] | (p[1] << 8));
}

uint32_t read32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) | (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) | (static_cast<uint32_t>(p[3]) << 24);
}

}  // namespace

ZipReader::~ZipReader() {
    if (file_ != nullptr) {
        std::fclose(file_);
        file_ = nullptr;
    }
}

bool ZipReader::readAt(uint64_t offset, void* buffer, size_t size) {
    if (file_ == nullptr) return false;
    if (std::fseek(file_, static_cast<long>(offset), SEEK_SET) != 0) return false;
    return std::fread(buffer, 1, size, file_) == size;
}

bool ZipReader::open(const std::string& path) {
    entries_.clear();
    error_.clear();
    file_ = std::fopen(path.c_str(), "rb");
    if (file_ == nullptr) {
        error_ = "cannot open file";
        return false;
    }

    if (std::fseek(file_, 0, SEEK_END) != 0) {
        error_ = "cannot seek";
        return false;
    }
    long fileSize = std::ftell(file_);
    if (fileSize < 22) {
        error_ = "file too small";
        return false;
    }

    const size_t tailSize = static_cast<size_t>(std::min<long>(fileSize, 65'557L));
    std::vector<uint8_t> tail(tailSize);
    if (!readAt(static_cast<uint64_t>(fileSize) - tailSize, tail.data(), tailSize)) {
        error_ = "cannot read end of file";
        return false;
    }

    long eocdIndex = -1;
    for (long i = static_cast<long>(tailSize) - 22; i >= 0; --i) {
        if (read32(&tail[static_cast<size_t>(i)]) == kEocdSignature) {
            eocdIndex = i;
            break;
        }
    }
    if (eocdIndex < 0) {
        error_ = "end of central directory not found";
        return false;
    }

    const uint8_t* eocd = &tail[static_cast<size_t>(eocdIndex)];
    const uint16_t entryCount = read16(eocd + 10);
    const uint32_t centralSize = read32(eocd + 12);
    const uint32_t centralOffset = read32(eocd + 16);

    std::vector<uint8_t> central(centralSize);
    if (centralSize == 0 || !readAt(centralOffset, central.data(), centralSize)) {
        error_ = "cannot read central directory";
        return false;
    }

    size_t cursor = 0;
    entries_.reserve(entryCount);
    for (uint16_t i = 0; i < entryCount; ++i) {
        if (cursor + 46 > central.size()) break;
        const uint8_t* header = &central[cursor];
        if (read32(header) != kCentralSignature) {
            error_ = "corrupt central directory";
            return false;
        }
        ZipEntry entry;
        entry.method = read16(header + 10);
        entry.compressedSize = read32(header + 20);
        entry.uncompressedSize = read32(header + 24);
        const uint16_t nameLength = read16(header + 28);
        const uint16_t extraLength = read16(header + 30);
        const uint16_t commentLength = read16(header + 32);
        entry.localOffset = read32(header + 42);
        if (cursor + 46 + nameLength > central.size()) break;
        entry.name.assign(reinterpret_cast<const char*>(header + 46), nameLength);
        entries_.push_back(std::move(entry));
        cursor += 46u + nameLength + extraLength + commentLength;
    }
    return true;
}

const ZipEntry* ZipReader::find(const std::string& name) const {
    for (const auto& entry : entries_) {
        if (entry.name == name) return &entry;
    }
    return nullptr;
}

bool ZipReader::read(const ZipEntry& entry, std::vector<uint8_t>& out) {
    uint8_t localHeader[30];
    if (!readAt(entry.localOffset, localHeader, sizeof(localHeader))) {
        error_ = "cannot read local header";
        return false;
    }
    if (read32(localHeader) != kLocalSignature) {
        error_ = "bad local header";
        return false;
    }
    const uint16_t nameLength = read16(localHeader + 26);
    const uint16_t extraLength = read16(localHeader + 28);
    const uint64_t dataOffset = static_cast<uint64_t>(entry.localOffset) + 30 + nameLength + extraLength;

    std::vector<uint8_t> raw(entry.compressedSize);
    if (entry.compressedSize > 0 && !readAt(dataOffset, raw.data(), raw.size())) {
        error_ = "cannot read entry data";
        return false;
    }

    if (entry.method == 0) {
        out = std::move(raw);
        return true;
    }
    if (entry.method != 8) {
        error_ = "unsupported compression method";
        return false;
    }

    out.assign(entry.uncompressedSize, 0);
    z_stream stream{};
    stream.next_in = raw.data();
    stream.avail_in = static_cast<uInt>(raw.size());
    stream.next_out = out.data();
    stream.avail_out = static_cast<uInt>(out.size());

    if (inflateInit2(&stream, -MAX_WBITS) != Z_OK) {
        error_ = "inflate init failed";
        return false;
    }
    const int result = inflate(&stream, Z_FINISH);
    inflateEnd(&stream);

    if (result != Z_STREAM_END) {
        error_ = "inflate failed";
        out.clear();
        return false;
    }
    out.resize(stream.total_out);
    return true;
}

}  // namespace engine
