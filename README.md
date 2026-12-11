# RadioEchoes (personal Android app)

A native Android app for browsing and playing old time radio from radioechoes.com.

- Browse by genre, A-Z series, collections, recent additions and "On this day"
- Search, favorites, history and resume where you left off
- Background playback with lock-screen controls, speed control and sleep timer
- Download episodes for offline listening
- "Spin the Dial" plays something random

## Get the APK
1. Upload everything in this folder to a GitHub repository.
2. Open the repository's **Actions** tab. The **Build APK** job starts by itself (3-6 minutes).
3. Open the finished run, scroll to **Artifacts**, download **RadioEchoes-apk**, unzip it.
4. Copy `app-debug.apk` to your phone and install it.

## Version 1.2: Channels
A new **Channels** tab plays seven-plus always-on radio channels (Mystery, Horror, Comedy, Drama, Sci-Fi, Police,
Detective, Western). A voice announces each channel, you join mid-episode as on a real radio, and there is a
programme guide, swipe-to-change, a "Saved" station and "More stations" (Surprise me, On this day, decades, and
stations built from radioechoes.com genres).

Edit `channels.json` to change channels or add series, then run the **Build APK** action.
The first run builds the catalog from the Internet Archive and takes a while.

## Version 1.7: Radio tab
The old Channels tab is now **Radio**. A toggle at the top switches between **Live radio** (121 stations from
`app/src/main/assets/stations.csv`) and **My channels** (your channels from the Internet Archive and RadioEchoes).
The play window shows a small icon for where the audio comes from: RadioEchoes, Internet Archive, or a live station.
To add or remove live stations, edit `stations.csv` (columns: title, location, location2, country, genres, stream_url, image_url).

## Version 1.8: Home and covers
Home now has a live-station card and "On this day" as a vertical list. The catalog builder picks one real cover per
series from the Internet Archive (see `catalog_report.md`, line "Series covers"); series without one show genre artwork.
