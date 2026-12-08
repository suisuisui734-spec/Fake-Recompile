cmake_minimum_required(VERSION 3.22.1)
project(fake_recompile_vulkan LANGUAGES CXX)

add_library(fake_recompile_vulkan SHARED vulkan_probe.cpp)

target_compile_features(fake_recompile_vulkan PRIVATE cxx_std_17)
target_compile_options(fake_recompile_vulkan PRIVATE -Wall -Wextra -Werror)

find_library(android-vulkan-lib vulkan REQUIRED)
target_link_libraries(fake_recompile_vulkan PRIVATE ${android-vulkan-lib})
