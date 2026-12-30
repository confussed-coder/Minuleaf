# Third-party notices · Minuleaf 0.2.0

Minuleaf's original code is licensed under the [GNU General Public License, version 3 only](LICENSE) (GPL-3.0-only). The components below retain their respective copyrights, license terms and notices. No trademark rights are granted.

Исходный код Minuleaf распространяется под [GNU GPL только версии 3](LICENSE) (GPL-3.0-only). У сторонних компонентов сохраняются собственные лицензии и уведомления об авторских правах. Права на товарные знаки не передаются. Копии лицензий и уведомлений находятся в каталоге [licenses](licenses/).

## Android release

The release dependency graph uses the [Apache License 2.0](licenses/Apache-2.0.txt), with additional terms for parts of the Kotlin standard library listed below. The table groups related Gradle modules, including their Android and JVM variants. Version platforms (BOMs) select versions at build time.

| Project and contributors | Modules | Version |
| --- | --- | --- |
| [AndroidX](https://android.googlesource.com/platform/frameworks/support/), Android Open Source Project | Activity, Activity Compose, Activity KTX | 1.10.1 |
| AndroidX | Annotation · Annotation Experimental | 1.9.1 · 1.4.1 |
| AndroidX | Arch Core Common and Runtime | 2.2.0 |
| AndroidX | Autofill | 1.0.0 |
| AndroidX | Collection, Collection KTX | 1.5.0 |
| AndroidX Compose | Compose BOM | 2025.05.01 |
| AndroidX Compose | Animation, Animation Core, Foundation, Foundation Layout, Material Ripple, Runtime, Runtime Saveable, UI, UI Geometry, UI Graphics, UI Text, UI Unit, UI Util | 1.8.2 |
| AndroidX Compose and [Google Material Design icons](https://github.com/google/material-design-icons) | Material Icons Core | 1.7.8 |
| AndroidX Compose | Material 3 | 1.3.2 |
| AndroidX | Concurrent Futures | 1.1.0 |
| AndroidX | Core, Core KTX | 1.16.0 |
| AndroidX | Core ViewTree, CustomView PoolingContainer, Interpolator | 1.0.0 |
| AndroidX | Emoji2 | 1.4.0 |
| AndroidX | Graphics Path, including libandroidx.graphics.path.so | 1.0.1 |
| AndroidX | Lifecycle Common, Common Java 8, LiveData Core, Process, Runtime, Runtime Compose, Runtime KTX, ViewModel, ViewModel KTX, ViewModel SavedState | 2.9.0 |
| AndroidX | ProfileInstaller | 1.4.0 |
| AndroidX | SavedState, SavedState KTX | 1.3.0 |
| AndroidX | Startup Runtime, Tracing, VersionedParcelable | 1.1.1 |
| [Guava](https://github.com/google/guava), The Guava Authors | ListenableFuture | 1.0 |
| [JetBrains](https://github.com/JetBrains/java-annotations/tree/23.0.0) | Java annotations | 23.0.0 |
| [Kotlin](https://github.com/JetBrains/kotlin/tree/v2.1.21), JetBrains and contributors | Standard library, common standard library | 2.1.21 |
| Kotlin | Standard library JDK 7 and JDK 8 compatibility artifacts | 1.8.20 |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines/tree/1.7.3), JetBrains and contributors | Android, Core and BOM · [NOTICE](licenses/kotlinx.coroutines-NOTICE.txt) | 1.7.3 |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization/tree/v1.7.3), JetBrains and contributors | Core and BOM · [NOTICE](licenses/kotlinx.serialization-NOTICE.txt) | 1.7.3 |
| [JSpecify](https://github.com/jspecify/jspecify/tree/v1.0.0) | JSpecify annotations | 1.0.0 |

### Kotlin standard library

The [upstream Kotlin inventory](https://github.com/JetBrains/kotlin/blob/v2.1.21/license/README.md) identifies the following contributions to common and JVM code.

| Component | Origin and attribution | Terms |
| --- | --- | --- |
| Collections | Derived from GWT, © 2007–08 Google Inc. | [Apache 2.0](licenses/Apache-2.0.txt) |
| Unsigned arithmetic | Derived from Guava's UnsignedLongs, © 2011 The Guava Authors | [Apache 2.0](licenses/Apache-2.0.txt) |
| Time | ThreeTen Backport, Copyright (c) 2007-present, Stephen Colebourne & Michael Nascimento Santos | [BSD 3-Clause](licenses/ThreeTenBP-BSD.txt) |
| Math | Derived from Boost special math functions, Copyright Eric Ford & Hubert Holin 2001 | [Boost Software License 1.0](licenses/Boost-1.0.txt) |

## Artwork, app names and fonts

The clock and leaf mark, local vector drawings and generic media symbols are Minuleaf artwork. The interface also uses Material Icons Core as listed above. Android supplies the system typeface and loads icons for installed apps through PackageManager. Minuleaf does not bundle a font or distribute installed applications' icon files.

Names such as YouTube, Shorts, Chrome and Brave identify supported applications or features. Product names and any marks visible in screenshots belong to their respective owners. Minuleaf is independent of those owners.

## Build and test files

- The [Gradle Wrapper 8.11.1](https://github.com/gradle/gradle/tree/v8.11.1) scripts and JAR use the [Apache License 2.0](licenses/Apache-2.0.txt). The scripts retain their copyright headers. The [Gradle distribution notice](licenses/Gradle-NOTICE.txt) refers to the distribution downloaded separately by the wrapper.
- The build uses Android Gradle Plugin 8.9.2 and Kotlin Android and Compose plugins 2.1.21. Gradle fetches these tools separately.
- Unit tests use [JUnit 4.13.2](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt) (EPL-1.0) and [Hamcrest Core 1.3](https://github.com/hamcrest/JavaHamcrest/tree/hamcrest-java-1.3) (BSD 3-Clause). These test libraries stay out of the release APK.
- The optional test player uses a silent, synthetic FFmpeg test pattern. The generation command is in test-player/build.gradle. Neither the player nor its clip ships in the Minuleaf APK. The project includes no FFmpeg or x264 binaries.
