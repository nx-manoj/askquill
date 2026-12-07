cmake_minimum_required(VERSION 3.22)
project(askquill_inference LANGUAGES C CXX)

if(ANDROID_ABI STREQUAL "armeabi-v7a" OR ANDROID_ABI STREQUAL "x86")
    add_library(askquill_inference SHARED unavailable.cpp)
    return()
endif()

include(FetchContent)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_CCACHE OFF CACHE BOOL "" FORCE)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

FetchContent_Declare(
    llama_cpp
    URL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/v1.1.1
    URL_HASH SHA256=fc070bab744397dba8bff7caf1b14346ff6305418da6a456ac5b74e293e4ed7b
)
FetchContent_MakeAvailable(llama_cpp)

add_library(askquill_inference SHARED inference.cpp)
target_compile_features(askquill_inference PRIVATE cxx_std_17)
target_link_libraries(askquill_inference PRIVATE llama)
target_link_options(askquill_inference PRIVATE "-Wl,--exclude-libs,ALL")
