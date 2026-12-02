cmake_minimum_required(VERSION 3.22.1)
project("naruto_native" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(naruto_native SHARED
    core_engine.cpp
    jni_bridge.cpp
)

target_compile_options(naruto_native PRIVATE
    -O3
    -DNDEBUG
    -fvisibility=hidden
    -ffunction-sections
    -fdata-sections
)

# Android 15+ 16KB page-size compatibility + dead-code strip
target_link_options(naruto_native PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,--gc-sections"
)

find_library(log-lib log)
find_library(jnigraphics-lib jnigraphics)

target_link_libraries(naruto_native
    ${log-lib}
    ${jnigraphics-lib}
)
