# Development and verification

Use JDK 11. Keep `ironassistant` configuration keys and the `gamerstay-companion` internal name stable; players already have saved profiles. Runtime code belongs in `src/main/java`, distributable files in `src/main/resources`. Keep catalogue facts in the bundled JSON and decision logic in Java. See [attribution](THIRD-PARTY.md) and [icon source](BRANDING.md).

## Before proposing a change

1. Run `python3 tools/check-hub-readiness.py`. It checks plugin metadata, catalogue references and ranges, licensing files, pinned wrapper checksums and selected API regressions. It is not a full code audit.
2. Run `./gradlew clean check -PruneLiteVersion=1.13.10` and `./gradlew clean check` (latest release). On Windows use `gradlew.bat`. The packaged test classpath contains the candidate JAR in place of the loose production classes. RuneLite's plugin loader, dependency injection and sidebar are real; client services and game state are test doubles.
3. Run `./gradlew checkCombatWindow` (on Linux CI: `xvfb-run -a ./gradlew checkCombatWindow`). The replay uses the packaged JAR and changes XP, the assignment count, and remaining casts for 24 frames each on Slayer and Gear & routes. It checks intermediate scroll events, the position of a visible control and its identity. On machines without a display it paints offscreen. This does not exercise a game server or a GPU.
4. Launch with `./gradlew run` for a live check. Record client version, where you clicked, expected and actual results. Remove private account details. Do not attach credentials, bank files or full client logs.

## Review size

Run `python3 -m pip install tiktoken==0.14.0` in a Python virtual environment and then `python3 tools/check-review-size.py`. The first run downloads the tokenizer vocabulary; counting runs locally. This is a development tool only, independent of the plugin and Gradle.

GitHub Actions reports an estimate for all Java files under `src/main/java`, using `o200k_base` after removing comments. The project budget of 195,000 tokens leaves a margin below the [200,000-token limit in RuneLite’s comment](https://github.com/runelite/plugin-hub/pull/23272#issuecomment-8128977405). The estimate excludes tests, resources and documentation. RuneLite determines its own count and review outcome.

## Solo regression checks

Run `./gradlew checkPackagedPlugin --tests '*AccountSidebarTest'` to render Plan, Slayer and Gear to `build/reports/account-previews/` at widths of 225 and 340 pixels. Use `gradlew.bat` on Windows. The test uses one real sidebar, four simulated profiles and the production quest, recommendation and gear services. It switches back to the first character, checks the visible task IDs, filters, weapon goals, scroll positions and wrapped text, and, together with SlayerLootPanelTest, writes 28 PNGs. These are offscreen renders, not screenshots of live accounts.

Run the normal check task above. The three-character test in PlanningAccountLifecycleTest uses real temporary profile files, login callbacks and the production recommendation engine. PlanScrollRefreshTest exercises the Swing sidebar; ProfitServiceTest and ProfitPanelTest cover reconnects, recovering unreadable data and account isolation. These also run against the packaged JAR. See [release review](RELEASE-REVIEW.md) for limits and a short live test.

Run `./gradlew checkPackagedPlugin --tests '*SlayerLootPanelTest'` to render Live, Task loot and Gear & routes at 225 and 340 pixels in the same preview directory. The simulated Bloodveld assignment includes an unpriced drop and checks scroll position when returning to Live. The Brine rat assignment checks its route and loot.

## Local Plugin Hub build

From a **clean local Git commit** on Linux with JDK 11 on PATH, git, Python 3, curl, tar and zstd, run:

```sh
python3 tools/hub/verify.py
```

This downloads the official [packager v6](https://github.com/runelite/plugin-hub-tooling/releases/tag/v6) and pinned [Hub inputs](https://github.com/runelite/plugin-hub/tree/1f21c3691e4c30769d688794e6992e77d7fbc00d). It verifies the inputs, records the RuneLite API, and builds a local clone of HEAD. A temporary Git marker supplies the expected name and local commit. Its URL is a dummy; it is never fetched. The local adapter calls the official packager's strict standard build, inspects the produced JAR, and runs the startup, scrolling, account switching, Profit, mixed farming, farming overlay and combat replay checks against that file. Output is under `build/hub/<commit>/`. Nothing is uploaded. A ZIP alone has no Git history: commit the clean repository contents locally first.

This exercises packaging, not GitHub access or a RuneLite review. For a future release, recheck the [Hub workflow](https://github.com/runelite/plugin-hub/blob/master/.github/workflows/build.yml), client version and verification metadata before updating pins. Review the [submission guide](https://github.com/runelite/plugin-hub#submitting-a-plugin) and [feature policy](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features). Submit only a manifest pointing to the public repository and exact tested commit. Never submit a local test marker or compiled JAR.
