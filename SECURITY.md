# Security Policy

## Supported versions

Security fixes are applied to the latest released version of D-Player. Please update to the latest version before reporting an issue, in case it has already been fixed.

| Version        | Supported |
| -------------- | --------- |
| Latest release | Yes       |
| Older releases | No        |

## Reporting a vulnerability

**Please don't report security problems in public issues, pull requests, or discussions.**

Send a private report to **[insert security contact email]**. If you prefer, use GitHub's private vulnerability reporting (the "Report a vulnerability" button on the repository's Security tab), if it is enabled for this repository.

Include as much of the following as you can:

- A description of the problem and its potential impact.
- The app version, Android version, and device model.
- Steps to reproduce, or a proof of concept.
- Any logs, screenshots, or files that help show the problem.

Please don't include personal data from other people in your report.

## What to expect

- We'll acknowledge your report within **7 days**.
- We'll confirm whether we can reproduce the problem, and tell you how we plan to fix it.
- We'll keep you updated until the fix is released.
- We'll credit you in the release notes if you'd like us to. Tell us the name or handle you want credited.

Please give us a reasonable amount of time to fix the problem before you disclose it publicly. We'll aim to release a fix within **90 days** of the report, and sooner for serious issues.

## Scope

In scope:

- The D-Player app and the code in this repository.
- Flaws that let an attacker read or change a user's music library, playlists, or settings, or run code on the device.
- Problems with the built-in DLNA server, such as unauthorised access to the library.
- Problems with how the app stores data or handles files it imports, such as `.m3u` playlists.

Out of scope:

- Issues in Android itself, or in other apps on the device.
- Problems that need a device that is already rooted or compromised.
- Social engineering or physical access to an unlocked phone.
- Reports from automated scanners without a clear, working proof of the problem.

## Safe harbour

We won't take legal action against researchers who report problems in good faith, follow this policy, and avoid privacy violations, data destruction, and service disruption.
