#include "gesture_math.h"

#include <gtest/gtest.h>

namespace touchpad::gesture {

TEST(GestureMathTest, ResolvesCardinalDirections) {
  EXPECT_EQ(Direction::kLeft, ResolveDirection(-1.0, 0.0, 1.4));
  EXPECT_EQ(Direction::kRight, ResolveDirection(1.0, 0.0, 1.4));
  EXPECT_EQ(Direction::kUp, ResolveDirection(0.0, -1.0, 1.4));
  EXPECT_EQ(Direction::kDown, ResolveDirection(0.0, 1.0, 1.4));
}

TEST(GestureMathTest, RejectsAmbiguousDirection) {
  EXPECT_EQ(Direction::kAmbiguous, ResolveDirection(1.0, 1.0, 1.4));
}

TEST(GestureMathTest, AppliesDirectionRatio) {
  EXPECT_EQ(Direction::kRight, ResolveDirection(1.5, 1.0, 1.4));
}

}  // namespace touchpad::gesture

