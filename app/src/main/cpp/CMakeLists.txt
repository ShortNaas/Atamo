# Atamo's native audio libraries: DSD playback (DSF/DFF).

cmake_minimum_required(VERSION 3.22.1)
project(atamo_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# 16KB page-size support (Android 15+ 16KB kernels, Play requirement): every
# library below aligns its LOAD segments to 16KB. A superset of 4KB alignment,
# so 4KB devices are unaffected.

# DSD playback (DSF/DFF). The decimator turns 1-bit DSD into float PCM for
# DsdExtractor; DST is the lossless compression SACD rips use inside DFF.
# DST is LGPL (see dsd/dst/NOTICE.md), so it is a library of its own that can
# be rebuilt or swapped without touching the rest.
add_library(atamo_dsd SHARED dsd/dsd_decimator.cpp)
target_compile_options(atamo_dsd PRIVATE -O3 -fno-fast-math -ffp-contract=off -fvisibility=hidden)
target_link_options(atamo_dsd PRIVATE "-Wl,-z,max-page-size=16384")

add_library(atamo_dst SHARED dsd/dst/decoder.c dsd/dst/jni.cpp)
target_compile_options(atamo_dst PRIVATE -O3 -fno-strict-aliasing -fvisibility=hidden)
target_link_options(atamo_dst PRIVATE "-Wl,-z,max-page-size=16384")
