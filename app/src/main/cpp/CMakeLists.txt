#
#     libchewingAndroidAppModule: libchewing Android App Module (AAR)
#     Copyright (C) 2024.  YOU, Hui-Hong
#
#     This program is free software: you can redistribute it and/or modify
#     it under the terms of the GNU General Public License as published by
#     the Free Software Foundation, either version 3 of the License, or
#     (at your option) any later version.
#
#     This program is distributed in the hope that it will be useful,
#     but WITHOUT ANY WARRANTY; without even the implied warranty of
#     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
#     GNU General Public License for more details.
#
#     You should have received a copy of the GNU General Public License
#     along with this program.  If not, see <https://www.gnu.org/licenses/>.
#

# For more information about using CMake with Android Studio, read the
# documentation: https://d.android.com/studio/projects/add-native-code.html.
# For more examples on how to use CMake, see https://github.com/android/ndk-samples.

# Sets the minimum CMake version required for this project.
# Keep same with libchewing (upstream):
cmake_minimum_required(VERSION 3.24.0)

# Declares the project name. The project name can be accessed via ${ PROJECT_NAME},
# Since this is the top level CMakeLists.txt, the project name is also accessible
# with ${CMAKE_PROJECT_NAME} (both CMake variables are in-sync within the top level
# build script scope).
project("libchewing_android_jni" LANGUAGES C CXX)

# Import libchewing here:
# never build unnecessary info documents
SET(BUILD_INFO false)
# never build testing code
SET(BUILD_TESTING false)
SET(WITH_SQLITE3 false)
# libchewing is always built for release; the JNI library below still follows the variant.
SET(VARIANT_BUILD_TYPE ${CMAKE_BUILD_TYPE})
SET(CMAKE_BUILD_TYPE Release)

# Reproducible builds: the same commit has to give the same libraries wherever it is built, so
# keep the checkout's path out of the C/C++ output. The build ID goes too, since it is a hash
# that covers the debug info, which is stripped later but still names the build directories.
add_compile_options("-ffile-prefix-map=${CMAKE_SOURCE_DIR}=.")
add_link_options("-Wl,--build-id=none")

add_subdirectory(${CMAKE_SOURCE_DIR}/libs/libchewing EXCLUDE_FROM_ALL)

# Likewise for Rust, whose panic messages name the source files of the crates in Cargo's home.
if (DEFINED ENV{CARGO_HOME})
    SET(CARGO_HOME_DIR "$ENV{CARGO_HOME}")
else ()
    SET(CARGO_HOME_DIR "$ENV{HOME}/.cargo")
endif ()
corrosion_add_target_rustflags(chewing_capi "--remap-path-prefix=${CARGO_HOME_DIR}=/cargo")

# Creates and names a library, sets it as either STATIC
# or SHARED, and provides the relative paths to its source code.
# You can define multiple libraries, and CMake builds them for you.
# Gradle automatically packages shared libraries with your APK.
#
# In this top level CMakeLists.txt, ${CMAKE_PROJECT_NAME} is used to define
# the target library name; in the sub-module's CMakeLists.txt, ${PROJECT_NAME}
# is preferred for the same purpose.
#
# In order to load a library into your app from Java/Kotlin, you must call
# System.loadLibrary() and pass the name of the library defined here;
# for GameActivity/NativeActivity derived applications, the same library name must be
# used in the AndroidManifest.xml file.
add_library(${CMAKE_PROJECT_NAME} SHARED
        # List C/C++ source files with relative paths to this CMakeLists.txt.
        libchewing_android_jni.cpp)

# Specifies libraries CMake should link to your target library. You
# can link libraries from various origins, such as libraries defined in this
# build script, prebuilt third-party libraries, or Android system libraries.
target_link_libraries(${CMAKE_PROJECT_NAME}
        # List libraries link to the target library
        libchewing
        android
        log)

# The Release flags forced above define NDEBUG, which compiles out the verbose logging;
# debug builds of the app keep it.
if (VARIANT_BUILD_TYPE STREQUAL "Debug")
    target_compile_options(${CMAKE_PROJECT_NAME} PRIVATE -UNDEBUG)
endif ()
