#include "gesture_math.h"

#include <cmath>

namespace touchpad::gesture {

Direction ResolveDirection(double delta_x, double delta_y, double ratio) {
  const double abs_x = std::abs(delta_x);
  const double abs_y = std::abs(delta_y);
  if (abs_x >= abs_y * ratio) {
    return delta_x < 0.0 ? Direction::kLeft : Direction::kRight;
  }
  if (abs_y >= abs_x * ratio) {
    return delta_y < 0.0 ? Direction::kUp : Direction::kDown;
  }
  return Direction::kAmbiguous;
}

std::string_view DirectionName(Direction direction) {
  switch (direction) {
    case Direction::kLeft:
      return "LEFT";
    case Direction::kRight:
      return "RIGHT";
    case Direction::kUp:
      return "UP";
    case Direction::kDown:
      return "DOWN";
    case Direction::kAmbiguous:
      return "AMBIGUOUS";
  }
  return "AMBIGUOUS";
}

}  // namespace touchpad::gesture

