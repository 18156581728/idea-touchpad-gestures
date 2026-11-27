# Security Policy

## Supported versions

Security fixes are provided for the latest published release on a best-effort
basis. This is an early public beta and does not promise long-term support.

## Reporting a vulnerability

Please use the repository's **Security** tab and choose **Report a
vulnerability** to open a private GitHub Security Advisory. Include:

- The affected plugin and native DLL versions.
- Windows and IntelliJ IDEA versions.
- Reproduction steps.
- Impact and any known preconditions.
- Whether the issue requires a malicious configuration, plugin, or local
  process.

If private reporting is unavailable, open a normal issue that asks for a
private contact channel without publishing exploit details.

## Security boundaries

- The plugin executes only actions registered in the current IntelliJ IDEA
  `ActionManager`.
- It does not execute scripts, shell commands, or external processes.
- It does not send touchpad events over the network.
- The native library is loaded from plugin resources.
- Raw coordinate diagnostics are off by default.

Reports about DLL loading, JNI lifetime, out-of-bounds parsing, unsafe action
dispatch, privilege boundaries, or secret leakage are especially relevant.
