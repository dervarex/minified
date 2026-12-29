---
title: Quick Start
description: Start from scratch with Minified.
---


## 1. Create the Project

1. Open **IntelliJ IDEA**.
2. Select **New Project** -> **Java/Kotlin** (Build System: Gradle).

---

## 2. Configure Gradle

Open your `build.gradle` file and add the repository and dependency:

```groovy
repositories {
    mavenCentral()
}

dependencies {
    // Replace {{version}} with your preferred version
    implementation 'io.github.dervarex.minified:minified-launch:{{version}}'
}
```
`minified-launch` already brings `minified-auth`, `minified-java`, `minified-utils` and `minified-events` with it, so you only need this one. `minified-modrinth` and `minified-worlds` are separate, add them if you want to use them.

Now, reload the Gradle project to download the dependencies.

Once that finishes, you can start coding your launcher.
