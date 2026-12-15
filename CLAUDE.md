# RedCtrl

Unofficial Reddit client in the VKNXWorks Ctrl series, through Reddit's official API (oauth.reddit.com) with the user's own "installed app" client id: no ads, no promoted posts, no trackers, no WebView. The Android port of RedCtrl-Linux (Rust/GTK, `~/RedCtrl-Linux` on the dev PC): same features, API calls, strings and settings file format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), DataStore for settings, sealed JSON files for the sign-in and the history. Template: DocCtrl.

## Layout

- `data/reddit/` is pure Kotlin (no Android imports), tested on the JVM:
  - `Reddit.kt`: tokens (application-only with a device id, authorization code, refresh, revoke), the request window (`X-Ratelimit-*`), the User-Agent (`android:com.vknxworks.redctrl:<version> (by /u/<name>)`), errors as `Problem`s, and a `Transport` (HttpURLConnection in the app, a fake in tests).
  - `Api.kt`: every call (port of `src/reddit/api.rs`), `Models.kt` (things t1–t5, more, listings, comment trees), `Html.kt` (Reddit's rendered markdown to blocks and a small inline markup) and `Markup.kt` (markup to styled runs), `Links.kt` (which addresses open in the app), `RedirectListener.kt` (the sign-in answer on 127.0.0.1:65010).
- `data/Stores.kt`: the sign-in and the history, sealed with the data key. `data/settings/`: settings (Linux's names and defaults) and the settings file (`redctrl-settings` v1, Linux's nested snake_case format).
- `ui/feed/`: the paged list (`ListModel`, `FeedList`), post cards, menus, sorts. `ui/post/`: the post page with its comment tree, `Markdown.kt`. `ui/media/`: the picture loader and cache (`Images`), Media3 videos (`PlayerHub`, one at a time), the full-screen viewers. `ui/screens/`: tabs, communities, profiles, search, writing. `ui/settings/`: You, Settings, backup, set up and sign in. `notify/InboxChecks.kt`: the periodic inbox check (JobScheduler) and its notifications.

## Hard rules

- Talk only to Reddit, with the user's own client id; never ship a client id. Respect Reddit's API rules (User-Agent, rate limits). Never use a real Reddit account in tests: `tests/mock/mock_reddit.py` in RedCtrl-Linux is the stand-in (debug builds accept `--es redctrl_api http://127.0.0.1:<port>` or Settings → Testing; release builds always use Reddit).
- **Google-free**, telemetry-free, no WebView. Media3 (with Guava) only as JellyCtrl and NaviCtrl use it. arm64-v8a only (`-Pctrl.emulatorAbi=x86_64` exists for local emulator tests only).
- Every user-facing string in `strings.xml` in en/nl/fr/de. New strings: add them to `~/ctrl-android-tools/redctrl-strings.py` and run `android-strings.py` (it takes translations from RedCtrl-Linux's `data/i18n`).
- `GroupRow(...)`: pass the action as `onClick =`, never as a trailing lambda (that's the `trailing` slot).
- Settings open only from the profile picture. The settings file stays compatible with RedCtrl-Linux both ways.

## Tests

`./gradlew testDebugUnitTest`: JUnit 4 tests for `data/` (RedCtrl-Linux's models, html, links, auth and backup tests, the client against a fake transport, the redirect listener) with answers recorded from RedCtrl-Linux's mock in `app/src/test/resources/fixtures`. CI runs them in the build job.

## Build, signing, releasing, changelog

As DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, compileSdk 37, minSdk 35, targetSdk 36; dependency verification in `gradle/verification-metadata.xml`; `build.yml` with an unsigned build job and a separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` is bumped, with a CHANGELOG section for it.
