# appFitness — Build Machine Setup (for Google Helium)

Date: 24 December 2026. Machine: Mac with Apple silicon.

This file records what is installed and tested. Do not install these items again.

## Status

| Item | State |
|---|---|
| Homebrew | present before this work |
| `adb` (Homebrew `android-platform-tools`) | present before this work |
| Android Studio 2026.2.3.7 | installed with Homebrew |
| Java 17 (Temurin 17.0.21.1) | installed with Homebrew |
| Android SDK | `~/Library/Android/sdk` |
| SDK platforms | `android-36` (project target), `android-37.0` |
| Build-Tools | 36.0.0 |
| Platform-Tools | 37.0.3 |
| Emulator and virtual device | `Medium_Phone_API_37.0` |
| SDK licenses | accepted by the owner |
| Physical Pixel 10 Pro XL | **not yet connected** |

## What was done

```bash
brew install --cask android-studio
brew install --cask temurin@17
echo 'export JAVA_HOME=$(/usr/libexec/java_home -v 17)' >> ~/.zprofile
echo 'export ANDROID_HOME="$HOME/Library/Android/sdk"' >> ~/.zprofile
```

Then in Android Studio:
1. Setup wizard, **Standard** install.
2. **More Actions → SDK Manager**, add **Android 16.0 (API 36.0)**.

## Problems found, and the answers

**1. `android-commandlinetools` does not work here.** macOS blocked its `android` binary because it is not notarized. It was uninstalled. Do not install it again. Do not remove the macOS block. Use the SDK Manager in Android Studio.

**2. Gradle failed with `PKIX path building failed`.** The network inspects TLS with a company root certificate, which Java does not trust. The fix is saved outside this repo:
- `~/.gradle/see-cacerts`: a copy of the Java 17 truststore with the company root added.
- `~/.gradle/gradle.properties`: `systemProp.javax.net.ssl.trustStore` points to that file.

Keep certificate checks on. Never commit the truststore. To undo, delete the file and the setting.

**3. Java 17 is required.** The build uses `jvmToolchain(17)`. In Android Studio, set **Gradle JDK** to 17.

## Test build result

The unchanged reference app (`alexandrslesarenko/calorie` at `014e0de`) was built from a temporary copy.

```bash
./gradlew testDebugUnitTest assembleDebug
```

- 155 unit tests, 0 failed.
- Debug APK built (70 MB).
- Installed and started on the emulator. The Today screen showed.

The temporary copy, the APK, and the installed test app were then removed. No appFitness code exists yet. Barcode scan and Gemini photo scan were not tested.

## Start here

1. Read `REVIEW.md`. It wins over `SPEC.md`.
2. Clone the references. `_refs/` is ignored by Git.
```bash
git clone https://github.com/alexandrslesarenko/calorie.git _refs/calorie
git -C _refs/calorie checkout 014e0de4055248684d3e2c24529f0ca2c8697182
git clone https://github.com/RepDB/exercise-dataset.git _refs/exercise-dataset
git -C _refs/exercise-dataset checkout 240f80216db18050f19d9cd8402ca126476d2b96
```
3. Do build plan step 1 in `REVIEW.md` section 4.

## Run on the emulator

```bash
~/Library/Android/sdk/emulator/emulator -avd Medium_Phone_API_37.0
```
```bash
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
```

## Owner and user

- The app user lives in the US. The free Gemini tier is allowed (see `REVIEW.md` C0).
- The app is Swedish first, with English as the second language.
- The owner must still confirm that the user is 18 or older.
- The API key is entered in the app. Never put it in Git.
