# HexDroid

<div align="center">

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF.svg)](https://kotlinlang.org)
[![GitHub release](https://img.shields.io/github/v/release/boxlabss/HexDroid)](https://github.com/boxlabss/HexDroid/releases)
[![GitHub stars](https://img.shields.io/github/stars/boxlabss/HexDroid)](https://github.com/boxlabss/HexDroid/stargazers)
[![Build](https://github.com/boxlabss/HexDroid/actions/workflows/build.yml/badge.svg)](https://github.com/boxlabss/HexDroid/actions)
[![RB Status](https://shields.rbtlog.dev/simple/com.boxlabs.hexdroid)](https://shields.rbtlog.dev/com.boxlabs.hexdroid)

**A fast, modern IRC client for Android.**

[Google Play](https://play.google.com/store/apps/details?id=com.boxlabs.hexdroid) &nbsp;·&nbsp; [IzzyOnDroid](https://apt.izzysoft.de/packages/com.boxlabs.hexdroid) &nbsp;·&nbsp; [Direct download](https://hexdroid.org/releases/hexdroid-latest.apk) &nbsp;·&nbsp; [Documentation](https://hexdroid.org/)

</div>

---

HexDroid is a free and open source IRC client for Android phones, tablets and Android TV. It has what you'd expect from a desktop client (IRCv3, SASL, TLS, bouncers, DCC and scripting) along with end-to-end encrypted chat and Tor support, in a Material 3 interface made for touch.

> **Requires** Android 8.0 (API 26) or newer &nbsp;·&nbsp; **License** GPLv3 &nbsp;·&nbsp; **Languages** 16

## Screenshots

<div align="center">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="Chat screen" />
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="30%" alt="Networks screen" />
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="Settings" />
</div>

## Features

**Connecting**
- Several networks at once, each with its own nick, login, TLS, encoding, auto-join list and post-connect commands
- Always connected: stays online in the background and reconnects by itself, optionally after a device restart
- ZNC and soju bouncers, including soju's network discovery and `BOUNCER BIND`
- Tor and SOCKS proxies, and servers on your local network
- `irc://` and `ircs://` links open in HexDroid

**Security and privacy**
- TLS by default, Trust On First Use pinning for self-signed certificates, and client certificates
- SASL PLAIN (over TLS only), EXTERNAL and SCRAM-SHA-256
- Passwords encrypted with the Android Keystore
- End-to-end encrypted channels and private messages: automatic group keys (`+AGE`), AES-256-GCM (`+AGM`) and Blowfish/FiSH (`+OK`)
- No ads, analytics, crash reporters or third-party SDKs. Previews and avatars are never fetched on a proxied network.

**IRCv3**
- Replies, reactions, typing indicators, read markers, chat history, multiline messages, account tags and more
- Metadata: avatars, display names, colours and statuses for people and channels
- Push notifications through UnifiedPush on servers with web push
- See the [IRCv3 reference](https://hexdroid.org/reference) for every supported capability

**Chatting**
- Swipe to reply, nick and `/command` completion (Tab on a keyboard), and a draft kept for every conversation
- One notification per conversation with reply, mark read and mute, plus bubbles and a floating chat window
- Notify list for friends coming online, a Mentions view across all networks, and sharing from other apps
- Paste guard: asks before a long paste floods a channel, and can upload it as a paste instead
- Image, video and link previews, mIRC and ANSI colours, and ASCII art that fits the screen
- Search one conversation or all of them, jump to unread, and browse the channel list
- Channel tools for ops (topic, modes, kick and ban, ban lists, channel avatar) and an IRCop panel
- Ignore and mute lists
- DCC SEND and CHAT with resume, IPv6 and TLS-encrypted SSEND/SCHAT (off by default)

**Making it yours**
- Light, dark and Matrix themes, accent colours, and adjustable fonts and spacing
- Searchable settings
- Sandboxed `.hex` scripts that add commands, react to events, draw native UI and call HTTP APIs
- Auto-away, per-network encoding and custom nick colours
- Backup and restore as JSON, with saved passwords encrypted under a passphrase
- Optional chat logs, kept on the device or in a folder you pick
- Remote control navigation on Android TV

## Install

<table>
<tr>
<td align="center">

**Google Play**

[<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="50" alt="Get it on Google Play">](https://play.google.com/store/apps/details?id=com.boxlabs.hexdroid)

</td>
<td align="center">

**IzzyOnDroid**

[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroidButtonGreyBorder_nofont.png" height="35" alt="Get it at IzzyOnDroid">](https://apt.izzysoft.de/packages/com.boxlabs.hexdroid)

*In the [IzzyOnDroid F-Droid repo](https://apt.izzysoft.de/fdroid/).*

</td>
<td align="center">

**Direct APK**

[hexdroid-latest.apk](https://hexdroid.org/releases/hexdroid-latest.apk)

</td>
</tr>
</table>

## Quick start

1. Open **Networks**, tap **+**, and enter the server's hostname and port (`6697` for TLS).
2. Set your nickname, and your SASL account if you have one.
3. Save, then tap **Connect**.
4. Type `/join #channel`, or tap **Channel list** to browse.

**To encrypt a conversation,** open the channel or private chat, choose **Secure Chat** from the overflow menu (⋮), generate a key and share it with your contact. Once they've imported it, check that the safety numbers match. The [encryption guide](https://hexdroid.org/encryption) walks through it.

## Documentation

The guides live at [hexdroid.org](https://hexdroid.org):
[Getting started](https://hexdroid.org/getting-started) ·
[Features](https://hexdroid.org/features) ·
[IRCv3 reference](https://hexdroid.org/reference) ·
[Commands](https://hexdroid.org/commands) ·
[Encryption](https://hexdroid.org/encryption) ·
[Scripting](https://hexdroid.org/scripting) ·
[Script reference](https://hexdroid.org/script-reference) ·
[Troubleshooting](https://hexdroid.org/troubleshooting)

## Build from source

You need JDK 17 or newer and the Android SDK (compile SDK 37).

```bash
git clone https://github.com/boxlabss/hexdroid.git
cd hexdroid
./gradlew assembleDebug     # a debug build you can install
./gradlew assembleRelease   # an unsigned release build, see Reproducible builds
```

## Privacy

No ads, analytics, crash reporters or third-party SDKs. HexDroid talks only to the IRC servers you add and, when you use them, the services you choose: a paste or upload site, a push distributor, the pages behind previews, or hexdroid.org for channel suggestions and search. Everything is stored on the device and removed with the app, and encryption keys never leave it. Read the full [privacy policy](https://hexdroid.org/privacy).

## Support

| Where | Link |
|---|---|
| IRC | [#HexDroid on irc.afternet.org](ircs://irc.afternet.org:6697/HexDroid) |
| Email | android@boxlabs.co.uk |
| Issues | [GitHub issues](https://github.com/boxlabss/HexDroid/issues) |

## Contributing

Bug reports and pull requests are welcome. For anything bigger than a small fix, please open an issue first.

**A good bug report includes:**
- Device model and Android version
- HexDroid version (Settings > About)
- Steps to reproduce
- Logcat output if you can get it (Android Studio > Logcat, filtered by `hexdroid`)

**Translations** are in `app/src/main/res/values-*/strings.xml`. A pull request adding a language or fixing a translation is very welcome.

**Client authors** who want to talk to HexDroid's encryption should start with the specs in [`docs/`](docs): [`+AGE` handshake](docs/age-handshake-spec.md), [`+AGE` wire format](docs/age-wire-format.md) and [`+AGM` wire format](docs/agm-wire-format.md). Plugins for `+AGM` in HexChat, irssi and WeeChat are in [`aes-client-plugins/`](aes-client-plugins). The scripting language is described in [`docs/hex-scripting.md`](docs/hex-scripting.md).

The full history is in [CHANGELOG.md](CHANGELOG.md).

## Reproducible builds

The Play Store and IzzyOnDroid releases are [reproducibly buildable](https://reproducible-builds.org/). The `RB Status` badge links to the verification record.

To check one yourself:

```bash
# 1. Build from a clean checkout, with no KEYSTORE_* variables set.
./gradlew clean assembleRelease
#    -> app/build/outputs/apk/release/app-release-unsigned.apk

# 2. Fetch the published APK to compare against.
curl -LO https://hexdroid.org/releases/hexdroid-latest.apk

# 3. Compare. apksigcopier copies the signature across and diffs everything else.
pip install apksigcopier
apksigcopier compare hexdroid-latest.apk --unsigned \
    app/build/outputs/apk/release/app-release-unsigned.apk
```

A match prints nothing and exits 0. To see any difference byte by byte, run `diffoscope` over the two APKs.

A signed release build needs all four of `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`; setting only some of them fails the build. Scripted release builds should pass `-PrequireSigning=true`, which fails the build when nothing will sign the output, so a misconfigured runner can't quietly produce an unsigned APK.

## License

```
This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
```

The full text is in [LICENSE](LICENSE).

<div align="center">

*Built with [Kotlin](https://kotlinlang.org/) · [Jetpack Compose](https://developer.android.com/jetpack/compose) · [Material Design 3](https://m3.material.io/)*

</div>
