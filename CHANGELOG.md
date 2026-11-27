# Changelog

All notable changes to this project are documented here.

## v0.2.1 - 2026-11-27

### Changed

- Prefer Windows Precision Touchpad physical coordinates for gesture travel so
  recognition no longer depends on a nearly stationary screen pointer.
- Display the minimum-travel unit with a practical millimeter approximation.
- Package and verify the Windows x64 native DLL together with the plugin.

### Verified

- IntelliJ IDEA 2026.3.0.1 compatibility.
- Three-finger gesture recognition and mapped IDE action execution on the
  development laptop.
- 17 Kotlin/JVM tests, 1 native test, plugin structure verification, and release
  artifact verification.

### Known limitations

- Windows x64 only.
- Three-finger gestures only.
- Unsigned native binary.

## v0.2.0 - 2026-11-26

### Added

- Windows Precision Touchpad three-finger gesture backend.
- Kotlin gesture state machine with threshold, direction, cooldown, and
  cancellation handling.
- Searchable IntelliJ IDEA action mapping.
- Settings, onboarding, diagnostics, and `.tpg` configuration import/export.
