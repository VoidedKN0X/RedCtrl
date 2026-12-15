# Security policy

Thank you for helping keep RedCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/RedCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of RedCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

RedCtrl has no server of its own: it talks only to Reddit, with your own app id. So these count:

- Any way for RedCtrl to send your sign-in, history or other data anywhere but Reddit, or for Reddit to get more than the calls you make
- Your refresh token or history being readable by another app, or ending up somewhere you didn't choose (a backup, a log, a settings file)
- A post, comment, link or picture that makes RedCtrl run code, open something you didn't tap, or crash or hang in a way that could be abused
- Weaknesses in the sign-in (for example the redirect listener on 127.0.0.1:65010 taking an answer that isn't for it)
- Ways around the app lock, or protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to make RedCtrl do something you didn't ask for
- Weaknesses in the app lock PIN

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
B8:10:83:47:0A:63:A7:73:55:92:82:A6:0B:3D:CC:55:C7:BF:F3:25:B8:C8:31:25:C3:FD:F9:A9:4C:F3:02:1F
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
