#pragma once

#include <string_view>

namespace touchpad::gesture {

enum class Direction {
  kLeft,
  kRight,
  kUp,
  kDown,
  kAmbiguous
};

Direction ResolveDirection(double delta_x, double delta_y, double ratio);

std::string_view DirectionName(Direction direction);

}  // namespace touchpad::gesture

