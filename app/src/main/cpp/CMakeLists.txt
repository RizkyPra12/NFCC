cmake_minimum_required(VERSION 3.22.1)

project("nfcc_media" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    nfcc_media
    SHARED
    nfcc_media_native.cpp
)

find_library(jnigraphics-lib jnigraphics)
find_library(log-lib log)

target_link_libraries(
    nfcc_media
    ${jnigraphics-lib}
    ${log-lib}
)
