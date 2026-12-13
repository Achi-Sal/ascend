# Ascend: a hunter-system workout log for Android

A personal training log with an RPG "System" on top. Log your workouts. Each of 18 muscle groups
climbs its own rank (E → SS) on a colour-coded body map. The System warns you about muscles you're
neglecting, recommends what to train next, and lets you compare stats with friends.

<p>
<img src="docs/screenshots/status.png" width="200" alt="Status window">
<img src="docs/screenshots/ranks.png" width="200" alt="Muscle ranks on the body map">
<img src="docs/screenshots/logging.png" width="200" alt="Logging a workout">
<img src="docs/screenshots/analysis.png" width="200" alt="System analysis and suggestions">
<img src="docs/screenshots/friend.png" width="200" alt="A friend's status window">
<img src="docs/screenshots/raid-cleared.png" width="200" alt="Workout summary with level up">
</p>

## Install

1. On your phone, download [`Ascend.apk`](Ascend.apk) (Android 8.0+).
2. Open it and allow "Install unknown apps" for your browser or file manager when asked.

All data stays on the phone, in a local database. Export a backup from **Settings → Backup**
before you reinstall, reset or switch phones.

> The APK is signed with a development key. If you later build your own copy (below) with a
> different key, Android won't install it over this one. Export a backup, uninstall, install the
> new build and import the backup.

## What it does

**Log raids (workouts).** 103 built-in exercises plus your own. Each set records weight × reps,
time or distance, with optional RPE and a warm-up flag. Last session's numbers appear next to every
set; tick an empty set to repeat them. A rest timer starts when you tick a set and keeps running
(with a notification) if you leave the app. Old workouts can be edited or deleted.

**Ranks on a body map.** Every completed working set earns XP for the muscles it trains: 10 XP for
each primary muscle, 5 for each secondary. PRs add a bonus. Each muscle climbs its own tier,
coloured on a front/back body model:

| Tier | E | D | C | B | A | S | SS |
|---|---|---|---|---|---|---|---|
| XP | 1 | 240 | 720 | 1,600 | 3,200 | 5,600 | 9,000 |
| ≈ hard sets | 1 | 24 | 72 | 160 | 320 | 560 | 900 |

The colours were checked for colour-blind separation, and the tier letter is always printed next to
the colour. Your overall hunter level and rank (E → SS) come from total XP, and five stats come from
where that XP went: STR, AGI, VIT, END, WIL.

**Neglected muscles.** Each muscle's weekly hard sets are compared with your target (default 10,
per Schoenfeld 2017). It is shown as *Neglected* (nothing for 10+ days), *Low*, *Building*,
*Optimal* or *High*. Neglected and under-trained groups appear on the Status screen and on a weekly
coverage map.

**Suggestions.** The Analysis tab gives:
- a recommended raid built from your biggest deficits, skipping muscles trained hard in the last 48 h and using only equipment you have;
- imbalance checks: push/pull, quads vs hamstrings, front vs rear delts, upper vs lower body;
- frequency tips (train each muscle at least twice a week);
- progressive-overload targets for your recent lifts.

There's also a daily quest: 3 sets for your weakest muscle, worth +60 XP.

**Notifications.** The System reaches you outside the app too. Each type has its own switch in
**Settings › Notifications** and its own Android channel:

| Notification | When |
|---|---|
| Rest timer | A countdown on the lock screen while you rest (+30s / Skip buttons), then an alert with your next set, e.g. *Next: Bench Press · set 3 · 80 kg × 8*. Rest length: 1–4 min. |
| Daily quest | At your reminder time (default 18:00) if today's quest isn't done, with progress so far and whether it would level you up. |
| Training reminders | At most one a day, in this order: **streak in danger** (weekend, fewer than 2 raids this week); **comeback** after 3, 5, 7 and 14 days without a raid; **neglected muscles** with an exercise to fix them; **close to a tier up** (1–3 sets away). Never on a day you trained. |
| Weekly report | Monday from 09:00: last week's raids, hard sets, XP, muscles on target and muscles missed. |
| System messages | After each raid, one message with XP, level and rank ups, tier promotions and new records; and when a daily quest is completed. |
| Guild | New friend requests, accepted requests, friends levelling or ranking up, and leaderboard passes (needs a guild server). |

Reminders stay quiet from 22:00 to 08:00 and while the app is open (guild news shows in the app
instead). Android 13+ asks for permission the first time; the Status screen offers it, and
Settings has a test button. Background checks run about every 30 minutes, so a reminder can arrive
up to half an hour after its time, or later when Android's battery saver delays background work.

**Research-based.** Muscle roles come from EMG and MRI studies found through PubMed. Each
exercise shows its research note and source. The full write-up, with DOIs, is in
[docs/RESEARCH.md](docs/RESEARCH.md); the same list is in the app under **Research**.

## Friends (Guild)

Everyone first creates a profile. Each profile gets a Hunter ID like `7KQ2-M9TX`. There are two
ways to add friends:

- **Hunter cards (no setup).** **Guild → Share card** sends a code of your current stats. Your
  friend pastes it into **Add hunter**, or shares it straight to Ascend. A card is a snapshot, so
  share it again to update what they see.
- **Guild server (live).** A free Firebase project syncs friends automatically. Add each other by
  Hunter ID, accept requests, and see each other's latest stats. One person sets it up once:

  1. Go to [console.firebase.google.com](https://console.firebase.google.com) and create a project. Analytics is not needed.
  2. **Build → Authentication → Get started → Sign-in method**: enable **Anonymous**.
  3. **Build → Firestore Database → Create database** (production mode, any location).
     Open the **Rules** tab, paste the contents of [docs/firestore.rules](docs/firestore.rules) and click **Publish**.
  4. **Project settings → General → Your apps → Add app → Android**, package name
     `com.ascend.fitness`. Register it; skip the `google-services.json` download.
  5. In Ascend, open **Settings → Guild server** and enter the **Web API key**, the **App ID**
     (`1:…:android:…`) and the **Project ID**, all from Project settings. Tap **Connect**.
  6. Tap **Share guild invite** and send the code to friends. They paste it into **Guild → Add
     hunter** to join the same server.

  Anyone with the invite code can join and look up hunters by ID. A friend sees only your name,
  level, stats, muscle ranks, weekly sets, raid count and streak, and top lifts. Your workout log never
  leaves the phone.

A friend's page shows their body map coloured by their tiers, a muscle-by-muscle tier comparison
with you, a stat comparison, their top lifts and their training week. The guild leaderboard ranks
everyone by XP.

## Build from source

Requirements: JDK 17+ and the Android SDK (platform 35).

```bash
git clone https://github.com/Achi-Sal/ascend.git && cd ascend
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit, integration and screenshot tests (Robolectric)
./gradlew recordRoborazziDebug     # re-render screenshots into app/build/screens/
```

To sign with your own key, create `keystore.properties` in the repository root (gitignored):

```properties
storeFile=/path/to/ascend.jks
storePassword=…
keyAlias=ascend
keyPassword=…
```

### Project layout

```
app/src/main/java/com/ascend/fitness/
  domain/   Muscle groups, tiers, exercise library, ProgressEngine (XP/ranks/PRs), SuggestionEngine,
            ReminderEngine (which reminders are due), Research
  data/     Room database, repository, backup; friends/ (share codes, Firebase guild)
  notify/   Notification channels, rest-timer alarm, background reminder worker, guild sync, message builders
  ui/       Compose screens, view models, theme, body map (ui/body), System UI kit (ui/components)
app/src/test/  Engine and library tests, DB + editor integration test, app launch test, screenshot tests
docs/          RESEARCH.md, firestore.rules, screenshots
```

Stack: Kotlin, Jetpack Compose (Material 3), Room, kotlinx.serialization, Navigation Compose, WorkManager, and
Firebase Auth + Firestore (optional, configured at runtime).

## Credits

The "Rajdhani" font is © Indian Type Foundry, licensed under the SIL Open Font License 1.1
([FONT_LICENSE_OFL.txt](FONT_LICENSE_OFL.txt)). The visual style is inspired by hunter-system
manhwa; all names, text and artwork in the app are original.
