#include "dex/dex_parser.h"

#include <cstring>

namespace engine {
namespace {

constexpr uint32_t kHeaderSize = 0x70;

uint32_t read32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) | (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) | (static_cast<uint32_t>(p[3]) << 24);
}

size_t readUleb128(const std::vector<uint8_t>& data, size_t cursor, uint32_t& value) {
    value = 0;
    int shift = 0;
    while (cursor < data.size()) {
        const uint8_t byte = data[cursor++];
        value |= static_cast<uint32_t>(byte & 0x7f) << shift;
        if ((byte & 0x80) == 0) break;
        shift += 7;
        if (shift > 28) break;
    }
    return cursor;
}

bool stringAt(const std::vector<uint8_t>& data, uint32_t stringDataOffset, std::string& out) {
    if (stringDataOffset >= data.size()) return false;
    size_t cursor = stringDataOffset;
    uint32_t utf16Length = 0;
    cursor = readUleb128(data, cursor, utf16Length);
    out.clear();
    while (cursor < data.size()) {
        const uint8_t byte = data[cursor];
        if (byte == 0) return true;
        if (byte < 0x80) {
            out.push_back(static_cast<char>(byte));
            cursor += 1;
        } else if ((byte & 0xE0) == 0xC0 && cursor + 1 < data.size()) {
            const uint32_t codePoint = ((byte & 0x1Fu) << 6) | (data[cursor + 1] & 0x3Fu);
            out.push_back(static_cast<char>(codePoint < 0x80 ? codePoint : '?'));
            cursor += 2;
        } else if ((byte & 0xF0) == 0xE0 && cursor + 2 < data.size()) {
            const uint32_t codePoint = ((byte & 0x0Fu) << 12) | ((data[cursor + 1] & 0x3Fu) << 6) |
                                       (data[cursor + 2] & 0x3Fu);
            if (codePoint < 0x80) {
                out.push_back(static_cast<char>(codePoint));
            } else {
                out.push_back('?');
            }
            cursor += 3;
        } else {
            cursor += 1;
        }
    }
    return true;
}

}  // namespace

DexInfo DexParser::parse(const std::string& name, const std::vector<uint8_t>& data) {
    DexInfo info;
    info.name = name;
    if (data.size() < kHeaderSize) return info;
    if (std::memcmp(data.data(), "dex\n", 4) != 0) return info;

    info.version.assign(reinterpret_cast<const char*>(data.data() + 4), 3);
    info.stringCount = read32(data.data() + 0x38);
    info.classCount = read32(data.data() + 0x60);
    info.methodCount = read32(data.data() + 0x58);
    info.valid = true;
    return info;
}

bool DexParser::hasString(const std::vector<uint8_t>& data, const std::string& needle) {
    if (data.size() < kHeaderSize) return false;
    if (std::memcmp(data.data(), "dex\n", 4) != 0) return false;

    const uint32_t stringCount = read32(data.data() + 0x38);
    const uint32_t stringIdsOffset = read32(data.data() + 0x3C);
    if (stringIdsOffset + static_cast<uint64_t>(stringCount) * 4 > data.size()) return false;

    for (uint32_t i = 0; i < stringCount; ++i) {
        const uint32_t offset = read32(data.data() + stringIdsOffset + i * 4);
        std::string value;
        if (!stringAt(data, offset, value)) continue;
        if (value.find(needle) != std::string::npos) return true;
    }
    return false;
}

}  // namespace engine
