# Build the official TinyASR Rust C API for the Android ABI selected by AGP.
set(TINYASR_DIR ${CMAKE_CURRENT_SOURCE_DIR}/tinyasr)
if(NOT EXISTS ${TINYASR_DIR}/Cargo.toml)
    message(FATAL_ERROR "TinyASR submodule is missing. Run: git submodule update --init --recursive")
endif()

find_program(CARGO_EXECUTABLE cargo)
if(NOT CARGO_EXECUTABLE)
    message(FATAL_ERROR "cargo is required to build TinyASR")
endif()

if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(TINYASR_RUST_TARGET aarch64-linux-android)
    set(TINYASR_CLANG_TARGET aarch64-linux-android)
elseif(ANDROID_ABI STREQUAL "armeabi-v7a")
    set(TINYASR_RUST_TARGET armv7-linux-androideabi)
    set(TINYASR_CLANG_TARGET armv7a-linux-androideabi)
    set(TINYASR_RUSTFLAGS -Ctarget-feature=+neon)
elseif(ANDROID_ABI STREQUAL "x86")
    set(TINYASR_RUST_TARGET i686-linux-android)
    set(TINYASR_CLANG_TARGET i686-linux-android)
elseif(ANDROID_ABI STREQUAL "x86_64")
    set(TINYASR_RUST_TARGET x86_64-linux-android)
    set(TINYASR_CLANG_TARGET x86_64-linux-android)
else()
    message(FATAL_ERROR "Unsupported Android ABI for TinyASR: ${ANDROID_ABI}")
endif()

if(CMAKE_HOST_SYSTEM_NAME STREQUAL "Darwin")
    set(TINYASR_NDK_HOST_TAG darwin-x86_64)
elseif(DEFINED ANDROID_NDK_HOST_TAG)
    set(TINYASR_NDK_HOST_TAG ${ANDROID_NDK_HOST_TAG})
else()
    set(TINYASR_NDK_HOST_TAG linux-x86_64)
endif()

set(TINYASR_NDK_BIN ${ANDROID_NDK}/toolchains/llvm/prebuilt/${TINYASR_NDK_HOST_TAG}/bin)
set(TINYASR_AR ${TINYASR_NDK_BIN}/llvm-ar)
string(REPLACE "android-" "" TINYASR_ANDROID_API ${ANDROID_PLATFORM})
set(TINYASR_CLANG ${TINYASR_NDK_BIN}/${TINYASR_CLANG_TARGET}${TINYASR_ANDROID_API}-clang)

string(TOUPPER ${TINYASR_RUST_TARGET} TINYASR_RUST_TARGET_KEY)
string(REPLACE "-" "_" TINYASR_RUST_TARGET_KEY ${TINYASR_RUST_TARGET_KEY})
string(TOLOWER ${TINYASR_RUST_TARGET} TINYASR_RUST_TARGET_ENV)
string(REPLACE "-" "_" TINYASR_RUST_TARGET_ENV ${TINYASR_RUST_TARGET_ENV})

set(TINYASR_CARGO_TARGET_DIR ${CMAKE_BINARY_DIR}/tinyasr-cargo)
set(TINYASR_LIBRARY ${TINYASR_CARGO_TARGET_DIR}/${TINYASR_RUST_TARGET}/release/libtinyasr.a)
file(GLOB_RECURSE TINYASR_SOURCES CONFIGURE_DEPENDS
        ${TINYASR_DIR}/src/*.rs
        ${TINYASR_DIR}/include/*.h)

add_custom_command(
        OUTPUT ${TINYASR_LIBRARY}
        COMMAND ${CMAKE_COMMAND} -E env
        CARGO_TARGET_DIR=${TINYASR_CARGO_TARGET_DIR}
        CARGO_INCREMENTAL=0
        CARGO_ENCODED_RUSTFLAGS=${TINYASR_RUSTFLAGS}
        CC_${TINYASR_RUST_TARGET_ENV}=${TINYASR_CLANG}
        CXX_${TINYASR_RUST_TARGET_ENV}=${TINYASR_CLANG}++
        AR_${TINYASR_RUST_TARGET_ENV}=${TINYASR_AR}
        CARGO_TARGET_${TINYASR_RUST_TARGET_KEY}_LINKER=${TINYASR_CLANG}
        ${CARGO_EXECUTABLE} build --release --features c-api --target ${TINYASR_RUST_TARGET}
        --manifest-path ${TINYASR_DIR}/Cargo.toml
        WORKING_DIRECTORY ${TINYASR_DIR}
        DEPENDS ${TINYASR_SOURCES} ${TINYASR_DIR}/Cargo.toml
        COMMENT "Building TinyASR Rust C API for ${ANDROID_ABI}"
        VERBATIM)

add_custom_target(tinyasr_rust DEPENDS ${TINYASR_LIBRARY})
add_library(tinyasr_rust_lib STATIC IMPORTED GLOBAL)
set_target_properties(tinyasr_rust_lib PROPERTIES IMPORTED_LOCATION ${TINYASR_LIBRARY})
