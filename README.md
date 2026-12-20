# MishanyaDLC

Client-side Minecraft mod for Minecraft 1.21.4.

## Platform

- Minecraft 1.21.4
- Fabric Loader 0.16.14
- Fabric API 0.119.2+1.21.4
- Yarn mappings 1.21.4+build.8
- Java 21
- Gradle 8.12
- Fabric Loom 1.10.1

## Project status

This branch contains Stage 1 of the MishanyaDLC refactor: build configuration, resource namespace, metadata, and a minimal Fabric client entrypoint. Existing implementation under the legacy `com.necrozd` package is intentionally retained for subsequent migration stages.

## Build

Use JDK 21 and the Gradle wrapper:

```bash
./gradlew --no-daemon clean build
```
