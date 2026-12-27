# Gamerstay Assistant

The plugin is now **Gamerstay Assistant**, named for the Gamerstay group. Its mascot is a friendly little iron helmet with warm gold eyes, silver-blue metal and a teal plume. The name appears in RuneLite's plugin list, sidebar tooltip, messages and launcher.

The sidebar loads `src/main/resources/com/ironassistant/gamerstay-icon.png` and scales it to 24 × 24 using RuneLite's image utilities. The transparent source is included for future artwork use. Actual 24 px rendering was inspected on the dark sidebar background.

Run `java tools/BuildIcons.java` with JDK 11 from the project root to rebuild both the 48 px listing icon and the matching in-client resource from `tools/helmet-source.png`. The large source stays outside the runtime JAR.

Java package/class names and the `ironassistant` config keys retain their identities. RC6 retains `gamerstay-companion` for RuneLite's plugin data directory and Hub manifest so existing characters keep their data. The repository URL is unchanged. See README.md for importing selected preferences from the older `iron-assistant` folder.

## Icon provenance

Generated for this project using the built-in image-generation tool in **generation** mode, with a transparent background and no reference images. No model was explicitly selected. No third-party logo was supplied.

Original prompt (before the RC6 rename):

> Use case: logo-brand. Create a single cute sidebar icon for a RuneLite group Ironman helper plugin named Gamerstay Companion. A friendly tiny iron knight helmet mascot, front facing, with two bright warm eyes and a cheerful simple expression in the dark visor, rounded chunky silhouette and a small teal plume. Clean charming game UI illustration, bold charcoal outlines, silver-blue metal with restrained warm gold accents, very few large flat shapes, designed to remain recognizable at 24 by 24 pixels. Centered square composition, mascot fills most of the canvas with a small even transparent margin. No text, no letters, no background, no shadow outside the silhouette, no additional objects, no fine detail. Genuine transparent background. Deliver one finished icon, not a sheet or mockup.
