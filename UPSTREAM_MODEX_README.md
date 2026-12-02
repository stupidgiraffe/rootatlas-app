<div align="center">

<img src="brand/modex_icon_512.png" width="112" alt="" />

# Modex

### Modules. Rooted. Better.

Every Magisk, Zygisk, LSPosed and KernelSU module, from every repo, in one catalog.<br/>
Search it, install straight from the app, and get told when a new version lands — **daily, weekly or monthly**.

[![Download the APK](https://img.shields.io/github/v/release/NikhilKain/Modex?style=for-the-badge&logo=android&logoColor=white&label=download&color=4ade6a)](../../releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/NikhilKain/Modex/build.yml?branch=main&style=for-the-badge&logo=githubactions&logoColor=white&label=build)](../../actions/workflows/build.yml)
[![Buy me a coffee](https://img.shields.io/badge/buy%20me%20a%20coffee-ff5f5f?style=for-the-badge&logo=gumroad&logoColor=white)](https://narzo7.gumroad.com/l/nhlevz)
[![License](https://img.shields.io/badge/license-Apache%202.0-4ade6a?style=for-the-badge)](LICENSE)

<sub>Android 8.0+ · Kotlin · Compose · Liquid Glass or Material 3 Expressive · no account, no ads, no tracking</sub>

</div>

---

## Look at it

<div align="center">

<img src="screenshots/01-home.jpg" width="24%" alt="Home" />
<img src="screenshots/02-browse.jpg" width="24%" alt="Browse" />
<img src="screenshots/03-detail.jpg" width="24%" alt="Module detail" />
<img src="screenshots/05-settings.jpg" width="24%" alt="Settings" />

<br/><br/>

**Two themes, one toggle.** *Liquid Glass* — an editorial layout on a wallpaper, with floating panes that
sample and bend what is behind them — or *Material 3 Expressive*, with cards, filled badges, springs and your
own wallpaper's palette.

<img src="screenshots/01-home.jpg" width="32%" alt="Liquid Glass" />
<img src="screenshots/06-expressive-skin.jpg" width="32%" alt="Material 3 Expressive" />

</div>

---

## The idea

Finding modules is still a scavenger hunt. The Alt Repo has some. Googlers Repo has others. LSPosed keeps its own index. Everything published in the last two years is a GitHub topic nobody curates. And once you've installed a dozen of them, **nothing tells you when they update** — Magisk checks its own modules, not the ones you found on a forum.

Modex does both halves:

> **Scrape every source into one catalog. Then watch the ones you keep.**

---

## Install

**[Download the latest APK →](../../releases/latest)**

Open that page on your phone, tap the `.apk`, and allow "install unknown apps" when prompted. There is no Play listing.

Root is **optional**. Without it Modex is a catalog and a watchlist; with it, it also reads what you actually have installed and compares against that.

---

## What it does

### One catalog, many sources

| Source | Format | What it carries |
|---|---|---|
| **Magisk Modules Alt Repo** | Alt Repo | The community continuation of the original repo. Every module is a reviewed submission. |
| **Googlers Repo** | MMRL | Full version history and changelogs for everything it lists. |
| **LSPosed Repository** | LSPosed | The official Xposed module index. Modules install as APKs. |
| **GitHub topics** | GitHub | `magisk-module`, `lsposed-module`, `zygisk-module`, `kernelsu` — the uncurated long tail, off by default. |
| **Your own repos** | MMRL | Paste any MMRL-format `modules.json` URL. |

Sources are **scraped concurrently but isolated**. One repo being down, rate-limited or newly incompatible costs exactly that repo — the rest of the catalog still lands, and the Sources screen says which one broke and why. Half of these are community-run and something is always broken, so this is the single most important property in the app.

A source that fails keeps whatever it contributed last time. Dropping it would make a flaky connection look like modules being deleted.

### Installing

With root granted, Modex installs modules itself. It detects which manager owns `/data/adb/modules` — **Magisk**, **KernelSU** or **APatch** — and shells out to that manager's own installer, streaming its stdout into a console sheet.

That output is the point. Module installers print their compatibility checks and their reasons for refusing, and a spinner-and-verdict UI throws all of it away. Rebooting afterwards is offered, never automatic.

Without root, the same button downloads the zip and stops there. Modex never writes to the modules directory itself.

### The update checker

Set it to **Manual, Daily, Weekly or Monthly**. It runs through WorkManager, so it survives reboots, respects Doze, and can be held to Wi-Fi and to charging.

What it compares against, in descending order of authority:

| | |
|---|---|
| **`updateJson`** | The endpoint Magisk itself polls, declared by the module author in `module.prop`. If a module publishes one, it is the truth. |
| **The catalog** | What the repo last indexed. Used when there's no `updateJson`, or fetching it failed. |
| **Your device** | With root granted, the installed `versionCode` read from `/data/adb/modules`. Without root, the version a module was at when you starred it. |

Versions compare on `versionCode`, because that's the field Magisk orders by. Where it's missing or obviously unmaintained — a great many modules ship `versionCode=1` forever — it falls back to a numeric reading of the version string, which catches the very common case of an author who bumps `version` and forgets the code.

Findings arrive as **one** notification listing everything, not one per module. A monthly check that turns up fifteen updates shouldn't produce fifteen notifications.

### Everything else

- **Search** across name, id, author and description — over the resident catalog, so it works offline
- **Filter** by family and curation, sort by recency, stars, name or author
- **Duplicate collapsing** — the same module in four repos is one row that says so, and links the newest build
- **Version history** with changelogs and per-version download, where the source publishes it
- **Downloads** through the system download manager, named `Module-v1.2.3.zip` rather than `module.zip`
- **Installed modules** read from `/data/adb/modules`, enabled and disabled alike, when you grant root
- **In-app install and reboot** through your own root manager

---

## How the scraping works

Each source owns its dialect end to end — fetching, any second-phase enrichment, and normalising into one `Module` shape. Nothing above that layer knows what a `module.prop` is.

<details>
<summary><b>Why the Alt Repo needs two phases</b></summary>

Its index is deliberately thin:

```json
{ "id": "AdGuardDNS4Magisk", "last_update": 1702463603000,
  "prop_url": ".../module.prop", "stars": 43, "zip_url": ".../main.zip" }
```

Everything a user actually reads — name, version, author, description — lives in the linked `module.prop`. So one index fetch is followed by a bounded fan-out (8 at a time) over a couple of hundred tiny text files.

That's only tolerable because the HTTP layer caches conditionally: the first sync pays for all of them, later syncs pay for the handful that changed.

</details>

<details>
<summary><b>How the catalog gets past GitHub's 1000-result cap</b></summary>

GitHub will not page any single search past 1000 hits, however many match. `topic:magisk-module` alone is several thousand repos, so a plain paged search sees a fraction and stops.

Each query is therefore split into star-count bands — `stars:>=1000`, `stars:300..999`, … down to `stars:0`. The bands are disjoint and exhaustive, so every matching repo lands in exactly one of them, and each gets its own 1000-result budget.

Organisation listing sidesteps the problem entirely: `/orgs/{org}/repos` has no ceiling and draws on the 60/hour core limit rather than search's 10/minute. That is why the Xposed and legacy Magisk repos are enumerated as orgs rather than searched.

</details>

<details>
<summary><b>Why the module count climbs over several refreshes</b></summary>

Ten searches a minute means a full sweep cannot fit inside one sync. Each source spends a fixed request budget, saves a cursor, and resumes mid-shard on the next run; results merge into what earlier runs found rather than replacing them.

Home reports how far along the crawl is. A GitHub token in Settings triples the budget.

</details>

<details>
<summary><b>Why GitHub modules arrive without a download</b></summary>

Resolving each repo's release asset is another request per repo. Doing it during a sync would turn one refresh into a thousand calls and exhaust the unauthenticated rate limit in seconds.

So topic-scraped modules land with a homepage and no download, and the asset is fetched on the tap that actually needs it. A personal access token in Settings raises the ceiling and is the only reason that field exists.

</details>

<details>
<summary><b>Why the parsers are deliberately lenient</b></summary>

Community indexes disagree with themselves. The Magisk update protocol documents `versionCode` as an integer, but plenty of modules publish `"27"`. Timestamps arrive as seconds, milliseconds, or floating-point seconds. The LSPosed index has moved its release data between `latestRelease` and `releases[0]` and its star count between a bare int and a `{ totalCount }` object.

Every accessor degrades to null instead of throwing, and the LSPosed parser reads positionally — trying each spelling that has existed. One malformed entry costs one module rather than the whole sync, and a module that loses its version to a schema change still shows up and still links to its release page.

</details>

---

## Screenshots

<div align="center">
<sub>Home · Catalog · Module detail · Updates</sub><br/>
<i>Material You palette shown; the app takes its colours from your wallpaper.</i>
</div>

---

## Architecture

```
app/src/main/java/com/vythera/modex/
├── core/
│   ├── net/Http.kt             OkHttp, conditional-GET cache, streaming download
│   ├── root/RootAccess.kt      su shell: read modules, install, reboot
│   ├── root/RootManager.kt     Magisk / KernelSU / APatch, and their commands
│   └── util/Json.kt            lenient accessors for disagreeing schemas
├── data/
│   ├── source/                 one file per repo dialect, behind ModuleSource
│   │                           incl. sharded GitHub search and org enumeration
│   ├── repo/CatalogRepository  concurrent, failure-isolated sync + merge
│   ├── local/CatalogCache.kt   the catalog as one atomically-written JSON file
│   └── local/ModexStore.kt     DataStore: settings, watchlist, update records
├── domain/
│   ├── UpdateChecker.kt        updateJson → catalog → baseline, in that order
│   └── CatalogQuery.kt         filter, sort, collapse duplicates
├── install/                    download, hand to the root manager, stream output
├── work/                       WorkManager schedule, worker, notifications
└── ui/
    ├── theme/                  expressive colour, type, shape, motion
    ├── components/             generated module art, expressive controls
    └── screens/                home, browse, detail, updates, sources,
                                settings, about
```

**Notes**

- **Material 3 Expressive throughout** — `MaterialExpressiveTheme` on the expressive motion scheme, so components move on springs. Real `ButtonGroup`, `ToggleButton`, `LoadingIndicator`, `LinearWavyProgressIndicator` and `MaterialShapes` rather than lookalikes. Requires material3 `1.5.0-alpha24`, pinned above the Compose BOM because the BOM's `1.4.0` doesn't ship that API.
- **Material You by default** — the interface takes its palette from your wallpaper. Module family accents stay fixed so a Zygisk module is recognisable whatever the wallpaper is doing. Android 11 and below fall back to a green scheme drawn from the app mark.
- **Module artwork is generated at draw time.** Repo icons are absent or inconsistent across every source, so shape, gradient, motif and monogram all fall out of a stable hash of the module id. No image loader in the dependency list, no grey placeholders, and the catalog renders instantly and offline.
- **The catalog lives in one JSON file**, written to a temp file and renamed into place — a sync killed halfway leaves the previous catalog intact rather than a truncated one.
- Single module, no annotation processors, no DI framework — a twelve-line service locator, so there's no codegen step.

---

## Build

```bash
git clone https://github.com/NikhilKain/Modex.git
cd Modex
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Requires JDK 21; everything else the wrapper fetches.

CI builds the debug APK on every push and uploads it as a run artifact, along with a condensed build report.

Launcher icons are generated from `logo.png` rather than hand-exported:

```bash
pip install Pillow && python3 tools/generate_icons.py
```

That produces the adaptive foreground (feathered into a background painted the logo's own near-black), the Android 13+ themed-icon monochrome layer, legacy round and square icons, and the padded status-bar glyph — at every density.

---

## Tests

```bash
./gradlew testDebugUnitTest
```

The tests target the failures that produce a plausible *wrong* answer rather than an obvious crash: a `module.prop` value containing `=` being truncated, a quoted `versionCode` being dropped so an update never fires, seconds-vs-milliseconds timestamps putting modules in 1970, version strings that sort backwards, and kind inference picking "Magisk" for a Zygisk module whose blurb mentions both.

---

## Support

Modex is free, has no ads and tracks nothing. If it saved you trawling four repos by hand:

<div align="center">

### [☕ Buy me a coffee](https://narzo7.gumroad.com/l/nhlevz)

</div>

There's the same button in the app under **Settings**. Every contribution genuinely helps. ❤️

## Privacy

No account, no analytics, no ad SDK, no location access. Your watchlist, settings and cached catalog never leave the device.

Modex talks to the module repositories you enable and nothing else. A GitHub token, if you add one, is stored on the device and sent only to `api.github.com`.

**What root is used for.** Root is optional, and nothing asks for it until you do something that needs it — opening a module to read about it never triggers an su prompt.

Granted, Modex does exactly two things with it:

- **Reads `/data/adb/modules`** to see what you actually have installed, so updates compare against that rather than against the version a module was at when you starred it.
- **Installs modules through your own root manager.** It detects which of Magisk, KernelSU or APatch owns the modules directory and shells out to *that manager's* installer, streaming its own output into a console sheet so you can see why something refused.

Modex never writes to the modules directory itself, never enables, disables or removes anything behind your back, and holds no persistent root shell. Rebooting is always a separate, explicit tap.

Without root it is a catalogue and a watchlist: modules download to your Downloads folder and you install them yourself.

**Modules run as root. Only install ones you trust, from authors you trust — and keep a way to recover your device.**

## Roadmap

- README rendering in the module detail screen
- Enable, disable and remove installed modules, not just install them
- Per-module update channels, so a beta track can be watched separately

## License

Modex is licensed under the **[Apache License 2.0](LICENSE)**. You may use, modify and redistribute it, including commercially, provided you keep the copyright and license notices and state what you changed. It also grants an explicit patent licence, and comes with no warranty.

Modex is not affiliated with Magisk, LSPosed, KernelSU or APatch. The modules it indexes belong to their own authors and carry their own licences — Modex catalogues them, it does not redistribute them.

---

<div align="center">
<sub>Built by Vythera · Apache 2.0</sub>
</div>
