# Jagex Account login for local development

The Gradle `run` task starts RuneLite in developer mode. In the Windows test ZIP, the batch launcher runs the same task.

1. In RuneLite's sidebar open the Jagex authentication panel. Choose **Add Jagex Account**.
2. Complete the official sign-in window, choose your character in RuneLite and click **Play Now**.
3. On subsequent launches choose your character in that panel, then play.

If you followed older instructions that enabled writing login credentials, remove that old launcher argument. RuneLite recommends removing the old `.runelite/credentials.properties` file if present. Never post this file or copy it into the project.

[Current RuneLite guide](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts)
