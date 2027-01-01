<p align="center"><img src=".github/beacon-header-compass.png" alt="beacon: a launcher for Android TV" width="100%"></p>

# beacon: an Android TV home built around Nuvio

An ad-free home screen for Android TV, Google TV and projectors, built around **Nuvio**. Switch Nuvio profiles right from the home screen and your Continue watching feed updates instantly. It also brings **Live TV channels** with a full guide, and one-press **streaming services**, each with its own page. And it's easy to set up, with a guided setup on first start and deep appearance customization.

It runs on any Android TV 8+ box or projector and is used daily on an NVIDIA Shield. Builds are installed and updated straight from this repo's Releases.

beacon is a fork of **Horizon Home Kit** by jyotiprakash101 (MIT), reworked and renamed, with several features incorporated from **Veil**.

![beacon home screen](screenshots/01-home.png)
*Home: your Continue watching row with the title's own artwork behind it, streaming services below, and your pinned apps in the dock.*

**Set up in a few minutes.** The first time you open beacon, a short setup walks you through the Home button, apps to install, how Home looks, the streaming row, weather, ad blocking, Now playing and the screensaver. Skip any step, and run it again from *System → Run setup again*.

![Guided setup](screenshots/16-setup.png)
*The guided setup. No PC needed.*

## A look around

![Continue watching and dock styles: Cards, Pills and Circles](screenshots/15-styles.png)

*Continue watching and the app dock each come in three styles: Cards, Pills and Circles. Pick a style for each in Home rows and mix and match them however you like.*

| | |
|---|---|
| ![Appearance](screenshots/04-appearance.png) *Appearance: theme colours (follow Nuvio, from artwork, or pick one), focus style, surface and screen edge margin.* | ![Profiles](screenshots/05-profiles.png) *Switch Nuvio profiles from the top bar. Continue watching changes with the profile.* |
| ![Continue watching menu](screenshots/06-continue-watching-menu.png) *Long-press a Continue watching item: go to details, mark as watched or remove it.* | ![Dock menu](screenshots/07-dock-menu.png) *Long-press an app: open it, rearrange the dock or unpin it.* |
| ![Streaming page](screenshots/08-streaming-page.png) *Every streaming service has its own Nuvio-powered page.* | ![Genres](screenshots/09-streaming-genres.png) *Jump into a service by genre.* |
| ![Live TV guide](screenshots/10-live-tv-guide.png) *The Live TV guide: live preview on top, schedule below.* | ![Guide filters](screenshots/11-live-tv-filters.png) *Filter channels by country, category, language and whether they work.* |
| ![System settings](screenshots/12-system.png) *System: Home screen, Nuvio app, language, sounds, Now playing and Reduced memory mode.* | ![Updates](screenshots/13-updates.png) *Updates & apps: update beacon, get our other apps and see what's new, all from the TV.* |
| ![Now playing on Home](screenshots/17-now-playing.png) *Now playing: the song playing in the background, at the top of Home.* | ![Now playing screensaver](screenshots/18-now-playing-screensaver.png) *While music plays, the screensaver becomes a music view. The background takes its colours from the album cover, and they move with the music.* |
| ![Device check-up](screenshots/19-device-check-up.png) *Device check-up: storage, memory and network, with one-press fixes.* | ![Get apps](screenshots/20-get-apps.png) *Get apps: Nuvio Beacon, Live TV and more, installed and updated from the TV.* |

## Installation

**Quickest way, straight from the TV:** install the free **Downloader** app (by AFTVnews) from the Play Store, open it and enter the code **`1900352`**. It downloads the newest beacon APK; choose *Install* and allow *Install unknown apps* for Downloader if Android asks. Then go to step 3 below.

Or by hand:

1. Open this repo's **Releases** page and download **`BeaconHome.apk`** from the release marked **Latest** (under *Assets*). Skip the ones marked **Pre-release**: those are test builds.
2. Install it on your TV, either way:
   - **On the TV:** copy the APK over (USB stick, the *Downloader* app, or a file manager) and open it. Allow *Install unknown apps* if Android asks.
   - **From a PC:** `adb install -r BeaconHome.apk`, or put the APK in the `windows` folder and run `install-beacon.bat`. New to the scripts? See the [Windows scripts guide](windows/USING-THE-SCRIPTS.md).
3. Open **beacon** from your app list and follow the setup. Its first step makes beacon your home screen: on a Shield beacon asks Android to make it the default, and on Google TV it adds a small helper that you switch on once in Accessibility. No computer needed. To do this later, open the beacon menu → *System → Home screen* (or run `windows/use-beacon-home.bat`; [step-by-step guide](windows/USING-THE-SCRIPTS.md)).

Needs Android TV / Google TV 8 or newer. Install the Android TV build of Nuvio too if you want *Continue watching* (or a Nuvio fork, then pick it in *System → Nuvio app*).

## Updating

beacon updates itself from this repo's Releases:

- Open the beacon menu (top-left pill) → **Updates & apps → Update beacon**, or, when the compass in the beacon pill glows in colour and "Update ready" slides out of it (an update is waiting), just press the pill: it opens the same page and checks right away. It checks GitHub and shows whether you're up to date; if a newer build exists, press it again to download and install it, then confirm Android's install prompt. The first time, Android may ask you to allow installs from beacon (*Settings → Apps → Special app access → Install unknown apps*).
- With **Check for updates** switched on (the default), beacon checks about twice a day and slides out "Update ready" when a new build is out. "Update ready" also appears when Nuvio Beacon, Nuvio Beacon + IPTV, Live TV, LumiTube or Prism has an update, and a small blue dot in the menu leads you to it.
- After a big update, a **What's new** card shows the highlights. Open it again from *Updates & apps → What's new → Update highlights*.
- After the install finishes beacon reopens by itself. For that to work on every update, run `install-beacon.bat` or `update-beacon.bat` once from a PC, which also grants the permission it needs. Every build is published as its own numbered release (for example `v3.3.661`), and the build number is shown under *Updates & apps → What's new → About*. New builds are tried out as pre-releases first, so updates arrive less often, with several changes at once. You can always download an APK from Releases by hand instead.

## Features

**Home**
- **Continue watching** from Nuvio, with time left and "done by" time, in three looks: Pills, Circles with a progress ring (the default) or Cards. Show titles as text, a white logo or a colour logo. Long-press an item for **Go to details, Start from beginning, Mark as watched** or **Remove**. These actions need [Nuvio Beacon](https://github.com/antgash/NuvioTVbeacon/blob/beacon/BEACON.md).
- **Other apps in Continue watching.** Apps that publish their own Continue watching to the TV join the row after Nuvio. Choose which in *Home rows → Continue watching → Included Apps*.
- **Title artwork** (the logo) instead of plain text for the focused show or movie, with the picture behind it.
- **Streaming services** row (Netflix, Prime Video, Apple TV, Hulu, Max, Paramount+ and more) plus a Live TV tile. Each service opens a Nuvio-powered page with its Top 10, popular and new titles, and genres. Rearrange or hide tiles, and add them back from the **+** tile. The row can also show a **Nuvio collection** or **another app's Home screen row** (LumiTube's, for example), or be switched off: *Home rows → Streaming row → Contents*.
- **Your apps** in a dock with room for as many as you like, in three styles: Pills, Circles or Cards. Long-press for Open, Rearrange or Unpin. Down on the dock opens **All apps**, which updates as soon as you uninstall something. Shortcuts that other apps pin, such as a Steam game from Artemis, get their own tile when beacon is your home screen.
- **Nuvio profile button** in the top bar to switch profiles. Press **Left** on it to go straight to the list. It works with Nuvio Beacon, which shares its profiles with launchers.
- **Now playing:** music playing in the background shows at the top of Home with its cover, the song, the artist and dots that move with the music. OK plays or pauses; hold OK to skip, open the app or hide it. Turn it on in *System → Now playing*.
- **Device check-up:** storage, memory, network and time since the last restart, with one-press fixes such as deleting leftover install files. The top bar button opens the check-up, TV inputs or Network settings. Hold OK on it to choose, and a small dot appears when something needs a look.
- Each row remembers your place, and Left and Right stop at the end of a row.

**Look and feel**
- **Theme colours:** follow the active Nuvio profile's accent, take the colour from the artwork on screen, or choose your own.
- Frosted glass, Smoke or Match theme surfaces, nine theme colors, Glow, Theme fill or White fill focus, a small, medium or large screen margin, navigation sounds, and the clock with the weather beside it (°F or °C). Frosted glass and Smoke blur the artwork behind them, and Match theme is solid, in a softer shade of the theme color.
- **12 languages:** English, Spanish, French, German, Italian, Portuguese, Polish, Russian, Turkish, Hindi, Indonesian and Vietnamese. beacon follows the TV's language, or pick one in *System → Language*.
- **Settings follow the profile:** each Nuvio profile is either *Shared* (same appearance and content as your other profiles) or *Personal* (its own). Choose in the menu → *Profiles → Profile settings*.
- **Reduced memory mode** in *System* keeps beacon light on smaller devices.

**Live TV guide**
- Big live preview, filters for country, category, language and source, favourites, a see-through guide while watching, and "Open in Nuvio". It picks the sharpest version of each stream. Needs the Live TV addon below, or install the stand-alone **Live TV** app from *Updates & apps → Get apps*.

**Screensaver**
- A drifting-artwork screen used both for Home's idle mode and as the real Android TV screensaver. It shuffles Continue watching, Nuvio's Ambient Mode catalogs and titles from your streaming services (switch each on or off in *Screensaver → Screensaver shows*), and press OK on any title to open its details in Nuvio and play it. With Now playing on, it turns into a music view while a song plays: the cover, the song and a progress bar, over the album cover's colours, which drift and glow with the music. Press OK for previous, pause and next. See *Using the screensaver* below.

**Ad blocking**
- The **shield button** in the top bar, right of the profile picture, blocks ads and trackers in **every app** on the TV, not only beacon, by switching the TV's encrypted Private DNS. Select it and pick **AdGuard DNS** (no account needed), **My AdGuard DNS** (your own free AdGuard DNS server and rules), **My NextDNS** (your own NextDNS list) or **Off**, which puts back whatever DNS the TV had before. The shield is crossed out while blocking is off. It's set once through network debugging, so nothing keeps running in the background.
- The NextDNS API key is long, so picking **My NextDNS** shows a QR code straight away: scan it, paste the ID and key on your phone, and the TV fills them in.
- With NextDNS and an API key, the same panel shows the stats: what was blocked in the last 24 hours, the most-blocked domains and the week at a glance. AdGuard keeps its numbers on its own site. Public AdGuard DNS already blocks 6 of the 10 Sportzx domains but not the main pop-up link, so use My NextDNS or My AdGuard DNS to block them all.
- **Custom blocklist for Sportzx.** beacon includes a small list of the pop-under and redirect ad networks that the third-party **Sportzx** app is set up to open (found in a safety review of Sportzx 3.2). With NextDNS and an API key, beacon adds them to your denylist for you; for your own AdGuard server it shows the rules to paste in. beacon **doesn't include, endorse or link to Sportzx**. The list only protects devices on which someone has installed it themselves.

**Updates**
- *beacon menu → Updates & apps* updates beacon and shows what's new. Its **Get apps** list installs **Nuvio Beacon** (the stable version; pick Beta in Nuvio Beacon's *Settings → About → Update channel* to try the beta), **Nuvio Beacon + IPTV**, the **Live TV** app, **LumiTube** (YouTube without ads, our version of SmartTube) and **Prism** (YouTube Music). beacon checks about twice a day and tells you on Home when a build is out.

## Default badges

![Slate badges on Nuvio Beacon's player](.github/slate-badges-player.jpg)
*Slate badges under the title in Nuvio Beacon's player: source, resolution, audio, codec, debrid service and language at a glance.*

Nuvio can show quality badges (4K, Dolby Vision, Atmos, WEB-DL and so on) on streams and in the player, but only once you've added a badge pack link to a profile. beacon's Nuvio builds now come with one built in, so badges work straight away.

- **Any profile without its own badges gets the Slate set.** Whenever a profile has no badge link, or you clear it, **Nuvio Beacon** and **Nuvio Beacon + IPTV** show the **Slate** badges. Nothing is saved to the profile, so if you add your own link later (in Nuvio or on the Nuvio website), yours take over straight away. This works on every install of those two apps, with or without beacon. The official Nuvio app isn't changed.
- **Turn it off** in the beacon menu → *Nuvio → Badges* (*Add beacon badges*). It's on by default and applies to the whole TV. Profiles with their own badge link aren't affected either way.
- The badges come from [antgash/Slate-Badges](https://github.com/antgash/Slate-Badges), a public pack of 181 badges in two styles (Slate and Icon Slate) that you can also add to any Nuvio app by hand. They're modelled on [FR-Badges](https://github.com/farizmohd70/FR-Badges) by farizmohd70, redone on a muted slate background with light text.

Needs beacon v3.3.319 or newer and Nuvio Beacon `beacon.33` or newer.

## What's inside

**beacon** (`launcher/`): the home screen app.

**Live TV addon** (`livetv-addon/`): a Nuvio/Stremio addon you host free on Cloudflare.
- About 15,500 channels in 180 countries, about 7,500 with a TV guide, from iptv-org, Free-TV, Samsung TV Plus, Pluto TV and Roku Channel.
- Every link is test-played every 3 hours, working and sharpest links first. Rows for On now, Starting soon and Tonight. It also gives a playlist and guide link for TiviMate or OTT Navigator.

**Nuvio setup** (`nuvio/`): an addon list in order (no keys) and a Home layout template (5 collections, 58 folders: Discover, Streaming Services, Genres, Anime, Formats).

**Windows scripts** (`windows/`): install, update, switch home screens, speed tweaks. Every script backs up the original setting and has an undo. See the [Windows scripts guide](windows/USING-THE-SCRIPTS.md).

To give the streaming service pages more titles, add a free TMDB v3 API key as a repository secret named `TMDB_KEY` (optional; the build bakes it into the app).

## Differences from Horizon Home Kit

- Renamed to **beacon** everywhere, with its own app id (`com.beacon.home`), so it installs next to Horizon instead of replacing it. Live TV guide links work with `beacon://guide` and the old `horizon://guide`.
- New top bar and menu (Appearance, Home rows, Screensaver, Profiles, System, Updates & apps), theme colours, three card styles and three dock styles, Nuvio profile switching, Continue watching actions, a built-in updater, a guided setup, Now playing, a Device check-up and a new Veil-style screensaver.
- Horizon's ad blocking (a NextDNS pill set up from PC scripts) is back as the shield button in the top bar (in place of the input button), set from the TV itself, with AdGuard as a no-account option and the stats in the same panel. The memory pill was removed.
- GitHub Actions builds with `bash launcher/build.sh` and publishes each build as a pre-release first. Public releases are made from those by hand (the newest 3 releases and 10 test builds are kept).

## Using the screensaver

![Screensaver](screenshots/14-screensaver.png)
*The screensaver drifts across artwork from your Continue watching, Nuvio's Ambient Mode catalogs and your streaming services. Press **OK / Select** on any title to open its details page in Nuvio, where you can play it.*

- **Change the picture:** press **Right** for the next one, or **Left** to go back to the ones before. **Back** exits.
- **Preview or in-app idle mode:** open the beacon menu (top-left pill) → *Screensaver → Start screensaver*. *Screensaver starts after* sets how long Home sits idle before it begins on its own.
- **As the Android TV screensaver:** Settings → Device Preferences → Screen saver → choose **beacon**. If your device doesn't list it, run:
  `adb shell settings put secure screensaver_components com.beacon.home/com.beacon.home.BeaconDream`
- The system screensaver's own start time is set in Android's Screen saver settings (*When to start*). The *Screensaver starts after* setting only controls beacon's in-app idle mode.
- If you used the earlier Horizon build as your screensaver, choose beacon again once.
- Set the weather city in *Home rows → Weather → Weather location* first so the screensaver can show the temperature.
