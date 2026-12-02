# RootAtlas App — Recovery Brief and Release Gates

Status: 2026-12-02. This supersedes treating a passing Gradle build as product completion. The first APK was functionally and visually rejected by the user.

## Non-negotiable repository isolation

ONLY modify https://github.com/stupidgiraffe/rootatlas-app (Android app). NEVER edit, branch, commit to, or depend upon https://github.com/stupidgiraffe/rootatlas (separate preexisting root-module catalog). Consult AGENTS.md.

## Verified first-build failures

- On the installed debug APK, launcher and Home still look exactly like Modex: Home header says "Modex"; eyebrow says "MODULES. ROOTED. BETTER."; the original Modex green palette, wallpaper_dark.jpg, wallpaper_light.jpg, app glyph/notification art, and Liquid Glass presentation remain. The user correctly considers this a failed rebrand.
- On-device Agent VScreen showed only 1.4k previously indexed modules, GitHub crawl about 14%, and tapping Refresh appeared to do nothing useful.
- Root device logcat showed repeated CatalogRepository failures across GitHub sources: IllegalArgumentException: Unexpected char 0x0a at 47 in Authorization value, thrown by OkHttp from Http.get at line 69. A saved GitHub auth token includes an embedded line break. That was never exercised by CI. Do not expose or log the token's content.
- In GitHubRepos.kt, authHeaders used the raw token and parseRepo discarded forks. Initial direct source fixes already committed: strip whitespace in auth header construction and token storage, preserve forks, add DiscoveryReliabilityTest. Check latest CI before proceeding. The malformed token may still be invalid after stripping; 401 must not silently exhaust every shard.
- GitHubSearchSource currently skips shards on non-OK statuses and can produce misleading crawl completion. Fix this with honest error reporting and retryability, not just a generic toast.
- BuiltInSources includes legacy source URLs. Verify real reachable endpoints and schemas (Magisk Alt Repo now also publishes json-v2 at magisk-modules-alt-repo.github.io/json-v2/json/modules.json; official LSPosed at modules.lsposed.org; KernelSU Modules at modules.kernelsu.org); add verified adapters, do not blindly repoint legacy parsers to incompatible schemas.

## Product direction — distinctly RootAtlas

RootAtlas should be a coherent public Android explorer for modules, utilities, and unusual root projects. Do NOT make an indistinguishable Modex clone. Reuse the Kotlin/Compose data/core architecture where useful, but redesign its presentation and identity.

Visual direction: precision exploration/atlas field guide; legible, information-dense without crowding. Base palette deep midnight/navy (#0D1325), bright periwinkle (#818CF8), soft cyan (#6CD7D2), occasional warm amber (#F6B76C); light mode cool ivory (#F7F8FC) with crisp ink typography. These are starting directions; tune for contrast, accessibility, and quality. Avoid Modex's green wallpaper/glass treatment.

**Required rebrand:**
- New original adaptive launcher mark (vector drawable is fine): recognizable compass/navigation ring or orbital atlas symbol, distinct in shape and palette from Modex; correct adaptive and monochrome variants.
- Change all user-facing Modex mastheads, eyebrow/tagline, splash, titles, navigation/notification art and icons, default backgrounds, color scheme, app name, deep-link branding and empty states. Preserve original author attribution in license/About; do not misrepresent lineage. No original Modex wallpaper or duplicated logo.
- Redesign Home as a functional discovery launchpad: RootAtlas mark/title, search as primary action, recent/candidate/source status, meaningful sections, visible new or noteworthy projects; not just cloned shelves.
- Redesign Browse and Details to emphasize readable descriptions, source and purpose, practical filters, and labels (confirmed module ZIP, LSPosed APK, source repository, related utility, unknown). Don't fabricate compatibility or installation safety.
- Preserve and polish Favorites, with actual search and import/export. Make it visually integrated.
- Navigational hierarchy must hold on small screens. Avoid overflow, clipped/overlapping components, illegible light/dark controls, flaky scroll and duplicate animations.

## Functional acceptance: discovery MUST work

- Clean install with **no GitHub token**: public feeds visibly populate the catalog; at least one confirmed live source must succeed, with verified nonzero listings. Crawl progress honest about search rate limits.
- Saved malformed token with embedded newline: sanitization prevents OkHttp header exception; test it.
- Revoked/invalid token: show useful nonsecret error and retry public GitHub discovery anonymously with appropriate request caps, or explicitly disable only that provider while others succeed. Never mark failed shards as complete, never silently hide failures.
- Tap Refresh: observable progress, ending in updated counts/statuses/errors; demonstrate via device logs and UI, not merely a success toast.
- Per-source status should distinguish not fetched, loaded, rate limited, unauthorized, failed, empty, completed; stale cached data should not be mislabeled as freshly loaded.
- Keep forks, mirrors and interesting alternative repositories visible with accurate provenance; do not suggest random source ZIPs are installable.
- Real purpose and framework categories: every category visible in nav must be populated using available tags or explicitly state why there is no data.
- No mandatory account, required paid backend, offline-first project, or specific root-device assumptions.

## Correct sequence and gates

1. Verify current repo and CI at app repository only. Audit data flow and installed application failure before editing.
2. Repair discovery/auth and first-run loading, add automated tests and verify live working sources. A CI-only test is not enough.
3. Establish complete brand design (new icon, colors, backgrounds, typography, navigation, Home/Browse/Details/Sources/Favorites), without wholesale rewrite of domain model.
4. Add meaningful categories, discoverability, metadata and download classification to match existing roadmap.
5. Build using GitHub Actions, download test APK artifact, update/install on rooted phone ONLY if permitted; test visually using **Agent VScreen** without taking user's main screen. Never use Cousin Unchi to manipulate the GUI directly; its shell role is fine.
6. Use Agent VScreen to run an acceptance tour: launch, search, Browse, category tabs, Favorites, Sources, tap Refresh, watch counts/errors, view 2 module details, inspect light/dark if relevant, ensure new launcher icon is distinct. Capture screenshots and inspect logcat. Fix and repeat until healthy.
7. Preserve tiny on-device workspace; builds on GitHub Actions. Don't modify installed original Modex, root modules, root settings or reboot.
8. Do NOT say "finished" because CI went green. Report verified features and remaining defects. Only deliver APK as acceptable when tested on a real device.

**Product acceptance is mandatory.** First debug APK passing CI without a unique icon, a functional sync, meaningful categories, and real visual QA is NOT an MVP.
