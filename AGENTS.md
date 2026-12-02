# Agent instructions — RootAtlas Android App

**This repository is ONLY the standalone Android app.**

**READ PRODUCT_ACCEPTANCE.md before implementation. A passing CI build does not count as a usable product. Rebranding, live discovery and on-device UI testing are mandatory release gates.**

## Hard project boundary

- Write Android app code, issues, CI, docs, and releases ONLY in **stupidgiraffe/rootatlas-app**.
- **stupidgiraffe/rootatlas** is a **separate, previously existing root-module catalog/index project**. Do not modify, branch, push, open PRs against, build in, or add dependencies on that repository.
- A prior attempt erroneously used a rootatlas-android branch inside the catalog repository. That branch was deleted after source migration. Never recreate it.
- Never conflate the Android app's product goals with the catalog/index's preexisting roadmap.
- The Android app can ingest upstream third-party sources independently. It must not automatically consume or modify the user's separate RootAtlas index as if they were a shared architecture.

## Product

RootAtlas App is a general-public Android root-module discovery app derived from Apache-2.0 Modex source. Retain accurate upstream notices and license. Its application ID must be distinct from the original Modex so it can install alongside it.

Top priorities, in order:

1. Reliable **searchable Favorites**, separate from update watching, using stable identity and persisted snapshots. Do not assume that the original Modex application's private data can be accessed.
2. Helpful, real, populated browsing categories and framework filters, while preserving Curated/Most-starred/Recently-updated.
3. Broader source discovery beyond GitHub, preserving unusual repositories, forks, and alternative projects.
4. Clear module descriptions and honest artifact types (installable module ZIP, APK, related utility, repository, unknown).

Do not add offline-first architecture, mandatory account infrastructure, Obtainium features, Sharp/temporary-root-specific behavior, aggressive duplicate elimination, or unrelated personal project dependencies.

## Development contract

- GitHub Actions builds the debug APK. Do not require large Android SDK or Gradle caches on the user's phone.
- The Android Gradle project is at the **root of this repository**. It uses app/, gradle/, gradlew, build.gradle.kts, settings.gradle.kts.
- Before editing, verify the GitHub repository identifier is exactly **stupidgiraffe/rootatlas-app**. If it is different, STOP.
- Verify published versions and compatibility for Gradle/Kotlin/Compose/Android dependencies rather than guessing future versions.
- Tests, CI logs and produced artifacts are the only grounds for declaring a successful build.
- Do not install root modules, modify root configuration, reboot a user device, or alter the installed original Modex while doing ordinary app development.
- Commit focused milestones and maintain a concise record of blockers.

## Baseline state (2026-12-02)

Android source and Favorites work were safely migrated from a mistakenly-created branch of the separate catalog repository. The transfer was verified. Existing CI in .github/workflows/android.yml has passed Android SDK setup, but Android debug APK has NOT passed: run 46960700320 failed resolving Kotlin Compose Gradle plugin version 2.4.10. Treat this as a current build blocker, not a completed deliverable. Recheck CI for more recent runs before acting.

The separate Plane design project is RATL, work item RATL-1. Read only if available. This document and the user's explicit instructions are the binding separation contract.