#include "touchpad_backend.h"

#include "touchpad_bridge/touchpad_bridge.h"

#if defined(_WIN32)
#include <windows.h>
#include <winternl.h>
#endif

namespace touchpad {
namespace {

class UnsupportedBackend final : public TouchpadBackend {
 public:
  int Start(EventCallback, ErrorCallback) override {
    return TOUCHPAD_STATUS_UNSUPPORTED;
  }

  void Stop() override {}

  [[nodiscard]] std::uint64_t Capabilities() const override {
    std::uint64_t capabilities = TOUCHPAD_CAPABILITY_NONE;
#if defined(_WIN32)
    using RtlGetVersionFunction = LONG(WINAPI*)(PRTL_OSVERSIONINFOW);
    const HMODULE ntdll = GetModuleHandleW(L"ntdll.dll");
    if (ntdll != nullptr) {
      const auto rtl_get_version =
          reinterpret_cast<RtlGetVersionFunction>(GetProcAddress(ntdll, "RtlGetVersion"));
      RTL_OSVERSIONINFOW version{};
      version.dwOSVersionInfoSize = sizeof(version);
      if (rtl_get_version != nullptr && rtl_get_version(&version) == 0 && version.dwMajorVersion >= 10) {
        capabilities |= TOUCHPAD_CAPABILITY_WINDOWS_11;
      }
    }
#endif
    return capabilities;
  }
};

}  // namespace

#if !defined(TOUCHPAD_HAS_WINRT_BACKEND)
std::unique_ptr<TouchpadBackend> CreateTouchpadBackend() {
  return std::make_unique<UnsupportedBackend>();
}
#endif

}  // namespace touchpad

