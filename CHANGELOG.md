# Changelog

Every released version of the MoonApp Android app, newest first. Each release is tagged `android-vX.Y.Z` and
its APK is on the [releases page](https://github.com/StormberryAS/MoonApp/releases). The short note shown in
the app store for a release is `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`; this file is
the full log it points to. Website changes (moon.stormberry.as) have no version number of their own; the ones
that ship with a release are listed under it.

## 2.0.0 (versionCode 10)

This is the last update of MoonApp for Android. Twinlit puts sun and moon times and alarms in one app, and it is
available on Zapstore and Google Play: [twinlit.stormberry.as](https://twinlit.stormberry.as).
This release was planned as 1.0.9 and is numbered 2.0.0; its versionCode is the one 1.0.9 would have had.

- The footer has one new line: "This is the last update of MoonApp. Twinlit puts sun and moon times and alarms
  in one app: twinlit.stormberry.as". The address is a link to https://twinlit.stormberry.as.
- The Google Play edition now has the alarms, so both editions are the same app: the same screens, the same
  ten permissions and the same code. They differ only in the package name (`no.stormberry.moonapp.play` on
  Play), the signing key and the versionCode (1010 on Play).
- The notice at first start opens once more after this update, because Google Play users have not yet read its
  paragraph on alarms.
- The home screen widgets are more see-through, their text is lighter so that it stays easy to read on a
  light wallpaper, and they show only the city name.
- A place you typed as coordinates is shown as "Your coordinates", never as numbers, in the alarm list, the alarm
  notifications and the ring screen. A place from the list keeps its full name there.
- A place typed as coordinates can now have its own name, shown in the app, the widgets and the alarms.
- The Stormberry Labs carousel has a new card for Twinlit, between UsernameGenerator and GDPRLetterBuilder. It
  opens twinlit.stormberry.as in your browser, and moon.stormberry.as shows the same card.
- Small fixes in the alarms: clearer small text, a generated alarm name that follows its event, nothing behind
  the status bar when the keyboard is open, and the ring notification shown on the lock screen. The moon times
  and the permissions are as in 1.0.8.

Tests and build
- `LabsAppsTest` pins the 22 cards with Twinlit after UsernameGenerator, and `LabsCarouselIconsTest` pins the Twinlit
  card's icon and the hash of the new `switcher-icons/twinlit.svg`; `LabsCarouselWebParityTest` keeps the app and
  `index.html` equal.
- The Play edition's alarm switch is gone: the manifest overlay `src/play/AndroidManifest.xml`, the
  `BuildConfig.PLAY_BUILD` branches in the app and the two Play footer lines. BuildConfig is no longer generated.
  `-PplayBuild=true` now changes only the application ID, the signing, the versionCode, the release guards and
  the archive name.
- `PlayManifestTest` is now `ManifestTest`: it fails if an overlay, a BuildConfig field or a product flavour
  comes back, or if any app source reads BuildConfig, and it pins the nine alarm permissions, `SCHEDULE_EXACT_ALARM`
  up to Android 12L, the systemExempted ring service and the widget rules. `PlayFooterTest` is gone;
  `LastUpdateNoticeTest` pins the new footer line and its link: it names Twinlit, links to
  https://twinlit.stormberry.as, gives no date and promises nothing beyond sun and moon times and alarms in
  one app. `FirstRunNoticeTest` pins the notice at version 2, so that an install which accepted version 1 sees
  it again.
- `android/tools/check-play-bundle.sh` (new in the repository) checks a Play bundle before upload: the same
  permissions as `expected-permissions.txt`, with the Play prefix on the one app-private permission, the alarm
  components and classes, the systemExempted service, and the upload signature. The release workflow runs its
  `--manifest` mode on the Play edition's merged manifest for every release, without the upload key.

## 1.0.8 (versionCode 9), 2026-10-31

Home screen widgets, in both the Zapstore and the Google Play edition. No permission changes.

- Moon (1x1): today's moon, drawn with the lit fraction on the side you see it from (mirrored south of
  the equator), and the lit percentage.
- Moon and times (2x1): the same, with today's moonrise, transit and moonset for the place chosen in the
  app, in that place's time. On a polar day it says Always Up or Always Down, as the website does.
- Moon, times and phases (4x2, resizable): the same, with the dates of the next new moon, first quarter,
  full moon and last quarter.
- The widgets show what the app's card shows for today, update at the place's midnight and at least every
  three hours while the phone is in use, after a clock or time zone change and after a restart, and never
  wake the phone to do it. Tapping one opens MoonApp.
- The Stormberry Labs carousel, as on moon.stormberry.as, now sits above the footer: the same cards in the
  same order, each opening its website in your browser, so the app still needs no internet permission. It
  slides as on the website, stops while you touch it or when "Pause the animation" is ticked, and stays still
  when animations are turned off or TalkBack is exploring by touch.
- The app opens on today's date for the chosen place, not the phone's, and "Back to today" goes there, so the
  app and the widgets show the same day: with Sydney chosen on a phone in Oslo late in the evening, it opens on
  Sydney's date.
- A time that does not happen on the chosen day is shown as an en dash on the card, as on the widgets.

Tests and build
- New tests for the moon drawing, the quarter dates (the new and full moon dates equal the app's for every
  day of 2026 and 2027, and the quarters equal the website's own suncalc.js, `quarter-parity.csv` from
  `tools/gen-quarter-parity.ts`), the widget texts, the refresh schedule and the large widget's layout
  choice. PlayManifestTest keeps the widget receivers in the Play build and still allows no permission there.
- The widget receivers are not exported, and the one that listens for clock and time zone changes is
  switched on only while a widget is placed, so without a widget the app is never started for them.
- The chosen place is read and written by `data/PlaceStore` instead of the alarm code, in the same storage, so
  the Play build still carries no alarm class.
- The carousel's tests pin its cards and their order to this repository's `index.html`, its icons to
  `switcher-icons/`, and its motion rules. `PlaceDayTest` checks that the app opens on the day the widget shows.
- `WidgetRenderTest` (new `src/androidTest`, on the platform's own test runner, so no new library) draws every
  widget on a device at small and large sizes and checks that its texts fit.

Website, shipped with this release
- A Google Play button beside the Zapstore one.

## 1.0.7 (versionCode 8), 2026-10-25

Nothing changes in the app you use: the moon times, the alarms and the permissions are as in 1.0.6. This release
adds the switch that builds MoonApp for Google Play.

- A separate build for Google Play, `no.stormberry.moonapp.play`, made with `-PplayBuild=true`. It has no alarms:
  no Alarms tab, no alarm permission (exact alarms, notifications, full-screen alarms, foreground service, boot,
  wake lock, vibration) and no alarm component. The moon times, phase and calendar are the same. Its footer
  says "No permissions. No internet. No tracking." and leaves the word alarms out of its other line. This app,
  with alarms, stays on GitHub Releases, Obtainium and Zapstore under `no.stormberry.moonapp`; the two packages
  install side by side and neither can update the other.
- `BuildConfig.PLAY_BUILD` is `false` in this app, so every screen, permission and component is as before.
- The README explains the Play build and keeps the table that maps each sovereign tag to its Play version (the Play
  versionName is the sovereign one; the Play versionCode is 1000 plus the sovereign code).

Tests and build
- `PlayManifestTest` fails when the main manifest names a permission or component that the Play manifest does not
  remove. `PlayFooterTest` pins the Play footer lines. A guard refuses a release bundle without the Play
  flag, a release APK with it, and an upload key that is the release key.

## 1.0.6 (versionCode 7), 2026-10-25

Shorter credits in the footer. Nothing else changes: the moon calendar, the alarms and the permissions are as
in 1.0.5.

- The footer's "Runs entirely on your device" sentence now credits only what the moon calculation is built on:
  SunCalc's formulae (BSD 2-Clause) and the city data from GeoNames and Kartverket (CC BY 4.0), each with a link
  to its source and licence. The Inter typeface, the Lucide LinkedIn and GitHub icons, Kotlin, Android Jetpack
  and Google's Java desugaring library are no longer named there. They are still credited, with their
  licences, in LICENSE and the README.
- The website footer now carries the same texts as the app, word for word: the credits sentence ("Runs entirely
  on your device: our own code, SunCalc's formulae (BSD 2-Clause) and city data from GeoNames and Kartverket
  (CC BY 4.0). Nothing is sent.") with the same links and licence labels, and the date of the city list. It no
  longer names the browser's Intl API as a library or says "Powered by". Two lines have a true web version,
  because the page has no alarms, permissions or device to disconnect: "Your places never leave this browser."
  and "No cookies. No tracking. Every calculation runs in your browser." The app keeps "Your places and
  alarms never leave this device. Disconnect and try it." and "Alarm permissions only. No internet. No
  tracking."
- Each licence label stays on one line.
- The footer screenshots in the app store are retaken from this build.

Tests and build
- The permissions are unchanged. The footer tests now pin the three credits and fail if an icon, a language, a
  platform library or the typeface is linked from the footer again.

## 1.0.5 (versionCode 6), 2026-10-24

A new top and bottom for the times screen, in the manner of CheckLink. Nothing else changes: the moon
calendar, the alarms and the permissions are as in 1.0.4.

Top
- The mark, the name and the tagline are now centred, with the mark larger and glowing, and the date and
  the moon's figures follow. The tagline is the one on moon.stormberry.as, word for word.

Bottom
- The small footer is replaced by CheckLink's: the Stormberry name and tagline, what runs on your device
  and everything it is built on, the Stormberry icon row (LinkedIn, GitHub, Nostr, Tor), a line to test
  the privacy claim by disconnecting, "Alarm permissions only. No internet. No tracking.", then the
  company line with Privacy and Disclaimer, and the date of the city list.
- The credits are in the footer itself, each with a link to its source and to its licence: SunCalc's
  formulae (BSD 2-Clause), the Inter typeface (OFL 1.1), Android Jetpack and Kotlin (Apache 2.0),
  Google's Java desugaring library (GPL 2 with Classpath Exception), the Lucide LinkedIn and GitHub icons
  (ISC), and city data from GeoNames and Kartverket (CC BY 4.0). The licence texts are also in LICENSE.
- Every link opens in your browser, or in a Nostr client for the Nostr one. If your phone has no app for a
  link, MoonApp says so instead of closing. The app still has no INTERNET permission.
- The footer's small print was dark blue on near black, hard to read. It is now at a readable contrast.

Tests and build
- The permissions are unchanged. A new test pins every footer link, and another keeps the tagline equal to the website's.

## 1.0.4 (versionCode 5), 2026-10-23

Alarms that are harder to lose, and a corrected moon calendar. Brings over the alarm fixes made in
EclipseTracker and SunApp, adapted to MoonApp's simpler engine (no snooze, one notification), fixes three
alarm defects found only in MoonApp, and carries the Android side of the website's moon calendar fixes.

Alarms
- Android 12 with exact alarms switched off: in 1.0.3 nothing was armed at all. Alarms now fall back to
  inexact alarms, with a backup notification that rings with the phone's alarm sound, and are set again
  whenever MoonApp is opened. If exact alarms are also off and notifications are off as well, the backup
  ring cannot sound until notifications are on again.
- Notifications off or turned down: the alarm still rings, and opening MoonApp shows the screen that stops
  it. The alarms screen says which Android setting is limiting alarms, and it updates when you come back
  from Settings.
- A second alarm while one is ringing no longer leaves the first tone playing after Dismiss.
- Android 7 to 8.1: the tone now repeats until dismissed instead of playing once.
- If Android refuses to start the ringing service, the alarm rings through the backup notification instead
  of crashing.
- No double rings: an alarm that has rung does not ring again when the clock is set back, and a transit
  alarm can no longer ring twice within an hour, which happened a few times a year.
- The ring screen fits at font size 2.0 in landscape, where Dismiss used to fall off the screen, and it
  closes by itself when the alarm stops.
- New notification channel "Ringing alarms, backup", beside "MoonApp Lunar Alarms" in Android's settings.

Moon calendar (the times screen)
- The next new and full moon are dated in the place's own time zone. Before, one that fell between midnight
  and noon UTC of the chosen day could be skipped, so the next one, a month later, was shown, and one between
  noon and midnight UTC was dated a day late.
- Lunar transit: the real culmination, not the highest of a set of samples, and a day without one shows a
  dash, so no transit alarm rings for it. "Always Up" now uses the same 0.133 degree threshold as a rise.
- The day runs from its own first instant to the next day's, so it is 23 or 25 hours long on the days a
  time zone changes its offset.
- A date the clocks skipped (Apia, 30 December 2011) says it did not happen there.

Known limit
- SunCalc's model of the moon puts a new or full moon a median of about two hours, and at most about six
  hours, from the true event (checked against astronomy-engine 2.1.19). An event close to midnight can still
  be dated on the neighbouring day: 4 of the 50 events in 2026 and 2027. The website and the app share this.

Tests and build
- 52 unit tests in 11 classes, up from 21 in 5. The permissions are unchanged. The unsigned release build is
  reproducible: Debian's JDK 21 and Temurin 21 gave the same APK, in different checkout paths.

Website, shipped with this release
- The page code is written in TypeScript (`ts/app.ts`) and compiled to the `app.js` the page loads. Visitors
  see no difference from the TypeScript move itself. The test-data generators now run from the repository,
  and the site has Node tests, city search tests and a browser check.
- The moon calendar fixes above apply to the website too. `data/cities.tsv`, which the page never loads, is
  no longer published.
- An opt-in offline trial for the iPhone Home Screen: a service worker keeps a copy of the site, and it
  switches on only for visits to `https://moon.stormberry.as/?offline=1`.

## 1.0.3 (versionCode 4), 2026-10-10

- Uses the Inter typeface throughout the app, the same one the website uses. The fonts are bundled inside
  the app, so nothing is downloaded and the app still has no INTERNET permission.
- The alarm screen that appears when an alarm rings uses the same typeface as the rest of the app.
- On narrow phones, a long date such as the next new moon no longer runs into its label. The date wraps on
  the right.

## 1.0.2 (versionCode 3), 2026-09-05

- Privacy and Disclaimer are links in the footer, so the terms are reachable from inside the app rather than
  only from the website.
- The Stormberry logo in the footer opens stormberry.as.
- Opening a link hands the address to your browser. MoonApp still has no INTERNET permission and still
  cannot reach the network itself.

## 1.0.1 (versionCode 2), 2026-09-05

Repairs the first release. Testing 1.0.0 on a phone found the app wearing SunApp's icon and with no theme of
its own; an audit then confirmed 44 defects.

- The launcher icon was SunApp's sun. It is now MoonApp's crescent, drawn from the website's favicon, with a
  themed-icon layer.
- Typed text was unreadable on the dark cards, because the app declared no colour scheme. This included the
  city search and both coordinate fields.
- The header ran underneath the status bar and the last alarm's switch sat in the home-gesture strip. The
  app now applies system-bar insets.
- Alarms have their own screen: any of the five lunar events, an offset, a name, editing and deleting.
- An unanswered alarm now stops after ten minutes, keeps the screen on while it rings, and ignores the back
  gesture so the dismiss button cannot be swiped away.
- Typed coordinates took the phone's time zone instead of the place's; Sydney's coordinates on a Norwegian
  phone showed Oslo times.
- Moon times are computed over the place's own day rather than the UTC day.
- Added: pick any date; phase name, distance to the moon and the dates of the next new and full moon; days
  when the moon stays up or never rises are told apart; a first-run notice that this is a prototype and that
  the figures are computed rather than observed.

## 1.0.0 (versionCode 1), 2026-09-05

First release, on Zapstore. Moonrise, lunar transit and moonset for any location, from a bundled catalogue of
25,007 cities or typed coordinates, and one fixed alarm, 15 minutes before moonrise. It shipped with the
defects that 1.0.1 repaired.
