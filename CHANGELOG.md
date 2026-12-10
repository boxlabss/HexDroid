# Changelog
All notable changes to HexDroid are documented here.

## [1.8.0] 2025-12-10
### Added
- Setup: language and nickname, then topics, then suggested channels for those topics, provided by netsplit.de from hexdroid.org
- Find channels on the Networks screen (the compass, also offered when the list is empty) runs the same topics and suggestions any time.
- Channel avatars, and the avatars of people you have private chats with, show beside their names in the conversation list and the channel bar.
- An emoji button in the custom reaction dialog.
- The long paste prompt says where an upload goes: the paste site's name, or the network's upload service.
- Show and hide buttons on backup passphrases, and the keyboard's Next and Done keys move between them and export.
- The notify list takes several nicks at once, separated by spaces or commas, lists people who are online first, and shows avatars.
- The topic editor shows how long the topic can be on servers that say, and can clear the topic.
- Channel tools can set a channel's avatar and display name on servers with ""draft/metadata-2"", for ops (and halfops where the server allows it). /metadata #channel set <key> [value] does the same from the message box.
- One button in the message box for formatting, emoji and uploads, in place of the emoji and attach buttons.
- Settings > Media shows how much the app's cache takes and can clear it.

### Changed
- Channel tools are split into Channel, Modes and People tabs. Modes are grouped by what they govern.
- Deleting a network asks first, since it also removes its saved passwords, client certificate and encryption keys. Removing a script asks first too.
- When sharing files, conversations on networks without an upload service are greyed out instead of failing after you pick one.
- Lower memory use. Image previews are decoded at the size they're shown, with a tall image cut to the part in view, and kept in a small memory cache instead of being decoded again on every scroll back. Animated GIFs are decoded at screen width, avatars are kept smaller, and image caches are emptied when HexDroid goes to the background or the system runs low on memory.
- Conversations you haven't opened recently keep only the scrollback length set in Settings, as does every conversation but the one on screen once HexDroid is in the background. Lines read from logs or loaded from the server beyond that are released, and on servers with chat history scrolling up loads them again.
- Less cache storage. The image cache is capped at 10 MB, the video player's web cache is cleared at startup once it passes 24 MB, and files left by DCC sends and script uploads that never finished are removed.
- A redesigned Networks screen. Each network shows its icon or initial with its connection state, your nick and how many channels you have open there (or what it is doing, with problems in red), any mentions waiting, and tags for no TLS, a bouncer or a proxy. A row has one button, Open, Connect or Cancel; auto-connect and the conversation-list switch are in the network's details. Favourites have their own section, the title says how many networks are connected, and a search box appears once there are 8 or more. Details open full height and lead with Open and Disconnect for a connected network, then Edit, the server, security, nick, account, lag, proxy and bouncer, and the network's switches, with the server's latest status line in full at the bottom.
- chathistory: Catching up on a conversation after time away fetches the most recent messages first: the page leading up to where the live conversation resumes. It used to walk forward from the last message you had and stop after six pages, which after a few days away left out the hours just before you came back. When more is missing than one page holds, a line marks where, and scrolling to it loads the missing messages a page at a time, or tap it. Several gaps can be open at once. They're kept across a reconnect and, with logging on, across restarts too: the log gets a ""*** History gap"" line where each one is.
- App minimisation.

### Fixed
- A line break in a topic edited from the topic bar sent the rest of it to the channel as a message.
- Setting an empty topic from channel tools only showed the current topic. It now clears it, and a line break in it no longer splits it.
- Typing a space in the notify list's nick field ran the nicks together.
- Playing a YouTube video kept its player, and the web view behind it, in memory until HexDroid was closed.
- A typo on the Hungarian Connect button.
- Your own nick could vanish from a channel's member list after joining, along with your avatar, when the server's history replayed the quit of your previous connection from under 30 seconds earlier.
- An avatar or other metadata you set for yourself didn't show in member lists until you reconnected, and after a reconnect it could go missing.
- Some avatars and network icons never appeared: images over 256 KB were refused, as were links that redirect.
- Loading older messages on servers with chat history could stop for good, or ask for the same page over and over, once it reached a stretch of joins, parts and quits.
- The line marking missing messages could only be resumed by reopening the conversation, stayed above the messages a resumed catch-up had just loaded, and after a reconnect a leftover line stopped a new gap from being marked.
- Private conversations found through CHATHISTORY TARGETS were caught up before their saved log had been read, so they got the latest page with an unmarked gap above it that scrolling up never filled. They now wait for the log, as channels do.
- Scrolling up in a busy channel could skip messages: new messages pushed the oldest loaded ones out of the conversation, and the next page carried on from beyond them. A conversation now keeps what you've loaded while you're reading back, until you leave it.
- After a reply's quoted message was fetched from further back than a conversation reached, loading older messages carried on from that message and skipped everything in between.
- When a request for older messages was refused while you were out of a channel, Load older messages didn't come back after rejoining until you reconnected.
- A server that answers a request for older messages with the same page again is treated as having no more history, so Load older messages stops instead of repeating.
- On servers without labeled-response, a page of older messages could be taken for a catch-up page, or the other way round, when both were waiting on the same conversation. Replies are now matched to requests in the order they were sent, and a rejection closes the request it answered instead of whichever load of older messages was open.
- A labelled chat history rejection that answered none of HexDroid's requests cancelled the conversation's load of older messages.
- People could vanish from a channel's member list, or stay listed after leaving, when chat history replayed their quit, part, kick or join from under 30 seconds earlier. Joins and departures replayed from chat history or a bouncer's playback no longer change member lists, which come from the list the server sends on join.
- After a netsplit, the people who split off stayed in member lists, and people rejoining in a netjoin weren't added back. They now leave and rejoin the lists, with the one summary line as before. The summary also names the servers involved, where it showed none for a netsplit and channel names for a netjoin.

## [1.7.9] 2026-11-23
### Added
- Notify list for each network. Add someone with `/notify <nick>` or from their nick actions, remove them with `/unnotify <nick>`, or manage the list from the people button above the conversation list. On servers with MONITOR the list shows who is online, private chats with someone on it show a presence dot, and an optional notification says when they come online (Settings > Notifications). Lists are kept with the network and in backups.
- Mentions, from the @ button above the conversation list or `/mentions`: every channel message that highlighted you this session, across all networks, newest first. Tap one to open the conversation at that message.
- Share to HexDroid from other apps. Text, images and videos can be shared to any channel or private chat; files are uploaded through the network's file host and their links put in the message box. Recent conversations appear as direct share targets.
- Mark read and Mute for 1 hour actions on message notifications. A paused conversation shows in its Channel settings with a Resume button, and push notifications follow the pause too.
- Paste guard, on by default. A message that would go out as more than 5 lines (adjustable) asks first, with how long sending will take, and offers to send it as lines, join it into one line, or upload it as a paste. Uploads use the network's file host, or otherwise pastebin.cloud, which can be changed or turned off in Settings > Chat & Messages. Nothing is uploaded on a proxied network.
- Auto-away (Settings > IRC, off by default): marks you away after HexDroid has been in the background for a set number of minutes and back when you return, with your own away message. It leaves an away status you set yourself alone and skips bouncers unless you turn that on.
- Accent colour (Settings > Appearance): HexDroid blue, wallpaper colours on Android 12 and later, six preset colours or a colour of your own. Text colours are adjusted to stay readable.
- Emoji button inside the message box, with recently used emoji, and the upload button now sits inside the box too.
- Link previews (Settings > Media, off by default): the title and description of a linked https page under the message. They follow the Wi-Fi only setting and are never fetched on a proxied network or from private addresses.
- `/say <text>` and a leading `//` send text that starts with `/` as a message.
- Conversation bubbles can be turned off in Settings > Notifications, which removes the bubble button from message notifications and closes open bubbles.

### Fixed
- A read marker from another client now clears the unread and highlight counts and the notification.
- Text starting with `/` that isn't a command, such as a path or a smiley, is sent as a message instead of failing as an unknown command.
- Pasting several lines that start with a command no longer drops the lines after the first.
- Text typed in the server window shows a hint instead of being sent to the server as a raw line.
- A command typed after a colour code is recognised as a command.

## [1.7.8] 2026-11-01
### Added
- Secure DCC chat (SCHAT) `/dcc schat <nick>` always offers a secure chat and `/dcc chat` follows the SDCC setting. The chat shows the certificate fingerprint.
- Added `/dcc accept`, `/dcc reject` and `/dcc close`
- `/dcc send <nick>` asks you to pick a file and offers it to them over DCC. Add a type such as `image/*` to narrow file selection.
  In a private message or DCC chat the nick can be left out, for every `/dcc` command.
- See who reacted to a message. Long-press a reaction, or pick See who reacted from the message menu, for a list of everyone who reacted with a filter for each reaction. Tap a name to open their actions. Screen readers also read out who reacted with each reaction.
- Choose which channel events show in chat: joins, parts, quits, nick changes, topic changes, kicks and mode changes, each on its own or all at once, from the Channel events card in Chat settings. Your own nick changes and kicks against you always show. The old join/part/quit switch carries over.
- Smart filter for channel events: joins, parts, quits and nick changes show only for people who spoke in the last 5, 10, 30 or 60 minutes. If someone speaks soon after joining, their join (and any nick change since) is shown at the time it happened.
- Settings for each channel and private chat, from Channel settings or PM settings in the chat menu: mute its notifications, add highlight words for it, and give a channel its own event settings and smart filter. Muting also silences push notifications for it. These settings are included in backups.
- Conversation notifications. Each channel or private message gets one notification holding its recent messages, with each sender's name and avatar: their IRCv3 avatar when they have set one, under the same rules as the member list (image previews on, never on a proxied network), otherwise a coloured initial. A channel's notification shows who last highlighted you rather than the channel's initial. Android lists them as conversations, so one can be made a priority conversation, and on Android 11 and later they can open as a bubble you can read and reply in.
- Search logs, from the chat menu. Search this conversation, this network or every log; all words must appear, quotes match a phrase and `from:nick` keeps one person's messages. Each result shows the lines around it and can open the conversation at that line when it is still in the scrollback.
- Ignore entries can be limited to what they drop: channel messages, private messages, notices, CTCP, invites, DCC offers, and joins, parts and quits. Choose them in the ignore list, or with `/ignore <mask> <types>` using PUBLIC, MSGS, NOTICES, CTCPS, INVITES, DCC, EVENTS or ALL. A CTCP request from someone ignored for CTCP gets no automatic reply.
- Backups can include the server, SASL and proxy passwords, encrypted with a passphrase you choose. Restoring such a backup asks for the passphrase, or restores everything else without the passwords.
- Copy debug info, in About: the app version and device, each network's state, negotiated capabilities and server settings, recent errors and, if you choose, the last 100 raw lines on each network with passwords hidden. It is shown for checking before it is copied.
- Manage soju networks from the app. The Bouncer networks section of a soju profile can add, edit and delete networks on soju, and a network you add can be imported as a profile straight away. Deleting a network can delete its profile too.
- Search logs also searches the history soju keeps, for the conversations the search covers. Those results are marked Bouncer, results already in your logs appear once, and opening one loads the messages around it if they aren't in the scrollback.
- Mutes are shared with soju. Muting a channel or private chat here mutes it for your other soju clients and the other way round, and a change made on either side while the other was away is kept when they next connect.

### Changed
- Lines you type are sent ahead of background requests.
- Server replies are matched to their requests instead of by time limits, so slow replies still land in the right place. Messages the server refuses are marked as not sent.
- soju: imported networks follow renames, and HexDroid doesn't hold back what it sends on servers with soju.im/SAFERATE.

### Fixed
- SDCC and DCC: SSEND failing when HexDroid was the listening side or with self-signed certificates, corrupted resumes, lowercase DCC offers being ignored, and DCC chat notifications and replies.
- Crashes on devices without a file picker, such as some Android TV boxes, and when a stored password was corrupted.
- Your own messages showing twice when the server was slow to echo them or after a multi-line paste.
- A channel's modes and creation date appearing in chat a while after joining.
- The server password always being sent with a leading, and one-word soju messages raising no push notification.
- Encrypted messages replayed by a bouncer showing as ciphertext.
- Web Push alerting for notices, so services and bots pinged after every bouncer reconnect.
- Android 17 not asking for the Local Network permission for a LAN server given by hostname, a LAN proxy, or passive DCC from a LAN peer.
- irc:// links to a network you already have now connect and join the channel, without adding it to auto-join.
- A reply from a notification that couldn't be sent is now kept in the message box.
- Away status missing for people already away in large channels, and on a busy network sometimes forgotten for everyone.
- soju printing an error for each metadata key on connect, and reconnecting endlessly when it needs an account.
- Many smaller fixes to reconnecting, notifications, logs, history and translations.

## [1.7.7] 2026-10-06
### Added
- Delete logs option when no folder is selected, Export logs as .zip
- Expanded .hex engine (docs at https://hexdroid.org/scripting)
- Each network now gets its own TLS client certificate, so you can auth with SASL EXTERNAL.
- Option to hide hostnames in join, part and quit messages (Settings > Chat).

### Fixed
- Replies now go over +AGE.
- Notifications, their actions and their channel names always being in English, and the connection notification saying "Connected to" while reconnecting.
- Replying from a notification now quotes the message on servers that support replies.
- ANSI art losing a colour reset written as an empty parameter, and colon-style ANSI colours.
- Push notifications showing ACTION for a /me

## [1.7.6] 2026-09-26
### Added
- Select text in the message box to make it bold, italic, underlined or coloured, and the message box now shows formatting as it will look.
- Optional read receipts for private messages (Settings > Privacy, off by default). When both people use HexDroid with it on, a double tick shows your message has been read.
- A one-page option for Settings and the network editor, showing every category on a single page as before 1.7.3.
- A "Regain primary nick" option in Settings > IRC.
- Delete message on any message where the server supports deletion. The server decides whether you're allowed.
- "Unshrink" link above ASCII art, for anything misdetected as art.
- Scripts can react to `JOIN`, `PART`, `QUIT`, `KICK`, `NICK`, `NOTICE`, `CONNECT` and `DISCONNECT`, and read the time with `$ctime`, `$ticks` and `$time`.

### Changed
- Bans, kickbans and mutes use `*!*@host` by default and usually apply instantly without a WHOIS. The channel tools let you ban by host, nick, account or domain, and account bans use the server's own syntax.
- Typing indicators are no longer sent while you type a command, and others' indicators clear sooner when they stop typing.
- Read markers for private messages now sync with your other clients on servers that support read markers.
- `/markread` marks up to the newest message rather than the current time.
- `/setname` works out of the box on new networks.
- ASCII art always uses a monospace font, scrolls sideways when it's too wide, and resizing the member list beside it is smooth.
- Outgoing text is always UTF-8 on networks that require it.
- The app is about 1 MB smaller.

### Fixed
- Networks reconnecting on their own after a manual disconnect, or on Wi-Fi return or app resume with auto-reconnect turned off.
- `/who` showing no results when typed.
- Keyed channels you joined yourself failing to rejoin after a reconnect or kick. The key you joined with is now remembered.
- A channel you were kicked from being rejoined on the next reconnect when Rejoin on kick is off.
- Your away status being lost after a reconnect on servers without pre-away.
- Channels with `!` or `+` prefixes being treated as private messages, and op controls on networks with non-standard prefixes.
- Reactions and replies breaking when a reaction contains spaces or other special characters.
- Long multiline messages occasionally being rejected for exceeding the server's size limit.
- Number fields in Settings jumping to their limits while typing.
- Lines with emoji, such as weather bots, being mistaken for ASCII art.

## [1.7.5] 2026-09-17
- **Share images from scripts.** The included `imgpaste.hex` adds `/img` and `/imgme` to pick a photo and post a link. HexDroid always asks before a script can open the file picker, and a script only gets the one file you chose.
- **More capable scripts.** Scripts can make richer web requests and see why one failed, send `/me` actions, and hide server replies they don't need (see the included `whoisfilter.hex`).
- **Script fixes.** Scripts no longer overwrite each other's settings or run over each other, a typo can no longer freeze script loading, and a variable at the end of a sentence now shows its value.
- **Chat history reworked.** History from the server now appears in order below your saved scrollback, without repeating your own messages, joins, parts or quits. Rejoining a channel fetches what you missed while away, and any stretch that couldn't be fetched is marked.
- **Channel greetings show on every join.**
- **Reactions appear on the message.** A reaction to a message that isn't loaded fetches that message instead of showing a message ID.
- **Faster scrollback loading** for long-running channels.
- **The member list stays accurate** while history is replayed.
- **Safer file uploads.** Your password only goes to an upload server that belongs to the same network, failed uploads say why, and the link is kept if you switch channels mid-upload.
- **The network editor uses the same layout as Settings** on phones.
- **All WHOIS replies appear where you ran WHOIS.**
- **`/ctcp` sends your text as typed.**
- **Fixed:** new aliases not saving, coloured text art breaking apart, and private messages sometimes opening a window for your own nick.
- **Fixed:** a wrong phone clock affecting which messages count as new, and the read marker jumping backwards.
- **Fixed:** a crash when long-pressing some lines, a crash while loading scrollback, a stall during log cleanup, and resources left behind after closing the app.

## [1.7.4] - 2026-09-06
- **Ability to draw over other apps** Tap the menu and "Float"
- **New privacy setting to stop answering CTCP requests.** Halt replies to VERSION, TIME, PING and similar. The setting is in Settings > Privacy.
- **Higher-quality sampling for network icons and avatars.** Remote images are decoded at their source size and drawn at 16 to 24dp, so the reduction now uses better filtering. 
- **`/away` always marks you away, and `/back` returns.**
- **Away state now survives a reconnect.** 
- **Reactions now show a count, and the row ends with a button to add another.** No need to go back through the message menu.

## [1.7.3] - 2026-08-22
- **Chathistory** Ability to load older messages for servers that support `chathistory before`, with `chathistory targets` support so conversations that happened while you were offline are picked up when you connect
- **Input** Text typed in the message field on one channel and left unsent stays there when you switch away, and comes back when you return with the cursor where you left it.
- **Push notifications** Servers that support webpush (or bouncers such as soju) can now reach you through a push distributor of your choosing and be notified of a highlight or a private message. Off by default, and it needs a distributor app installed. Built on UnifiedPush.
- **UI improvements** Settings are searchable and categorised. Network settings redesigned with smoother drag and drop reordering.
- **Timestamp and nick formatting** Ability to change timestamp colour and brackets for timestamps and nicks.
- **Tab complete** With a physical keyboard ie Chromebook, Tab completes nicks against the nicklist and repeat presses cycle through the matches, Shift+Tab to go backwards.
- **Wait for Wi-Fi on boot** Connect on boot can now hold until an unmetered network is up rather than connecting over mobile data.
- **More Android TV reach** Better navigation with a remote.
- **Bug fix** The custom font family was rebuilt on every recomposition, so every line of chat resolved its own Typeface from the font file instead of reusing a cached one.

## [1.7.2] - 2026-08-16
- **Fix CAP NAK sending CAP END without checking saslInProgress**
- **Fix SCRAM-SHA-256 skipping SASLprep/PRECIS on the password**
- **Fix casemapping for channels like #foo[bar]**
- **Implement send side draft/multiline, with "show more" for large paragraphs**
- **Include a new reconnect on reboot option for "Keep the connection alive"**
- **Include an option to add raw logging for debugging. Keeps credentials removed.**
- **Include options to change chat spacing and font line height.**
- **Fix bug with channel op UI mode selector. Some UI improvements.**

## [1.7.1] - 2026-08-06
- **Fix Android TV banner**

## [1.7.0] - 2026-08-03
- **IRCv3.x additions** Added several new IRCv3 capabilities: FILEHOST, network icons, metadata2, message deletion, extended-isupport, strict transport security and more.
- **Expanded translations**
- **Add auto accept file transfer option (nicklist)**
- **Fix focus related issues with Android TV**

## [1.6.9] - 2026-07-20
- Improve art detection with an option to disable it completely.
- Improve auto reconnection and selecting of text in input box.
- Fix bug where tapping a highlight would sometimes not scroll to the message.
- Fix bug where the reply fallback wouldn't show in private messages.
- Add Android 17 and Android TV support

## [1.6.8] - 2026-07-14
- **+AGE encryption** Added "+AGE" (Authenticated Group Exchange), an identity-based, forward-secret E2E scheme alongside +AGM and FiSH. Each device has a pinned identity (Ed25519 sign + X25519 DH using BouncyCastle. PMs get a Signal-style handshake (NEGOTIATING/ESTABLISHED states, forward-secret ratchet, reliability retry loop) and channels get real encrypted "tables" via a shared group key. 
- **hex scripting** Added a sandboxed .hex scripting system (parser, backend, view renderer) that ships inside the APK. Scripts react to chat events, talk to the network, draw UI, and call HTTP/JSON. Script aliases register as slash-commands (e.g. /tr), script launchers appear in the chat UI, and mounted script views render as overlays (for game scripts in the future). Games can run over +AGE-encrypted channels via a script bridge. Manage from Settings > Scripts. See docs/hex-scripting.md.
- **Network tabs** New Setting to show networks as a horizontal tab strip instead of the vertical tree.
- **Conversation switcher** New Settings option to pin a network/channel switcher just above the message input.
- **IRCv3 labeled-response** Own messages are now correlated to their server echo by exact label (echo-message + labeled-response)
- **DCC over IPv6 link-local** now works when transfering files between local devices.
- **Bug fix: foreground-service crash** Fixed a ForegroundServiceDidNotStartInTimeException process crash. A non-debounced isActivityStarted signal now gates startForegroundService(), so the FGS watchdog is no longer armed while the app is actually going to the background.
- **Bug fix:** SASL on InspIRCd. PLAIN aborted with unexpected server challenge "" on servers that send the challenge as a trailing parameter. Affects EXTERNAL and SCRAM too.
- **Bug fix:** now honour CLIENTTAGDENY instead of drawing 412 on every keystroke. Reactions too, which is user-visible: they'll silently stop on servers that deny the tag.


## [1.6.7] - 2026-06-14
- **New commands** Add /clear, /alias [list | add <name> <expansion> | remove <name>] and /slap <target>
- **Log retention** "0" keeps logs indefinitely
- **Media** Optimise image/gif's for Image Previews
- **Nick regaining** Client attempts to regain primary nick after a reconnect
- **Bug fixes** Font styles & topic display settings weren't being saved after restart. Fix strict RFC2812 trailing param for MODE and others (InspIRCd). No longer show yourself as typing.
- **Hungarian translation** Added by Greg M. [https://github.com/cyberdyne-sys]

---
## [1.6.6] - 2026-06-06
- **DCC**  Add support for file transfers larger than 4.3GB, IPv6 and proxy support. 
- **Notifications** Added new per network Notification setting, ignore notifications/highlights per nick/IRC wildcard or regex.
- **Connections** Added Tor and SOCKS5/4a support. Fixed a ping bug causing EOF on older RFC1459 IRCd's (ircd 2.9.x)
- **Channel lists** Improved /list with ELIST support for larger networks.
- **Media previews** Added an option to play X videos inline from X posts (Settings > Media Previews).

## [1.6.5] - 2026-06-01

### Notification Settings
- **Transient reconnect notifications** no longer clutter app notifications. Instead, reconnections display on the current buffer. An option to enable error notifications added.
- **Mute notifications** Per network ignore highlights from users. Use nick, * ? wildcards, or /regex/

### DCC RESUME support

- **Interrupted DCC downloads can now be resumed.** When a file transfer fails partway, the partial bytes are remembered (sender + filename + size) along with the path on disk. A subsequent offer of the same file from the same peer shows a **Resume** button next to **Accept** / **Reject**.
- **Honour incoming `DCC RESUME` on outgoing sends.** If a peer requests resume of one of our outgoing sends, we now reply with `DCC ACCEPT` and start from the agreed offset. 
- **Partial state survives app restarts.** Partial transfers persist to `${filesDir}/dcc_partials.json` via a tmp-rename, are pruned after 30 days, and tolerate file corruption (a bad JSON is treated as empty rather than crashing). Rejecting an incoming offer also deletes its partial bytes on disk so the user has a clear way to reclaim the space.

## [1.6.4] - 2026-05-25
- **Blowfish interoperability**: Fix
- **Other improvements**


## [1.6.3] - 2026-05-23

### Added Secure Chat
- **AES-256-GCM with Blowfish fallback**: Added 256-bit, per message authenticated per message encryption. +AGM with +OK fallback for interoperability with other clients. A new option appears in `menu` for Secure Chat, when you're on a channel/PM. +AGM is currently only available for HexDroid (and HexChat), See https://hexdroid.org/encryption and `aes-client-plugins/docs/agm-wire-format` for more (if you're a developer and want to implement this into another client) See `/aes-client-plugins/hexchat` to add support to HexChat

### Crashes fixed

- **Backup-restore crash after picking the server**: a `SecurityException` thrown by `ContentResolver.query` when the saved `logFolderUri` from a restored backup didn't carry its SAF permission grant.
- **Settings warning for permission-lost log folder**: when LogWriter discovers the saved URI is unreadable, the Settings/Log folder row now shows an `errorContainer`-coloured warning with a one-tap re-pick CTA. Picking the same (or a new) folder grants a fresh persistable permission and clears the warning immediately.
- **Samsung One UI PendingIntent SecurityException**: `PendingIntent.getActivity / getBroadcast` rate-limited under load on certain OEM builds, producing a fatal `SecurityException` from `buildConnectionNotification`. Added stable per-purpose request codes (`CONNECTION_PI_REQUEST_CODE`, `CONNECTION_QUIT_PI_REQUEST_CODE`, `CONNECTION_EXIT_PI_REQUEST_CODE`) so the same code is reused across status updates rather than allocating fresh, plus a `safePi { }` companion helper that wraps every `getActivity` / `getBroadcast` call in `runCatching` and returns nullable. All callers now handle the nullable PendingIntent with `?.let { b.setContentIntent(it) }`.
- **Bitmap drawing crash in ImagePreview**: `BitmapFactory.decodeByteArray` is now called with explicit `Options(inPreferredConfig = Bitmap.Config.ARGB_8888, inPremultiplied = true, inMutable = false)` and the rendering guard `!s.bitmap.isRecycled && s.bitmap.width > 0 && s.bitmap.height > 0` runs before `Image(bitmap = ..)`, preventing "trying to use a recycled bitmap" / "Trying to draw too large bitmap" exceptions.
- **LazyColumn "key was already used" crash on channel merge / busy buffers**: `DisplayItem.key` is now a type-tagged string ("S:<id>" / "A:<firstId>:<size>") instead of a Long arithmetic key that could collide.
- **`events()` flow crashes**: the `client.events().collect { ... }` block is now wrapped in `try/catch` that produces a clean `Disconnected` handler invocation on any throw instead of taking the process down. `CancellationException` is re-thrown so structured-concurrency cleanup still works.
- **`NotificationReplyReceiver` crash dialog**: `onReceive` was unguarded, a throw from `RemoteInput.getResultsFromIntent`, the `HexDroidApp` cast, the ViewModel call, or `NotificationManagerCompat.notify` surfaced as the "Unfortunately, HexDroid has stopped" system dialog.
- **Profile-save crash on keystore invalidation**: `secretStore.setSaslPassword` / `setServerPassword` go through Android Keystore, which throws `IllegalStateException` / `InvalidKeyException` after a lock-screen change, fingerprint reset, or OEM keystore corruption from an OTA. Bubbled up from `saveEditingNetwork`'s coroutine and crashed the app the moment the user tapped Save. Now wrapped in `runCatching`; failure surfaces as an in-screen error on the edit screen with the credential state untouched so the user can retry.

### Concurrency

- **HashMap corruption under multi-network use** each IRC network's events flow runs on its own `Dispatchers.IO` coroutine, so the moment two networks are active every event handler races against its sibling on a thread-pool worker. A dozen of the `IrcViewModel`'s field-level maps and sets were plain `mutableMapOf()` / `mutableSetOf()` Java HashMap is documented as undefined-behaviour under concurrent mutation and a concurrent `put` during `resize()` can leave the internal node chain pointing into a cycle, producing infinite `get()` loops that the user sees as an ANR. 21 maps and sets converted to `ConcurrentHashMap` / `ConcurrentHashMap.newKeySet()`: `runtimes`, `desiredConnected`, `autoReconnectJobs`, `reconnectAttempts`, `stableConnectionJobs`, `manualDisconnecting`, `noNetworkNotice`, `authBlockedReconnect`, `pingTimeoutTimestamps`, `flapPaused`, `pendingCloseAfterPart`, `chanNickCase`, `chanNickStatus`, `nickAwayState`, `recentKickRejoins`, `recentJoinAtMs`, `dccChatSessions`, `pendingPassiveDccSends`, `outgoingSendJobs`, `pendingSendsByNet`, `receivedTypingExpiryJobs`.
- **`_state.value` read-modify-write race fixed**: the `val st = _state.value; ..; _state.value = st.copy(...)` patterns scattered through `handleEvent` were not atomic, a concurrent UI tap (on Main) could land its own write between the read and the write, and the event handler would clobber it with state derived from the pre-tap snapshot. User-visible: rare "tapped a buffer and it bounced back" / "unread badge cleared then came back". Event handling now hops to `Dispatchers.Main.immediate` before touching state, so there is exactly one thread that ever writes `_state.value` and the read-modify-write sequence is atomic by construction.
- **Log disk writes off Main**: with handleEvent now on Main.immediate, `logs.append(...)` (synchronous BufferedWriter / SAF OutputStream) would otherwise run on the UI thread for every received message. Both call sites (the per-message append and the `ServerLine` raw-log path) now dispatch the disk write to `Dispatchers.IO` via `viewModelScope.launch` so a slow flush can't cause UI jank or push into ANR territory.
- **LogWriter thread-safety**: `appendSaf` was unguarded, two concurrent writes to the same SAF stream could interleave bytes mid-line. `appendSaf`, `flushAll`, `readTailInternal`, and `readTailSaf` are now all locked per-key via the existing `writeLockFor()` map, matching the internal-path lock pattern. `purgeOlderThan` / `purgeOlderThanSaf` evict the lock entry on file deletion so the lock map can't grow unboundedly across long sessions that churn through many files.

### SASL / bouncer

- **soju SASL authentication regression from 1.6.2 fixed**: in 1.6.2 the SASL authcid fallback chain changed from "nick" to "username (if set) > nick", which silently broke every profile created in 1.6.1 where the `username` field still held the placeholder default "hexdroid" (the field wasn't visibly tied to SASL in the old UI). soju rejected the unknown account with 904 and the new `AuthFailed` halt-auto-reconnect behaviour prevented the silent retry that would have masked it. Migration guard added: both PLAIN and SCRAM authcid fallbacks now treat the literal default "hexdroid" as unset, so legacy profiles fall through to nick (1.6.1 behaviour) while new profiles where the user explicitly set the bouncer username keep the 1.6.2 design intent.
- **`cloneBouncerNetwork` PASS-to-SASL auto-upgrade hardened**: importing a bouncer upstream silently corrupted credentials when the parent profile used a hand-formatted PASS line like `eck/afternet:secret` (the whole string was copied into the SASL password slot, producing `\0authcid\0eck/afternet:secret` on the wire). Now detects the hand-formatted shape (a `/` before the first `:` same heuristic `effectivePassLine` uses) and refuses the SASL upgrade for those, copying the PASS through verbatim with a status-message hint. Also clears `saslAuthcid` when auto-upgrading from a PASS-only parent so a stale leftover authcid can't short-circuit `effectiveAuthIdentity` and SASL the clone as the OLD network's identity.
- **`refreshBouncerNetworks` symmetric pre-wipe for SOJU**: was previously asymmetric. ZNC wiped its cached upstream list before re-fetching but SOJU didn't, leaving stale entries in the UI for networks that were removed via `sojuctl` while we were offline./ Both paths now pre-wipe.
- **Bouncer-network sort consistency**: the sort key (`it.name ?: it.id`) and the dedupe / render predicates (`name.takeIf { isNotBlank() }`) had different definitions of "no name", so an upstream with `name = ""` sorted as an empty string (first in the list) but rendered via the unnamed-string-resource fallback. Now both use the same blank-→-null treatment. Also switched `lowercase()` to `lowercase(Locale.ROOT)` so the order is stable across Turkish vs English locales (the dotless-`I` fold).

### Encoding

- **5-minute auto-detect timeout**: the encoding auto-detector previously ran for the entire connection lifetime, so a single odd character could flip a settled-on-UTF-8 stream over to Cyrillic mid-session. The detector now force-locks to the leader (or UTF-8) after 5 minutes and raised the leader thresholds (`MIN_EVIDENCE_LINES` 2 > 4, `LEAD_THRESHOLD` 2 > 4) so transient noise can't flip the lock.

### Other fixes

- **Empty NOTICE bodies no longer render as blank `from:` lines**: same fix as the 1.6.2 ChatMessage empty-text guard, now applied to the NOTICE path in both the IrcCore emitter and the IrcViewModel handler. Triggered in the wild by ZNC bootstrapping notices (`NOTICE * :`), services-bot keepalive pings, and encoding-mangled NOTICEs that decode to empty after auto-detect.
- **Quit handler defensiveness**: removed the `allChannelTargets` fallback that could spam a QUIT line in every channel buffer when the parser's per-channel routing came back empty. Quit lines now only appear in channels where the quitting nick was actually visible.

---
## [1.6.2] - 2026-06-06

### Chathistory marker
- **New** Added a chathistory marker similar to the scrollback one. Shows the date of last messages.

### AWAY notify suppression
- **New "Hide away/back notifications" setting.** Added to Settings to suppress the inline `* user is away` / `* user is back` lines emitted by the away-notify IRCv3 capability.

### Coloured channel events
- **New setting.** Joins, parts, quits, kicks, and nick changes are now colour-coded by default, green for joins, orange for parts, brown for quits, red for kicks, cyan for nick changes. Helps visual scanning on busy channels.
-  Toggle in Settings "Coloured channel events" if you prefer plain output.

### Bouncer (soju + ZNC) multinetwork
- **Discover-and-clone import.** When connected through a soju or ZNC bouncer without a network chosen, the Networks screen now shows a "Bouncer networks" section listing every upstream the bouncer reports (name, host, connection-state).
Tap **Import** on any upstream and HexDroid creates a new local profile that inherits the bouncer host/port/TLS/SASL credentials and binds to that upstream via `bouncerNetworkName`
  - **soju** path: structured `BOUNCER NETWORK` push protocol (`soju.im/bouncer-networks`).
  - **ZNC** path: opportunistically scrapes the `*status ListNetworks` table reply. 
- **Refresh.** A refresh button on each section sends `BOUNCER LISTNETWORKS` (soju) or `PRIVMSG *status :ListNetworks` (ZNC)

### Sidebar
- **Toolbar** Added toggle/clear unread chats/search buttons

### Memory
- **`recentJoinAtMs` and `pingTimeoutTimestamps` weren't purged on disconnect.**  Both are now cleared in `cleanupNetworkMaps` so per-network state lifecycle is consistent.

### IRCv3 multiline (`draft/multiline`)
- **implemented for messages longer than 512 bytes or containing line breaks** when the server supports the multiline cap

### Notice routing
- **Service-bot welcome notices route to the channel they greet you in.** When you join a channel and the network's services bot (X3, ChanServ, etc) sends a welcome notice to your nick instead of the channel, the notice is now scanned for any channel name you have an open buffer for and routed there.

### Concurrency
- **Race on outbound writes fixed.** `writeLine` was called from at least four IO-pool coroutines (writer queue, PING loop, PONG handler, registration sequence).
Two concurrent `outputStream.write(...)` calls on the same `SSLOutputStream` could interleave their byte arrays, producing a malformed IRC line that some servers tolerate and others kill the connection on,
and corrupting the TLS record stream so the peer drops with `decryption_failed`. Most likely manifestation: rare unexplained disconnects under heavy outbound traffic. Writes are now serialised by a per-connection `Mutex`.
- **`ConcurrentModificationException` in network-callback handlers fixed.** `onAvailable` and `onLost` iterated over `desiredConnected` while the loop body called `connectNetwork`/`disconnectNetwork`, which mutate the same set via downstream coroutines.
On a rapid mobile/WiFi handover the iteration could collide with a queued mutation. Both callbacks now snapshot `desiredConnected.toList()` before iterating.

### Bouncer / playback
- **Cross-path duplicate-on-reconnect.** PMs received while disconnected from a ZNC bouncer were displaying twice with the same timestamp on reconnect because ZNC's automatic `*playback` dump and a subsequent CHATHISTORY LATEST request both replayed the line, and the `*playback` dump arrives without a `BATCH` wrapper so it wasn't classified as history at the time of first delivery. The msgid-based dedup in 1.6.1 didn't catch this because the two paths can carry different msgids. Now: the content fingerprint `(timeMs, from, text-hashCode)` is computed for *every* message with a sender (not just history-without-msgid), so a future replay of any retained line dedupes against it regardless of which path delivered the original.
- **SASL failure no longer logged twice per failure.** The 904/905/906 handler was emitting both an `EmitError` AND an `EmitAuthFailed`, so each numeric produced a "ERROR" line *and* an "AUTH" line.
- **SASL failure no longer logged again after MOTD.** Bouncers (notably soju when forwarding upstream-IRC SASL outcomes) deliver a second 906 for the same conceptual auth failure once the bouncer-side MOTD finishes. A new `saslAuthFailedEmitted` flag in the SASL state machine suppresses the relayed second numeric so you see one auth-fail line per session, not one for the bouncer + one for the upstream.

### WHOIS
- **Numerics 330, 338, 378, 379, 671 now formatted properly.** `/whois <nick>` was producing lines like `[330] Jordan Eck is logged in as` and `[671] Jordan is connected via SSL` because the formatter had no cases for these and they fell through to the bracketed-numeric default. Now formatted as `Jordan Eck is logged in as Jordan`, `Jordan is using a secure connection`, etc.

### Connection robustness
- **Auto-reconnect halts on authentication failure.** When the server rejects credentials via 464 (PASS) HexDroid now stops the reconnect loop until you take manual action.

### Other
- Added `/quote` (same as `/raw`) sends a verbatim IRC line to the server.

---
## [1.6.1] - 2026-04-19

### Bouncer support
- **Correct soju vs ZNC username syntax.** New "Bouncer type" dropdown on the network edit screen. soju uses `user/network@clientid`; ZNC uses `user@clientid/network`. Previously HexDroid only emitted the soju-style form, which silently misrouted ZNC per-client buffers.
- Separate **Network name** and **Client ID** fields (was a single field).
- `/znc <cmd>` and `/bouncerserv <cmd>` (alias `/bnc`) slash commands.
- `BouncerServ` replies routed to the server buffer.
- Spec-correct `BOUNCER NETWORK` parsing: handles the `*` deletion sentinel and reports unconfigured upstreams as a hint.
- **Subcommand hints** for `/ns`, `/cs`, `/ms`, `/hs`, `/bs`, `/as` (services) and `/znc`, `/bouncerserv`, `/bnc` (bouncer control). Type the parent command plus a space and a chip row of sub-verbs appears — narrowing as you type — so common commands like `ListNetworks`, `JumpNetwork`, `network status`, `IDENTIFY`, `GHOST` are one tap away. Verbs sourced from the authoritative docs (Atheme/Anope for services, `wiki.znc.in` for ZNC, `soju(1)` for BouncerServ).

### Bouncer bug fixes
- **Double playback on ZNC ≥1.7** — `znc.in/server-time-iso` is no longer requested when the server already supports `server-time`.
- **Stray `*playback` query window** — our own echoed `PLAY` commands are filtered so they don't open a query buffer.
- **Duplicate playback on reconnect** — `PLAY` and `CHATHISTORY LATEST` are skipped when a JOIN is part of buffer replay.
- **Oversized IRC lines** (>32 KiB) are now dropped with a one-shot notice instead of disconnecting. Limit raised from 8 KiB to 32 KiB.
- **Duplicate self-messages** from echo-message + chathistory overlap — msgid-based second-layer dedup.
- **SASL status messages shown twice** — 903–908 numerics were emitted both as a Status/Error event by the SASL state machine AND as raw ServerText by the generic numeric handler. Now suppressed in the generic path so each event appears exactly once.
- **`*status` / bouncer module NOTICEs opened query buffers** — ZNC replies to `/msg *status` (and the new `/znc` shorthand) with NOTICE, not PRIVMSG. The NOTICE handler didn't know about pseudo-user routing, so each reply created a `*status` query window. Routing now applies to both PRIVMSG and NOTICE.
- **Incomplete pseudo-user list** — the routing fixed above now matches any nick starting with `*` (ZNC's reserved module prefix) rather than a hardcoded list. `*playback`, `*clientbuffer`, `*log`, and any user-loaded ZNC module now route correctly to the server buffer.

### TLS
- **TOFU fingerprint pinning now enforced.** Learn-on-first-connect (when "Allow invalid certs" is on), verify-on-subsequent-connect, refuse mismatches with a clear warning. Fingerprints are normalised so hand-pasted values (uppercase, missing colons) still work.
- Shared `SSLContext` cache enables TLS session resumption on reconnect.

### Connection
- **Rejoin on kick** setting (off by default). Rejoin once after 1.5s; a second kick within 60 seconds is suppressed to avoid loops against +i/+k/+b modes.
- Autoconnect fan-out staggered by 500 ms to avoid bouncer rate limits.

### Other fixes
- Typing indicators no longer sent to DCC chat buffers (was producing `401` noise).
- Orphaned SASL/server passwords in `SecretStore` are cleaned up when `importBackup` removes their profiles.
- **Chat crash on channel merge** — fixed an `IllegalArgumentException` from `LazyColumn` that could fire when two buffers with case-variant names (e.g. `#Channel` and `#channel`) merged. The chat display-item cache was keyed on `(count, newest-id, oldest-id)`, which could stay stable across a sort that reordered interior messages, producing duplicate LazyColumn keys. Cache now keys on the message list by reference identity.
- **"Internal OpenSSL error or protocol error"** shown as a raw library message after Play Store updates — the mapping now walks the exception cause chain and matches the BoringSSL state-machine-confusion signature that fires when the previous process was killed without a TLS close_notify. Rendered as "TLS session interrupted — connection will retry", and the existing exponential backoff handles the rest.
- **`/ban nick`, `/kick nick`, `/kb nick` were silently broken** — the parser treated the first arg as the channel name and required `/ban #channel nick` to actually do anything. Fixed: nick comes first by default, optional channel can come either before or after, matching the existing `/op` / `/voice` convention.

### Channel-op improvements
- **Mask-aware bans** — `/ban`, `/kb`, `/mute` now accept a mask-type keyword: `nick` (default, `nick!*@*`), `user` (`*!ident@*`), `host` (`*!*@host`), `domain` (`*!*@*.example.com`), `account` (IRCv3 extban `$a:account`). Examples: `/ban spammer host`, `/kb spammer account flood`. The host/user/domain/account types issue a WHOIS in the background and apply the ban once the reply arrives; if the user is offline or services-unauthenticated, falls back to a nick mask with a status message.
- **Raw masks pass through** — `/ban *!*@evil.example` or `/unban $a:troublemaker` now work; previously the literal mask was wrapped in another `nick!*@*`.
- **`/mute` and `/unmute` (aliases `/quiet`, `/unquiet`)** — set/clear `+q` on ircds that support it, fall back to `+b` otherwise. Same mask-type syntax as `/ban`.

### Backup format
- Bumped to **v3**. Adds `bouncerKind`, `bouncerClientId`, `tlsTofuFingerprint` on profiles and `rejoinOnKick` in settings. `minCompatVersion` stays at 1 — older builds can still open v3 backups, they just won't understand the new fields.

### Breaking
- `effectiveAuthIdentity` no longer appends `/network` when the username already contains `@`. Users who hand-rolled `myname@phone` as a workaround should move the `@phone` portion to the new **Client ID** field.

---
## [1.6.0] - 2026-04-15
- **Improvements** several improvements to app performance. 
- **Bug fixes** DCC outgoing, welcome splash and more

## [1.5.9] - 2026-04-10
- **Improvements** several improvements to app performance
- **Bug fixes** SASL, CTCP and replies. incoming Secure DCC file transfer offers

## [1.5.8] - 2026-03-30
- **UI** improvements: reply gestures, scroll to unread marker
- **SDCC** add SSEND support for encrypted file transfers 
- **IRCv3** Improve replies and typing support
- **Other** Improvements for RAM usage and more

## [1.5.7] - 2026-03-21
- **ASCII Rendering** for bots that provide ascii/ansii art, render this in groups to fit the chat screen with no line spaces.
- **Nick colours** improve nick colours by splitting hues so each nick has a unique one. Also add option to select a custom colour in Settings
- **irc:// links** IRC links eg: irc:// or ircs:// (for SSL ports)
- **/LIST improved** added sorting by name/users to the channel list
- **Notifications** Tapping a highlighted message now scrolls to that message.
- **Bug fixes** /join #channel [key] would not parse if there was a [key] - improve IntroTour

## [1.5.6] - 2026-03-13
- **Inline Media** - Added inline image previews with a "Load preview" button and inline YouTube videos (using https://github.com/PierfrancescoSoffritti/android-youtube-player)
- Images are capped to 5MB. Two options added to Settings (Enable, Wifi only) - disabled by default
- **Labels for SASL certs** - Make clear you can either select .crt/.pem bundles, crt + key OR PKCS12 .p12/.pfx
- **Unread marker** - Bug fix: unread marker would display too often, now it only displays if you scroll up past the visible messages
- **Fixes** - Improved scrolling, ANSI colour support, alerts in the notification drawer, and input cursor

## [1.5.5] - 2026-03-07

### UI
- **Nicklist font scales with panel width** - Dragging the nicklist divider now also adjusts the nick font size so nicks stay on one line across the full drag range.
- **Better colour code support** - Added more control codes and improved the font style picker
- **DCC Chat notifications** - Incoming DCC CHAT offers show a notification that deep-links directly to the `DCCCHAT:peer` buffer, with an "Open Transfers" action button for accept/reject.
- **Transfers screen DCC chat cards** - Pending offers show a badge count, stand-out colouring, and an "Accept & Open" one-tap button.
- Added readline marker
- **Chromebook / hardware keyboard Enter sends the message** — pressing Enter on a physical keyboard now sends, matching desktop chat conventions. **Shift+Enter** inserts a newline for multi-line composition. Up/Down arrow still recall input history but only when the cursor is on the first/last line, so they don't fight cursor movement during multi-line edits.

### IRCv3
- **caps** - added several, including typing indicators (disabled by default)
- `away-notify` fully implemented - `AWAY` messages drive live status lines in every channel where the nick is present. Away state is seeded from WHOX flags on join and cleaned up on `QUIT`, `NICK`, and disconnect.
- `extended-join` account display - JOIN lines show `[logged in as account]` when the user is authenticated with services.
- WHOX away flags parsed from 354 replies to seed initial away state for all channel members.
- `draft/relaymsg` receive handler - relay bot messages are attributed to the relayed nick, including ACTION and reply-tag support.
- `draft/channel-rename` race condition fixed - map mutations no longer execute twice on CAS retry inside `StateFlow.update {}`.
- `CAP NEW` / `CAP DEL` events now emitted and displayed in the server buffer.
- `ChannelRenamed`, `MessageReaction`, `ChannelModeChanged` event handlers added.
- `WhoxReply` handler now correctly seeds away state from the WHOX `isAway` field.

### Translations
- All translations are complete. Arabic, Chinese, Dutch, French, German, Italian, Japanese, Korean, Polish, Portuguese, Russian, Spanish, Turkish

### Commands
- **`/setname`** - Change your realname via `SETNAME` (requires `setname` CAP).
- **`/query` command** - `/query <nick>` opens a PM buffer and switches to it immediately. `/query <nick> <message>` also sends the message.
- **Command completion additions** - `query`, `ns`, `cs`, `as`, `hs`, `ms`, `bs` are now listed in the `/`-completion bar above the input field.
- **Nick `@` mention completion** - Type `@` followed by characters in a channel buffer to get a nick completion popup. Tapping inserts `nick: ` at the start of a line or `@nick ` mid-sentence.

### Bug Fixes
- **Auto scroll** - Tapping a buffer while it is still loading no longer disables auto-scroll.
- **Font size slider** - Tapping the slider caused the settings screen to jump to the top. Also improved font size range.
- Post-connect commands with leading/trailing whitespace are now trimmed before dispatch.
- Passive DCC offers with `port == 0` but no token no longer crash; a readable error is shown.

### Security
- **TOFU certificate pinning** - Replaced the all-or-nothing `allowInvalidCerts` toggle with Trust On First Use fingerprint pinning. First connect learns and persists the SHA-256 fingerprint; subsequent connects verify it. A fingerprint change aborts the connection with a clear warning.
- **Secret migration reliability** - SASL password migration flags are now always written regardless of errors, preventing indefinite retry on each launch.

---

## [1.5.4] - 2026-02-22

### App

- Fixed compilation warnings and deprecations
- Themed adaptive icon with monochrome layer for Android 13+
- Battery improvements: Compose now uses `collectAsStateWithLifecycle`

### UI

- Drag-and-drop network reordering in the Networks screen and sidebar
- New "Matrix" theme (green-on-black)
- MOTD on connect resizes to fit the server buffer
- Improved message input box

### Tools

- Improved channel op tools panel
- Added IRCop tools (displayed in the menu when the user has umode +o)
- Added backup/restore: export all network configurations and settings to a JSON file

### Connection

- Fixed SSL handshake failures on certain MediaTek, MIUI, and OneUI devices
- Improved bouncer support (ZNC, soju)

---

## [1.5.3] and earlier

See [GitHub Releases](https://github.com/boxlabss/HexDroid/releases) for earlier release notes.
