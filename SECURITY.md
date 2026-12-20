# Security policy

## Scope

NECROZDLC is a Minecraft client. It must not collect, transmit, log, or persist Minecraft session tokens, passwords, browser data, cookies, or other account secrets.

---

## Description

NECROZDLC is a modular Minecraft client built on Fabric. It includes a module system, a HUD editor, and a set of features for customizing display and behavior in both single-player and multiplayer.

---

## Defensive controls

- Configuration files contain only display settings and module preferences. Storing credentials in them is prohibited.
- JSON input is treated as data and validated against expected types. Unsupported or corrupted files must not cause silent overwrites. Add limits: maximum file size, nesting depth, and maximum number of elements.
- When writing configuration files, use a temporary file in the same directory and perform an atomic replacement (where the filesystem supports it). Define an explicit fallback if an atomic operation is not possible.
- Do not add code that downloads anything at runtime, executes arbitrary scripts, creates hidden persistence, injects into other processes, or establishes unexplained network connections.
- All dependencies must be declared in Gradle. Review any changes. Do not load external JARs from directories that the user can write to.
- Publish SHA-256 checksums for every official release. Sign artifacts with a key stored outside the source repository, and verify signatures before distributing.

---

## Limitations

A public JAR cannot be made completely immune to reverse engineering or modification. Integrity checks help users distinguish official builds from modified ones, but they cannot prevent all forms of repackaging. Do not promise “perfect” protection.

Furthermore, the client runs in an environment where the user can modify memory and use third-party tools. This means that “protecting” individual features from external interference is really about reducing risk, not about providing an absolute guarantee.

---

## Reporting

Report suspected vulnerabilities privately to the project maintainers — before any public disclosure.

---

## 0.8.0 controls

NECROZDLC 0.8.0 is a modular Minecraft client built on Fabric. It combines a module system, a HUD editor, and features for customizing display and behavior in single-player and multiplayer.

- **Network & multiplayer.** The client handles standard Minecraft packets. Any custom structures must undergo strict validation (type, size, allowed values). For optional HTTP requests, set timeouts and verify certificates. Do not create connections that look like an attempt to bypass game mechanics or to transmit data outside official protocols.
- **Modules.** Modules should be broadly isolated. Do not allow one module to arbitrarily modify the internal state of another or to alter memory outside its designated context. The registry rejects duplicates by ID and by name.
- **Movement & multiplayer.** Functions that affect movement and character state rely on local input and the standard player state. Do not implement workarounds that bypass server-side physics validation. Server-side validation is the primary protection mechanism; using features that provide an unfair advantage can trigger anti-cheat systems and result in a ban.
- **HUD & UI.** Coordinates, scales, and other parameters are clamped to finite, bounded ranges before they are used. The editor does not execute scripts, load external plugins, or make network requests. Drag-and-drop data stays in memory; settings are written when the editor is closed.
- **Configs & input.** The same rules as in the general section apply. Additionally, enforce limits on size, depth, and element count so that a corrupted file does not cause a memory overflow.
- **Dependencies.** The runtime dependency set is intentionally limited to Fabric Loader and Fabric API. Do not add new libraries unless a specific feature requires them, and only after their provenance has been reviewed.
- **Logs.** Record event IDs and technical error codes. Do not write sensitive or personal data to logs.
