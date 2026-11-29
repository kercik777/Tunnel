# Tunnel Dash 🚀

An endless 3D-ish arcade racer for Android: dash through a highway portal, a jet-fan
tunnel and a rain-soaked neon city, dodge traffic, thread close calls and chase the
high score.

Built with **Kotlin + Jetpack Compose**, 100 % procedural — no image or audio assets,
every sound and every frame is synthesised in code.

## What's in v2.0

- **Full localization** — English and Russian, auto-detected from the phone locale,
  with a manual language switch in Settings (`Auto / English / Русский`).
- **Three worlds** that cross-fade as you score: *Highway Portal*, *Jet-Fan Tunnel*
  and the new *Neon City* with rain, neon signs and a wet-road sheen.
- **Coins & Garage** — collect coins in runs, buy one of 8 cars (each with its own
  livery, taxi sign, gold trim…) that colors your car in-game.
- **Power-ups** — Shield (soaks one crash), Magnet (pulls coins in) and ×2 score,
  each with its own sound, HUD timer and pickup toast.
- **Combo system** — chain close calls to build a multiplier up to ×6 (×12 with ×2).
- **Achievements** — 10 permanent goals with claimable coin rewards.
- **Juice** — particle sparks, exhaust flames, camera shake + roll, FOV kick with
  speed, confetti on a new record, count-up score, pulsing play button, star field.
- **Procedural audio** — engine hum that pitch-shifts with speed, crash, close-call
  whoosh, coin blip, power-up chime, shield shatter.
- Persistence via `SharedPreferences`: best score, coins, unlocks, achievements,
  settings, run statistics.

## Build

Open the project in Android Studio (or run `./gradlew assembleRelease` after
setting `sdk.dir` in `local.properties`). See `GRADLE-EXPORT.md` for the generated
toolchain notes (AGP 8.13, Kotlin 2.4, Gradle 8.13).

## Play flow

Home → Play (3-2-1 countdown) → swipe left/right to change lanes · grab coins and
power-ups · skim cars for close-call bonuses → crash → results card (score, coins,
distance, close calls, best combo) → retry or bank the run.
