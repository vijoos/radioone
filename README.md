## 4.13
Schedules page with time zone setting; search tabs for Archive, RadioEchoes and On air; recently played covers; Theater Channel schedule removed.

## 4.12
13 more recently played lists; Theater Channel lineup; On now and When is it on screen.

## 4.11
Recently played for 38 stations; web buttons for Mushroom Escape, CJNU, Relic Radio and M4D; add your own playlist link; When Radio Was skips its opening adverts.

# RadioEchoes (personal Android app)

A native Android app for browsing and playing old time radio from radioechoes.com.

- Browse by genre, A-Z series, collections, recent additions and "On this day"
- Search, favorites, history and resume where you left off
- Background playback with lock-screen controls, speed control and sleep timer
- Download episodes for offline listening
- "Spin the Dial" plays something random

## 4.10
- Pumpkin channels named as on their website; two added, duplicate American Gold removed; three more schedules.
- Recently played lists (Online Radio Box) for 25 stations; tap a title to search.
- History (formerly My listening) opens only when tapped.

## 4.9
- Pumpkin FM schedules: Notify and Record on each programme, and the whole week.
- My listening moved to Settings, latest first.
- Big buttons now has a label.

## 4.8
- Widget shows the cover or genre picture, and play returns to the last live station.
- Big-button screen, cover-colour background on Now Playing, and "My listening" at the foot of Home.

## 4.7
- Larger widget with cover and five controls (skip buttons hidden on live radio).
- Weekly schedules for Pumpkin FM stations on Now Playing.
- When Radio Was sits just above the Antioch schedule on Home.

## 4.6
- Magnifier: episode and show together (Internet Archive, then RadioEchoes), then the show alone.
- Series covers are read when the app starts. Abbott and Costello counts as Comedy.
- Two dead podcasts removed; removed podcasts can no longer be restored.

## 4.5
- Magnifier: episode then show, each on the Internet Archive then RadioEchoes.
- 18 podcasts added, doubtful ones removed. Live radio programme covers. Home-screen widget.

## 4.4
- When Radio Was shows get genre pictures. Boost button clearly shows off and on.

## 4.3
- Player buttons are icons only; Restart replaces Sleep for episodes, and Sleep is in the ⋮ menu.
- Magnifier ignores dates and numbers. When Radio Was shows show covers. Recordings on Home.
- GitHub workflow actions updated.

## 4.2
- New Now Playing screen: labelled buttons, Boost on the player, magnifier beside the show name, ⋮ menu.
- Now Playing always opens; that setting and the Volume boost setting are gone.
- When Radio Was card on Home (Radio Spirits' free daily show, play only).
- Follow a show: Notify and Record can both be on.
- Magnifier tries show and episode, then episode, then show.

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

## Version 1.9: seasons, now playing, new genre covers
Illustrated genre covers (res/drawable-nodpi). Home shows a Christmas card in December and a Halloween card in October.
Live stations show what is on air when the station sends it. The build also writes `series_index_report.md`
(shows found in the Internet Archive collection); the app does not use it yet.

## Version 2.0: Internet Archive in Browse and Search
Search can look at RadioEchoes, the Internet Archive, or both. The Series tab lists shows from both sources and says
where each is available. The build writes `series_index_report.md` and gives the app a list of Archive shows
(`app/src/main/assets/series_index.json`; the repository ships an empty one so the app works without it).

## Version 2.0.1
The Archive show list is tidier (placeholders removed, "Show"/"page"/"Eps" endings handled, lone years cut), and
Archive searches ignore little words such as "the" and "of".

## Version 2.1
Live stations: a standby list (not-responding stations greyed at the end), automatic skipping to the next working
station, Previous/Next station buttons, "now playing" text, and recording ("record now", saved under Library >
Recordings). Icon-only action row in the play window. The catalog builder reads more kinds of air dates.

## Version 2.2
Grey (standby) stations: tapping one that fails steps to the very next station in the list until one plays.
"Check stations" tests every station and greys or restores them. Recordings show their length and can be shared or
saved as a copy. The five Library tabs fit on screen.

## Version 2.3
Removed the Check stations button. The live play window shows the station's text without a label and has Sleep and
Record pills. Settings has a Genre pictures chooser (Illustrated, Anime, Noir, Cinematic). Home has a link card to the
free daily episodes on OTRCAT.com.

## Version 2.4
Home has a "Free daily episodes" section: the five free episodes OTRCAT.com offers each day for today, yesterday and
two days ago, playable in the app. Thanks to OTRCAT.com.

## Version 2.5
Favourite stations: a star on each live station (in the list and in the play window) puts it at the top of the live
list; favourites are saved in the backup file. "Scan the dial" on the live list plays each working station for about
ten seconds and hops to the next until you tap Stop or a station.

## Version 2.6
- History has a "Clear history" button (with a confirmation). Resume points and favourites stay.
- The sepia looks are gone. The colour choices are White (the default), Midnight blue, Forest green, Burgundy, Sky blue,
  Black and Match my phone. Anyone who had a sepia look now has White. The status and navigation bars follow the colour.
- Home is "The Dial": swipe the dial (or use the arrows) to tune between your channels and your starred live stations,
  tap the centre to play or pause. Continue listening stays below it. The free daily episodes and "On this day" moved to
  Browse > Today.
- Shows with no Internet Archive cover get a public-domain picture from Wikimedia Commons when one clearly matches the
  show (its name and the word radio appear in the picture's own text). It is saved on the phone and the play window
  shows its credit; tap the credit to open the picture's page. Otherwise the genre artwork stays.

## Version 2.7
- Home is rebuilt around the Cover Wall: three rows of show covers drifting past. Tap a cover to play an episode of that
  show, hold it to open the show, touch a row to stop it drifting, "Shuffle" for a new wall (it also changes every day).
- A greeting for the time of day with a soft matching colour, and a small sign in December and October.
- Two quick buttons: Bedtime (pick 30, 60 or 90 minutes and a kind of show; it tunes a station and sets the sleep timer)
  and Surprise me.
- "Next unheard": the main genre you have heard least of, with one button to tune it.
- Your last channel and last live station, Continue listening and the seasonal card stay on Home.
- The Dial from 2.6 is no longer used on Home (its files are still in the project but nothing calls them).



## Version 2.8
- The app is now called Radio One, with a new icon (a small radio, white on black).
- Home has four rows of up to six slideable covers, with no movement: Today (shows first broadcast on today's date),
  Live OTR Radio (your starred stations first), OTR Cat today (the free daily episodes, with two icons at the end for
  Yesterday and 2 days ago), and Listen to Classic Shows (six series; a tap opens the show). Nothing else is on Home.
  The six classic shows are listed at the top of HomeCore.kt (ClassicsCore.DEFAULT_SIX) and can be changed there.
- All covers are drawn in black and white; a switch in Settings > Appearance turns this off.
- New looks "Black and white, light" (the default) and "Black and white, dark". Everyone moves to the light one once.
- The seasonal themes (Christmas, Halloween) are gone everywhere.
- Files that are no longer used are emptied rather than removed (SeasonUi, Seasons, DialUi, DialCore, HomeWall and their
  tests); they can be deleted on GitHub whenever you like.

## Version 2.9
- Every Home row ends with a "View more" card: Today opens the full list of today's shows, Live OTR Radio opens the Radio
  tab, OTR Cat opens Browse > Today, and Classic Shows opens Browse > Series.
- Live OTR Radio shows the stations you played most recently first (the app remembers the last six), then your starred
  stations, then a daily pick.
- Listen to Classic Shows has one show from each of six genres (Comedy, Detective, Western, Sci-Fi, Thriller, Drama); the
  plan is at the top of HomeCore.kt (ClassicsCore.PLAN).
- Today is plain text cards (title, show and date), with no pictures.
- Surprise me is back above Today, with a Continue button beside it when something is half-heard.
- The sleep timer now fades the volume down over its last minute.

## Version 3.0
- Podcasts are a third side of the Radio page (Live radio, My channels, Podcasts). The list is built in
  (assets/podcasts.csv, 151 feeds); a feed is read only when you open it, a feed that does not work is left out of the
  list for a week, and "+ Add" takes the address of any other podcast feed. Podcast episodes play, download and keep like
  all others, and Search has a Podcasts choice.
- Follow a podcast with its star: the Following filter, "new" counts on followed shows and a New list show what appeared
  since you last looked (checked when Podcasts opens, and by "Check for new episodes now").
- Downloaded episodes with their own web address (podcasts, OTRCAT, Internet Archive) now play from the downloaded file.
- Bookmarks: a bookmark button in the player saves the moment; Library > Bookmarks lists them and a tap plays from there.
- The black and white looks are now black and white all through (one layer over the whole app); the coloured looks are
  unchanged and still in Settings. The lock screen and notification picture follow the black and white covers setting.
- The Home row "Today" is now "This Day That Year"; its cards show the show name in bold on top, the episode below and the year.
- The 27 stations marked standby are gone from the station list.
- The backup file also keeps bookmarks, followed and added podcasts, and the six recent stations.

## Version 3.1
- Faster: the channel loader (speech, catalog merge, download and the 21-page show directory crawl) no longer runs every
  time the app opens; it runs when you tap Surprise me or open Auto. The six classic shows are worked out once a week and kept.
  Home results are kept for ten minutes. A new release APK is built next to the debug one: use app-release.apk.
- Podcasts: long-press a podcast (or use the bin in its page) to remove it for good; "Check all podcasts and remove the ones
  that do not work" clears out dead feeds in one go (feeds that could not be reached are kept); "Restore" brings removed ones back.
- Lists remember where you were scrolled to (podcasts, live stations, genres, series, show pages), and the Podcasts search
  and filter stay as they were.
- Black and white (covers, colours, symbols) now belongs to the two black and white looks only. The coloured looks have
  full-colour covers. The "Black and white covers" switch is gone.
- Radio page: Live, Auto (was My channels) and Podcasts. Auto uses the same font as the rest of the app.

## Version 3.2
- Classic Shows on Home: each genre has a shortlist and shows one show a day (the same all day, another tomorrow). The
  week's candidate shows are kept and the day's six are picked on the phone, so opening the app stays quick.
- Show of the day: a card under the Surprise me button with one more show, never one already in the Classic Shows row.
- Settings > Played episodes > Hide them: finished episodes are left out of show and podcast lists (History and Favourites keep them).
- Podcasts: "Try the failed feeds again now" and "Remove the failed feeds from the list" (Restore brings them back). Once a
  week, when the app opens on Wi-Fi, feeds marked as failed get another chance by themselves; nothing is removed automatically.
- Internet Archive: results show the item's own picture. Episode dates are also read from month-name dates in file names and,
  for one-episode items, from the date the Archive gives for the item.
- Scheduled recording: Library > Recordings > + Schedule. Pick a live station, a start time, a length (15 min to 2 hours) and
  the days (none = once). It starts by itself and stops after the length. It uses an alarm-clock alarm, so the phone may show
  a small alarm icon in the status bar.
- Settings > Storage also shows how much space recordings use.

## Version 3.3
- Bookmarks are gone: the player button, the Library > Bookmarks tab and the saved list. A backup made earlier that holds
  bookmarks still loads; the bookmarks in it are ignored.
- Dates are written day/month/year everywhere (22/06/1937, 06/1937 or 1937).
- Home is simpler: the title, Surprise me (and Continue), the Show of the day with its cover, and "This Day That Year" with
  covers and the full date. The Live OTR Radio, Classic Shows and OTR Cat rows are removed (the radio, Browse and Search
  screens still have them).
- Podcasts: the "Check all podcasts", progress bar and failed-feed buttons are removed. Feeds that did not work stay hidden
  with a "Show them" button, and the quiet weekly retry still runs.

## Version 3.4
- Show pages have "Site order / Oldest first". Oldest first lists the episodes by broadcast date (undated ones last), and
  Play all and auto-play follow that order. The choice is remembered.
- Search is on Home (a box under the title) and the Search tab is gone. One search: RadioEchoes first; if it finds nothing or
  cannot be reached, the Internet Archive is searched instead. (Reversed in 3.6.) The source icon in the player is unchanged.
- Browse > Genres: smaller covers, three to a row, with the name (and episode count) below each.
- Podcasts: the list no longer starts empty until you leave and come back. Podcasts marked as failed are removed once, on
  the first start of this version (Restore at the foot of the list brings any back); no automatic checking any more.

## Version 3.5
- Home: "Recently played" under This Day That Year: the last 8 things played (episodes, OTR Cat and now also live radio),
  one under the other, each with its cover; "See all" opens Library > History. Live radio is now kept in History too (plays
  from before this version are not there).
- Home: the OTR Cat row is back (today's free episodes, then the Yesterday and 2 days ago tiles and View more).
- Home covers are smaller (104 dp) with the name, and the date where there is one, written below each cover.
- Now Playing shows the broadcast date as day/month/year (22/06/1937).
- Now Playing and the Auto card show where the show is hosted, with a tap-through: Internet Archive, RadioEchoes or OTRCAT
  (nothing for live radio).
- Settings > Credits and support: links for RadioEchoes (radioechoes.com/?page=support), the Internet Archive (archive.org/donate)
  and OTRCAT (otrcat.com).

## Version 3.6
- Scheduled recording is easier to use. The window has big buttons: the station (already filled in when you start from a live
  station), the start time (quick "In 15 min / 30 min / 1 hour" buttons, or the phone's own clock), the length, and the days
  as round buttons (with Once / Every day / Weekdays / Weekends). A summary at the top says exactly when the next recording
  starts, for example "Tomorrow, 04:10".
- A Schedule button sits next to Record in the live play window, and on the Radio page where Scan the dial was.
- The alarm now has fallbacks (alarm clock, exact alarm, approximate alarm) and the exact-alarm permissions are declared; if the
  phone still refuses, the message says why.
- Search: the Internet Archive first, RadioEchoes as the fallback.
- Radio page: "N live stations, N on standby" and "Scan the dial" are removed.
- Home: the Continue pill next to Surprise me is removed (Recently played covers it).

## Version 3.7
- The Schedule recording button in the live play window is now on its own row below Sleep, the star and Record (it was squeezed
  to a thin line at the edge). It, and the one on the Radio page, now read "Schedule recording".
- Episode order: "As listed / Oldest first / Newest first" now appears on RadioEchoes show pages, Internet Archive items and
  podcast pages, and one choice is kept for all of them. Episodes without a date stay at the end. Play all and auto-play follow
  the order shown.

## Version 3.8
- The "Auto" button in the Radio tab is now called "Mix" (the heading inside stays "Channels").
- Search results from the Internet Archive no longer show the download count; each line just says "Internet Archive".
- Schedule recording window: the repeat buttons are in two rows (Once, Every day / Weekdays, Weekends), so the words are no longer cut off.
- Live radio categories: the row of genre buttons at the top is replaced by Music, Drama & Mystery, Comedy, Horror & Thriller, Western,
  Sci-Fi & Adventure, News & Talk and General OTR (a button shows only when at least two stations fit it; a station can be in more than one).
  They are worked out from each station's name and tags (see `LiveCategories.kt`).
- Antioch OTR programme in Indian time: the daily table from radio.macinmind.com (given in US Central time) is converted with the real time zones, so it
  moves one hour in the US summer. It shows "on now" and the next shows at the bottom of Home (tap to listen) and under the buttons in the live player
  of the Antioch station. The table is stored in the app (`AntiochCore.kt`); if the station changes its programme, edit `SLOTS` there.
- (3.8 also added a second Antioch station entry; it was taken out again in 3.9.)

## Version 3.9
- Antioch OTR rows now show the real programme. The app reads the station's own "Recent & Upcoming" page (radio.macinmind.com/days.php),
  at most every 30 minutes, keeps a copy in the cache folder and shows, in Indian time, "Show - Episode (hourly heading)" for what is on now and what
  follows (broadcast date and episode number are left out). The start time stays still; the line on the air now scrolls when it is too long.
  If the page cannot be read or is out of date, the built-in hourly table from 3.8 is shown instead. See `AntiochSchedule.kt` (reader) and
  `AntiochUi.kt` (screen and fetching). The reader works on the page text line by line, so a change to the page's layout may need a small fix there.
- The words "Indian time" are gone from the two titles ("Antioch OTR (tap to listen)" on Home, "On Antioch OTR" in the player).
- The extra "Antioch OTR (official stream)" station entry is removed; only the original ABN Antioch OTR entry remains.
- Spreadsheet-style row shading: every second row in the long lists (episodes, series, live stations, search results, podcasts, recordings and schedules,
  the queue, playlists, collections, Recently played and the Antioch rows) has a light grey band. The grey comes from the theme's text colour, so it suits
  every theme (`Stripe.kt`). The rounded cards (On this day, Channels tiles) and the Settings rows are not shaded.

## Version 4.0
- Now Playing screen: the whole screen scrolls when its content is taller than the phone (the Antioch schedule was cut off at the bottom). On tall
  screens the spacing looks as before (the gaps use the screen height as a minimum).
- Record this episode: each line of the Antioch schedule (Home and the live player) has a small record dot. It schedules a one-time recording
  of that episode through the existing Schedule recording, starting a minute early and stopping a minute late (`RecordPlan.kt`); if the show is
  already on, it starts within seconds and records the rest. A short message says what was scheduled. The scheduled recordings list holds 12;
  when it is full, one-time recordings that have already happened are dropped first.
- Continue series: on a series page a "Continue: <episode>" button plays on from the first unheard episode after the furthest one heard,
  in the order shown (oldest first or newest first). It appears only when something has been heard and something unheard follows
  (`SeriesCore.continueIndex`).
- Keep recordings: Settings > Storage has a rule (Keep all, Newest 10, Newest 25, 30 days), applied at app start, when a recording is saved and when
  the rule is changed. Favourites, recordings in a playlist, the episode playing and anything saved in the last 15 minutes are never removed
  (`TidyCore`, `Tidy.kt`). The default is Keep all.

## Version 4.1
- Now Playing opens by itself when you tap something to play (an episode, a station, a show). Settings > "When I start something" switches this
  to "Keep it small" (only the small player bar then). It does not open when you tap the item that is already playing, or when the app moves to
  the next episode by itself.
- Magnifier in the top bar of Now Playing: opens the normal Search screen (RadioEchoes and the Internet Archive) with the show's name filled in:
  the series (else the title) of an episode; for a live station the show on now (Antioch: from the programme; other stations: the stream's own
  "now playing" text). With nothing to search for, the icon is not shown (`ShowName` in `FollowCore.kt`).
- Star in the top bar of Now Playing (episodes): 1 to 5 stars and an optional note. Library > "My best" lists the rated episodes, highest first,
  and ratings are part of the backup file (`RatingCore.kt`, `Ratings.kt`, `GuideUi.kt`).
- Volume boost (Settings): Off, Low, Medium, High, using Android's LoudnessEnhancer on the player's audio (`PlayerSettings.kt`, set up in `PlaybackService.kt`).
  Gains are 0, 3, 6 and 9 dB; change `GAIN_MB` if they should be different.
- Antioch guide: the "Guide" button in the Antioch block (Home and live player) opens a screen with the programme from the show on now, grouped by
  Indian day, with a filter by show name, a star to follow a show and the record dot (`AntiochGuideScreen` in `GuideUi.kt`, `GuideCore`). The station's
  page covers about a day and a half ahead, so that is how far the guide goes.
- Follow a show (Antioch): the star in the guide opens "Notify me before it starts" / "Record it" / "Stop following". For every upcoming episode of
  a followed show in the loaded programme, the app sets a reminder alarm (a notification two minutes before) or schedules a one-time recording through
  the existing scheduler, once per episode (a repeat in a "Replay" slot is skipped). It looks whenever the programme loads: when the app starts (if any
  show is followed), from Home or from the guide. Followed shows are part of the backup (`AntiochFollow.kt`, `FollowCore`). Reminders are set again after
  a restart (`BootReceiver`).
