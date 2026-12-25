# appFitness — Engineering Review and Build Plan (for Gemini Helium)

Date: 24 December 2026. Reviews `SPEC.md` against the reference code.

**If this file and `SPEC.md` disagree, this file wins.**

## Sources

| Repo | Commit | License |
|---|---|---|
| https://github.com/alexandrslesarenko/calorie | `014e0de4055248684d3e2c24529f0ca2c8697182` | Apache 2.0, no `NOTICE` file |
| https://github.com/RepDB/exercise-dataset | `240f80216db18050f19d9cd8402ca126476d2b96` | RepDB Free Tier v1.0 |

Clone both into `_refs/` (ignored by Git). Paths below are relative to `app/src/main/java/com/calorie/app/`.

Not verified: nothing was built or run. No Gemini request was sent. The Android SDK is not installed on the Mac.

## Verdict

Adapt `calorie`. Do not start a new app.

It already has the hard parts: diary, dish library, barcode lookup, AI answer cache, retry queue, key storage, goal math, and unit tests. The work is removal, five fixes, and new features.

The spec's promise "zero duplicate charge" is **not true** for the current code. Fix C1 to C3 first.

---

# 1. Critical issues

## C0. The user lives in Sweden — a paid Gemini key is required

**Confirmed by the owner on 24 December 2026.** The Gemini API terms (effective 23 March 2026, https://ai.google.dev/gemini-api/terms) say:

- "You may use only Paid Services when making API Clients available to users in the European Economic Area, Switzerland, or the United Kingdom."
- Users of the API must be 18 or older.
- The API is for professional or business use, "not for consumer use". A paid key does not remove this clause. The owner accepts or rejects this risk.

**Owner actions (not Helium):**
1. Enable billing on the Google Cloud project of her AI Studio key.
2. Set a budget alert. An alert only warns. It does not stop spending.
3. Confirm that she is 18 or older.

**Helium changes:**
- `logic/Recognizers.kt`: remove `freeTier = true` from `GEMINI_LITE`. Verify its prices (300 / 2500 nano-USD per token in the repo) on the Gemini pricing page.
- Settings: keep the request and cost counter. Label it "estimate".
- Remove all "free" wording from the UI and the strings, including the free-tier privacy note in the spec.
- Privacy text: with Paid Services, Google does not use prompts or responses to improve its products.
- Offline library, barcode lookup, and manual entry must work without a key.

A duplicate call now costs money. C1 to C3 are therefore release blockers.

## C1. A cancelled screen loses a paid answer

`ui/MainActivity.kt` `runAi` starts the request in `lifecycleScope`. `closeOverlay()` calls `work?.cancel()`. `ai/AiQueue.kt` `ask` runs a blocking OkHttp call inside `withContext(Dispatchers.IO)`.

Cancel does not stop the HTTP call. Google completes and counts it. The coroutine then throws before `putAiCached`. The next tap pays again.

Back causes this. An activity recreate (theme, language, font size) also causes it.

**Fix:** run the request in an app scope. Share one in-flight request for each `cacheKey`.

Before:
```kotlin
val a = AiQueue.ask(this@MainActivity, keys, req)
```

After:
```kotlin
// new file ai/AiRunner.kt
object AiRunner {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Deferred<AiAnswer>>()

    fun ask(app: Context, keys: AiKeys, req: AiRequest, swapBusy: Boolean = false): Deferred<AiAnswer> {
        val d = inFlight.computeIfAbsent(req.cacheKey) {
            scope.async(start = CoroutineStart.LAZY) { AiQueue.ask(app, keys, req, swapBusy) }
        }
        d.invokeOnCompletion { inFlight.remove(req.cacheKey, d) }
        d.start()
        return d
    }
}
// MainActivity and AiQueueWorker
val a = AiRunner.ask(applicationContext, keys, req).await()
```

Cancel of `await()` does not cancel the request. The answer still goes to the cache.

**Accept when:** a test with a 5 s `MockWebServer` delay cancels the caller, asks again, and sees exactly 1 HTTP request.

**`AiRunner` alone is not enough.** It lives in memory. The screen state (`overlay`, with the JPEG) is lost on an activity recreate. A retaken photo has new bytes, so it misses the cache. A process death leaves the request unknown.

**Also do this, before the request is sent:**
1. Save a `pending` row and the JPEG with a new state `sending`.
2. On an answer, set the row to `ready`. It then shows on Today, even if the screen is gone. Delete the row when she saves or drops the answer.
3. At app start, change old `sending` rows to `failed` / `NO_ANSWER`. Never resend them automatically.
4. Before a queued send, check the cache, also when `useCache = false` and the answer is newer than the row.

**Also accept when:** a recreate during a request gives 1 HTTP call and the answer opens from Today. A `sending` row found at start gives 0 automatic calls.

## C2. A timeout is resent automatically

`logic/Retry.kt` says failed requests are not billed. This is false for a read timeout. The server can finish the work after the phone stops waiting. `GeminiFood.send` maps every `IOException` to `NETWORK`, which is retryable.

Before:
```kotlin
} catch (e: IOException) {
    throw AiException(AiFailure.NETWORK, e.message, e)
}
```

After:
```kotlin
} catch (e: IOException) {
    val neverSent = e is UnknownHostException || e is ConnectException
    throw AiException(if (neverSent) AiFailure.NETWORK else AiFailure.NO_ANSWER, e.message, e)
}
```

- Add `NO_ANSWER(false)`. Show "No answer. Try again?" and let the user decide. In `runAi`, build the `retry` action for `NO_ANSWER` too. Today it exists only for `BAD_ANSWER`.
- Apply the same rule to the second `catch` (body read).
- Add `.retryOnConnectionFailure(false)` to the `OkHttpClient` builder.

**Accept when:** a server that reads the request and never answers gets exactly 1 request.

## C3. Other quota waste

| Gap | Fix |
|---|---|
| `QUOTA_DAY` retries every 15 min and stops after 6 h | Set `nextTry` to the next midnight in `America/Los_Angeles`. Do not apply `GIVE_UP_MS`. |
| `BAD_ANSWER` offers a free-looking "Retry" | Label it "Send again (new request)". |
| "No food" answers are not cached | Keep this. A new photo is normal then. |
| A retaken photo has new bytes, so a new key | Cannot fix. Before the camera opens, show recent and favorite dishes. |
| Cache key has no schema version | Add `PROMPT_VERSION` to `Keys.photo` and `Keys.description`. |

Change the spec text to: "A saved food never needs a new request. The same image is never sent twice."

## C4. Removing Claude and Pulsar breaks the build if done as written

**Claude.** `ai/ClaudeFood.kt` also defines `AiFailure`, `AiException`, `AiUsage`, `AiResponse`, `FoodRecognizer`, and `FoodPrompt`. `GeminiFood` needs all of them.

1. Move those types to `ai/FoodRecognizer.kt`.
2. Delete `ClaudeFood.kt`, its test, and the `anthropic-java` dependency.
3. In `logic/Recognizers.kt`, delete `HAIKU_5_5` and set `DEFAULT = GEMINI_LITE`.
4. In `data/SecretKey.kt`, delete the `Provider.CLAUDE` default arguments.
5. Keep `okhttp` explicit. Delete the Jackson `packaging` block.

**Pulsar.** It reaches `PulsarSource.kt`, `ActivityData.kt`, `ActivityFeed.kt`, `Burn.kt`, `Prefs.kt`, `Backup.kt`, `Transfer.kt`, `HealthConnectSource.kt` (uses `PulsarSource.HISTORY_DAYS`), `MainActivity.kt`, `SettingsScreen.kt`, and the manifest permission.

**Also delete for v1:**
- The phone-to-phone transfer: `TransferServer.kt`, `TransferStore.kt`, `Transfer.kt`, `TransferScreens.kt`, the `calorie://transfer` intent filter, and `zxing`. It runs a LAN web server that can send API keys. JSON backup is enough.
- The signing-lineage task in `app/build.gradle.kts`.
- The 8 `values-*` locales other than the new `values-sv`.

**Accept when:** `./gradlew testDebugUnitTest assembleDebug` passes, and `grep -ri "claude\|anthropic\|pulsar" app/src` finds nothing.

## C5. Do not write a v4→v5 migration

The new `applicationId` cannot open the old app's database. No v4 users exist.

- Start `appfitness.db` at version 1 with the full schema.
- Delete `MIGRATION_1_2` to `MIGRATION_3_4`.
- Set `exportSchema = true`. Commit the schema JSON.

## C6. "Eaten − burned" counts exercise twice

`logic/Goals.kt` multiplies BMR by an activity factor. That factor already includes her workouts.

**Decision:** show workout kcal as information only. Do not add it to the daily budget. Set the activity factor from the profile.

## C7. Backup does not include the new data

`logic/Backup.kt`, `data/BackupStore.kt`, `importBackup`, and the clear queries list tables by hand. New tables are silently lost on "replace".

- Set `FORMAT = 4`.
- Add `water_log`, `workout_log`, `user_machine`, `mood_log`, `meal_plan`, sugar values, the new target values, and new prefs.
- Never add the API key.

`allowBackup="true"` also sends mood and weight data to Google backup. Decide this and state it in Settings. Recommendation: keep it on, because phone loss is the larger risk.

**Accept when:** a test exports, clears, imports, and compares every table.

---

# 2. Recommended changes

## 2.1 Gemini

**Model:** keep `gemini-3.5-flash-lite` as default. Its model page lists image input and structured output. It is stable. Use a paid key (C0).

- `gemini-helium` is the model that **builds** this app. It can also be an optional "more accurate" choice in Settings. It accepts images. It costs $1.50 / $7.50 per million input / output tokens when paid.
- Remove the 2.5 fallbacks from the spec. `gemini-2.5-flash` shut down on 1 December 2026. `gemini-2.5-flash-lite` needs earlier use of 2.5.
- The current docs use the Interactions API. The repo uses `generateContent` with `response_schema`. The fetched pages do not say it is removed. Keep it, and prove it with one live request in step 3.
- Flash-Lite thinking defaults to minimal. Set nothing.
- Rate limits are per project. Read them in AI Studio. Do not put numbers in the UI.

**Schema and parsing:**
- Add `sugar_g` to the schema. Do not add it to `required`.
- In `AiParser`, a missing sugar value stays `null`. Do not use `pos()`, which returns 0.
- Reject non-finite values. Cap grams at 5000 and kcal at 10000 per item.
- `MAX_TOKENS` finish reason already maps to `BAD_ANSWER`. Keep that.
- Add tests: empty `items`, blocked prompt, missing `candidates`, `null` sugar, numbers as strings.

**Keys:**
- New AI Studio keys are "authorization keys". Do not require the `AIza` prefix. Change the placeholder in `SettingsScreen.kt`.
- A new key can take 1 minute to work. Show this before you mark a key bad.
- `ApiKeyStore.masked` shows 14 characters. Show only the last 4.
- Never log the request headers.

## 2.2 Database

```kotlin
@Entity(tableName = "water_log", indices = [Index("day")])
data class WaterLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val ts: Long, val day: Long, val ml: Int)

@Entity(tableName = "workout_log", indices = [Index("day"), Index("exerciseId")])
data class WorkoutLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long, val day: Long,
    val exerciseId: String, val name: String, val category: String,
    val durationMin: Int, val intensity: String,
    val mode: String?,                       // "walk" | "run"
    val speedKmh: Double?, val inclinePct: Double?,
    val sets: Int?, val reps: Int?, val loadKg: Double?,  // weight lifted
    val bodyKg: Double,                      // body weight used for kcal
    val kcal: Int, val kcalEdited: Boolean,
)

@Entity(tableName = "user_machine")
data class UserMachine(@PrimaryKey val exerciseId: String, val bookmarked: Boolean, val note: String?, val lastUsed: Long?)

@Entity(tableName = "mood_log")
data class MoodLog(@PrimaryKey val day: Long, val ts: Long, val mood: Int, val stress: Int, val note: String?)

@Entity(tableName = "meal_plan", indices = [Index("inputHash")])   // not unique: read the newest row
data class MealPlan(@PrimaryKey(autoGenerate = true) val id: Long = 0, val createdAt: Long, val inputHash: String, val json: String)
```

Rules:
- `entry`, `dish`, `product`: add `sugar REAL` nullable.
- `logic/Nutrition.kt` `Nutrients`: add `sugar: Double?`. It carries all values through scaling, sums, and `FoodDraft`. Null scaled stays null. Also update `rememberDishes`, `prepareDishes`, and the edit forms.
- `DayTotal`: add the sum of known sugar **and** `COUNT(*) - COUNT(sugar)`. SQL `SUM` skips nulls silently.
- `day_target`: add `proteinG`, `fatG`, `carbsG`, `waterMl`. Then past days keep their own targets.
- Water, workout, and mood all support edit and delete. Water also has "Undo" after a tap.
- A weight change recalculates **today** only. Past targets and past workout kcal do not change.
- Validate in code: mood and stress 1 to 5, `ml` 1 to 3000, duration 1 to 600.
- Seed `user_machine` in `RoomDatabase.Callback.onCreate`.

## 2.3 Math

**Goal date.** `Goals.target` takes a fixed `Pace`. Change the parameter to `rateKgPerWeek: Double`, so the existing floor and 1% cap still apply.

```kotlin
fun rateFor(weightKg: Double, goalKg: Double, today: LocalDate, goalDate: LocalDate): Double? {
    val weeks = ChronoUnit.DAYS.between(today, goalDate) / 7.0
    if (weeks <= 0) return null               // ask for a new date
    return ((weightKg - goalKg) / weeks).coerceAtLeast(0.0)
}
```

| Case | Behavior |
|---|---|
| Date is today or past | Ask for a new date. Use 0.5 kg/week until then. |
| Date too aggressive | Show the limit reason and the realistic date. |
| Goal weight above current | v1 gives maintenance. Say so. |
| Goal BMI below 18.5 | Reject the input. |
| Age below 18 | Do not give a deficit. |

**Macros.**
```
protein = proteinG(height, weight)          // existing
fat     = round(kcal * 0.30 / 9)
carbs   = max(0, round((kcal - 4*protein - 9*fat) / 4))
```
If `4*protein + 9*fat > kcal`, lower fat to 20% first. A low custom target can cause this.

**Sugar.** Store **total** sugar. Photos and Open Food Facts (`sugars_100g`) can give total sugar, not added sugar. Do not apply the WHO 25 g free-sugar limit to total sugar. Use a user-editable target with default 90 g (EU reference intake). If some entries have no sugar value, show "≥ X g".

**Water.** Default is `33 ml × kg`, rounded to 250, within 1500 to 3500. The user can edit it.

**Workout kcal.** Show **net** kcal, which excludes rest energy.
```
machines:  kcal = (MET * k - 1) * bodyKg * minutes / 60     k: low 0.85, moderate 1.0, high 1.2
treadmill: v = speedKmh * 1000 / 60;  g = inclinePct / 100
           walk: vo2 = 0.1*v + 1.8*v*g + 3.5
           run:  vo2 = 0.2*v + 0.9*v*g + 3.5
           kcal = (vo2 - 3.5) * bodyKg / 200 * minutes
```
- **Do not switch equations at 6.5 km/h.** On flat ground, VO2 jumps from about 14 to 25. Add a Walk/Run toggle. Default to walk below 7 km/h.
- Incline empty: use 0. Clamp incline to 0–30. Clamp speed to 1–25.
- Speed empty: use MET 3.5 for walk and 8.0 for run. RepDB gives `walking` 3.5.
- RepDB machine MET values (5 to 6) are high when the duration includes rest. Default intensity to low for strength.
- v1 is metric only. Accept `,` and `.` as decimal signs. `parseNumber` already does this.

Test values for 70 kg, 30 minutes:

| Speed | Incline | Mode | Net kcal |
|---|---|---|---|
| 5.0 | 0% | walk | 88 |
| 5.0 | 10% | walk | 245 |
| 3.0 | 15% | walk | 194 |
| 10.0 | 0% | run | 350 |

## 2.4 Machine catalog

- Ship an explicit ID list in `assets/exercises/machines.json`. Do not filter by `equipment` at run time.
- Use `machines.json` in the repo root: **101 IDs** from the pinned commit (gym machines, cable, Smith, cardio machines, and `walking`). Copy it to `assets/exercises/`. This replaces "99" in the spec. It contains no jumps or floor moves. The owner can remove IDs.
- `lat-pulldown` has `equipment: "cable"`. A "machine" filter drops it.
- Seed these: `walking`, `incline-treadmill-walk`, `treadmill-running`, `leg-press`, `leg-extension`, `seated-leg-curl`, `lat-pulldown`, `machine-shoulder-press`, `machine-seated-crunch`.
- RepDB has English, German, and Spanish text. **It has no Swedish.** Put Swedish names in a small `names_sv.json`. For v1, translate names and short tips for the list. Otherwise show English text with a label.
- Write an import script that reads the pinned commit and copies only listed IDs and images.

## 2.5 Performance and theme

Size is not a problem. A 79-exercise set is 144 images and 3.6 MB.

- Bundle in `assets/exercises/`. Load with Coil 3. Give each image a fixed size, so it decodes at display size.
- Use `LazyVerticalGrid` with `key` and `contentType`.
- Do **not** use `Modifier.blur`, `RenderEffect`, or large shadows for glow. Draw 3 strokes with low alpha:

```kotlin
fun Modifier.glow(color: Color, radius: Dp = 20.dp) = drawWithCache {
    val r = CornerRadius(radius.toPx())
    val strokes = listOf(10.dp to 0.06f, 5.dp to 0.12f, 1.5.dp to 0.9f).map { (w, a) -> Stroke(w.toPx()) to a }
    onDrawBehind { strokes.forEach { (s, a) -> drawRoundRect(color, cornerRadius = r, alpha = a, style = s) } }
}
```

- Run the water wave and shimmer only when visible. Read animation values inside the draw lambda.
- Respect the system "remove animations" setting.
- Measure on a **release** build on the Pixel. Debug builds are slow and mislead. At 120 Hz a frame has 8.3 ms.
- `ui/Common.kt` `AppTheme` takes colors from the wallpaper. Replace it with the two fixed schemes. Delete `logic/Palette.kt` and its test.
- Theme choices are System, Light, Dark. Default is Dark. The `theme` pref already exists.
- Use a flat soft style. The references show neon (174427), flat pastel gradient (165240), clay icons (173207), and pink gloss (164245). Build the flat gradient with a light glow. Do not build 3D icons.

**Contrast (computed).** The spec's light accents fail for text and icons.

| Color on white | Ratio | Use |
|---|---|---|
| `#E47AB9` | 2.70 | decoration only |
| `#3BB7E0` | 2.32 | decoration only |
| `#A8347A` | 6.11 | light-mode pink text and icons |
| `#0B6A8C` | 6.08 | light-mode blue text and icons |

Dark mode passes: `#A5AEBF` on `#161A26` is 7.77, and `#F7A8D8` is 9.54. On pink or cyan buttons use dark text `#1A1D2B`. Test at 200% font size. Rings also need numbers, not color only.

## 2.6 Water reminders

Use **WorkManager**. Do not use exact alarms. A few minutes of delay is fine for water.

- One unique `OneTimeWorkRequest` with `initialDelay` to the next slot. The worker schedules the next one. `AiQueue` already uses this pattern.
- Compute the next slot inside active hours. Handle a window that crosses midnight.
- The worker checks: enabled, inside hours, goal not reached.
- Use `APPEND_OR_REPLACE` from the worker and `REPLACE` when settings change. `REPLACE` from inside the worker cancels itself.
- Permission: `POST_NOTIFICATIONS`. Ask when the user turns reminders on. If denied, show the toggle off and link to settings.
- Create a notification channel. Add a `+250 ml` action.
- WorkManager restores work after reboot.
- Android 16 tightens the job runtime quota. It applies to WorkManager and depends on the app standby bucket. Keep the worker short. Debug with `WorkInfo.getStopReason()`.
- Do not ask for a battery exemption. Doze and standby buckets can delay a reminder. Say "about every 2 h".
- "Force stop" cancels reminders until the app opens again.

If on-time delivery is later necessary, use `AlarmManager.setWindow` (minimum 10 minutes) with a boot receiver.

## 2.7 Licensing and security

- Keep the Apache `LICENSE`. Keep the copyright notices. Add a line "Modified for appFitness" to changed files.
- Use a new name, icon, and package. Change the Open Food Facts `User-Agent` in `data/OffApi.kt`.
- About screen: the link "Exercise data by RepDB (repdb.co)", calorie (Apache 2.0), and Open Food Facts (ODbL).
- RepDB: **do not give the images to a generative model.** Do not restyle or regenerate them. This rule also applies to Helium during the build.
- Do not copy `premium-samples/`.
- Keep the repo private while it contains RepDB images.
- Keep cleartext traffic off.

## 2.8 Meal suggestions

- Only a button tap sends a request.
- `inputHash` = language + diet preferences + allergies + targets rounded to 100 kcal / 10 g + prompt version.
- Show the saved plan first. "New plan" is a separate, clear button.
- Ask for grams and nutrition per item, so "Save to My dishes" works.
- Add an **allergies** field. Show "Check ingredients. AI can be wrong."
- Apply the C1 and C2 rules. `AiRunner` is typed for food answers, so make its in-flight map generic, or give meal plans their own map and parser.

## 2.9 Mood and doctor export

- One mood entry per day is enough. A second save replaces it.
- PDF: A4 is 595 × 842 pt. Use `StaticLayout` for wrapping and page breaks. Black on white only.
- Order: profile and period, weight, nutrition averages with min and max, water, workouts, mood.
- Show "days logged: N of M". Average only logged days.
- Print "Self-reported data. Nutrition values are estimates."
- Exclude free-text mood notes unless the user turns them on.
- Write to `cacheDir/exports/`. Add that path to `res/xml/file_paths.xml`.
- CSV: the current file uses `,` and `.` decimals. Test it in Swedish Excel.

## 2.10 Phase 2 and Health Connect

- Cloud sync and Apple Health stay in Phase 2.
- Health Connect: keep the existing code, **off by default**. It reads exercise and writes nutrition and weight. If you enable it, do not count one workout twice.

## 2.11 Signing

Create one release keystore. Back it up outside Git. A build signed with a different key cannot update the app. Uninstall deletes all data.

---

# 3. Nice-to-haves

- Swedish keyboard rows in `logic/DishSearch.kt`: `qwertyuiopå`, `asdfghjklöä`, `zxcvbnm`. Make `a↔å/ä` and `o↔ö` a cheap error. Do not fold them completely.
- Swedish words in `logic/CookedGuess.kt` (`ris`, `pasta`, `kokt`, `stekt`). It has none today.
- Home screen widget for `+250 ml`.
- "Repeat yesterday's breakfast".
- Machine photo note ("seat 4, pin 7").
- Weekly summary card.

---

# 4. Build plan for Helium

Do one step at a time. Commit after each step. Do not start a step while the previous check fails.

**Toolchain (do not upgrade during the port):** JDK 17, Gradle 8.13, AGP 8.11.1, Kotlin 2.2.0, compileSdk 36, minSdk 31. Install Android Studio and SDK 36 first.

| # | Work | Main files | Done when |
|---|---|---|---|
| 1 | Copy `calorie`, unchanged | whole project | `./gradlew testDebugUnitTest assembleDebug` passes |
| 2 | Remove Claude, Pulsar, transfer, extra locales (C4). Rename to `com.appfitness.android` | see C4 | Tests pass, grep is clean, app starts |
| 3 | Fix duplicate calls (C1–C3), new keys UI. The live request needs the paid key (C0) | `ai/*`, `data/Db.kt`, `logic/Retry.kt`, `MainActivity.kt` | C1 and C2 tests pass. One live photo request works |
| 4 | New schema at version 1, sugar, backup format 4 (C5, C7) | `data/Db.kt`, `logic/Nutrition.kt`, `logic/Backup.kt`, `logic/AiResult.kt`, `logic/OffParser.kt`, edit forms | Backup round-trip test passes |
| 5 | Goal date, macros, workout math (C6) | `logic/Goals.kt`, new `logic/Workout.kt` | Unit tests include the treadmill table |
| 6 | Theme, glow, 5 tabs, Swedish strings | `ui/Common.kt`, `res/values*/strings.xml` | Both themes at 200% font. No missing `sv` string |
| 7 | Machine import and catalog | `assets/exercises/`, `ui/Workouts*.kt` | 9 seeded IDs show. Smooth scroll on release build |
| 8 | Water and reminders | `ui/`, `logic/Reminder.kt`, worker | Next-slot tests pass, with midnight crossing |
| 9 | Mood, progress charts, PDF and CSV | `ui/`, `data/Export*.kt` | PDF opens, Swedish characters are correct |
| 10 | Meal suggestions | `ai/`, `meal_plan` | Second open sends 0 requests |
| 11 | About screen, privacy text, signed release | `ui/SettingsScreen.kt` | Installed on the Pixel |

**Install on the Pixel 10 Pro XL:**
1. Open Settings → About phone. Tap "Build number" 7 times.
2. Open Settings → System → Developer options. Turn on USB debugging.
3. Connect the cable. Accept the prompt on the phone.
4. Run:
```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

# 5. Open questions for the owner

1. Is the user 18 or older? (C0)
2. Is workout kcal information only (C6)? This plan says yes.
