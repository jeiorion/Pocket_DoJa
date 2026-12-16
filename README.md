**English** | [Español](README.es.md)

# Pocket DoJa TARO — unofficial fork by jeiorion

> **This is not the official Pocket DoJa.** It is an independent, unofficial fork of
> [Pocket DoJa](https://github.com/shibesan-dev/Pocket_DoJa), the i-appli emulator for Android
> created by Shibesan. It is not made, reviewed, endorsed or supported by Shibesan or the original
> project.
>
> - For the **official app**, its updates, news, support and donations, go to the
>   [original repository](https://github.com/shibesan-dev/Pocket_DoJa).
> - **Do not report problems of this fork to the original project.** If something fails only in
>   this fork, it is this fork's responsibility.

## About this fork

This fork focuses on comfort and quality-of-life improvements: a consistent interface, more
flexible controls, easier importing and a tidier library. It follows the original project and adds
its own changes on top.

The changes in this fork were made with AI assistance.

**Testing so far:** each change has been tried only locally, on the maintainer's own phone (a
Samsung Galaxy S21) and with the games in their own library. They have not been tested by other
users or on other devices, so expect problems that have not been found yet, and please report
them.

## Download

Builds of this fork are published in this repository's
[Releases](https://github.com/jeiorion/Pocket_DoJa/releases).

| | Official Pocket DoJa | This fork |
|:---|:---|:---|
| Where to get it | [shibesan-dev/Pocket_DoJa](https://github.com/shibesan-dev/Pocket_DoJa/releases) | [jeiorion/Pocket_DoJa](https://github.com/jeiorion/Pocket_DoJa/releases) |
| Android package | `com.shibesan.pocketdoja` | `com.taro.pocketdoja` |
| Version names | `1.3.0a`, … | `1.3.0a-mod.1`, `1.3.0a-mod.2`, … |
| Signed by | Shibesan | this fork's own key |

Because the package is different, **this fork installs next to the official app instead of
replacing it**. The two apps do not share games, saves or settings: import your games again in the
fork. Updates of this fork install over earlier versions of the fork and keep your data.

## Screenshots

Taken on the maintainer's phone with the app in English. The game shown is Katamari Damacy-kun.

<table>
<tr><td align="center"><img src="docs/screenshots/library.png" width="240" alt="Library with &quot;Continue playing&quot; and the jump index"><br><sub>Library with "Continue playing" and the jump index</sub></td><td align="center"><img src="docs/screenshots/by_phone.png" width="240" alt="&quot;By phone&quot; tab, grouped by handset generation"><br><sub>"By phone" tab, grouped by handset generation</sub></td><td align="center"><img src="docs/screenshots/import.png" width="240" alt="Folder browser for importing"><br><sub>Folder browser for importing</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/controls.png" width="240" alt="Controls settings"><br><sub>Controls settings</sub></td><td align="center"><img src="docs/screenshots/storage.png" width="240" alt="Storage usage per game"><br><sub>Storage usage per game</sub></td><td align="center"><img src="docs/screenshots/settings.png" width="240" alt="Settings by category"><br><sub>Settings by category</sub></td></tr>
</table>

**Control schemes**

<table>
<tr><td align="center"><img src="docs/screenshots/game_skin.png" width="240" alt="Phone skin"><br><sub>Phone skin</sub></td><td align="center"><img src="docs/screenshots/game_classic.png" width="240" alt="Classic phone"><br><sub>Classic phone</sub></td><td align="center"><img src="docs/screenshots/game_console.png" width="240" alt="Console"><br><sub>Console</sub></td></tr>
</table>

<table>
<tr><td align="center"><img src="docs/screenshots/game_skin_land.png" width="400" alt="Phone skin, landscape"><br><sub>Phone skin, landscape</sub></td><td align="center"><img src="docs/screenshots/game_classic_land.png" width="400" alt="Classic phone, landscape"><br><sub>Classic phone, landscape</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/game_console_land.png" width="400" alt="Console, landscape, translucent Keitai buttons"><br><sub>Console, landscape, translucent Keitai buttons</sub></td><td align="center"><img src="docs/screenshots/library_land.png" width="400" alt="Library, landscape"><br><sub>Library, landscape</sub></td></tr>
</table>

<table>
<tr><td align="center"><img src="docs/screenshots/lcd_filter.png" width="240" alt="&quot;Phone LCD&quot; filter, close-up"><br><sub>"Phone LCD" filter, close-up</sub></td><td align="center"><img src="docs/screenshots/game_menu.png" width="240" alt="In-game emulator menu"><br><sub>In-game emulator menu</sub></td></tr>
</table>

## What this fork adds

Everything below exists only in this fork; it is not part of the official app. Each item was
tried locally on one phone, as described above.

**Look and settings**
- One consistent look across the whole app, taken from the library: every screen and dialog follows the chosen theme (including a dark version for Flow Midnight).
- Redesigned Settings with categories (Display, Controls, Theme, System, Storage), switches, sliders and bottom-sheet pickers, designed to be used with a D-pad too. Changes save when you leave.
- Theme screen with a live preview of each theme.

**Controls**
- Control schemes: *Phone skin* (the original handset casing, default), *Classic phone* (a roomier keypad) and *Console*, each laid out for portrait and landscape.
- Make your own schemes: in the button editor you can move and resize the D-pad, number keys, soft keys and the game screen itself. Each orientation keeps its own layout. Pick a scheme per game from the in-game menu, or set a default, rename and delete them in Settings.
- Gamepad buttons (Console scheme): the scheme starts with the switch button and a Select button. Add more free round buttons in the editor and give each one a phone key, such as 0 or Select, for the keys a game uses most. A switch button swaps between these buttons and the full keypad, for menus and name entry. While the buttons show, the D-pad has no centre key, so Select is a button of its own. In the editor, *Gamepad/Keypad* places each set on its own and *Rotate* shows the other orientation without turning the phone.
- Physical controllers: keys without an assignment in Key mapping use defaults: D-pad and stick move, A is Select, B is Clear, Start is the left soft key and Select the right one. With *Landscape controls* on, the controller D-pad turns like the on-screen one.
- Landscape controls: a per-game switch in the in-game menu for games played with the phone sideways (such as Ridge Racers). The screen is drawn sideways and the D-pad turns with it.
- The SOFT1/SOFT2 buttons show the captions the game sets (for example "Menu" or "Exit"), like the label strip of a real handset. The most common Japanese captions (such as 終了 or 戻る) are shown in the app's language; this can be turned off in Settings → Controls.
- On-screen buttons in the style of a Japanese flip phone ("Keitai"): pearl keys with relief that sink when pressed, letters under the digits, and a round D-pad. There is also a translucent version, and the original look is still available, in Settings → Controls → Button style.
- Round touch D-pad with diagonals, adjustable button opacity, and an option to hide the landscape D-pad when unused.

**Screen**
- Automatic orientation that rotates with the device (respecting the system rotation lock); reverse portrait and reverse landscape now work.
- Immersive mode that hides the system bars.
- Screenshot button in the in-game menu.
- "Phone LCD" filter: the look of a period handset screen, with a pixel grid that follows the game's resolution, RGB subpixels and the colours of those panels.

**Importing and library**
- A full-screen folder browser: shortcuts to internal storage, SD card, Downloads and the last import folder; a tappable path; folders show how many games they hold; Back goes up one folder.
- Importing a folder finds games in all its subfolders, shows a live count and ends with a summary of what was imported, skipped or failed.
- Library tabs: Recent, Favorites, All and By phone, with a "Continue playing" row and a jump index on the right edge (A–Z, kana, kanji, or handset series). On a controller, L1/R1 are meant to change tab and L2/R2 to jump between sections (not yet tried with a real controller).
- "By phone" groups games by handset generation (DoJa 1 / 503i … DoJa 5.1 / 905i-906i, i-appli Star), detected from each game's data or the folder it came from, or set by hand.
- Built for large libraries (tried with about 3,500 games): the library loads only what is on screen, remembers what it already read, and reopens without reading everything again.
- Games from different collections with the same file name are all kept on import.
- Game names in English or romaji: games from Keitai Archive's "Fully-Working i-Appli" collection get the archive's own titles (with the version, such as "Patched" or "F-09C Version"); other Japanese names get their kana romanized. Search finds games by any of these names.
- Favorites, play time, sorting options and home-screen shortcuts.

**Storage**
- Storage usage screen: space per game (game, save, cache, SD data), leftover folders and actions to free space.
- Smaller footprint: the debug log is capped, save backups are compressed, temporary files are cleaned up, and an unused compiler library was removed (the APK is about 40% smaller).

**Game compatibility**
- More i-appli Star games start: about 40 missing Star classes and methods were added (timers, 3D math, file access, mail, picture folder, exceptions), and Bluetooth reports itself as unavailable instead of stopping the game. Taisen Puzzle Bobble, Dokodemo Chocobo 2, Famista Wireless and Power Smash were tried and reach their title or first screen.
- Two 3D fixes: point sprites get room for all their values (Puzzle Bobble's launcher), and inverting a matrix that has no inverse no longer stops the game (Katamari Damacy Mobile now loads its levels).
- Brings in the newer openDoJa engine work (up to openDoJa 0.2.6): the reworked MLD/FueTrek sound engine (music such as Katamari's sounds closer to the handsets), the Eruption 3D engine (Sonic Golf DX 3D now plays), and many more i-appli Star classes. Parts that only make sense on a computer, or that would move existing saves, were left out.
- Motion sensors: games read the phone's accelerometer and gyroscope. Games that steered by moving the camera image (the 直感 "Chokkan" series, Touch DE Bowling, Ridge Racers, Kororinpa and others) follow the phone's own movement instead. Katamari Damacy Mobile was tried with tilt (one game round was completed); the camera-steered games have not been tried yet.
- i-appli Star games draw sprites with their transparency again (no black boxes in Katamari's menus), and can copy the screen into a texture for effects such as blur.
- i-appli Star touch screens: games that ask for the touch panel or pointing device get the screen taps.
- A game that closes itself returns to the library instead of leaving a black screen.

## Reporting problems with this fork

Report problems of this fork in this repository's
[Issues](https://github.com/jeiorion/Pocket_DoJa/issues), and please do **not** send them to the
original project. First check whether the same problem happens in the official app: if it does,
it belongs to the original project; if it only happens here, it belongs to this fork.

When describing a problem, include the game title, what you did, what happened, your device model
and Android version, and if possible a screenshot and the log file.

**Getting the log file:** enable logging in Settings, open the game that fails, then disable
logging. The log is saved in `Android/data/com.taro.pocketdoja/`.

Game compatibility lists, such as the original project's
[compatibility tracker](https://github.com/shibesan-dev/Pocket_DoJa/wiki), describe the official
app; results in this fork may differ.

## Building

Requirements: Android SDK (compileSdk 34, minSdk 24), JDK 17 or newer, and the included Gradle
wrapper.

```bash
./gradlew :app:assembleDebug
```

On Windows:

```bat
gradlew.bat :app:assembleDebug
```

Release builds need a signing configuration kept outside the project (see `app/build.gradle`).

## Project structure

- `app/` — Android application module
- `opendoja/` — OpenDoJa host/runtime (Java)
- `dexlib/` — DEX utilities
- `public/` — Themes and assets (game files are *not* distributed)
- `configs/` — Runtime configuration

## Based on

This fork is built on the work of others; all credit for the emulator itself belongs to them.

- **Pocket DoJa** by Shibesan (aka DominicTei) — the Android app this fork is based on:
  https://github.com/shibesan-dev/Pocket_DoJa
- **OpenDoJa** — the original emulator project: https://github.com/GrenderG/openDoJa
- **Wandering Hunter (流浪的猎人)** — the original Android port.
- More information and related resources: https://keitaiarchive.org/
- **Keitai Archive** — the English and romanized game titles come from the folder names of its
  "Fully-Working i-Appli" collection: https://keitaiarchive.org/

Pocket DoJa's original themes, artwork and branding belong to its developer. "Pocket DoJa" is the
name of the original project; this fork, Pocket DoJa TARO, keeps it in its name only to show what
it is based on.

## Disclaimer

This fork does not provide or distribute game files. Users are responsible for obtaining their own
files and ensuring their use complies with applicable laws and copyright. It is not affiliated with
or endorsed by NTT DOCOMO, game developers or publishers. All trademarks belong to their respective
owners.

## License

Like Pocket DoJa and OpenDoJa, this fork is distributed under the GNU GPLv3. Third-party components
remain subject to their own licenses (see `THIRD-PARTY-NOTICES.md`).
