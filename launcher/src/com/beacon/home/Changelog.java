package com.beacon.home;

/**
 * beacon's major revisions, newest first, for the changelog in Menu > Updates & downloads. Each has a one-line
 * summary (shown on the row) and its main changes (shown when the row is opened), with an optional picture from
 * assets/changelog/. Add new revisions at the top.
 */
final class Changelog {
    static final class Entry {
        final String title, date, summary, image;
        final int[] icons;
        final String[] changes;

        Entry(String title, String date, String summary, String image, Object... iconTextPairs) {
            this.title = title;
            this.date = date;
            this.summary = summary;
            this.image = image;
            icons = new int[iconTextPairs.length / 2];
            changes = new String[iconTextPairs.length / 2];
            for (int i = 0; i < icons.length; i++) {
                icons[i] = (Integer) iconTextPairs[i * 2];
                changes[i] = (String) iconTextPairs[i * 2 + 1];
            }
        }
    }

    static final Entry[] ENTRIES = {
            new Entry("Favourites from every country", "Nov 30", "Live TV Favourites now show every channel you've starred", null,
                    Icon.GLOBE, "Favourites list your starred channels from every country, with a small flag on the ones from other countries",
                    Icon.CHECK, "Language and source filters no longer hide favourites; picking a language or source from Favourites switches back to all channels",
                    Icon.PLAY, "The Live TV app works the same way"),
            new Entry("Continue watching on wake", "Nov 30", "Continue watching catches up as soon as the TV wakes", null,
                    Icon.PLAY, "Watched half a film on another TV? When this one wakes, beacon asks Nuvio Beacon for your latest progress straight away, without opening Nuvio",
                    Icon.WIFI, "It waits for the internet to come back first, so the check doesn't fail while Wi-Fi reconnects",
                    Icon.CHECK, "Nothing runs in the background while the TV sleeps"),
            new Entry("Your Nuvio collections on Home", "Nov 30", "Show one of your Nuvio collections in place of the streaming services", null,
                    Icon.EYE, "System > Streaming row: Off, Streaming services, or Choose a collection",
                    Icon.NUVIO, "Choose lists the collections of your current Nuvio Beacon profile, fresh from your Nuvio account",
                    Icon.PLAY, "Select a folder to open it straight in Nuvio Beacon; Live TV stays first in the row",
                    Icon.CHECK, "Each profile keeps its own choice; needs the latest Nuvio Beacon"),
            new Entry("Celsius or Fahrenheit", "Nov 30", "Choose how the weather shows the temperature", null,
                    Icon.SUN, "Menu > Weather > Units switches between Fahrenheit (°F) and Celsius (°C)",
                    Icon.CHECK, "The clock and the screensaver change straight away; Fahrenheit stays the default",
                    Icon.SHIELD, "Like the rest of the weather settings, it's the same for every profile on the TV"),
            new Entry("Settings per profile", "Nov 29", "Language, look and sounds follow your Nuvio profile", null,
                    Icon.NUVIO, "Switch profiles and beacon switches to that profile's language, theme, styles, dock, streaming row and sounds",
                    Icon.CHECK, "Changes you make carry over to every profile that hasn't changed that setting itself, so several profiles of your own only need setting up once",
                    Icon.GEAR, "Once another profile changes a setting, it keeps its own; System > Profile settings > Use shared settings undoes that",
                    Icon.SHIELD, "Screensaver, weather, Reduced memory mode and updates stay the same for the whole TV"),
            new Entry("Live TV animation ending", "Nov 29", "The live dot now shrinks away at the end of the Live TV tile loop", null,
                    Icon.HDMI, "After \"live tv\" breaks up, the ring pulls back onto the red dot",
                    Icon.PLAY, "The dot then shrinks to nothing, the reverse of how it grew in, instead of fading"),
            new Entry("More languages", "Nov 29", "Nine more languages in System > Language", null,
                    Icon.GLOBE, "Português (Brasil), Français, Deutsch, Italiano, Türkçe, Polski, हिन्दी, Bahasa Indonesia and Tiếng Việt join English, Español and Русский",
                    Icon.GEAR, "beacon picks yours up from the TV, or choose one in System > Language",
                    Icon.CHECK, "Anything not translated yet shows in English"),
            new Entry("Language", "Nov 29", "beacon speaks Spanish and Russian", null,
                    Icon.GLOBE, "Menus, Home and the Live TV guide are now in English, Spanish (Español) or Russian (Русский)",
                    Icon.GEAR, "It follows your TV's language by default; System > Language picks one for beacon alone",
                    Icon.CHECK, "The change shows straight away, no restart needed",
                    Icon.SHIELD, "The Google TV recommendations option is gone: recommendations now stay off for good"),
            new Entry("Streaming services", "Nov 29", "Up to 60 titles in every row on a service page", null,
                    Icon.PLAY, "Latest, Top and Popular rows, genre pages too, now go up to 60 titles instead of 20",
                    Icon.CHECK, "The first 20 show at once; more join the end of the row as you get near it, with no button to press",
                    Icon.SPEAKER, "Your selection stays where it is and nothing beeps while the extra titles arrive",
                    Icon.APPS, "Posters load only as they come on screen, and Reduced memory mode lets go of ones far behind you"),
            new Entry("Streaming row", "Nov 29", "Live TV can be moved and hidden like the other services", null,
                    Icon.APPS, "Long-press any tile in the streaming row, Live TV included, to Rearrange it or Hide it from Home",
                    Icon.CHECK, "The tile you move stays selected while you slide it and after OK puts it down",
                    Icon.PLUS, "Hidden tiles come back from the + tile at the end of the row"),
            new Entry("Switching profiles", "Nov 29", "Home settles in one go after a profile switch", null,
                    Icon.NUVIO, "Continue watching updates once for the new profile instead of refreshing several times",
                    Icon.SPEAKER, "No more beeps while the row reloads: only your own presses make a sound",
                    Icon.CHECK, "The row flashes once, and your selection stays put while the rest of it loads"),
            new Entry("Live TV backdrop", "Nov 29", "A cleaned-up channel collage behind Live TV", null,
                    Icon.WALL, "Garbled logos in the collage are replaced with BBC, NBC, FOX and HISTORY",
                    Icon.CHECK, "Made-up poster titles are gone and the tiles line up properly",
                    Icon.PLAY, "Discovery Network and Showtime have swapped places, lined up with the grid"),
            new Entry("Rearranging the dock", "Nov 29", "The selection stays on the app you move", null,
                    Icon.APPS, "Moving an app along the dock no longer sends the selection up to the beacon menu",
                    Icon.CHECK, "After OK puts it down, the app you moved stays selected",
                    Icon.MOON, "The screensaver now says: Press OK to load content in Nuvio, Back to exit"),
            new Entry("Live TV animation", "Nov 29", "A new animation on the Live TV tile", null,
                    Icon.PLAY, "Focusing the Live TV tile now plays a short loop",
                    Icon.HDMI, "The red live dot grows in and pulse rings fire out across the tile",
                    Icon.PLAY, "\"live tv\" appears, then breaks up into static as the dot fades"),
            new Entry("Reduced memory mode", "Nov 29", "A lighter beacon for low-memory TVs", null,
                    Icon.ORBIT, "A new switch in System, off unless you turn it on",
                    Icon.WALL, "Pictures in the rows are let go while a film plays, and come back when you return",
                    Icon.HDMI, "Streaming logos load when shown instead of all being kept ready",
                    Icon.MOON, "The backdrop stays still and fewer pictures are kept in memory",
                    Icon.CHECK, "Continue watching is checked once a minute instead of every 20 seconds"),
            new Entry("Live TV", "Nov 28", "A new look for Live TV", "asset:changelog/live-tv-live-dot.jpg",
                    Icon.HDMI, "The Live TV tile shows the new icon: a red live dot inside pulse rings",
                    Icon.PLAY, "Focusing it sends the rings pulsing out from the dot",
                    Icon.HDMI, "The Live TV logo above Continue watching uses the new design too",
                    Icon.PLAY, "A fresh channel collage behind it when the Live TV tile is focused",
                    Icon.DOWNLOAD, "The Live TV app has the same icon and matching navy colours"),
            new Entry("Live TV logo", "Nov 28", "A new Live TV logo above Continue watching", null,
                    Icon.HDMI, "Focusing the Live TV tile shows the Live TV logo instead of the TV Guide one",
                    Icon.PLAY, "Streaming service logos show straight away, without the name flashing up first"),
            new Entry("Live TV updates", "Nov 28", "beacon updates the Live TV app for you", null,
                    Icon.DOWNLOAD, "Updates & downloads checks GitHub for a newer Live TV app when you open it",
                    Icon.CHECK, "The row says Update Live TV app, with both versions, when one is out",
                    Icon.PLAY, "Select it to download and install the update; otherwise it checks again"),
            new Entry("Appearance", "Nov 28", "Simpler style names", null,
                    Icon.PLAY, "Card style is now called Continue watching, with Pills, Cards and Circles",
                    Icon.APPS, "Dock style uses the same names: Pills, Cards and Circles"),
            new Entry("Continue watching", "Nov 28", "Up to date without opening Nuvio Beacon", null,
                    Icon.PLAY, "Opening Home asks Nuvio Beacon for your latest progress in the background",
                    Icon.NUVIO, "Something watched on another TV shows up here within a few seconds",
                    Icon.NEXT, "Next episodes of series you finished elsewhere appear too"),
            new Entry("Live TV tile", "Nov 28", "The original Live TV tile is back", null,
                    Icon.HDMI, "The first streaming tile is red again, with Live over TV Guide",
                    Icon.PLAY, "The TV Guide artwork still shows above Continue watching"),
            new Entry("Rearranging", "Nov 28", "A clearer hint when moving tiles", null,
                    Icon.APPS, "The Rearrange hint now sits above the dock, so every app stays in view",
                    Icon.SLIDERS, "It takes the menu colours of your surface, with the keys in your theme colour"),
            new Entry("Streaming pages", "Nov 27", "Simpler service pages with genres", null,
                    Icon.PLAY, "Every service shows Latest, Top and Popular, for movies and for series",
                    Icon.G_SCIFI, "A row of genre tiles under them, from Action to Mystery",
                    Icon.GRID4, "Each genre opens a page of that genre\u2019s movies and series on the service",
                    Icon.SLIDERS, "Movie and series rows are paired: Latest movies, then Latest series, and so on"),
            new Entry("New look", "Nov 27", "A lighthouse icon and banner", "asset:changelog/beacon-lighthouse.jpg",
                    Icon.LIGHTHOUSE, "New lighthouse icon and app banner, also on the screensaver",
                    Icon.GEAR, "Menu descriptions now list what each page contains"),
            new Entry("Nuvio Beacon", "Nov 26", "Switch Nuvio profiles from Home", "asset:changelog/nuvio-beacon.jpg",
                    Icon.NUVIO, "Nuvio Beacon: a build of Nuvio made for beacon, downloadable from this page",
                    Icon.EYE, "Profile button at the top right shows who's watching; select it to switch profiles",
                    Icon.PLAY, "Continue watching is named after the profile, like “Anthony’s continue watching”",
                    Icon.NEXT, "Switching profiles updates Continue watching straight away",
                    Icon.CHECK, "Titles open in Nuvio Beacon without asking for a profile again"),
            new Entry("Surfaces", "Nov 26", "Menus match your surface style", null,
                    Icon.SLIDERS, "Menus are solid and take their colours from Frosted glass, Smoke or Slate",
                    Icon.ORBIT, "Changing the surface restyles the open menu instantly",
                    Icon.APPS, "Larger round icons for your apps"),
            new Entry("beacon", "Nov 25", "A new name, icon and app of its own", "asset:changelog/beacon.jpg",
                    Icon.BEACON, "Renamed to beacon, with the pulse-rings icon and banner",
                    Icon.APPS, "Installs next to Horizon instead of replacing it",
                    Icon.CHECK, "Built-in updater: checks GitHub, downloads and installs new builds",
                    Icon.GEAR, "Every setting lives in the beacon menu"),
            new Entry("Sound & screensaver", "Nov", "Navigation sounds and an ambient screensaver", null,
                    Icon.SPEAKER, "Soft navigation sounds with an on/off switch and 8-step volume",
                    Icon.MOON, "Artwork screensaver for Home and for Android TV, with clock and weather",
                    Icon.PLAY, "Select a title on the screensaver to open it in Nuvio"),
            new Entry("Home screen", "Nov", "Card styles, title art and focus glow", null,
                    Icon.GRID4, "Continue watching as pills, progress rings or poster cards",
                    Icon.EYE, "Title artwork replaces plain-text titles when it can be found",
                    Icon.ORBIT, "Focus glow in your theme colour",
                    Icon.PIN, "Pin, rearrange and hide apps and streaming tiles",
                    Icon.NUVIO, "Choose which Nuvio app beacon uses"),
            new Entry("Live TV", "Nov", "A TiviMate-style guide", null,
                    Icon.WALL, "Live preview, with filters by country, category, language and source",
                    Icon.PLAY, "Full screen with channel up/down and a see-through guide",
                    Icon.CHECK, "Favourites, and the sharpest version of each stream"),
            new Entry("Horizon roots", "Nov 22", "Where beacon started", null,
                    Icon.WALL, "Started from Horizon Home Kit (MIT): an ad-free Android TV home screen",
                    Icon.SHIELD_OFF, "Ad blocking and the memory pill removed",
                    Icon.SUN, "Centred clock with the weather beside it"),
    };

    private Changelog() {}
}
