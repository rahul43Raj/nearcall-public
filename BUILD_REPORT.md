# NearCall Build Report

## Build Toolchain
- **JDK:** OpenJDK 21.0.13 targeting JVM 17 bytecode
- **Gradle:** 8.8 (`./gradlew`)
- **Android Gradle Plugin:** 8.5.2
- **Kotlin:** 2.0.21 (Compose Compiler + Kotlinx Serialization)
- **Android SDK:** `compileSdk 35`, `minSdk 26`, `targetSdk 35`, `build-tools 35.0.0`

## Compiled & Verified Live-Wired Debug APKs
1. **Public App (`NearCall`)**
   - **Package ID:** `com.ankush.nearcall`
   - **Version:** `1.0.0` (`versionCode = 1`)
   - **Size:** `66,995,678` bytes (`63.9 MiB`)
   - **SHA-256:** `dfb1fffeb89e6b7c26bbed26345f6ff12730eab1b48013ebb505c279fc321aaf`
   - **Isolation Verified:** Zero Owner code, zero `admin endpoints` routes, zero personal phone/email literals in DEX or resources.
