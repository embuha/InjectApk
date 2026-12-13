#include "axml/axml_scan.h"

#include <cstring>

namespace engine {
namespace {

constexpr uint16_t kStringPoolType = 0x0001;

uint16_t read16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0] | (p[1] << 8));
}

uint32_t read32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) | (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) | (static_cast<uint32_t>(p[3]) << 24);
}

std::string decodeUtf8String(const uint8_t* data, size_t size, size_t offset) {
    if (offset + 2 > size) return {};
    size_t cursor = offset;
    uint32_t utf16Length = data[cursor++];
    if (utf16Length & 0x80) {
        utf16Length = ((utf16Length & 0x7f) << 8) | data[cursor++];
    }
    uint32_t byteLength = data[cursor++];
    if (byteLength & 0x80) {
        byteLength = ((byteLength & 0x7f) << 8) | data[cursor++];
    }
    if (cursor + byteLength > size) return {};
    return std::string(reinterpret_cast<const char*>(data + cursor), byteLength);
}

std::string decodeUtf16String(const uint8_t* data, size_t size, size_t offset) {
    if (offset + 2 > size) return {};
    size_t cursor = offset;
    uint32_t length = read16(data + cursor);
    cursor += 2;
    if (length & 0x8000) {
        if (cursor + 2 > size) return {};
        length = ((length & 0x7fff) << 16) | read16(data + cursor);
        cursor += 2;
    }
    std::string out;
    out.reserve(length);
    for (uint32_t i = 0; i < length && cursor + 2 <= size; ++i) {
        const uint16_t unit = read16(data + cursor);
        cursor += 2;
        out.push_back(unit < 0x80 ? static_cast<char>(unit) : '?');
    }
    return out;
}

}  // namespace

AxmlInfo AxmlScanner::scan(const std::vector<uint8_t>& data) {
    AxmlInfo info;
    if (data.size() < 8) return info;
    if (read16(data.data()) != 0x0003) return info;

    size_t cursor = 8;
    while (cursor + 8 <= data.size()) {
        const uint16_t type = read16(data.data() + cursor);
        const uint16_t headerSize = read16(data.data() + cursor + 2);
        const uint32_t chunkSize = read32(data.data() + cursor + 4);
        if (chunkSize < 8 || cursor + chunkSize > data.size()) break;

        if (type == kStringPoolType && headerSize >= 28) {
            const uint32_t stringCount = read32(data.data() + cursor + 8);
            const uint32_t flags = read32(data.data() + cursor + 16);
            const uint32_t stringsStart = read32(data.data() + cursor + 20);
            const bool utf8 = (flags & 0x00000100) != 0;
            info.stringCount = stringCount;

            const uint8_t* pool = data.data() + cursor;
            for (uint32_t i = 0; i < stringCount; ++i) {
                const size_t offsetField = 28 + i * 4;
                if (offsetField + 4 > chunkSize) break;
                const uint32_t stringOffset = read32(pool + offsetField);
                const size_t absolute = stringsStart + stringOffset;
                if (absolute >= chunkSize) continue;
                const std::string value =
                        utf8 ? decodeUtf8String(pool, chunkSize, absolute)
                             : decodeUtf16String(pool, chunkSize, absolute);
                if (value == "manifest") info.hasManifestRoot = true;
                if (value == "application") info.hasApplication = true;
            }
        }
        cursor += chunkSize;
    }
    return info;
}

}  // namespace engine
