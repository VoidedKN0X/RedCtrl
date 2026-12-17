# Changelog

What changed in each RedCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/RedCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.3 (2026-12-18)

### Security
- Requests that carry your Reddit sign-in only follow a redirect within the same host over HTTPS; one to anywhere else isn't followed, so your token stays with Reddit.
- Copied text is marked sensitive, so Android shows no preview of it.
- The keyboard is asked not to learn from what you type in RedCtrl. Words it already knows are still suggested.
- A library used for video (Guava) is updated to a release without a known flaw; RedCtrl was not affected by it.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

### Fixed
- The current tab always shows its name when there is room for it, and starts clear of an unread count.
- Stat tiles no longer break a word in two with large text, and tiles next to each other are the same height.
- A switch's explanation is never cut short; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.

## v0.1.2 (2026-12-15)

### Fixed
- **Links and notifications opened while Android had closed RedCtrl in the background now open what they point at** (RedCtrl used to come back on its last screen).
- **Create a post** without an account offers to sign in, instead of an editor that can't post.
- A quick double tap on Back (or Back while a screen is still closing) no longer leaves an empty screen.
- **Sideways**, the screens keep clear of the navigation buttons and the camera cutout.
- With large text or display size, the tab bar no longer squeezes a tab out of sight (the label of the current tab gives way), the stat tiles on the You page shrink a long word or date instead of cutting it, and the feed chips keep a gap before the sort button.
- The switches in the post editor line up with the fields above them.

### Changed
- The floating tab bar sits 16 dp lower, closer to the bottom edge, as in every Ctrl app.

## v0.1.1 (2026-12-15)

### Fixed
- **Signing in on phones that block background data.** Reddit's answer reaches RedCtrl while your browser is in front, and Android 15+ (and many phone makers) cut the network of apps in the background, so the sign-in could fail with "Can't reach Reddit". RedCtrl now keeps the answer, the page brings RedCtrl back to the front, and the sign-in finishes there; a network hiccup is tried once more, and **Retry** keeps the answer.
- When Android blocks RedCtrl's network in the background, the message says so and the sign-in screen has a button to RedCtrl's app settings (allow background data there).

## v0.1.0 (2026-12-15)

The first Android version of RedCtrl, the Ctrl series' unofficial Reddit client (until now only on Linux phones).

### New
- **Your own Reddit app id**, set up on the first screen in five steps; **sign in with Reddit** on Reddit's own page in your browser, or **just read** without an account. The same redirect address as RedCtrl for Linux, so one Reddit app works for both.
- **Feeds:** Home, Popular and All with Best, Hot, New, Top, Rising and Controversial (and the time for Top and Controversial), endless scrolling, pull to refresh, cards or a compact layout, opened posts dimmed. Never ads or promoted posts.
- **Posts:** Reddit markdown (bold, italics, strike-through, superscript, code, quotes, lists, tables, headings, links, spoilers), pictures with a full-screen viewer (pinch up to 8×, double-tap, galleries, captions, save a copy), Reddit videos with sound through AndroidX Media3, link previews, polls with results and crossposts. NSFW and spoiler pictures covered until tapped.
- **Comments:** the full tree with coloured thread rails, OP and moderator badges, folding, seven sorts, "load more replies", "continue this thread" and single threads with "View all comments".
- **Acting:** vote, reply, edit and delete your own posts and comments, save, hide, share (Android's share sheet or copy), report with the community's or Reddit's rules, block, mark your posts NSFW or spoiler.
- **Posting:** text with a Markdown toolbar, links and pictures (uploaded through Reddit's media upload), flair, NSFW, spoiler and inbox replies, with the community's posting rules on top.
- **Communities:** banner, members and online count, Join/Leave, search within, About with sidebar, rules and flairs, message the moderators; your communities and custom feeds (create, delete, add to).
- **Inbox:** all, unread, messages, replies, mentions and sent; reply, mark read or unread, context, new message, mark all read; the unread count on the tab.
- **Notifications** for new messages, replies and mentions every 15, 30, 60 or 180 minutes through Android's job scheduler, with "Mark as read".
- **Profiles**, **search** (posts, communities, people; recent searches; r/ and u/ go straight there) and a **history** of the posts you opened, stored encrypted on the phone.
- **Content settings** (NSFW, blur, spoilers, community and word filters, blocked people), the **data saver** (smaller pictures, videos at about 480p), muted and looping videos.
- **Reddit links** (`reddit:` links, and reddit.com and redd.it links once allowed under "Open by default"), share links followed to the post, and "Open a link from the clipboard".
- **Reddit's API rules:** its User-Agent format, tokens renewed by themselves, the rate-limit window respected (shown in Settings).
- **Settings backup** in the same format as RedCtrl for Linux, the **app lock** with PIN and fingerprint, **Hide in screenshots** and **Hide in recent apps**.
- English, Dutch, French and German.
