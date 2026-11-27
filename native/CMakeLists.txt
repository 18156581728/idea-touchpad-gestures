cmake_minimum_required(VERSION 3.28)

project(touchpad_bridge LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
if(MSVC)
  set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
endif()

option(TOUCHPAD_BUILD_TESTS "Build native unit tests" OFF)
option(TOUCHPAD_ENABLE_WINRT_BACKEND "Build the Windows Precision Touchpad backend" ON)
option(TOUCHPAD_REQUIRE_WINRT_BACKEND "Fail configuration when the WinRT backend is unavailable" ON)

if(NOT JAVA_HOME)
  message(FATAL_ERROR "JAVA_HOME must point to a JDK or JetBrains Runtime.")
endif()

find_path(JNI_INCLUDE_DIR
  NAMES jni.h
  HINTS
    "${JAVA_HOME}/include"
    "$ENV{JAVA_HOME}/include"
  NO_DEFAULT_PATH
  REQUIRED
)
find_path(JNI_MD_INCLUDE_DIR
  NAMES jni_md.h
  HINTS
    "${JAVA_HOME}/include/win32"
    "$ENV{JAVA_HOME}/include/win32"
  NO_DEFAULT_PATH
  REQUIRED
)

set(TOUCHPAD_SOURCES
  src/jni_bridge.cpp
  src/touchpad_session.cpp
  src/unsupported_backend.cpp
  src/gesture_math.cpp
)

if(TOUCHPAD_ENABLE_WINRT_BACKEND)
  find_path(CPPWINRT_INCLUDE_DIR
    NAMES winrt/Windows.UI.Input.h
    HINTS ENV CPPWINRT_INCLUDE
    PATH_SUFFIXES include
  )
  if(CPPWINRT_INCLUDE_DIR)
    list(APPEND TOUCHPAD_SOURCES src/windows_touchpad_backend.cpp)
    set(TOUCHPAD_HAS_WINRT_BACKEND ON)
  else()
    if(TOUCHPAD_REQUIRE_WINRT_BACKEND)
      message(FATAL_ERROR
        "C++/WinRT headers were not found. Install Microsoft.Windows.CppWinRT and set "
        "CPPWINRT_INCLUDE to its include directory.")
    endif()
    message(WARNING "C++/WinRT headers were not found; building the unsupported touchpad backend")
  endif()
endif()

add_library(touchpad_bridge SHARED ${TOUCHPAD_SOURCES})

target_include_directories(touchpad_bridge
  PRIVATE
    include
    src
    ${JNI_INCLUDE_DIR}
    ${JNI_MD_INCLUDE_DIR}
)

if(TOUCHPAD_HAS_WINRT_BACKEND)
  target_compile_definitions(touchpad_bridge PRIVATE TOUCHPAD_HAS_WINRT_BACKEND=1)
  target_include_directories(touchpad_bridge PRIVATE ${CPPWINRT_INCLUDE_DIR})
  target_link_libraries(touchpad_bridge PRIVATE WindowsApp runtimeobject)
endif()

if(MSVC)
  set_property(
    TARGET touchpad_bridge
    PROPERTY MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>"
  )
  target_compile_definitions(
    touchpad_bridge
    PRIVATE
      _WIN32_WINNT=0x0A00
      NTDDI_VERSION=0x0A000010
  )
  target_compile_options(touchpad_bridge PRIVATE /W4 /permissive- /EHsc /utf-8)
  target_compile_definitions(touchpad_bridge PRIVATE UNICODE _UNICODE NOMINMAX WIN32_LEAN_AND_MEAN)
else()
  target_compile_options(touchpad_bridge PRIVATE -Wall -Wextra -Wpedantic)
endif()

set_target_properties(touchpad_bridge PROPERTIES
  OUTPUT_NAME "touchpad_bridge"
  PREFIX ""
  SUFFIX ".dll"
)

if(TOUCHPAD_BUILD_TESTS)
  enable_testing()
  include(FetchContent)
  FetchContent_Declare(
    googletest
    GIT_REPOSITORY https://github.com/google/googletest.git
    GIT_TAG v1.17.0
    GIT_SHALLOW TRUE
  )
  set(gtest_force_shared_crt OFF CACHE BOOL "" FORCE)
  FetchContent_MakeAvailable(googletest)

  add_executable(touchpad_native_tests
    tests/gesture_math_test.cpp
    src/gesture_math.cpp
  )
  target_include_directories(touchpad_native_tests PRIVATE include src)
  target_link_libraries(touchpad_native_tests PRIVATE GTest::gtest_main)
  add_test(NAME touchpad_native_tests COMMAND touchpad_native_tests)

  add_executable(touchpad_injector tests/touchpad_injector.cpp)
  target_compile_definitions(
    touchpad_injector
    PRIVATE
      UNICODE
      _UNICODE
      NOMINMAX
      WIN32_LEAN_AND_MEAN
      _WIN32_WINNT=0x0A00
      NTDDI_VERSION=0x0A000010
  )
  target_compile_options(touchpad_injector PRIVATE /W4 /permissive- /EHsc /utf-8)
  target_link_libraries(touchpad_injector PRIVATE user32)
endif()

