# Contributing

Thanks for helping improve Idea Touchpad Gestures.

## Before opening an issue

Search existing issues first. For a bug report, include:

- Windows version and architecture.
- IntelliJ IDEA version and build number.
- Touchpad vendor and model, if available.
- Gesture direction and the action you expected.
- Whether the setting page reports `Running`, `Disabled`, or `Failed`.
- Redacted diagnostics or relevant log lines.

Do not post credentials, personal file paths, project source, full IDE
configuration directories, or unredacted logs.

## Development setup

Use a Windows 11 x64 machine and JetBrains Runtime 25 or JDK 25.

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2026.3\jbr"
.\gradlew.bat check verifyPluginStructure verifyReleaseArtifacts
```

The verified x64 native DLL is committed so the plugin can be built without a
C++ toolchain. Rebuilding native code requires Visual Studio 2022 C++ build
tools, Windows SDK 10.0.26100 or newer, CMake 3.28+, Ninja, and C++/WinRT.

```powershell
.\scripts\build-native.ps1 -Preset windows-x64-ninja-release -JavaHome $env:JAVA_HOME
```

## Pull requests

- Keep each pull request focused on one behavior or documentation change.
- Add or update tests for recognition, settings, native boundaries, or action
  dispatch changes where practical.
- Run the Gradle verification commands above before submitting.
- Preserve foreground-only execution and the registered-action security model.
- Do not add script, shell, or arbitrary process execution.
- Keep diagnostic logging free of raw coordinates unless the user explicitly
  opts in.
- Update the README and CHANGELOG when behavior or compatibility changes.

Use clear Conventional Commit-style messages, for example
`fix(native): handle missing physical position`.

## Hardware reports

Reports from additional Precision Touchpad models are valuable. Include the
touchpad vendor/model, Windows build, IDE build, directions tested, system
gesture configuration, and whether normal two-finger scrolling remained
unchanged. Do not include a serial number or device instance path.
