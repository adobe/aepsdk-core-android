# Managing Gradle Dependencies

Our getting started guide and the Android installation instructions generated for Mobile Properties in [Data Collection UI](https://developer.adobe.com/client-sdks/documentation/getting-started/get-the-sdk/) use dynamic versioning for Gradle dependencies. This is done to simplify getting started with the latest versions of our SDKs 

Use of dynamic dependency version is not recommended as it makes builds non-deterministic. This causes builds to break without any obvious change, and worse, can be caused by a transitive dependency that the build author has no control over.

To have predictable builds, follow one of these approaches when managing gradle dependencies. 

## Resolve dependencies using IDE

To ensure consistent builds, it is best to explicitly specify the versions of dependencies and manually update them as necessary. This allows for full control over version updates and the ability to thoroughly review the dependency changelog and assess the changes before implementation.

IDEs such as Android Studio or IntelliJ highlight dynamic or outdated dependencies as warnings. Follow the suggestions provided to update them to appropriate version.

![Dynamic dependency warning](../assets/dependencies_hint1.png)
![Outdated dependency warning](../assets/dependencies_hint2.png)

## Locking dependency versions

Gradle dependency locking is a feature that allows developers to lock the versions of dependencies used in a project, ensuring that the same versions are used consistently across different builds and environments. This increases build's stability and predictability, and prevents version conflicts or unexpected behavior caused by using different versions of dependencies.

For instructions on how to enable and utilize dependency locking within your project, please refer to the following resource: [https://docs.gradle.org/current/userguide/dependency_locking.html](https://docs.gradle.org/current/userguide/dependency_locking.html)

## Known issues

### Manifest merger fails with duplicate `androidx.vectordrawable` namespace on Android Gradle Plugin 9

Apps that build with Android Gradle Plugin (AGP) 9.0 or later may fail at the `process<Variant>MainManifest` task with the following error:

```
Namespace 'androidx.vectordrawable' is used in multiple modules and/or libraries:
androidx.vectordrawable:vectordrawable-animated:1.0.0, androidx.vectordrawable:vectordrawable:1.0.0.
Please ensure that all modules and libraries have a unique namespace.
```

Mobile Core declares a dependency on `androidx.appcompat:appcompat:1.0.0`, which transitively brings in `androidx.vectordrawable:vectordrawable:1.0.0` and `androidx.vectordrawable:vectordrawable-animated:1.0.0`. Both of these library versions declare the same namespace, and AGP 9 requires every library namespace to be unique. Apps that already declare a newer version of AppCompat, either directly or through another library such as Material Components, are not affected.

To resolve the error, add **one** of the following dependencies to your app module. Gradle resolves the conflict to the highest requested version, so the older versions requested by Mobile Core are no longer used.

**Option 1:** Declare AppCompat 1.1.0 or newer.

#### Kotlin

```kotlin
dependencies {
    implementation("androidx.appcompat:appcompat:1.1.0")
}
```

#### Groovy

```groovy
dependencies {
    implementation 'androidx.appcompat:appcompat:1.1.0'
}
```

**Option 2:** Declare VectorDrawable 1.1.0 or newer and VectorDrawable Animated 1.1.0 or newer.

#### Kotlin

```kotlin
dependencies {
    implementation("androidx.vectordrawable:vectordrawable:1.1.0")
    implementation("androidx.vectordrawable:vectordrawable-animated:1.1.0")
}
```

#### Groovy

```groovy
dependencies {
    implementation 'androidx.vectordrawable:vectordrawable:1.1.0'
    implementation 'androidx.vectordrawable:vectordrawable-animated:1.1.0'
}
```

The versions shown are the minimum versions that resolve the error, and they are compatible with every `minSdk` and `compileSdk` supported by Mobile Core. Newer versions also resolve the error, but check that the version you choose is compatible with your app's `minSdk` and `compileSdk`. For example, AppCompat 1.8.0 requires `minSdk` 23 or higher.
