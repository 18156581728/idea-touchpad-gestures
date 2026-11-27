# Idea Touchpad Gestures v0.2.1

This is the first public beta of Idea Touchpad Gestures for Windows 11 x64.

## What it does

Map Windows Precision Touchpad three-finger swipes to registered IntelliJ IDEA
actions. The initial defaults are:

- Left: Navigate Back
- Right: Navigate Forward
- Down: Hide Active Tool Window
- Up: Show Tool Window Chooser

## Install

1. Download `idea-touchpad-gestures-0.2.1.zip`.
2. Open **Settings | Plugins** in IntelliJ IDEA 2026.3.x.
3. Choose **Install Plugin from Disk** and select the ZIP.
4. Restart the IDE.
5. Open **Settings | Tools | Touchpad Gestures** and confirm `Running`.

If Windows system gestures consume the same swipes, disable the conflicting
three-finger actions in Windows Touchpad settings.

## Highlights

- Custom action mapping from the live IDE action catalog.
- Per-gesture activation and reset.
- Foreground-only action dispatch.
- Travel, direction, cooldown, cancellation, and inertia filtering.
- Native capability and recent-event diagnostics.
- Local-only processing with raw coordinate logging disabled by default.
- Windows x64 C++/WinRT JNI backend with safe failure handling.

## Compatibility

- Windows 11 x64
- IntelliJ IDEA 2026.3.x
- Microsoft Precision Touchpad

## Verification

- 17 Kotlin/JVM tests passed.
- 1 native GoogleTest passed.
- `check`, `verifyPluginStructure`, and `verifyReleaseArtifacts` passed.
- The ZIP contains `core.jar`, `touchpad_bridge.dll`, and `plugin.xml`.
- The x64 DLL has PE machine `0x8664`.

## Known limitations

- Windows x64 only; no ARM64 package.
- Three-finger swipes only; no two-finger horizontal, four-finger, or combined
  gesture sequences.
- The DLL and ZIP are not code-signed.
- Hardware validation is currently concentrated on one laptop model.
- Microsoft still marks parts of the Precision Touchpad API as pre-release.

## SHA-256

```text
3E533958F29802519245DCE6768A182D32816B4DAD0094673F7BFD15F953E4F8  idea-touchpad-gestures-0.2.1.zip
```
