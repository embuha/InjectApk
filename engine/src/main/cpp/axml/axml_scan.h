#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace engine {

struct AxmlInfo {
    uint32_t stringCount = 0;
    bool hasManifestRoot = false;
    bool hasApplication = false;
};

class AxmlScanner {
public:
    static AxmlInfo scan(const std::vector<uint8_t>& data);
};

}  // namespace engine
