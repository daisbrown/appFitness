# appFitness

A local-first, bilingual (**Swedish** & **English**) Android fitness, nutrition, hydration, mood, and gym workout tracker built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Room**.

Designed for **Android 12+ (minSdk 31 / targetSdk 36)** and optimized for the **Google Pixel 10 Pro XL**, featuring a customizable glowing pastel/neon wireframe theme system, offline gym machine illustrations, and bring-your-own **Google Gemini API key** meal photo analysis with zero-duplicate-charge local caching.

---

## Key Features

### 1. Nutrition & AI Food Recognition (Zero Duplicate Charges)
- **Photo, Text, Barcode & Manual Entry:** Snap a plate with the system camera, pick from gallery, describe a meal in words, scan a packaged barcode (Open Food Facts), or enter label values manually.
- **Bring-Your-Own Gemini API Key:** Uses Google Gemini (`gemini-3.5-flash-lite` over plain REST via OkHttp) with strict JSON `response_schema`. Your API key is encrypted on-device using **Android Keystore (AES-GCM)** in a backup-excluded file (`secret.xml`) and never leaves your phone except in the `x-goog-api-key` header.
- **Never Pay Twice for the Same Food:**
  - Every logged or scanned food is automatically saved in **My Dishes** (`dish` table) with per-100 g values, last portion weight, thumbnail, favorite star, and barcode — re-logging costs **0 API calls**.
  - Identical photo/text requests hit the local `ai_cache` table first.
  - App-scoped `AiRunner` + persisted `sending` state prevents cancelled screens, activity recreates, or read timeouts from silently resending a paid request.
  - `QUOTA_DAY` retries automatically wait until midnight `America/Los_Angeles`.
- **Daily Calorie Ring & 4 Macro Bars:** Spring-animated calorie ring with daily **Protein**, **Carbs**, **Fat**, and **Total Sugar** progress bars (displays `≥ X g` when any entry lacks sugar data).
- **AI Meal Suggestions:** On-demand 1-day meal plans (breakfast, lunch, dinner) matching daily targets, diet, and allergies — cached locally in Room (`meal_plan`) with 1-tap **Save to My Dishes**.

### 2. Workouts & Offline Gym Machine Catalog (101 Machines)
- **101 Offline Machine & Cardio Exercises** bundled in `app/src/main/assets/exercises/` with **194 flat WebP illustrations** (`start`/`peak` or `main` poses) — zero API calls or rate limits.
- **9 Pre-Pinned Starter Workouts:** Walking, Incline Treadmill Walk, Treadmill Running, Leg Press, Leg Extension, Seated Leg Curl, Lat Pulldown, Machine Shoulder Press, and Machine Seated Crunch.
- **Expandable & Bookmarkable:** Browse/search by body part (`Cardio`, `Legs`, `Back`, `Chest`, `Shoulders`, `Arms`, `Core`), star new machines as you discover them at the gym, and save personal seat/pin notes.
- **Accurate Net Calorie Burn (Info-Only):**
  - Strength machines use MET × intensity multiplier (net above rest).
  - **Treadmill** supports a **Walk / Run** toggle plus **speed** (`mph` or `km/h`) and **incline %** using the ACSM VO2 equation.
  - Workout kcal are displayed as information only (never double-counted into the Mifflin-St Jeor activity-multiplied daily food budget).

### 3. Hydration & Drink-Water Reminders
- Glowing **Water Card** on Today with animated progress bar, quick `+250 ml` / `+500 ml` buttons, and **Undo**.
- Automatic water target (`33 ml/kg`, rounded to `250 ml`, clamped `1500–3500 ml`) or custom ml goal in Settings.
- **WorkManager Water Reminders:** Configurable interval (`1.5 h`, `2 h`, `3 h`) and active hours (`07:00–21:00`, `08:00–22:00`, `09:00–23:00`), Android 13+ `POST_NOTIFICATIONS` permission flow, auto-skip once daily goal is met, and a direct **`+250 ml`** notification action.

### 4. Profile, Goal Date, Mood & Doctor-Visit Export
- **Profile & Goal Date:** Mifflin-St Jeor BMR/TDEE, BMI safety checks (underweight / under-18 protection, 1200/1500 kcal floors, max 1% body weight/week cap), optional **Target Date** picker, and **US (`lb`, `mph`) / Metric (`kg`, `km/h`)** unit toggle.
- **Daily Mood & Stress Check-In:** 1–5 mood and stress logging persisted per day (`mood_log`).
- **Progress & Doctor-Visit Export:** Weight & intake charts, 7-day workout/mood summary, and native offline **PDF** (US Letter or A4 via `PdfDocument` + `StaticLayout`) and **CSV** export for `7 / 30 / 90` days shared via `FileProvider`.
- **Full JSON Backup (Format 4):** Exports and restores diary, weights, dishes (+ thumbnails), day targets, water logs, workout logs, bookmarked machines, mood logs, and meal plans (API keys are never exported).
- **Optional Health Connect Sync:** Off by default; can be enabled in Settings.

### 5. Customizable Glow Theme Picker & Bilingual UI
- **4 Selectable Color Styles** (each with full **Dark**, **Light**, and **System** modes):
  - **Pastel Glow** *(default)* — Soft glowing pastel pink + baby blue/light cyan wireframe borders.
  - **Cyber Neon** — Deep obsidian dark mode with vibrant neon magenta + electric cyan glow.
  - **Cotton Candy** — Dreamy baby-blue ↔ baby-pink pastel palette.
  - **Pink Crystal** — Glossy crystal pink + pearl rose accents.
- **1-Tap Live Cycle:** Tap the glowing gradient circle in the top-right corner of **Today** (or use **Settings → Theme**) to cycle styles instantly.
- **Swedish (`sv`) & English (`en`):** First-run language chooser and in-app language switcher using Android 13+ `LocaleManager` (`generateLocaleConfig = true`).
- **Always-On 5-Tab Bottom Navigation:** `Today`, `Food`, `Workouts`, `Progress`, `Settings` remain accessible from every screen and overlay for 1-tap return home.

---

## Tech Stack & Project Structure

| Layer | Technology |
| :--- | :--- |
| Language & UI | Kotlin `2.2.0`, Jetpack Compose (BOM `2025.06.01`), Material 3 |
| Database | Room `2.7.2` (`appfitness.db`, schema v1 exported to `app/schemas/`) |
| Background Work | AndroidX WorkManager `2.10.1` (`AiQueueWorker`, `WaterReminderWorker`) |
| Networking & AI | OkHttp `4.12.0` (Gemini `generateContent` REST, Open Food Facts v2) |
| Images | Coil 3 (`io.coil-kt.coil3:coil-compose:3.3.0`) loading local WebP assets |
| Security | Android Keystore AES-GCM (`SecretKey.kt`), `FileProvider` |
| Build Toolchain | JDK 17, Gradle `8.13`, AGP `8.11.1`, `compileSdk = 36`, `minSdk = 31` |

```text
app/src/main/
├── assets/exercises/          # catalog.json + 194 offline WebP machine illustrations
├── java/com/appfitness/android/
│   ├── App.kt                 # Process-start stale 'sending' cleanup
│   ├── ai/                    # GeminiFood, AiRunner, AiQueue, MealPlanService, Photo
│   ├── data/                  # Db, NewTables, Prefs, SecretKey, BackupStore, WaterReminder, DoctorExport, OffApi
│   ├── logic/                 # Goals, Daily, Workout, Nutrition, AiResult, DishSearch, Retry, Backup
│   └── ui/                    # MainActivity, Theme, Common, TodayScreen, FoodScreen, WorkoutsScreen, DiaryScreen, SettingsScreen, AddScreens, DishScreens
└── res/
    ├── values/strings.xml     # English strings
    └── values-sv/strings.xml  # Full Swedish translation
```

---

## How to Build the App

### Prerequisites
- **JDK 17** (e.g. Temurin 17: `brew install --cask temurin@17` on macOS)
- **Android Studio** (or Android SDK Platform **36** installed at `~/Library/Android/sdk` on macOS)
- **Git**

### Option A: Build from the Command Line (Fastest)
```bash
git clone https://github.com/daisbrown/appFitness.git
cd appFitness

export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

1. **Run unit tests and build the Debug APK:**
   ```bash
   ./gradlew testDebugUnitTest assembleDebug --console=plain
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`

2. **Build the Release APK (R8 minified, smaller & faster at 120 Hz):**
   First create a release keystore once (keep it safe **outside Git** — if you lose it, future updates can't install over the old app without uninstalling):
   ```bash
   keytool -genkey -v -keystore ~/appfitness-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias appfitness
   ```
   Add these 4 lines to `~/.gradle/gradle.properties`:
   ```properties
   releaseStoreFile=/Users/YOUR_NAME/appfitness-release.jks
   releaseStorePassword=YOUR_STORE_PASSWORD
   releaseKeyAlias=appfitness
   releaseKeyPassword=YOUR_KEY_PASSWORD
   ```
   Then build:
   ```bash
   ./gradlew assembleRelease --console=plain
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`  
   *(If you skip the keystore setup, `assembleRelease` still builds using the debug signing key.)*

### Option B: Build in Android Studio
1. Open **Android Studio → Open** and select the `appFitness` folder.
2. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, set **Gradle JDK** to **17**.
3. Wait for Gradle Sync to finish, then click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

### Run on an Android Emulator
```bash
~/Library/Android/sdk/emulator/emulator -avd Medium_Phone_API_37.0
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## How to Add / Install on Your Phone (Google Pixel 10 Pro XL / Android 12+)

### Method 1: Direct APK Install (No Computer Cable Needed on Her Phone)
1. Build the APK (`app/build/outputs/apk/release/app-release.apk` or `app-debug.apk`).
2. Send the `.apk` file to the phone (Google Drive, email, Nearby Share/Quick Share, or USB file copy).
3. On the phone, open the **Files** app and tap the `.apk` file.
4. If Android asks, tap **Settings → Allow from this source** ("Install unknown apps"), go back, and tap **Install**.
5. Open **appFitness** from the app drawer.

### Method 2: Install via USB Cable (`adb`)
1. On the phone, enable **Developer Options**:
   - Open **Settings → About phone**.
   - Scroll to **Build number** and tap it **7 times** (enter PIN if prompted).
2. Enable **USB debugging**:
   - Open **Settings → System → Developer options**.
   - Turn on **USB debugging**.
3. Connect the phone to your Mac/PC with a USB cable and tap **Allow** on the *"Allow USB debugging?"* popup on the phone.
4. Verify the device is connected and install:
   ```bash
   adb devices
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
   *(The `-r` flag updates the app in place while keeping all saved meals, weights, workouts, and settings.)*

---

## How to Use appFitness (Quickstart Guide)

### First-Time Setup (2 Minutes)
1. **Choose Language:** On first launch, pick **Svenska** or **English** (you can switch anytime in **Settings → Language**).
2. **Set Up Profile:** Go to **Settings → Profile** and enter **Sex**, **Date of birth**, **Height**, **Current weight**, and **Activity level**.
3. **Set Your Goal & Units:** Go to **Settings → Goal** to enter your **Goal weight**, pick a **Target date**, choose **US (`lb`, `mph`)** or **Metric (`kg`, `km/h`)**, and adjust your daily **Water goal** or **Sugar cap** if desired.
4. **Add Your Gemini API Key (for Photo Food Scan & Meal Plans):**
   - Open [Google AI Studio](https://aistudio.google.com/apikey) and sign in with your Google account.
   - Tap **Create API key** and copy it.
   - In `appFitness`, open **Settings → AI / Recognition → Add key**, paste the key, and tap **Save** (a brand-new key can take ~1 minute to activate).
   - *Privacy note:* On Google's free tier, submitted photos and text may be reviewed by Google to improve its products — avoid photographing faces or personal documents.

### Everyday Use
- **Today (`Idag`):**
  - Check your animated **calorie ring** and **Protein / Carbs / Fat / Sugar** bars.
  - Tap **`+250 ml`** / **`+500 ml`** (or **Undo**) on the **Water** card.
  - Log your daily **Mood & Stress** (1–5) and tap **Save**.
  - Tap the **glowing gradient circle** in the top-right corner to cycle live between the 4 color themes (**Pastel Glow**, **Cyber Neon**, **Cotton Candy**, **Pink Crystal**), or switch **Dark / Light / System** in **Settings → Theme**.
- **Food (`Mat`):**
  - Tap **Photo** to snap a meal (Gemini returns name, portion grams, kcal, protein, carbs, fat, and sugar), **Text** to describe a meal, **Barcode** to scan a package, or **Manual** to type label values.
  - **Re-log for free:** Every food you log is saved in **My Dishes** — next time, just tap it under *My Dishes*, adjust grams if needed, and save with **0 API calls**.
  - Tap **Meal Plan (AI)** to generate breakfast/lunch/dinner ideas tailored to your targets, diet, and allergies (cached locally so reopening costs 0 extra calls; tap **Save to My dishes** on any meal you like).
- **Workouts (`Träning`):**
  - Your **9 pinned starter workouts** (Treadmill + 6 machines) appear at the top.
  - Browse or filter all **101 gym machines** with pictures, tap any machine to see its start/peak form illustrations, tap the **star** to pin new machines you try at the gym, and save personal seat/pin notes.
  - For **Treadmill**, pick **Walk / Run** and enter **speed** and **incline %** for an automatic net calorie-burn estimate.
- **Water Reminders:** Turn on in **Settings → Goal → Water reminders**, accept the notification permission, and choose your interval (`1.5 h`, `2 h`, `3 h`) and active hours. Tap **`+250 ml`** directly on any reminder notification.
- **Progress (`Framsteg`) & Doctor Export:**
  - Track your weight curve, daily adherence, 7-day workouts, and mood/stress averages.
  - Tap **Export doctor summary (PDF / CSV)** (or go to **Settings → Data**) to choose `7 / 30 / 90` days and share a clean **PDF** or **CSV** report.
- **Backups:** Go to **Settings → Data → Save backup** to save a full JSON backup (diary, weights, dishes + thumbnails, water, workouts, bookmarked machines, mood, meal plans). API keys are never included in backups.
- **Always Get Home:** The 5-tab bottom bar stays visible on every screen — tap **Today** (or any tab) to jump straight back from any overlay.

---

## Attribution & Licenses

- **Base application:** Adapted from [alexandrslesarenko/calorie](https://github.com/alexandrslesarenko/calorie) under the **Apache License 2.0** (see [LICENSE](LICENSE)).
- **Exercise catalog & illustrations:** Exercise data by [RepDB (repdb.co)](https://repdb.co) under the **RepDB Free Tier License v1.0**.
  - *Important:* RepDB images may not be redistributed as a standalone dataset/API or submitted to generative AI models. Keep this repository private while bundled RepDB assets are included.
- **Barcode nutrition lookup:** [Open Food Facts](https://world.openfoodfacts.org/) (**ODbL**).
