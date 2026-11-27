#pragma once

#include <cstdint>
#include <functional>
#include <memory>

namespace touchpad {

struct EventFrame {
  int event_type;
  int finger_count;
  double delta_x;
  double delta_y;
  std::int64_t timestamp_nanos;
  int source;
};

using EventCallback = std::function<void(const EventFrame&)>;
using ErrorCallback = std::function<void(int)>;

class TouchpadBackend {
 public:
  virtual ~TouchpadBackend() = default;

  virtual int Start(EventCallback event_callback, ErrorCallback error_callback) = 0;

  virtual void Stop() = 0;

  [[nodiscard]] virtual std::uint64_t Capabilities() const = 0;
};

std::unique_ptr<TouchpadBackend> CreateTouchpadBackend();

}  // namespace touchpad

