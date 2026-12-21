# Security policy

## Supported project

NecrozClient is a client-side Fabric mod for Minecraft 1.21.4 (Java 21). It is multiplayer-first and relies on client state and server-synchronized data. The mod ID is `necrozd`; its main package is `com.necrozd.client`.

## Reporting vulnerabilities

Report suspected vulnerabilities privately to the project maintainers before public disclosure. Include the affected version/commit, reproduction steps and relevant logs, while removing personal or account-sensitive information.

## Data handling

- The client must not collect, transmit, log or persist Minecraft session tokens, passwords, browser data, cookies or other account secrets.
- Client configuration and profile files must contain only the data required for client preferences and feature state.
- ClientStorage is rooted at `gameDir/necrozd/`. File input must be validated and bounded before use.
- Malformed or unsupported configuration data must not be silently overwritten.
- Persistent writes must use a temporary file in the same directory and atomic replacement where supported, through the project's safe-file layer.
- Tick and render hot paths must not perform disk I/O. Panic mode's directory hiding and RAM isolation are local privacy measures; they are not secure erasure or a guarantee against forensic recovery.

## Network and multiplayer behavior

- Use standard Minecraft client/server protocols and validate all server-provided values before they affect client state.
- Do not introduce unexplained network connections, runtime downloads, arbitrary script execution, process injection or hidden persistence.
- Do not add functionality intended to bypass server-side validation, anti-cheat systems or server protections.
- Do not use an integrated-server implementation as a substitute for multiplayer behavior.

## Dependencies and builds

- Declare dependencies in Gradle and review their provenance and permissions before adoption.
- Do not load arbitrary external JARs from user-writable directories.
- Build verification is provided by `.github/workflows/build.yml`.
- For official releases, publish SHA-256 checksums. If release signing is introduced, keep signing keys outside the source repository and verify signatures before distribution.

## Security limitations

A public JAR cannot be made completely immune to reverse engineering or modification. Integrity checks and signed releases can help users identify official artifacts, but cannot prevent all repackaging.

The mod runs in an environment where the user controls the process, memory and installed tools. Panic mode and other client-side privacy controls reduce local exposure but cannot guarantee protection from a privileged local user, malware, server operators or external process inspection.
