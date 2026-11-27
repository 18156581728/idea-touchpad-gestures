#include "touchpad_backend.h"

#if defined(TOUCHPAD_HAS_WINRT_BACKEND) && defined(_WIN32)

#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.UI.Core.h>
#include <winrt/Windows.UI.Input.h>
#include <windows.h>

#include <atomic>
#include <chrono>
#include <future>
#include <mutex>
#include <thread>
#include <unordered_map>

#include "touchpad_bridge/touchpad_bridge.h"

namespace touchpad {
namespace {

namespace winui = winrt::Windows::UI::Core;
namespace wininput = winrt::Windows::UI::Input;

constexpr float kHimetricUnitsPerNormalizedUnit = 5000.0F;
constexpr float kPixelUnitsPerNormalizedUnit = 500.0F;

std::int64_t MonotonicNanos() {
  return std::chrono::duration_cast<std::chrono::nanoseconds>(
             std::chrono::steady_clock::now().time_since_epoch())
      .count();
}

class WindowsTouchpadBackend final : public TouchpadBackend {
 public:
  ~WindowsTouchpadBackend() override {
    Stop();
  }

  int Start(EventCallback event_callback, ErrorCallback error_callback) override {
    if (started_.exchange(true)) {
      return TOUCHPAD_STATUS_ALREADY_STARTED;
    }

    event_callback_ = std::move(event_callback);
    error_callback_ = std::move(error_callback);
    std::promise<int> startup_result;
    auto result = startup_result.get_future();
    thread_ = std::thread([this, result = std::move(startup_result)]() mutable {
      Run(std::move(result));
    });

    if (result.wait_for(std::chrono::seconds(5)) != std::future_status::ready) {
      Stop();
      return TOUCHPAD_STATUS_INITIALIZATION_FAILED;
    }
    const int status = result.get();
    if (status != TOUCHPAD_STATUS_OK) {
      Stop();
    }
    return status;
  }

  void Stop() override {
    if (!started_.exchange(false)) {
      return;
    }
    const DWORD thread_id = thread_id_.load();
    if (thread_id != 0) {
      PostThreadMessageW(thread_id, WM_QUIT, 0, 0);
    }
    if (thread_.joinable()) {
      thread_.join();
    }
    thread_id_.store(0);
  }

  [[nodiscard]] std::uint64_t Capabilities() const override {
    return capabilities_.load();
  }

 private:
  void Run(std::promise<int> startup_result) {
    bool apartment_initialized = false;
    try {
      winrt::init_apartment(winrt::apartment_type::multi_threaded);
      apartment_initialized = true;
      thread_id_.store(GetCurrentThreadId());

      if (!wininput::TouchpadGesturesController::IsSupported()) {
        startup_result.set_value(TOUCHPAD_STATUS_UNSUPPORTED);
        winrt::uninit_apartment();
        return;
      }

      controller_ = wininput::TouchpadGesturesController::CreateForProcess();
      controller_.SupportedGestures(
          wininput::TouchpadGlobalGestureKinds::ThreeFingerManipulations);
      controller_.Enabled(true);
      capabilities_.store(
          TOUCHPAD_CAPABILITY_WINDOWS_11 |
          TOUCHPAD_CAPABILITY_PRECISION_TOUCHPAD |
          TOUCHPAD_CAPABILITY_THREE_FINGER);

      pointer_pressed_token_ =
          controller_.PointerPressed([this](auto const&, winui::PointerEventArgs const& args) {
            try {
              OnPointerPressed(args);
            } catch (...) {
              OnCallbackFailure();
            }
          });
      pointer_moved_token_ =
          controller_.PointerMoved([this](auto const&, winui::PointerEventArgs const& args) {
            try {
              OnPointerMoved(args);
            } catch (...) {
              OnCallbackFailure();
            }
          });
      pointer_released_token_ =
          controller_.PointerReleased([this](auto const&, winui::PointerEventArgs const& args) {
            try {
              OnPointerReleased(args);
            } catch (...) {
              OnCallbackFailure();
            }
          });

      startup_result.set_value(TOUCHPAD_STATUS_OK);

      MSG message{};
      while (GetMessageW(&message, nullptr, 0, 0) > 0) {
        TranslateMessage(&message);
        DispatchMessageW(&message);
      }

      if (gesture_active_) {
        Emit(TOUCHPAD_EVENT_CANCEL, 0.0, 0.0);
        gesture_active_ = false;
      }
      if (controller_ != nullptr) {
        controller_.Enabled(false);
        controller_.PointerPressed(pointer_pressed_token_);
        controller_.PointerMoved(pointer_moved_token_);
        controller_.PointerReleased(pointer_released_token_);
        controller_ = nullptr;
      }
      capabilities_.store(TOUCHPAD_CAPABILITY_NONE);
      if (apartment_initialized) {
        winrt::uninit_apartment();
      }
    } catch (...) {
      try {
        startup_result.set_value(TOUCHPAD_STATUS_INITIALIZATION_FAILED);
      } catch (...) {
      }
      if (error_callback_) {
        error_callback_(TOUCHPAD_STATUS_INITIALIZATION_FAILED);
      }
      capabilities_.store(TOUCHPAD_CAPABILITY_NONE);
      if (apartment_initialized) {
        winrt::uninit_apartment();
      }
    }
  }

  void OnPointerPressed(winui::PointerEventArgs const& args) {
    const auto pointer_id = args.CurrentPoint().PointerId();
    const auto position = NormalizedPosition(args.CurrentPoint());
    points_[pointer_id] = position;
    if (points_.size() == 3 && !gesture_active_) {
      gesture_active_ = true;
      last_centroid_ = Centroid();
      Emit(TOUCHPAD_EVENT_BEGIN, 0.0, 0.0);
    }
  }

  void OnPointerMoved(winui::PointerEventArgs const& args) {
    if (!gesture_active_) {
      return;
    }
    const auto pointer_id = args.CurrentPoint().PointerId();
    const auto found = points_.find(pointer_id);
    if (found == points_.end()) {
      return;
    }
    found->second = NormalizedPosition(args.CurrentPoint());
    const auto centroid = Centroid();
    const double delta_x = centroid.X - last_centroid_.X;
    const double delta_y = centroid.Y - last_centroid_.Y;
    last_centroid_ = centroid;
    if (delta_x != 0.0 || delta_y != 0.0) {
      Emit(TOUCHPAD_EVENT_UPDATE, delta_x, delta_y);
    }
  }

  void OnPointerReleased(winui::PointerEventArgs const& args) {
    if (gesture_active_) {
      Emit(TOUCHPAD_EVENT_END, 0.0, 0.0);
      gesture_active_ = false;
      points_.clear();
      return;
    }
    points_.erase(args.CurrentPoint().PointerId());
  }

  void OnCallbackFailure() {
    if (gesture_active_) {
      Emit(TOUCHPAD_EVENT_CANCEL, 0.0, 0.0);
      gesture_active_ = false;
    }
    points_.clear();
    if (error_callback_) {
      error_callback_(TOUCHPAD_STATUS_INTERNAL_ERROR);
    }
  }

  [[nodiscard]] winrt::Windows::Foundation::Point NormalizedPosition(
      const winrt::Windows::UI::Input::PointerPoint& point) const {
    POINTER_TOUCH_INFO touchpad_info{};
    if (GetPointerTouchpadInfo(point.PointerId(), &touchpad_info)) {
      return {
          static_cast<float>(touchpad_info.pointerInfo.ptHimetricLocation.x) /
              kHimetricUnitsPerNormalizedUnit,
          static_cast<float>(touchpad_info.pointerInfo.ptHimetricLocation.y) /
              kHimetricUnitsPerNormalizedUnit,
      };
    }

    if (point.IsPhysicalPositionSupported()) {
      const auto physical = point.PhysicalPosition();
      return {
          physical.X / kHimetricUnitsPerNormalizedUnit,
          physical.Y / kHimetricUnitsPerNormalizedUnit,
      };
    }

    const auto position = point.Position();
    return {
        position.X / kPixelUnitsPerNormalizedUnit,
        position.Y / kPixelUnitsPerNormalizedUnit,
    };
  }

  [[nodiscard]] winrt::Windows::Foundation::Point Centroid() const {
    double x = 0.0;
    double y = 0.0;
    for (const auto& [_, point] : points_) {
      x += point.X;
      y += point.Y;
    }
    const double count = static_cast<double>(points_.size());
    return {
        static_cast<float>(x / count),
        static_cast<float>(y / count),
    };
  }

  void Emit(int event_type, double delta_x, double delta_y) {
    if (event_callback_) {
      event_callback_(EventFrame{
          .event_type = event_type,
          .finger_count = 3,
          .delta_x = delta_x,
          .delta_y = delta_y,
          .timestamp_nanos = MonotonicNanos(),
          .source = TOUCHPAD_SOURCE_PRECISION_TOUCHPAD,
      });
    }
  }

  std::atomic<bool> started_{false};
  std::atomic<std::uint64_t> capabilities_{TOUCHPAD_CAPABILITY_NONE};
  std::thread thread_;
  std::atomic<DWORD> thread_id_{0};
  wininput::TouchpadGesturesController controller_{nullptr};
  winrt::event_token pointer_pressed_token_{};
  winrt::event_token pointer_moved_token_{};
  winrt::event_token pointer_released_token_{};
  EventCallback event_callback_;
  ErrorCallback error_callback_;
  std::unordered_map<std::uint32_t, winrt::Windows::Foundation::Point> points_;
  winrt::Windows::Foundation::Point last_centroid_{};
  bool gesture_active_ = false;
};

}  // namespace

std::unique_ptr<TouchpadBackend> CreateTouchpadBackend() {
  return std::make_unique<WindowsTouchpadBackend>();
}

}  // namespace touchpad

#endif

