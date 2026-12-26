```markdown
# NecrozClient-main/SECURITY.md

# Security policy

## Supported project

NecrozClient is a client-side Fabric cheat client for Minecraft 1.21.4 (Java 21).
It is multiplayer-first and relies on client state and server-synchronized data.
The mod ID is `necrozd`; its main package is `com.necrozd.client`.

This document covers the security posture of the client itself — user data,
filesystem writes, network behavior, supply chain. It does not describe
anticheat evasion and does not claim that the client is undetectable.

## Reporting vulnerabilities

Report suspected vulnerabilities privately to the project maintainers before
public disclosure. Include the affected version/commit, reproduction steps and
relevant logs, with personal or account-sensitive information removed.

In scope for reports:

- Remote code execution or arbitrary file write through configuration/profile
  loading, mod metadata or command input.
- Session token, account credential or personal data leakage.
- Unexpected outbound network connections or runtime downloads.
- Corruption of persistent client data through malformed input.
- Crash or hang caused by malicious server-supplied packets or entity data.
- Leak of the local filesystem path or username through logs, chat or error
  messages.

## Data handling

- The client must not collect, transmit, log or persist Minecraft session tokens,
  passwords, browser data, cookies or other account secrets.
- Client configuration and profile files must contain only the data required for
  client preferences and feature state.
- ClientStorage is rooted at `gameDir/necrozd/`. File input must be validated and
  bounded before use.
- Malformed or unsupported configuration data must not be silently overwritten.
- Persistent writes must use a temporary file in the same directory and atomic
  replacement where supported, through the project's safe-file layer (`SafeFiles`).
- Tick and render hot paths must not perform disk I/O.
- MemoryOnly mode holds configuration, profile and UI changes in RAM and blocks
  `SafeFiles` writes; it does not delete files already on disk and does not
  guarantee that the process memory is cleared.
- Panic mode's directory hiding and RAM isolation are local privacy measures;
  they are not secure erasure and do not survive forensic recovery of the disk or
  a privileged local process.

## Network and multiplayer behavior

- Use standard Minecraft client/server protocols. Do not fabricate server-to-client
  packets; all traffic the client emits is a vanilla client packet.
- Validate all server-provided values before they affect client state.
- Do not introduce unexplained network connections, runtime downloads, arbitrary
  script execution, process injection or hidden persistence.
- No telemetry, crash reporting, analytics or update endpoints.
- Combat, movement, rotation and automation features are intended to operate on
  multiplayer servers and may be detected or punished by server operators. This
  is expected behavior, not a vulnerability. The project does not guarantee
  undetectability against any anticheat.

## Dependencies and builds

- Declare dependencies in Gradle and review their provenance and permissions
  before adoption.
- Do not load arbitrary external JARs from user-writable directories.
- Build verification is provided by `.github/workflows/build.yml`.
- For official releases, publish SHA-256 checksums via the `releaseChecksums`
  task. Signing via `signRelease` uses an Ed25519 PKCS#8 key held outside the
  repository; verify the signature before distribution.

## Security limitations

- A public JAR cannot be made completely immune to reverse engineering or
  modification. Integrity checks and signed releases help users identify official
  artifacts but cannot prevent all repackaging.
- The mod runs in an environment where the user controls the process, memory and
  installed tools. Panic mode and other client-side privacy controls reduce local
  exposure but cannot guarantee protection from a privileged local user, malware,
  server operators or external process inspection.
- Anticheat systems inspect traffic and behavior. Detection and punishment are
  inherent to the use of the client; the project does not claim immunity to
  Grim, Vulcan, Matrix, Polar, or any other server-side check.
