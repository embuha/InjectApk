#include "elf/elf_scanner.h"

namespace engine {
namespace {

uint16_t read16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0] | (p[1] << 8));
}

}  // namespace

std::string ElfScanner::detectAbi(const std::vector<uint8_t>& data) {
    if (data.size() < 20) return {};
    if (data[0] != 0x7f || data[1] != 'E' || data[2] != 'L' || data[3] != 'F') return {};

    const uint8_t elfClass = data[4];
    const uint8_t elfData = data[5];
    if (elfData != 1) return {};  // little endian only

    const uint16_t machine = read16(data.data() + 18);
    if (elfClass == 1) {
        switch (machine) {
            case 0x28:
                return "armeabi-v7a";
            case 0x03:
                return "x86";
            case 0x08:
                return "mips";
            default:
                return {};
        }
    }
    if (elfClass == 2) {
        switch (machine) {
            case 0xB7:
                return "arm64-v8a";
            case 0x3E:
                return "x86_64";
            case 0x08:
                return "mips64";
            default:
                return {};
        }
    }
    return {};
}

}  // namespace engine
