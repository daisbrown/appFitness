# appFitness — Step-by-Step Build Guide (for Google Helium)

**Order of authority: `BUILD.md`, then `REVIEW.md`, then `SPEC.md`.** `REVIEW.md` explains why. This file says what to do.

## 0. Rules for the agent

1. Do one step at a time, in order. Do not skip. Do not combine.
2. Read a file before you change it.
3. After each step, run the step's check. Commit only when it passes. Use the step's commit message.
4. After each commit, run `git push`. Work in this existing checkout. Do not clone the project again, because the checkout holds the Git identity to use.
4a. If a check fails two times, **stop**. Report the command, the error, and what you tried.
5. Never delete or weaken a test to make it pass. The steps say which tests to delete.
6. Do not upgrade Gradle, AGP, Kotlin, Compose, Room, or any library.
7. Add no dependency except `io.coil-kt.coil3:coil-compose:3.3.0` (step 10).
8. Never commit API keys, keystores, passwords, `local.properties`, or `_refs/`.
9. Never give RepDB images to a generative model.
10. **Do not build:** cloud sync, accounts, Apple Health, iOS, dependency injection, new architecture layers, navigation libraries, chart libraries.
11. Stop at each **OWNER** gate and ask.

**Line numbers** refer to `calorie` commit `014e0de`. They move after your first edit, so search for the quoted text.

**Snippets.** `snippets/` holds code that compiled against that commit, after the package rename. Only the math in `Daily`, `Workout` and `InFlight` has unit tests. Copy the files. Do not retype them. Text in this guide marked *(sketch)* has not been compiled.

## Commands

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
```
**CHECK** in every step means:
```bash
./gradlew testDebugUnitTest assembleDebug --console=plain
```
It must print `BUILD SUCCESSFUL`. The unchanged base runs 155 tests with 0 failed.

`J` = `app/src/main/java/com/calorie/app` before step 6, and `app/src/main/java/com/appfitness/android` after it.
`T` = the same path under `app/src/test/java`.

---

## Step 1 — Copy the base app

```bash
[ -d _refs/calorie ] || git clone https://github.com/alexandrslesarenko/calorie.git _refs/calorie
git -C _refs/calorie checkout 014e0de4055248684d3e2c24529f0ca2c8697182
[ -d _refs/exercise-dataset ] || git clone https://github.com/RepDB/exercise-dataset.git _refs/exercise-dataset
git -C _refs/exercise-dataset checkout 240f80216db18050f19d9cd8402ca126476d2b96
rsync -a --exclude .git --exclude .gitignore --exclude 'README*' _refs/calorie/ ./
cat _refs/calorie/.gitignore >> .gitignore
```
Keep `LICENSE` and `gradle/wrapper/gradle-wrapper.jar`.

**Done:** CHECK passes. `git status` shows no `_refs/`.
**Commit:** `Import calorie 014e0de (Apache 2.0)`

## Step 2 — Remove the extra languages

```bash
rm -r app/src/main/res/values-{de,es,fr,it,ja,ko,ru,zh-rCN}
```
**Done:** CHECK passes. **Commit:** `Remove unused locales`

## Step 3 — Remove the phone-to-phone transfer

Delete:
- `J/data/TransferServer.kt`, `J/data/TransferStore.kt`, `J/logic/Transfer.kt`, `J/ui/TransferScreens.kt`
- `T/logic/TransferTest.kt`

Then edit:
- `app/src/main/AndroidManifest.xml`: remove the `calorie://transfer` intent filter and `ACCESS_NETWORK_STATE`.
- `J/ui/MainActivity.kt`: remove `Overlay.TransferSend`, `Overlay.TransferReceive`, `openTransferLink` (line 480), `transferLinkFromClipboard`, `onWindowFocusChanged`, `onNewIntent`, the receive scanner, and `finishTransfer` (line 538).
- `J/ui/AddScreens.kt`, `J/ui/SettingsScreen.kt`: remove the transfer branches and buttons.
- `app/build.gradle.kts`: remove `com.google.zxing:core`.
- `res/values/strings.xml`: remove strings that only transfer used (`grep -n transfer`).

Keep the JSON backup (`Backup.kt`, `BackupStore.kt`).

**Done:** CHECK passes. **Commit:** `Remove phone-to-phone transfer`

## Step 4 — Remove the signing lineage

In `app/build.gradle.kts` remove:
- `"releaseLineage"` from the `signingProps` list. The list is all-or-none, so a leftover name breaks release signing.
- The class `SignWithLineage`, the `androidComponents { }` block, and the unused imports at the top.
- In `buildTypes.debug`, remove the release signing line. Debug uses the debug key.

**Done:** CHECK passes. **Commit:** `Remove signing lineage`

## Step 5 — Remove Pulsar, then Claude

### 5a. Pulsar
1. In `J/data/HealthConnectSource.kt` add `const val HISTORY_DAYS = 120`. Use it at line 102 instead of `PulsarSource.HISTORY_DAYS`.
2. Delete `J/data/PulsarSource.kt`.
3. `J/logic/ActivityFeed.kt`: `ActivitySource` keeps only `HEALTH_CONNECT("hc")`. Delete the `AUTO` and `PULSAR` merge logic. `merge` returns the Health Connect minutes.
4. `J/logic/Burn.kt` lines 20 and 34: the default `origin` becomes `HEALTH_CONNECT`.
5. `J/data/ActivityData.kt`: remove `pulsar`. `usable` = Health Connect is OK.
6. `J/data/Prefs.kt` line 73: `activityFromPulsar` is also the Health Connect switch, and it defaults to **true**. Rename it to `useHealthConnect`, key `use_health_connect`, default **false**.
7. `J/logic/Backup.kt`: rename the `ProfileData` field the same way.
8. `MainActivity.kt`, `SettingsScreen.kt`, `TodayScreen.kt`, `DiaryScreen.kt`: fix compile errors. Remove Pulsar UI.
9. Manifest: remove `com.puls.app.permission.READ_ACTIVITY` and `<package android:name="com.puls.app" />`.
10. Tests: in `ActivityFeedTest.kt` delete only `autoFillsTheDayAroundPulsar`, `hcMinutesFarFromPulsarStay`, and `sessionsDoNotJoinAcrossSources`. Update `sourceKeysAreStable` to `listOf("hc")`. Update the `ProfileData(...)` call in `BackupTest.kt` line 24.

**Done:** CHECK passes. **Commit:** `Remove Pulsar`

### 5b. Claude
1. Create `J/ai/FoodRecognizer.kt`. **Move** into it from `ClaudeFood.kt`: `AiFailure`, `AiException`, `AiUsage`, `AiResponse`, `FoodRecognizer`, `FoodPrompt`.
2. In its `create` function keep only the Gemini branch.
3. Delete `J/ai/ClaudeFood.kt` and `T/ai/ClaudeFoodTest.kt`.
4. `J/logic/Recognizers.kt`: `Provider` = `GEMINI` only. Delete `HAIKU_5_5`. `DEFAULT = GEMINI_LITE`.
5. `J/data/SecretKey.kt`: remove `Provider.CLAUDE` defaults. Change the alias string `"claude_api_key"` to `"gemini_api_key"`. No user has a stored key yet.
6. `J/ui/SettingsScreen.kt`: rename `SettingsPage.CLAUDE` to `AI` and `ClaudeSettings` to `AiSettings`. Delete the Claude header, key card and spend card (lines 721–745 area) and the `sk-ant-` checks (lines 864–966). Placeholder is `API key`. Accept any key longer than 20 characters with no spaces.
7. `J/ui/MainActivity.kt` line 199: delete `object Console` URLs for Claude. Keep a link `https://aistudio.google.com/apikey`.
8. `J/ui/AddScreens.kt` lines 165, 686, 687: use `SettingsPage.AI`.
9. `app/build.gradle.kts`: remove `com.anthropic:anthropic-java` and the Jackson `packaging { }` block. Keep `okhttp`.
10. `app/proguard-rules.pro`: delete all lines. None apply now.
11. `T/logic/RecognizersTest.kt`. There is one recognizer now. Make exactly these changes:

| Test | Change |
|---|---|
| `chosenFirstThenTheRestInListOrder` | assert `order(DEFAULT){true} == [GEMINI_LITE]` |
| `providersWithoutKeySkipped` | assert `order(DEFAULT){false}` is empty |
| `storedKeysReadBack` | keep the loop, `byKey(null)` and `byKey("sonnet-9")`; drop `haiku-4-5` |
| `goneMovesToTheNextAndSaysWho` | delete: there is no second recognizer |
| `otherFailureEndsTheRound` | `all = listOf(GEMINI_LITE)`, throw `Busy`, expect `asked == [GEMINI_LITE]` |
| `allGoneThrowsTheFirst` | use `all`, expect `GEMINI_LITE` |
| `fallbackSurvivesTheDetailColumn` | use `GEMINI_LITE` twice, drop the last assert |
12. Replace "Claude" in comments, string values, and string names with "AI" or "Gemini". Fix `res/xml/backup_rules.xml` comments.

**Done:** CHECK passes and this prints nothing:
```bash
grep -rniE "claude|anthropic|pulsar|com\.puls" app/src app/build.gradle.kts app/proguard-rules.pro
```
**Commit:** `Remove Claude SDK`

## Step 6 — Rename the package (tested commands)

```bash
mkdir -p app/src/main/java/com/appfitness app/src/test/java/com/appfitness
mv app/src/main/java/com/calorie/app app/src/main/java/com/appfitness/android
mv app/src/test/java/com/calorie/app app/src/test/java/com/appfitness/android
rm -rf app/src/main/java/com/calorie app/src/test/java/com/calorie
grep -rl "com\.calorie\.app" app/src app/build.gradle.kts app/proguard-rules.pro | xargs sed -i '' 's/com\.calorie\.app/com.appfitness.android/g'
```
Then:
- `settings.gradle.kts`: `rootProject.name = "appFitness"`.
- `strings.xml` `app_name`: `appFitness`.
- `J/data/Prefs.kt` line 34: preferences name `"appfitness"`.
- `J/data/OffApi.kt` line 46: `User-Agent` = `appFitness/${BuildConfig.VERSION_NAME} (Android)`.
- `versionCode = 1`, `versionName = "1.0"`.
- Replace `res/drawable/ic_launcher_fg.xml` with a simple new vector (a water drop or ring).

**Release check now**, because release uses R8:
```bash
./gradlew assembleRelease --console=plain
```
**Done:** CHECK and release pass. **Commit:** `Rename to appFitness`

## Step 7 — No double requests

1. Copy `snippets/ai/AiRunner.kt` to `J/ai/`. It compiles after the edits in points 2 to 4.
2. `J/data/Db.kt`, in `FoodDao`, add:
```kotlin
@Query("UPDATE pending SET state = 'sending' WHERE id = :id AND state = 'waiting'")
suspend fun pendingSending(id: Long)

/** Once per process start: a request with no known answer is never resent automatically. */
@Query("UPDATE pending SET state = 'failed', failure = 'NO_ANSWER' WHERE state = 'sending'")
suspend fun failStaleSending()
```
3. Change two existing queries:
   - `pendingRetry`: start with `UPDATE pending SET state = 'waiting', attempts = :attempts, ...`
   - `pendingRetryNow`: `... WHERE id = :id AND state NOT IN ('ready', 'sending')`
4. Add `const val SENDING = "sending"` to `Pending`.
5. New `J/App.kt` *(sketch)*, and add `android:name=".App"` to `<application>`:
```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FoodDb.get(this@App).dao().failStaleSending()
            } finally {
                AiRunner.ready.complete(Unit)
            }
        }
    }
}
```
Do not put this cleanup in `MainActivity`. A recreate would fail a live request.

6. `AiQueueWorker.attempt`: call `dao.pendingSending(p.id)` first. Then use `AiRunner.ask(...).await()` in place of `AiQueue.ask(...)`.
7. `MainActivity.runAi` (line 771) *(sketch)*: replace `AiQueue.ask` and `AiQueue.enqueue` with
```kotlin
val t = AiRunner.askTracked(applicationContext, keys, req, day, defaultMeal().key).await()
```
   - `t.answer != null`: show Review with `pendingId = t.rowId`. Saving then deletes the row.
   - `t.error` retryable: `Overlay.Queued(t.rowId!!)`.
   - `t.error` is `NO_ANSWER`: show "No answer. Send again?" with a retry button. The button deletes the row, then sends.
   - Other errors: the Failed screen as today (the row is already gone).
8. `TodayScreen` pending list: a `sending` row shows "Analyzing…" with no buttons.
9. `GeminiFood.send`: add `AiFailure.NO_ANSWER(false)`. Replace **both** `IOException` catches:
```kotlin
val neverSent = e is UnknownHostException || e is ConnectException
throw AiException(if (neverSent) AiFailure.NETWORK else AiFailure.NO_ANSWER, e.message, e)
```
   Add `.retryOnConnectionFailure(false)` to the client. Handle `NO_ANSWER` in each `when` over `AiFailure`.
10. `Retry`: for `QUOTA_DAY`, the next try is the next midnight in `America/Los_Angeles`, and `giveUp` does not apply.
11. `ApiKeyStore.masked`: `"..." + key.takeLast(4)`.

**Tests to add** (in `T/ai/GeminiFoodTest.kt`; `mockwebserver` is already a test dependency):
- A server that reads the request and never answers gets exactly 1 request, and the failure is `NO_ANSWER`. Give `GeminiFood` a timeout parameter for this.
- Copy the `cancelledCallerDoesNotStartASecondRequest` test from `snippets/test/DailyWorkoutTest.kt`.

**Done:** CHECK passes. **Commit:** `Never send the same request twice`

## Step 8 — Database version 1, sugar, backup

1. Copy `snippets/data/NewTables.kt` to `J/data/`.
2. `J/data/Db.kt`: database name `appfitness.db`, `version = 1`. Delete `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, their SQL constants, and `addMigrations`. Add to `entities`: `WaterLog, WorkoutLog, UserMachine, MoodLog, MealPlan`. Add `abstract fun tracker(): TrackerDao`. Set `exportSchema = true`.
3. `app/build.gradle.kts` (tested):
```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```
4. Seed `user_machine` in `RoomDatabase.Callback.onCreate` with `bookmarked = true` for: `walking, incline-treadmill-walk, treadmill-running, leg-press, leg-extension, seated-leg-curl, lat-pulldown, machine-shoulder-press, machine-seated-crunch`.
5. Sugar (**total** sugar, nullable):
   - `Entry`, `Dish`, `CachedProduct`: add `val sugar: Double?` as the **last** field with default `null`.
   - `logic/Nutrition.kt` `Nutrients`: add `val sugar: Double? = null`. Scaling null gives null. Adding null and a number gives the number.
   - `GeminiFood.schema`: add `sugar_g`, not in `required`.
   - `AiResult.kt`: missing `sugar_g` stays `null`. Do not use `pos()`.
   - `OffParser.kt`: read `sugars_100g`. Missing stays `null`.
   - `rememberDishes`, `prepareDishes`, `save`, the review and dish edit forms: carry `sugar`.
   - `DayTotal`: add `sugar: Double?` and `sugarMissing: Int`; SQL `SUM(sugar) AS sugar, COUNT(*) - COUNT(sugar) AS sugarMissing`.
6. `day_target`: add `proteinG`, `fatG`, `carbsG`, `waterMl` (all `Int`, default 0).
7. `AiParser`: skip non-finite values. Skip items over 5000 g or 10000 kcal.
8. `Keys.photo` and `Keys.description`: add `const val PROMPT_VERSION = "1"` to the hash.
9. Backup `FORMAT = 4`: export and import every new table, sugar, and new prefs. Never the API key. In `Backup.merge`, a record is a duplicate when:

| Table | Same when |
|---|---|
| water_log | `ts` and `ml` |
| workout_log | `ts` and `exerciseId` |
| user_machine | `exerciseId` (keep the phone's row) |
| mood_log | `day` (keep the phone's row) |
| meal_plan | `createdAt` and `inputHash` |

**Tests:** round trip of every table. Sugar `null` survives. Format 3 files still import.
**Done:** CHECK passes. `app/schemas/**/1.json` exists and is committed. **Commit:** `Add tracker tables, sugar, backup format 4`

## Step 9 — Math and units

1. Copy `snippets/logic/Workout.kt` and `Daily.kt` to `J/logic/`, and `snippets/test/DailyWorkoutTest.kt` to `T/logic/`.
2. `J/logic/Goals.kt`, line 104 (tested; `GoalsTest` stays green):

Before:
```kotlin
fun target(b: Body, activityFactor: Double, pace: Pace, goalKg: Double?): Target {
    ...
    var rate = pace.kgPerWeek
```
After:
```kotlin
fun target(b: Body, activityFactor: Double, pace: Pace, goalKg: Double?): Target =
    targetForRate(b, activityFactor, pace.kgPerWeek, goalKg)

fun targetForRate(b: Body, activityFactor: Double, rateKgPerWeek: Double, goalKg: Double?): Target {
    ...
    var rate = rateKgPerWeek
```
3. `Prefs`: add `goalDate: LocalDate?`, `units` (`us` or `metric`, default `us`), `waterGoalMl: Int` (0 = automatic).
4. With a goal date, call `targetForRate` with `Daily.rateFor(...)`. If it returns `null`, ask for a new date and use 0.5 kg/week.
5. Macros come from `Daily.macros(kcal, proteinG)`.
6. Reject a goal weight below BMI 18.5. Under 18: no deficit.
7. Workout kcal is **information only**. Never add it to the food budget.
8. **Units.** Store metric. US treadmills show mph and machines show lb. In `us` mode, inputs and displays use mph, lb, and ft/in for height. Convert with `Workout.mphToKmh` and `Workout.lbToKg`.

**Done:** CHECK passes. **Commit:** `Goal date, macros, workout math, units`

## Step 10 — Theme, five tabs, language

1. Copy `snippets/ui/Theme.kt` to `J/ui/`.
2. `ui/Common.kt`: `AppTheme` uses `DarkScheme` or `LightScheme`. Delete `appScheme`, the wallpaper colors, the `colors` pref, its setting, `logic/Palette.kt`, and `PaletteTest.kt`. Theme default is **dark**.
3. Cards use `Modifier.glow(Pink)` or `Modifier.glow(Cyan)`. No `blur`, no `RenderEffect`. In light mode use the scheme colors for text and icons.
4. `MainActivity`: add `enum class MainTab { TODAY, FOOD, WORKOUTS, PROGRESS, SETTINGS }`. The tab number is hard-coded today. Replace **all** of these: `tabRequest = 2` (line 684; lines 487 and 510 went away in step 3), `DiaryScreen.kt` line 121 (`tabRequest = 0`), the pager size `3` (line 585), the alert-dot check `i == 2`, and the `when (page)` block.
5. Replace the top `PrimaryTabRow` with a Material 3 `NavigationBar` at the bottom.
6. **Language.** The app follows the phone language, so a US phone shows English. On first start show one screen with "Svenska" (selected) and "English". Apply it with the same `LocaleManager` call as `LanguageSettings` (`SettingsScreen.kt` line 1034). Show it once.
7. Add `res/values-sv/strings.xml` with **every** string from `values/strings.xml`. Keep placeholders such as `%1$s` unchanged. `aiLanguage()` then asks Gemini for Swedish names automatically.
8. Add `io.coil-kt.coil3:coil-compose:3.3.0` (tested with this toolchain).

Words to use:

| English | Swedish |
|---|---|
| Today / Food / Workouts / Progress / Settings | Idag / Mat / Träning / Framsteg / Inställningar |
| Water | Vatten |
| Protein / Carbs / Fat / Sugar | Protein / Kolhydrater / Fett / Socker |
| Goal weight / Target date | Målvikt / Måldatum |
| Mood / Stress | Humör / Stress |
| Add / Save / Cancel / Delete | Lägg till / Spara / Avbryt / Ta bort |

**Screens** (top to bottom):

| Tab | Content |
|---|---|
| Today | date arrows; calorie ring (eaten / target, number in the middle); 4 bars: protein, carbs, fat, sugar ("≥ X g" if `sugarMissing > 0`); water card with wave, `+250`, `+500`, custom, undo; "Add food"; "Add workout"; burned kcal (information); mood card; pending requests |
| Food | search; My dishes (favorites first, thumbnail); buttons: photo, text, barcode; today's entries by meal |
| Workouts | pinned machines; search; filter chips: All, Cardio, Legs, Back, Chest, Shoulders, Arms, Core; grid of machine images; history |
| Progress | weight chart with goal line and date; kcal and macro adherence; water streak; workouts per week; mood and stress; export |
| Settings | profile and goal; AI key; theme; language; units; water reminders; backup; about |

Draw charts with Compose `Canvas`, as `DiaryScreen.kt` does now.

**Done:** CHECK passes. In the emulator, both themes and both languages work at 200% font size. **Commit:** `New theme, five tabs, Swedish`

## Step 11 — Machine catalog and workouts

1. Run the tested script:
```bash
python3 -I scripts/make_catalog.py _refs/exercise-dataset app/src/main/assets/exercises
```
It must print `101 exercises, 194 images, 4.6 MB, without image: []`.
2. Load `assets/exercises/catalog.json` once, off the main thread. Fields: `id, nameEn, nameSv, category, bodyPart, equipment (can be null), met, images (main, or start and peak), instructionsEn, tipsEn`.
3. Images: `file:///android_asset/exercises/img/<name>` in Coil with a fixed size. `LazyVerticalGrid` with `key = id`.
4. `nameSv` exists for 9 machines. Add Swedish names for the other 92 in the `SV` map of the script. Instructions stay English, with the label "Instruktioner på engelska".
5. Detail sheet: both images, bookmark, note (seat or pin), log form.
6. Log form: minutes (required), intensity (default low for strength), sets, reps, load. Treadmill: Walk/Run toggle (default walk), speed, incline. Calculate with `Workout`. The user can edit kcal; then set `kcalEdited`.
7. Edit and delete from history.

**Done:** CHECK passes. The 9 pinned machines show first. **Commit:** `Add machine catalog and workout log`

## Step 12 — Water and reminders

1. Quick add writes `water_log`. "Undo" deletes the last row.
2. Goal = `waterGoalMl` pref, or `Daily.waterGoalMl(weightKg)`.
3. Settings: on/off, every 1.5 / 2 / 3 h, start and end (default 08:00–22:00).
4. One unique `OneTimeWorkRequest`, `initialDelay` from `Daily.nextReminder`. The worker notifies if enabled and the goal is not reached, then schedules the next one with `APPEND_OR_REPLACE`. Settings changes use `REPLACE`. Turning off cancels it.
5. Ask for `POST_NOTIFICATIONS` when the user turns reminders on. If denied, show the switch off. Add a notification channel and a `+250 ml` action.
6. No exact alarms. No battery exemption.

**Done:** CHECK passes. A reminder arrives in the emulator. **Commit:** `Add water tracker and reminders`

## Step 13 — Mood, progress, export

Follow `REVIEW.md` 2.9. Mood: one row for each day, mood and stress 1–5, optional note. Export uses `android.graphics.pdf.PdfDocument` and `StaticLayout`, A4 595×842, ranges 7/30/90 days, and CSV. Share through `FileProvider`; add `<cache-path name="exports" path="exports/" />`.
US users may prefer Letter paper: use 612×792 when units are `us`.

**Done:** CHECK passes. The PDF shows å, ä, ö correctly. **Commit:** `Add mood, progress and export`

## Step 14 — Meal suggestions

Follow `REVIEW.md` 2.8. Add prefs `diet` and `allergies`. Only a button sends a request. Read `tracker().mealPlan(hash)` first. Use its own `InFlight` map, its own response schema (`meals[] {type, name, items[] {name, grams, kcal, protein_g, carbs_g, fat_g, sugar_g}}`), and the C1/C2 rules. Show "Check ingredients. AI can be wrong."

**Done:** CHECK passes. Open the screen twice: 1 request. **Commit:** `Add meal suggestions`

## Step 15 — About, privacy, release

- About: link "Exercise data by RepDB (repdb.co)", "Based on calorie (Apache 2.0)", "Open Food Facts (ODbL)".
- Privacy text: on the free tier Google can use and review photos and text. Do not photograph faces or personal papers.
- Health Connect stays off by default.
- Run `./gradlew assembleRelease`.

**Done:** release builds. **Commit:** `About and privacy`

---

## OWNER gates

| Gate | Before |
|---|---|
| Confirm the user is 18 or older | first live Gemini request |
| Enter the API key in the app and send one photo | end of step 7 |
| Check the Swedish text | end of step 10 |
| Create the release keystore and keep a copy outside Git. Put `releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword` in `~/.gradle/gradle.properties` | step 15 |
| Connect the Pixel and install | after step 15 |

## Install on the Pixel 10 Pro XL

1. Phone: Settings → About phone. Tap **Build number** 7 times.
2. Settings → System → Developer options. Turn on **USB debugging**.
3. Connect the cable and accept the prompt on the phone.
4. Run:
```bash
adb devices
```
```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Kickoff prompt (paste into Antigravity)

```
Read AGENTS.md, SETUP.md and BUILD.md in this repository. Do BUILD.md step 1 only.
Run its check, commit, then report the result and wait for me.
Follow the rules in BUILD.md section 0.
```
For later steps: `Do BUILD.md step N only. Check, commit, report, wait.`
