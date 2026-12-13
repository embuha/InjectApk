#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace engine {

struct DexInfo {
    std::string name;
    std::string version;
    uint32_t classCount = 0;
    uint32_t methodCount = 0;
    uint32_t stringCount = 0;
    bool valid = false;
};

class DexParser {
public:
    static DexInfo parse(const std::string& name, const std::vector<uint8_t>& data);
    static bool hasString(const std::vector<uint8_t>& data, const std::string& needle);
};

}  // namespace engine
