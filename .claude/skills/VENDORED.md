# Vendored third-party skills

Copied (not symlinked) so they are pinned to a reviewed version. Each folder keeps its upstream LICENSE.

| Skills | Upstream | Commit | License |
|---|---|---|---|
| android-data-layer, android-debugging, android-dev, android-gradle-logic, android-retrofit, android-source-search, android-testing, android-ux, coil-compose, compose, datastore, gradle-build-performance, kmp-boundaries, kmp-ktor, koin, kotlin-coroutines, kotlin-flows, modularization, paging, pdf-annotations, rxjava-migration | https://github.com/rcosteira79/android-skills | fa39ae2 | MIT |
| mobile-android-design | https://github.com/wshobson/agents (plugins/ui-design) | ec7a90c | MIT |

Google's official https://github.com/android/skills is installed as a plugin instead (see .claude/settings.json).
rcosteira79's pack can't be added as a marketplace alongside it: both marketplaces are named `android-skills`.

To update: re-copy the folders from upstream, review the diff, and bump the commit here.
