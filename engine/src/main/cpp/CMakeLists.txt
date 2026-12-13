cmake_minimum_required(VERSION 3.22.1)

project(engine LANGUAGES CXX)

add_library(
        engine
        SHARED
        jni_bridge.cpp
        zip/zip_reader.cpp
        dex/dex_parser.cpp
        elf/elf_scanner.cpp
        axml/axml_scan.cpp
)

target_include_directories(engine PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

find_library(ZLIB_LIB z)
find_library(LOG_LIB log)

target_link_libraries(engine ${ZLIB_LIB} ${LOG_LIB})

target_compile_options(engine PRIVATE -Wall -Wextra -Wno-unused-parameter)

set_target_properties(engine PROPERTIES CXX_STANDARD 17 CXX_STANDARD_REQUIRED ON)
