# RuneLite compatibility

The development launcher uses `latest.release`. The v0.30.0-RC1 local compatibility target is RuneLite **1.13.10**, JDK **11** and Gradle **8.10**. [Build checks](CONTRIBUTING.md) exercise the plugin loader, sidebar and resources headlessly. Live account behavior and Windows launcher startup need separate checks.

## Keeping startup independent

RuneLite 1.13.0 rejected a direct dependency on Time Tracking because it did not expose a public module. Gamerstay reads stored patch data without requesting that plugin's instance or injector. Time Tracking records visits and controls its own notification settings. Gamerstay shows the bell read-only. The bundled crop and patch model needs periodic updates; unknown patch data stays unknown.

## Source and license

The data/model and adapted farming panel in `src/main/java/com/ironassistant/routines/stored/` derive from RuneLite's BSD-2-Clause Time Tracking code. Each source file retains its original copyright and redistribution notice. The reader includes only prediction and summary logic; recording, notification services and plugin injection are excluded.

Authoritative snapshot: `net.runelite:client:1.13.0` source JAR:
https://repo.runelite.net/net/runelite/client/1.13.0/client-1.13.0-sources.jar

Source JAR SHA-256: `6e31503f03646dd5cf5401318ff2e986e6da3a56abbe9f1ed8420cd7af6ca2d4`

Original source directory:
https://github.com/runelite/runelite/tree/runelite-parent-1.13.0/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/farming
