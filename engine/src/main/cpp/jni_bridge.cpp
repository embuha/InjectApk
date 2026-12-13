#include <jni.h>

#include <sstream>
#include <string>
#include <vector>

#include "axml/axml_scan.h"
#include "dex/dex_parser.h"
#include "elf/elf_scanner.h"
#include "zip/zip_reader.h"

namespace {

std::string escape(const std::string& value) {
    std::string out;
    out.reserve(value.size() + 8);
    for (const char c : value) {
        switch (c) {
            case '"':
                out += "\\\"";
                break;
            case '\\':
                out += "\\\\";
                break;
            case '\n':
                out += "\\n";
                break;
            default:
                out += c;
        }
    }
    return out;
}

bool endsWith(const std::string& value, const std::string& suffix) {
    return value.size() >= suffix.size() &&
           value.compare(value.size() - suffix.size(), suffix.size(), suffix) == 0;
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_app_froud_apkinject_nativebridge_EngineBridge_nativeScanApk(JNIEnv* env,
                                                                 jobject /*thiz*/,
                                                                 jstring path,
                                                                 jstring deviceAbi) {
    if (path == nullptr) {
        return env->NewStringUTF(R"({"ok":false,"error":"no path"})");
    }

    const char* rawPath = env->GetStringUTFChars(path, nullptr);
    const std::string apkPath(rawPath != nullptr ? rawPath : "");
    if (rawPath != nullptr) env->ReleaseStringUTFChars(path, rawPath);

    std::string device;
    if (deviceAbi != nullptr) {
        const char* rawAbi = env->GetStringUTFChars(deviceAbi, nullptr);
        if (rawAbi != nullptr) {
            device = rawAbi;
            env->ReleaseStringUTFChars(deviceAbi, rawAbi);
        }
    }

    engine::ZipReader reader;
    if (!reader.open(apkPath)) {
        std::ostringstream error;
        error << R"({"ok":false,"error":")" << escape(reader.error()) << R"("})";
        return env->NewStringUTF(error.str().c_str());
    }

    std::ostringstream dexJson;
    std::ostringstream libsJson;
    std::vector<std::string> abis;
    std::vector<std::string> libs;
    int dexCount = 0;
    int libCount = 0;

    for (const auto& entry : reader.entries()) {
        const bool isDex = entry.name.rfind("classes", 0) == 0 && endsWith(entry.name, ".dex");
        const bool isLib = entry.name.rfind("lib/", 0) == 0 && endsWith(entry.name, ".so");

        if (isDex) {
            std::vector<uint8_t> data;
            if (!reader.read(entry, data)) continue;
            const auto info = engine::DexParser::parse(entry.name, data);
            if (dexCount++ > 0) dexJson << ',';
            dexJson << R"({"name":")" << escape(entry.name) << R"(","version":")" << escape(info.version)
                    << R"(","classes":)" << info.classCount << R"(,"methods":)" << info.methodCount
                    << R"(,"strings":)" << info.stringCount << R"(,"valid":)"
                    << (info.valid ? "true" : "false") << '}';
        } else if (isLib) {
            // ABI can be derived from the path; only touch the payload for small
            // libraries, so a 200 MB APK does not get fully read into memory.
            std::string abi;
            const auto slash = entry.name.find('/', 4);
            if (slash != std::string::npos) {
                const auto end = entry.name.find('/', slash + 1);
                if (end != std::string::npos) abi = entry.name.substr(slash + 1, end - slash - 1);
            }
            if (entry.uncompressedSize <= (8u * 1024u * 1024u)) {
                std::vector<uint8_t> data;
                if (reader.read(entry, data)) {
                    const std::string detected = engine::ElfScanner::detectAbi(data);
                    if (!detected.empty()) abi = detected;
                }
            }
            bool known = false;
            for (const auto& existing : abis) {
                if (existing == abi) known = true;
            }
            if (!abi.empty() && !known) abis.push_back(abi);

            if (libCount++ > 0) libsJson << ',';
            libsJson << R"({"name":")" << escape(entry.name) << R"(","abi":")" << escape(abi)
                     << R"(","size":)" << entry.uncompressedSize << '}';
        }
    }

    std::ostringstream abiJson;
    for (size_t i = 0; i < abis.size(); ++i) {
        if (i > 0) abiJson << ',';
        abiJson << '"' << escape(abis[i]) << '"';
    }

    engine::AxmlInfo manifest;
    int manifestSize = 0;
    if (const auto* manifestEntry = reader.find("AndroidManifest.xml")) {
        std::vector<uint8_t> data;
        if (reader.read(*manifestEntry, data)) {
            manifest = engine::AxmlScanner::scan(data);
            manifestSize = static_cast<int>(data.size());
        }
    }

    std::ostringstream json;
    json << R"({"ok":true)"
         << R"(,"path":")" << escape(apkPath) << '"'
         << R"(,"deviceAbi":")" << escape(device) << '"'
         << R"(,"dex":[)" << dexJson.str() << ']'
         << R"(,"abis":[)" << abiJson.str() << ']'
         << R"(,"libs":[)" << libsJson.str() << ']'
         << R"(,"manifest":{"bytes":)" << manifestSize << R"(,"strings":)" << manifest.stringCount
         << R"(,"hasApplication":)" << (manifest.hasApplication ? "true" : "false")
         << R"(,"hasManifestRoot":)" << (manifest.hasManifestRoot ? "true" : "false") << '}'
         << R"(,"error":null})";

    return env->NewStringUTF(json.str().c_str());
}
