# appFitness — Detailed Design & Engineering Spec

> **Status:** Pre-build specification for review  
> **Target Device:** Android — Google Pixel 10 Pro XL (direct sideload / Developer Mode)  
> **Workspace Path:** `/Users/georgebrown/project/appFitness` (intentionally separate from `HOAHell`)  
> **Cloned Reference Repos:** `/Users/georgebrown/project/appFitness/_refs/`  
> **Visual Reference Folder:** `/Users/georgebrown/Downloads/fitnessAPP/`

---

## 1. Executive Summary

`appFitness` is a local-first, bilingual (Swedish preferred + English toggle) Android fitness, nutrition, hydration, and workout tracking app built with **Kotlin + Jetpack Compose + Material 3 + Room**.

Instead of building from scratch or merging incompatible repositories, we adapt **`alexandrslesarenko/calorie`** (Apache 2.0) as a clean, lightweight Android base and bundle offline gym-machine data + illustrations from **`RepDB/exercise-dataset`** (Free Tier with attribution). We add custom modules for:
1. Soft **glowing pastel-pink & light-cyan wireframe UI** with **Light / Dark mode toggle**
2. **Swedish (`values-sv`) + English** localization & Swedish keyboard-aware fuzzy food search
3. **Target goal date** + daily **calories / protein / carbs / fat** goals with animated progress rings & bars
4. **Water tracker** with animated wave fill + WorkManager drink-water reminders
5. **Workouts & expandable gym machine catalog** (99 machine/cardio exercises with 512×512 WebP illustrations + MET-based calorie-burn estimates + treadmill speed/incline inputs)
6. **Zero-duplicate-charge local food library** (every scanned meal saved locally with per-100 g values, thumbnail, barcode, and AI response cache)
7. **Bring-your-own Google Gemini API key** stored with Android Keystore AES-GCM encryption

---

## 2. User Requirements (Parsed from Chat & References)

### Core Requirements
- **Platform:** Android, specifically targeting **Google Pixel 10 Pro XL** (needs a short Developer Mode / sideload guide).
- **Onboarding / Profile:** Register:
  - Gender (sex for Mifflin-St Jeor BMR formula)
  - Age (or birth date)
  - Height (cm)
  - Current weight (kg)
  - Goal weight (kg)
  - Target date to reach goal weight
  - Exercise/activity frequency level
- **Photo Food Lookup (AI):**
  - Snap a photo of food (or pick from gallery)
  - Use the user's **own Google Gemini API key** (from Google AI Studio)
  - Return: food name, estimated portion weight (g), calories (kcal), protein (g), carbs (g), fat (g), confidence
  - Let user review/edit values before saving to the diary
- **No Double API Charges (Local Food Reuse):**
  - Save every scanned/logged food locally so it can be re-picked without calling Gemini again
  - Allow adjusting portion grams with instant local scaling of kcal/protein/carbs/fat
  - Store meal photo thumbnail and barcode when available
  - Cache AI responses locally so retries/duplicates hit local cache first
- **Daily Nutrition Goals & Visual Progress:**
  - Track daily totals for calories, protein, carbs, fat
  - Show daily targets with animated **progress bars & rings** indicating distance from goal
- **Water Tracker & Reminders:**
  - Track daily water intake (ml) vs. daily water goal
  - Visual progress indicator + quick-add buttons (`+250 ml`, `+500 ml`, custom)
  - Local notification reminders to drink water (configurable interval & quiet hours)
- **Workouts & Expandable Gym Machines:**
  - Log: category, duration/time, intensity, and **estimated calories burned**
  - Initial known workouts to pre-pin as favorites/starter list:
    1. **Treadmill** — must support **speed** and **incline** inputs
    2. **Leg Press**
    3. **Seated Leg Extension**
    4. **Seated Leg Curl**
    5. **Lat Pulldown**
    6. **Seated Shoulder Press**
    7. **Seated Crunch**
  - Expandable catalog: include many more gym machines so she can visually browse and bookmark/mark new ones as she discovers them at the gym
  - **Machine pictures/illustrations** required so she can recognize machines without knowing their names
- **Language:** Swedish preferred (`sv`), with English (`en`) option/toggle.

---

## 3. Visual Direction & Theme System

Derived from the 4 reference screenshots in `/Users/georgebrown/Downloads/fitnessAPP/`:

| File | What We Take From It |
| :--- | :--- |
| `Screenshot_20261223-174427.png` | **Layout style:** Glowing rounded wireframe card outlines & subtle neon edge accents — toned down heavily so it does *not* strain the eyes |
| `Screenshot_20261223-165240.png` | **Color harmony:** Flat pastel gradient blending **baby blue / light cyan** and **light pink** with crisp icons |
| `Screenshot_20261223-173207.png` | **Accent warmth:** Soft 3D/clay-like pastel pink + cyan/teal tones |
| `Screenshot_20261223-164245.png` | **Pink highlight:** Glossy soft pink accent reference ("Pink Crystal") |

### Proposed Design Tokens
- **Dark Mode (Default option):**
  - Background: `#0E1018` (deep midnight slate — softer than harsh pure black)
  - Surface / Card: `#161A26` with subtle translucent fill
  - Primary Accent (Pastel Pink): `#F7A8D8` (glow `#F7A8D8` @ 22–35% alpha)
  - Secondary Accent (Light Cyan / Baby Blue): `#9EE7FF` (glow `#9EE7FF` @ 22–35% alpha)
  - Gradient Accent: `#9EE7FF` → `#F7A8D8`
  - Primary Text: `#F4F6FB`, Secondary Text: `#A5AEBF`
- **Light Mode (Toggleable):**
  - Background: `#F6F8FC` (airy mist)
  - Surface / Card: `#FFFFFF` with soft pastel pink/cyan border glow (`#F2B5DA` / `#8ADBF7`)
  - Primary Accent: `#E47AB9` (darker enough for AA text/icon contrast on light surfaces)
  - Secondary Accent: `#3BB7E0`
  - Primary Text: `#1A1D2B`, Secondary Text: `#5B6478`
- **Motion & Fast UI:**
  - Spring-animated calorie ring & macro progress bars (`animateFloatAsState` with `spring(dampingRatio = 0.8f)`)
  - Animated **water-fill wave** canvas on the hydration card
  - Soft pink/cyan **shimmer glow** while Gemini Vision analyzes a food photo
  - Shared-element/smooth card expansion from the machine catalog grid into machine detail + log sheet
  - Instant optimistic UI updates on water taps, food re-logs, and workout saves

---

## 4. Reference Repo Audit & Licensing

### Repositories Inspected / Cloned in `_refs/`

| Repo | License | Role in `appFitness` | Key Verified Details |
| :--- | :--- | :--- | :--- |
| **`alexandrslesarenko/calorie`** | **Apache 2.0** | **Primary base codebase** (copy & refactor into `appFitness`) | `compileSdk = 36`, `minSdk = 31`, `targetSdk = 36`, Compose BOM `2025.06.01`, Room `2.7.2`, WorkManager `2.10.1`, OkHttp `4.12.0`, `generateLocaleConfig = true`. No bloated DI. |
| **`RepDB/exercise-dataset`** | **RepDB Free Tier** | **Offline machine library & illustrations** | 708 total exercises (`exercises.json`), **99 machine & cardio exercises**, 512×512 flat WebP illustrations on soft baby-blue backgrounds (match her palette!), includes `met` values on every exercise. Requires visible attribution: *"Exercise data by RepDB (repdb.co)"*. No redistribution as dataset / no generative AI training. |
| **`yuhonas/free-exercise-db`** | Unlicense (JSON only) | Not used (backup reference) | Accompanying images carry upstream copyright warnings; RepDB is cleaner and includes `met` values. |
| **`alessioGalatolo/PerfectGymCoach`** | GPLv3 | UX/motion inspiration only | Do **not** copy code directly unless open-sourcing under GPLv3. |
| **`Joji228/Thermida`** | None found | Pattern inspiration only | No explicit LICENSE file; do not copy code verbatim. |
| **`saqibcheema/calourie_ai`** | Educational/personal use | Pattern inspiration only | Do not copy code verbatim. |

### Verified Reusable Files in `_refs/calorie`
- `app/src/main/java/com/calorie/app/ai/GeminiFood.kt`
  - Calls Gemini over **plain REST** (`OkHttpClient`) with `x-goog-api-key` header and strict JSON `response_schema`
  - Current `MODEL = "gemini-3.5-flash-lite"` — **review item:** verify active/best Gemini model name for Google AI Studio keys at build time (e.g., `gemini-2.5-flash` or `gemini-2.5-flash-lite` as fallback, and consider making model selectable in Settings)
  - Proper HTTP error mapping: `401/403` and `API_KEY_INVALID` → `BAD_KEY`, `404` → `MODEL_GONE`, `429 PerDay` → `QUOTA_DAY`, `429` → `RATE_LIMIT`, `5xx` → `OVERLOADED`
  - Handles thinking-model output tokens (`thoughtsTokenCount` / filtering `thought == true` parts)
- `app/src/main/java/com/calorie/app/data/SecretKey.kt`
  - Encrypts API key via **Android Keystore AES-GCM** inside a backup-excluded SharedPreferences file (`secret`)
  - Never sends the key anywhere except the `x-goog-api-key` header to `generativelanguage.googleapis.com`
- `app/src/main/java/com/calorie/app/logic/Goals.kt`
  - Implements **Mifflin-St Jeor** BMR, BMI, activity multiplier TDEE, safe calorie floors (`1200` F / `1500` M), max `1% body weight / week` safety cap, and protein target (`1.6 g/kg` capped at BMI 25 reference weight)
- `app/src/main/java/com/calorie/app/data/Db.kt` (Room v4)
  - `entry` — logged diary meals (snapshot values so future dish edits never mutate history)
  - `dish` — **"My dishes" saved library** (per-100 g values, `lastGrams`, `uses`, `lastUsed`, `favorite`, `barcode`)
  - `dish_photo` — separate table holding compressed JPEG thumbnails so list updates stay fast
  - `ai_cache` — cached Gemini JSON responses keyed by photo/text hash
  - `product` — cached Open Food Facts barcode lookups
  - `weight` — daily weight marks
  - `day_target` — historical daily calorie targets
  - `pending` — offline retry queue backed by WorkManager (`AiQueue.kt`)
- `app/src/main/java/com/calorie/app/logic/DishSearch.kt`
  - Keyboard-aware typo-forgiving fuzzy search (exact matches first, then Damerau-Levenshtein sorted by favorites → recent)
  - **Enhancement needed:** add Swedish keyboard layout / `å, ä, ö` normalization & neighbor mapping

### Verified Machine Matches in `_refs/exercise-dataset/exercises.json`

All 7 workouts she listed are present with `met` values and flat WebP images (`start`/`peak` or `main`):

| User's Workout | RepDB `id` | `equipment` | `met` | WebP Images |
| :--- | :--- | :--- | :--- | :--- |
| **Treadmill** | `incline-treadmill-walk`, `treadmill-running` | `treadmill` | `8.0` | `main` |
| **Leg Press** | `leg-press` (+ 5 variants) | `leg_press` | `6.0` | `start`, `peak` |
| **Seated Leg Extension** | `leg-extension`, `single-leg-extension` | `leg_extension` | `5.0` | `start`, `peak` |
| **Seated Leg Curl** | `seated-leg-curl` (+ 2 variants) | `leg_curl` | `5.0` | `start`, `peak` |
| **Lat Pulldown** | `lat-pulldown`, `v-bar-lat-pulldown` (+ variants) | `lat_pulldown_machine` | `6.0` | `start`, `peak` |
| **Seated Shoulder Press** | `machine-shoulder-press` | `shoulder_press_machine` | `6.0` | `start`, `peak` |
| **Seated Crunch** | `machine-seated-crunch` | `ab_crunch_machine` | `5.0` | `start`, `peak` |

Total filtered gym machine + cardio exercises available to bundle offline: **99 exercises**.

---

## 5. Planned Architecture & Data Model Extensions

### Package / App Identity
- App name: `appFitness`
- Proposed package / `applicationId`: `com.appfitness.android` (separate from `com.calorie.app`)
- Remove optional **Claude SDK (`com.anthropic:anthropic-java`)** and **Pulsar** integration to keep APK smaller, faster to build, and focused on **Gemini BYO API key**.

### New Room Tables (Migration v4 → v5)
Keep all existing `calorie` tables (`entry`, `dish`, `dish_photo`, `ai_cache`, `product`, `weight`, `day_target`, `pending`) and add:

1. **`water_log`**
   - `id: Long` (autoGenerate)
   - `ts: Long`
   - `day: Long` (epochDay, indexed)
   - `ml: Int`
2. **`workout_log`**
   - `id: Long` (autoGenerate)
   - `ts: Long`
   - `day: Long` (epochDay, indexed)
   - `exerciseId: String` (matches bundled RepDB `id` or custom ID)
   - `name: String`
   - `category: String` (`cardio`, `strength`, `core`, `other`)
   - `durationMin: Int`
   - `intensity: String` (`low`, `moderate`, `high`)
   - `speedKmh: Double?` (nullable — for Treadmill)
   - `inclinePct: Double?` (nullable — for Treadmill)
   - `sets: Int?`, `reps: Int?`, `weightKg: Double?` (optional strength tracking)
   - `caloriesBurned: Int` (computed via MET formula, editable by user)
3. **`user_machine`**
   - `exerciseId: String` (PK — matches bundled RepDB `id`)
   - `bookmarked: Boolean` (pre-seeded `true` for her 7 starter workouts)
   - `customNote: String?` (e.g., seat height / pin setting at her gym)
   - `lastUsed: Long?`

### Calorie & Macro Goal Enhancements
- Extend `Goals.kt` to accept **target goal date** (`goalDate: LocalDate?`):
  - Compute required weekly rate from `(currentWeightKg - goalWeightKg) / weeksRemaining`
  - Still enforce safe floors (`1200` kcal F / `1500` kcal M, never below BMR, max `1% body weight / week`) and clearly notify the user in UI if the target date is too aggressive
- Compute daily macro targets:
  - **Protein:** existing `1.6 g/kg` (capped at BMI 25 reference weight)
  - **Fat:** `25–30%` of daily kcal ÷ `9` (configurable)
  - **Carbs:** remaining kcal ÷ `4`
- Compute daily **water goal**:
  - Default `30–35 ml/kg` body weight (e.g., `~2000–2500 ml`), user-editable, plus optional bump on workout days

### Treadmill & Workout Calorie Burn Math
- Standard machines: `kcal = (MET × intensityMultiplier) × weightKg × (durationMin / 60.0)`
  - `low`: `0.85`, `moderate`: `1.0`, `high`: `1.2`
- **Treadmill** (when speed & incline are entered):
  - Use **ACSM walking/running VO2 equation** converted to kcal/min:
    - Walking (`speed < 6.5 km/h`): `VO2 = 0.1 × speed_m_min + 1.8 × speed_m_min × grade + 3.5`
    - Running (`speed ≥ 6.5 km/h`): `VO2 = 0.2 × speed_m_min + 0.9 × speed_m_min × grade + 3.5`
    - `kcal/min = (VO2 × weightKg) / 200.0`
  - Falls back to RepDB `met = 8.0` if speed/incline are blank.

### Water Reminders
- `WorkManager` `PeriodicWorkRequest` (or `AlarmManager` exact/inexact repeating window respecting Android 13+ `POST_NOTIFICATIONS` permission)
- Configurable: enabled toggle, interval (e.g., every 1.5h / 2h / 3h), active hours (e.g., 08:00–22:00)
- Smart suppression: skip notification if daily water goal is already reached

### Google AI Studio API Key Onboarding & Privacy
- User (Lotta) already received her **Google AI Studio** welcome email (no key is inside that email).
- In-app **Settings → Gemini API Key** flow:
  - Link button opening Google AI Studio API keys page
  - Secure paste field saved via `ApiKeyStore` (Android Keystore AES-GCM)
  - **"Test Key"** button calling `GeminiFood.checkKey()`
  - Clear privacy note: on the free/unpaid Gemini API tier, Google states submitted images/prompts may be reviewed to improve products (avoid photographing sensitive personal info/faces)
  - **Optional model selector** in Settings (default fast/cheap Flash model, fallback if `404 MODEL_GONE`)

---

## 6. Screen / Navigation Map

Bottom navigation (5 clean tabs with glowing active indicator):
1. **Today (Idag):** Daily calorie ring, animated P/C/F macro bars, water wave card (`+250/+500 ml`), quick-add meal & workout buttons, daily summary (eaten − burned).
2. **Food (Mat):** Searchable **"My Dishes" library** (favorites first, thumbnails, zero API calls to re-log!), Camera Photo AI scan, text entry, barcode scan, today's meal log grouped by meal.
3. **Workouts (Träning):** Quick-log her pinned machines (Treadmill w/ speed & incline, 6 starter machines), browse **all 99 gym machines with WebP pictures** (filter by body part/category), bookmark/star new machines, workout history & calories burned.
4. **Progress (Framsteg):** Weight trend chart vs. goal weight & target date, daily calorie/macro adherence, hydration streak, workout frequency.
5. **Settings (Inställningar):** Profile & goal date editor, **Gemini API Key** setup & test, **Light / Dark theme toggle**, **Swedish / English language toggle**, water reminder schedule, backup/export, **About & RepDB attribution** (*"Exercise data by RepDB (repdb.co)"*).

---

## 7. Localization Plan (`en` + `sv`)
- Use Android 13+ per-app locale API (`generateLocaleConfig = true`, already enabled in `calorie`).
- Add `app/src/main/res/values-sv/strings.xml` covering every screen, button, error state, notification, and onboarding step.
- Localize common starter machine names/categories in Swedish (e.g., *Löpband*, *Benpress*, *Benspark*, *Sittande lårcurl*, *Latsdrag*, *Axelpress i maskin*, *Sittande crunches*) while showing the English gym name underneath if helpful.
- Add `å`, `ä`, `ö` to `DishSearch.kt` keyboard neighbor/normalization rules.

---

## 8. Local Environment & Open Questions for Reviewer

### Local Machine Status (macOS)
- `adb` installed: `/opt/homebrew/bin/adb`
- `java` present: `/usr/bin/java`
- **Missing right now:** `Android Studio.app`, `~/Library/Android/sdk`, and `gradle` on PATH (will need Android SDK / Studio installed to compile and sideload the APK to Pixel 10 Pro XL).

### Questions / Items We Want Reviewed
1. **Architecture & Base Reuse:** Is adapting `alexandrslesarenko/calorie` (and stripping Claude/Pulsar dependencies + upgrading Room v4→v5) the right call vs. a fresh minimal Compose app?
2. **Gemini Model & Error Handling:** Verify `GeminiFood.kt`'s `MODEL` (`gemini-3.5-flash-lite` in the repo — confirm best current free-tier vision model for Google AI Studio keys in Dec 2026) and whether structured `response_schema` + thinking tokens need any changes.
3. **Database Schema & Edge Cases:** Review the proposed `water_log`, `workout_log`, and `user_machine` Room tables, indexes, and zero-double-charge flow (`dish` + `ai_cache` + `product`).
4. **Offline Image Bundling Size:** Confirm best way to bundle **99 RepDB WebP machine illustrations** (`assets/exercises/` loaded via Coil or lightweight Bitmap decoder) without bloating APK size or hurting scroll performance.
5. **Goal Date & Treadmill Calorie Math:** Check the Mifflin-St Jeor + safe-floor + target-date logic and the ACSM treadmill kcal equation for edge cases (imperial vs. metric inputs, steep incline, slow walking).
6. **Water Reminders on Pixel 10 Pro XL (Android 16):** Best reliable scheduling strategy (`WorkManager` vs. `AlarmManager` with battery optimization considerations).
7. **Swedish / English UX & Accessibility:** Any contrast, font-scaling, or dark/light glow-rendering pitfalls in Jetpack Compose (especially avoiding sluggish `RenderEffect` blur on long scrolling lists).


---

## 9. Addendum — Maze's Expanded Specification (Dec 24 Update)

Maze sent an updated spec adding the following items. Merged scope & phase boundaries:

### New v1 Requirements (Build Now — Local-First)
1. **Sugar Tracking (`sugar_g`)**
   - Add `sugar_g` to `GeminiFood.kt` JSON `response_schema`, `entry`, `dish`, `product`, and `DayTotal` (note: bump `food.db` migration and default existing rows to `0.0` / nullable `sugar: Double?` so old/barcode entries without sugar remain valid).
   - Display sugar progress bar alongside protein, carbs, and fat (WHO-aligned default soft cap: `<= 25–30 g/day` added sugar or `<= 10%` of daily kcal, user-editable).
   - Mention automatic portion/nutrition adaptation whenever current weight or goal weight updates (already supported via `Goals.kt` + `day_target` history).
2. **Meal Suggestions (Breakfast / Lunch / Dinner Plans)**
   - Generate personalized breakfast, lunch, and dinner suggestions aligned with her daily kcal/macro/sugar targets, diet preferences, and language (Swedish/English).
   - **API-cost protection:** Only generate on user tap ("Suggest plan") via her Gemini key, **cache generated plans locally** in Room (`meal_plan`) so browsing/reusing costs **0 extra API calls**, and let her save any suggested meal directly into **"My dishes"** or log it in one tap.
3. **Mental Health — Daily Mood & Stress Logging**
   - Lightweight daily check-in card on **Today** / **Progress**: mood rating (1–5 emoji/icon scale), stress rating (1–5 scale), optional short note.
   - New Room table **`mood_log`**: `day: Long` (PK, epochDay), `ts: Long`, `mood: Int` (1–5), `stress: Int` (1–5), `note: String?`.
   - Plot mood & stress trends alongside weight, calories, hydration, and workouts in **Progress**.
4. **Doctor-Visit Data Export (PDF + CSV)**
   - Built natively offline using Android's `android.graphics.pdf.PdfDocument` (no heavy third-party PDF SDK).
   - Selectable date range (e.g., 7 / 30 / 90 days) exporting a clean, printer-friendly summary:
     - Profile snapshot (age, height, weight change vs. goal)
     - Averages & min/max for calories, protein, carbs, fat, **sugar**, and water intake
     - Workout log summary (sessions, total duration, estimated kcal burned)
     - Mood & stress trend summary
   - Share via Android Share Sheet (plus optional raw CSV export).
5. **Visual Database Reinforcement**
   - Confirm **Walking & Treadmill Running** + **Arm & Leg Strength Machines** are front-and-center in the Workout tab filters alongside the full 99-machine RepDB visual catalog (start/peak illustrations + form instructions + tips).

### Phase 2 / Future Scope (Flagged Clearly for Review)
6. **Platform Sync (Health Connect / Google Fit / Apple Health)**
   - **Android:** `alexandrslesarenko/calorie` already includes **`HealthConnectSource.kt` / `HealthConnectExport.kt`** — note that Google Fit REST APIs are deprecated in favor of **Health Connect**, which unifies Pixel Watch / Wear OS / Fitbit / Samsung Health. Keep Health Connect wired as an optional toggle.
   - **Apple Health:** iOS-only (not accessible from Android). Document as future cross-platform option only (would require a future iOS/KMP port).
7. **User Accounts & Cloud Backup / Sync**
   - **v1:** Local-first on device (Room + Keystore API key + local JSON/backup export) — zero server hosting, no login friction, maximum privacy.
   - **Phase 2 (optional):** Google Sign-In + encrypted backup to user's **Google Drive appDataFolder** (free, no custom backend) or Firebase Auth/Firestore if multi-device/iOS sync is ever needed.

### Extra Review Items for Sonnet 5.6
- Should `sugar_g` be **total sugar** or **added sugar** (Gemini vision can estimate total more reliably from photos than added; Open Food Facts reports total sugars)?
- Best schema/UX for **cached `meal_plan` suggestions** so they stay useful without blowing through free-tier Gemini daily quotas.
- Review **`mood_log`** (1 entry/day vs. multiple timestamped entries/day).
- Review **`PdfDocument` layout** for clean Swedish/English doctor-visit summaries.
- Validate keeping **Cloud Sync** & **Apple Health** in Phase 2 while enabling **Health Connect** cleanly in v1/v1.1.
