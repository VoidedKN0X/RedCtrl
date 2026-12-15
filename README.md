# RedCtrl

**An unofficial Reddit client: no ads, no promoted posts, no trackers.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/RedCtrl?label=download)](https://github.com/VoidedKN0X/RedCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) ![Google-free](https://img.shields.io/badge/Google-free-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

RedCtrl reads and posts on Reddit through Reddit's official API (oauth.reddit.com) with a free app id of your own. No ads, no promoted posts, no trackers, no web views. **Not affiliated with Reddit Inc.; Reddit is a trademark of Reddit Inc.**

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [RedCtrl for Linux phones](https://github.com/VoidedKN0X/RedCtrl-Linux), with the same features where Android allows; a settings file moves between the two.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/RedCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## First start: your own Reddit app id

Reddit only lets third-party apps in with an app id. Making one is free and takes a minute; the app walks you through it on its first screen:

1. Open <https://www.reddit.com/prefs/apps> in your browser and sign in there.
2. At the bottom, tap **create another app…** (or **are you a developer? create an app…**). If Reddit asks, accept its Developer Terms.
3. Give it any name (e.g. "my phone") and choose the type **installed app**.
4. As **redirect uri** enter exactly `http://127.0.0.1:65010/authorize_callback`.
5. Tap **create app**. The **client id** is the line of letters and digits under "installed app", next to the name. Paste it into the app.

Then **Sign in with Reddit** (your browser opens Reddit's own page; after "Allow" the app picks up the answer on 127.0.0.1:65010 on the phone itself; if your browser shows an error page instead, copy its address into the app), or **Just read, without an account** (application-only tokens with the same client id). The redirect address is the same as RedCtrl for Linux's, so one Reddit app works for both. The client id isn't secret and stays in the settings; the sign-in (a refresh token) is kept encrypted on the phone.

## Features

- **Feeds**: Home (your subscriptions; Reddit's front page without an account), Popular and All, sorted by Best, Hot, New, Top, Rising or Controversial (Top and Controversial with hour, day, week, month, year or all time). Endless scrolling, pull to refresh. Card layout with big pictures or a compact one. Posts you opened are dimmed.
- **Communities**: banner, picture, members and online count, Join/Leave, posts with sort, search within, About with the description, sidebar (Reddit markdown), rules and post flairs; message the moderators; add to a custom feed.
- **Posts**: Reddit markdown with bold, italics, strike-through, superscript, inline code, code blocks, quotes, lists, tables, headings, links (Reddit links open in the app) and spoilers you tap to reveal; pictures with a full-screen viewer (pinch to zoom up to 8×, double-tap, swipe through galleries, captions, save a copy, copy the link); galleries; Reddit videos with sound (v.redd.it HLS through AndroidX Media3, as JellyCtrl plays; play, pause, seek, sound on/off, full screen, looping); link posts with their preview picture; polls with results; crossposts with the original post inside. NSFW and spoiler pictures are covered until tapped.
- **Comments**: the full tree with coloured thread rails, OP and moderator badges and flairs; tap a header to fold a comment with its replies; sort (Best, Top, New, Controversial, Old, Q&A, Random); "load more replies" and "continue this thread"; a link to one comment shows that thread with "View all comments". Pictures in comments are shown.
- **Acting**: upvote/downvote, reply, edit and delete your own posts and comments, save/unsave, hide, share (Android's share sheet, copy the link, title and link, or the post's own link; open in the browser), report with the community's rules or Reddit's, block people, mark your posts NSFW or spoiler.
- **Posting**: text (Markdown with a toolbar for bold, italics, strike-through, code, spoiler, link, quote and list), link or picture posts (JPEG/PNG/GIF/WebP from Android's photo picker, uploaded through Reddit's own media upload), flair, NSFW, spoiler, inbox replies on/off; the community's posting rules on top.
- **Inbox**: all, unread, messages, comment replies, post replies, mentions and sent; reply, mark read/unread, open the context, new message, mark all read; the unread count on the Inbox tab.
- **Notifications** for new messages, replies and mentions while the app is closed, every 15, 30, 60 or 180 minutes through Android's job scheduler (only with a network and enough battery; one small request per check, nothing stays running). "Mark as read" right on the notification.
- **Profiles**: picture, karma, Reddit birthday, description; Overview, Posts and Comments with sort; message or block them. Your own profile adds Saved and Upvoted.
- **Your communities and custom feeds** (multireddits): filter, open, create, delete, add a community to one. Saved, upvoted and hidden posts.
- **Search**: posts (sort and time), communities and people; within one community; recent searches on this phone; typing r/name or u/name goes straight there.
- **History** of the posts you opened, on this phone only (Reddit isn't asked or told), stored encrypted.
- **Content settings**: show NSFW (also sets your account's "show mature content"), blur NSFW, cover spoilers, filters for communities in Popular/All and for words in titles, blocked people with Unblock.
- **Data saver** (on mobile data, always or off): smaller pictures and videos capped at about 480p; videos never start by themselves anyway. Start videos muted, loop videos.
- **Links**: `reddit:` links open here; reddit.com and redd.it links too once you allow them in Android's **Open by default** settings (Settings → Links in the app has a button for it). Share links (`/r/x/s/…`) are followed to the post. Share a Reddit link to RedCtrl from another app, or "Open a link from the clipboard".
- **Reddit's rules**: the User-Agent is `android:com.vknxworks.redctrl:<version> (by /u/<you>)`; access tokens are renewed with the refresh token by themselves; Reddit's rate-limit headers are respected (requests wait for the window to reset instead of going over; Settings shows the current state).
- **Settings backup**: save and restore RedCtrl's settings as a file, in the same format as RedCtrl for Linux (never the sign-in, the app lock or the history; privacy settings only get stricter).
- **App lock** with its own PIN and optional fingerprint unlock, and **Hide in screenshots** / **Hide in recent apps** (both off until you turn them on).
- **English, Dutch, French and German**, following your phone's language.
- **Ctrl look**, shared by every Ctrl app: dark and light, following your phone's dark theme setting, orchid (#F06CD8) as its own colour or your wallpaper's, your phone's own fonts; landscape, tablet and foldable layouts. And an easter egg.

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- A Reddit app id of your own (free, see above). A Reddit account only if you want to vote, post, comment or read your inbox.
- **Google-free and de-Googled:** no Google Play services, Firebase or ML Kit, and the app never contacts Google. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps). The video player (AndroidX Media3, as in JellyCtrl and NaviCtrl) brings Guava, a plain Java library.

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/RedCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `RedCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your sign-in, history and settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds RedCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/RedCtrl` in Obtainium by hand.

## Getting started

- **Home, Communities and Inbox** are the tabs at the bottom. The + button at the top creates a post, the magnifier searches, and your profile picture opens You (your account, saved posts, history, Settings and About).
- **Posts:** tap a card to open it with its comments; the ⋮ button has save, hide, share, report, block and filter. Tap a picture for the full-screen viewer, the play button for a video.
- **Comments:** tap a comment's header to fold it with its replies; ⋮ has save, share, copy text, edit and delete (yours), report and block.
- **Reddit links:** to open reddit.com links from other apps here, tap **Settings → Links → Use as default for Reddit links** and add the links under **Open by default**.

## Is it safe to install?

- **Open source.** All of RedCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests and checks that the app has no Google Play services, Firebase or ML Kit. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over RedCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of RedCtrl's signing certificate is:

  ```
  B8:10:83:47:0A:63:A7:73:55:92:82:A6:0B:3D:CC:55:C7:BF:F3:25:B8:C8:31:25:C3:FD:F9:A9:4C:F3:02:1F
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum RedCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify RedCtrl-vX.Y.Z.apk -R VoidedKN0X/RedCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** RedCtrl asks for only these:

| Permission | What RedCtrl uses it for |
| --- | --- |
| Full network access | Reddit's API, pictures and videos. RedCtrl talks only to Reddit (and opens other links in your browser). |
| View network connections | The data saver's "On mobile data": whether the current network is metered. |
| Show notifications | Inbox notifications (new messages, replies and mentions). Asked for when you turn them on. |
| Run at startup | The periodic inbox check stays scheduled after the phone restarts (Android's job scheduler needs this). Nothing runs at startup otherwise. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| App-internal broadcasts (`com.vknxworks.redctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only RedCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |
| Hide other apps' floating windows over the PIN screen | While the lock or PIN screen, or a delete or reset confirmation, is showing, other apps' floating windows (chat heads, overlays) are hidden over it, so nothing can cover or imitate it. No prompt; overlays work as usual everywhere else. |

No camera, microphone, storage, location or contacts permission. Pictures for a post come from Android's photo picker, one at a time, only the one you choose.

See [Privacy](#privacy) for what happens to your data.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your profile picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts.
- **Forgot your PIN?** It can't be recovered. The lock screen offers to delete your history and cached pictures, sign you out of Reddit on this phone and turn the lock off, like RedCtrl for Linux. If your phone has a screen lock (PIN, pattern or password), it asks for that first, so someone who picks up your unlocked phone can't reset RedCtrl's lock and get in.

**Hide in screenshots** and **Hide in recent apps** (both off by default): the first keeps RedCtrl out of screenshots and screen recordings, the second shows a blank card in the recent-apps view while screenshots still work. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** RedCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and no ads. It talks only to Reddit: oauth.reddit.com for the API, www.reddit.com for tokens and Reddit's picture and video servers, with your own app id.

- **Your sign-in** (the refresh token Reddit gives after you allow RedCtrl) and **your history** are stored encrypted on the phone (AES-256-GCM, with a key protected by the phone's secure hardware). Sign out tells Reddit to forget the token. The settings are an ordinary file and hold nothing secret.
- **History** of the posts you open and your recent searches stay on this phone; Reddit isn't asked for them and isn't told. Turn them off in Settings, or clear them.
- **Pictures** are cached in the app's own cache folder (at most about 120 MB; "Clear the picture cache" in Settings).
- RedCtrl is left out of Android's cloud backup and its phone-to-phone transfer, so nothing leaves the phone that way.
- Links to other sites open in your browser, only when you tap them.

## What RedCtrl can't do on Android

- **Your own app id first:** Reddit requires an app id per user for third-party apps since its 2023 API changes, so the first start needs the five steps above on reddit.com (Reddit may also ask you to accept its Developer Terms or, for new apps, to register for API access); the app can't do that for you.
- **Instant notifications:** Reddit has no push for third-party apps, so notifications come from checks every 15 minutes or more (Android may stretch them a little to save battery). RedCtrl for Linux can use NtfyCtrl for the timing; on Android the system's job scheduler does it.
- **Not in Reddit's public API:** voting in polls, chat (Reddit Chat), awards, live streams, Reddit's own recommendation mixing and moderation tools (polls show their results).
- **Embedded videos of other sites** (YouTube and the like) open as links.
- **reddit.com links by default:** Android verifies web links only for the site's own app, so RedCtrl opens reddit.com and redd.it links once you allow them under **Open by default**; `reddit:` links work right away. Every other link goes to your browser, as on Linux.
- **The theme setting** of RedCtrl for Linux (System, Light, Dark, Black): like every Ctrl app on Android, RedCtrl follows your phone's dark theme. A settings file keeps the Linux choice for the Linux app.
- **Signing in** happens on Reddit's own page in your browser; it comes back to 127.0.0.1:65010 on the phone (the same redirect as RedCtrl for Linux), so that port must be free while signing in. If your browser doesn't come back, paste the address it shows.
- Everything was tested against a local mock of Reddit's API with made-up data (no Reddit account was used): the first real sign-in, a real picture upload to Reddit's storage and Reddit's live rate limits are for you to check.

## How RedCtrl is made

RedCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/RedCtrl.git
   cd RedCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Or open the folder in Android Studio and press **Run** with your phone connected.

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

RedCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your profile picture: **About** at the bottom of the You page has **Support RedCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/RedCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/RedCtrl/issues/new/choose). Starring the repo helps too.

Found a security problem? Please don't open a public issue; see [SECURITY.md](SECURITY.md).

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| **RedCtrl** (this app) | Unofficial Reddit client with your own app id: no ads, no trackers | [RedCtrl](https://github.com/VoidedKN0X/RedCtrl) | [RedCtrl-Linux](https://github.com/VoidedKN0X/RedCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

RedCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

Not affiliated with Reddit Inc. Reddit is a trademark of Reddit Inc. RedCtrl uses your phone's own fonts; nothing is downloaded.
