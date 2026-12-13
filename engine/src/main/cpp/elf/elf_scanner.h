#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace engine {

class ElfScanner {
public:
    /// Returns "arm64-v8a", "armeabi-v7a", "x86", "x86_64" or empty string.
    static std::string detectAbi(const std::vector<uint8_t>& data);
};

}  // namespace engine
