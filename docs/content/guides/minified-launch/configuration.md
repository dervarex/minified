---
title: Launching Configuration
description: Learn how to configure the Minecraft launch process with Minified.
---


## 1. The LaunchConfiguration
The `LaunchConfiguration` is the central configuration object for launching Minecraft with Minified.
It can be built using the `LaunchConfiguration.Builder` class, which provides a fluent API for setting various launch parameters.

Example usage:

<Tabs>
  <TabItem label="Java">

```java
LaunchConfiguration config = new LaunchConfiguration.Builder()
        .downloadThreads(10)
        .launcherName("YourLauncherName")
        .launcherVersion("1.0.0")
        .assetsDirectory(Path.of("<assets-directory>"))
        .librariesDirectory(Path.of("<libraries-directory>"))
        .jarFile(Path.of("<client.jar>"))
        .isDemoUser(false)
        .loader(new VanillaLoader("1.21.11"))
        .build();
```

  </TabItem>

  <TabItem label="Kotlin">

```kotlin
val config = LaunchConfiguration.Builder()
    .downloadThreads(10)
    .launcherName("YourLauncherName")
    .launcherVersion("1.0.0")
    .assetsDirectory(Path.of("<assets-directory>"))
    .librariesDirectory(Path.of("<libraries-directory>"))
    .jarFile(Path.of("<client.jar>"))
    .isDemoUser(false)
    .loader(VanillaLoader("1.21.11"))
    .build()
```

  </TabItem>
</Tabs>

## 2. Fields

Configure how Minecraft is downloaded, prepared, and launched.

See [the API Documentation](/api/com.dervarex.minified.launch.launch/LaunchConfiguration/)

:::caution[There's no resolutionWidth()/resolutionHeight() builder method]
`resolutionWidth` and `resolutionHeight` can't be set individually - the only way to change them is `.resolution(width, height)`, which sets both at once and also flips an internal `customResolution` flag to `true`. Without calling `.resolution(...)`, that flag stays `false` and the 1920×1080 defaults are used regardless of what you might expect the fields to contain.
:::