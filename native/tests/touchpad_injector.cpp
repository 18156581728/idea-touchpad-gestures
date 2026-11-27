#include <windows.h>

#include <array>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <string_view>
#include <thread>

namespace {

constexpr int kFingerCount = 3;
constexpr int kFrameCount = 12;
constexpr LONG kDeviceWidth = 6000;
constexpr LONG kDeviceHeight = 4000;
constexpr LONG kDistancePerFrame = 200;
constexpr auto kFrameDelay = std::chrono::milliseconds(25);

BOOL CALLBACK FindProcessWindow(HWND window, LPARAM parameter) {
  const auto target_process = static_cast<DWORD>(parameter);
  DWORD process_id = 0;
  GetWindowThreadProcessId(window, &process_id);
  if (process_id == target_process && IsWindowVisible(window)) {
    SetPropW(window, L"TouchpadInjectorTarget", reinterpret_cast<HANDLE>(1));
    return FALSE;
  }
  return TRUE;
}

HWND FindMainWindow(DWORD process_id) {
  EnumWindows(FindProcessWindow, process_id);
  HWND target = nullptr;
  EnumWindows(
      [](HWND window, LPARAM parameter) {
        if (GetPropW(window, L"TouchpadInjectorTarget") != nullptr) {
          *reinterpret_cast<HWND*>(parameter) = window;
          return FALSE;
        }
        return TRUE;
      },
      reinterpret_cast<LPARAM>(&target));
  if (target != nullptr) {
    RemovePropW(target, L"TouchpadInjectorTarget");
  }
  return target;
}

POINTER_TOUCH_INFO MakeContact(
    int index,
    LONG center_x,
    LONG center_y,
    POINTER_FLAGS flags) {
  POINTER_TOUCH_INFO contact{};
  contact.pointerInfo.pointerType = PT_TOUCHPAD;
  contact.pointerInfo.pointerId = static_cast<UINT32>(100 + index);
  GetCursorPos(&contact.pointerInfo.ptPixelLocation);
  contact.pointerInfo.ptHimetricLocation = {
      center_x + (index - 1) * 350,
      center_y,
  };
  contact.pointerInfo.pointerFlags =
      index == 0 ? flags | POINTER_FLAG_PRIMARY : flags;
  contact.touchFlags = TOUCH_FLAG_NONE;
  contact.touchMask =
      TOUCH_MASK_CONTACTAREA | TOUCH_MASK_ORIENTATION | TOUCH_MASK_PRESSURE;
  contact.rcContact = {
      contact.pointerInfo.ptHimetricLocation.x - 50,
      contact.pointerInfo.ptHimetricLocation.y - 50,
      contact.pointerInfo.ptHimetricLocation.x + 50,
      contact.pointerInfo.ptHimetricLocation.y + 50,
  };
  contact.orientation = 0;
  contact.pressure = 32000;
  return contact;
}

int InjectFrame(
    HSYNTHETICPOINTERDEVICE device,
    LONG center_x,
    POINTER_FLAGS flags) {
  std::array<POINTER_TYPE_INFO, kFingerCount> pointers{};
  for (int index = 0; index < kFingerCount; ++index) {
    pointers[index].type = PT_TOUCHPAD;
    pointers[index].touchInfo =
        MakeContact(index, center_x, kDeviceHeight / 2, flags);
  }
  if (!InjectSyntheticPointerInput(
          device,
          pointers.data(),
          static_cast<UINT32>(pointers.size()))) {
    std::fprintf(stderr, "InjectSyntheticPointerInput failed: %lu\n", GetLastError());
    return static_cast<int>(GetLastError());
  }
  return 0;
}

}  // namespace

int wmain(int argc, wchar_t** argv) {
  if (argc < 2) {
    std::fprintf(stderr, "usage: touchpad_injector.exe <idea-process-id> [left|right]\n");
    return 2;
  }

  const DWORD process_id =
      static_cast<DWORD>(std::wcstoul(argv[1], nullptr, 10));
  const bool move_right = argc >= 3 && std::wstring_view(argv[2]) == L"right";
  const HWND target = FindMainWindow(process_id);
  if (target == nullptr) {
    std::fprintf(stderr, "Could not find IDEA window for process %lu\n", process_id);
    return 3;
  }
  ShowWindow(target, SW_RESTORE);
  BringWindowToTop(target);
  SetForegroundWindow(target);
  std::this_thread::sleep_for(std::chrono::milliseconds(500));
  if (GetForegroundWindow() != target) {
    std::fprintf(stderr, "Target window did not become foreground.\n");
    return 4;
  }
  const bool gesture_only = argc >= 4 && std::wstring_view(argv[3]) == L"gesture-only";

  SYNTHETIC_DEVICE_CREATION_PARAMS parameters{};
  parameters.pointerType = PT_TOUCHPAD;
  parameters.maxCount = kFingerCount;
  parameters.feedbackMode = POINTER_FEEDBACK_NONE;
  parameters.hMonitor = nullptr;
  parameters.deviceWidth = kDeviceWidth;
  parameters.deviceHeight = kDeviceHeight;
  parameters.options =
      gesture_only
          ? static_cast<SYNTHETIC_DEVICE_CREATION_OPTIONS>(
                SDCO_PHYSICAL_SIZE | SDCO_TOUCHPAD_GESTURE_ONLY)
          : SDCO_PHYSICAL_SIZE;

  HSYNTHETICPOINTERDEVICE device = CreateSyntheticPointerDevice2(&parameters);
  if (device == nullptr) {
    std::fprintf(stderr, "CreateSyntheticPointerDevice2 failed: %lu\n", GetLastError());
    return static_cast<int>(GetLastError());
  }

  int result = 0;
  LONG center_x = kDeviceWidth / 2;
  try {
    result = InjectFrame(
        device,
        center_x,
        POINTER_FLAG_DOWN | POINTER_FLAG_INRANGE | POINTER_FLAG_INCONTACT);
    if (result == 0) {
      for (int frame = 0; frame < kFrameCount; ++frame) {
        center_x += move_right ? kDistancePerFrame : -kDistancePerFrame;
        result = InjectFrame(
            device,
            center_x,
            POINTER_FLAG_UPDATE | POINTER_FLAG_INRANGE | POINTER_FLAG_INCONTACT);
        if (result != 0) {
          break;
        }
        std::this_thread::sleep_for(kFrameDelay);
      }
    }
    if (result == 0) {
      result = InjectFrame(
          device,
          center_x,
          POINTER_FLAG_UP | POINTER_FLAG_INRANGE);
    }
  } catch (...) {
    result = 1;
  }

  DestroySyntheticPointerDevice(device);
  if (result == 0) {
    std::printf(
        "Injected three-finger %s swipe into process %lu\n",
        move_right ? "right" : "left",
        process_id);
  }
  return result;
}
