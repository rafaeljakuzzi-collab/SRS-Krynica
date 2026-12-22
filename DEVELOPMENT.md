# Development

## What you need

| Tool | Notes |
|---|---|
| JDK 17 or newer | The JDK bundled with Android Studio works (`<Android Studio>\jbr`). Tested with version 25. |
| Android SDK | Platform 37.2 and build tools 37.0.0. |
| Git | |

Gradle and Kotlin need no installation. The Gradle wrapper downloads them.

## Set up the paths

Two files hold the paths for one computer. Git ignores both.

`local.properties` tells Gradle where the Android SDK is:

```properties
sdk.dir=D\:\\NEXUS\\Android\\Sdk
```

`dev.local.cmd` sets the variables that `dev.cmd` passes to Gradle:

```bat
set "JAVA_HOME=E:\android_visual_stud\jbr"
set "GRADLE_USER_HOME=D:\NEXUS\gradle"
set "NEXUS_DATA_DIR=D:\NEXUS\data"
```

`GRADLE_USER_HOME` keeps the large download cache off drive C:. `NEXUS_DATA_DIR` does the same for the app's database.

## Commands

Run these in PowerShell from the project folder. `dev.cmd` is the Gradle wrapper with the paths above.

| Command | Result |
|---|---|
| `.\dev.cmd :desktopApp:run` | Starts the Windows app |
| `.\dev.cmd check` | Runs all tests and checks |
| `.\dev.cmd :core:jvmTest` | Runs the database tests |
| `.\dev.cmd :ui:jvmTest` | Runs the UI tests |
| `.\dev.cmd :androidApp:assembleDebug` | Builds the APK in `androidApp/build/outputs/apk/debug` |
| `.\dev.cmd :androidApp:installDebug` | Builds the app and installs it on the connected phone |
| `.\dev.cmd :androidApp:connectedDeviceTestAndroidTest` | Runs the database and file tests on the connected phone |

The tests on a phone run in an app of their own, "NEXUS test". They delete its data and cannot reach the data of NEXUS. Unlock the phone first, because one test turns the screen.

## Adding a text

Add it to `Strings.kt` in `ui`, in English and in Polish. Texts with a number need `plural` for English and `polishPlural` for Polish, which has three forms. Do not write texts for the user in `core`; add a `Problem` instead.

## Android Studio

Open the project folder. In the Gradle settings, set the Gradle user home to the same folder as `GRADLE_USER_HOME`. Otherwise Android Studio downloads everything again to drive C:. It also does not read `dev.local.cmd`, so an app started from the IDE uses the database in `%LOCALAPPDATA%\NEXUS` unless you set `NEXUS_DATA_DIR` in the run configuration.

## Known limitations

- There is no Windows installer. Building one needs `jpackage`, which the JDK in Android Studio does not include.
- The Android app was tested on one phone, a Samsung Galaxy A56 with Android 17. Older versions, where images are decoded and PDF files refused by other code, were not tried.
- On Android, turning the phone closes an open dialog, such as the one for a new subject.
- When Android closes NEXUS in the background, an exam, lesson or card that was not saved is lost. Notes are saved as you type.
- The Android app is a debug build, signed with the key of this computer. An app built elsewhere cannot update it.
- The file dialogs, for documents and for card images, were not tested automatically.
- The automatic tests use a small server that imitates the AI program. The features were also tried with the real Gemma 4 E4B in LM Studio, but not with a model in Ollama.
- An exam that is not saved is lost when the app closes. The answers given in practice are saved one by one.
- Lessons are shown as plain text, without headings, images or formulas.
- Document import was tested with generated files, not with a large collection of real ones.
