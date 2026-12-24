# Reliability

What StoreScore does so that a shop's music plays from opening to closing without anybody touching the phone, what has been proven so far, and what an owner may have to set on the phone.

## Status of the evidence

| What | Proven by | Where |
|---|---|---|
| Which session returns after a crash, kill, boot, update, alarm | `RestartTest`, engine `RecoveryTest`, `SessionEngineTest` | computer |
| Boot never starts the service directly; alarms, fallbacks, watchdog, crash loop, refused start | `AlarmsTest`, `CrashGuardTest` | Robolectric (simulated Android) |
| Service, hub, engine and output thread together: play, pause, stop, call, take-over, sample, return after a kill, tries after a failure | `PlaybackServiceTest` | Robolectric, with a simulated speaker |
| Real process death by `kill -9` and `am crash`, real restart of the phone, 45 s with the screen off, exact alarm at opening time, two-second start | `PlaybackOnDeviceTest`, `.github/emulator-test.sh` | CI job `emulator`, Android 14 and 16; figures below |
| After 1.1.1: another place in the piece from the bar on the lock screen; music that cannot be made keeps the app's place in the foreground and comes back by itself | `PlaybackOnDeviceTest` | CI job `emulator`, Android 14 and 16 |
| An hour of music that nobody touches, or of a file, holds no more memory than its beginning. New in 1.1.1; 1.1.0 kept every piece it had played | `LongPlayHeavyTest`, with the recorded instruments | computer |
| 170 minutes of music that nobody touches, without a fault and with level memory. New in 1.1.1; the music of 1.1.0 ended after 96 minutes in the same measurement | one measurement, run 51545300332 | emulator, Android 14, 192 MB for an app |
| A real phone: installs, opens, plays, sounds right | the owner, on their own phone, 0.10.0, 23 December 2026 | real phone, model not recorded |
| A real phone for a whole day: screen off, calls, speaker, restart, the maker's battery manager | nothing yet | [the test below](#test-on-a-real-samsung-phone) |

Measured on the CI emulators (two processors, software graphics), three rounds each, all passed (run 51056174630, 2026-12-22). Lowest and highest value:

| | Android 14 | Android 16 |
|---|---|---|
| Release build, cold app, tap one second after the first screen: sound after | 0.02 to 0.10 s | 0.04 to 0.06 s |
| First tap in the instrumented test | 0.10 to 0.11 s | 0.13 to 0.21 s |
| Another style that was not prepared: sound after | 0.2 to 0.3 s | 0.2 to 0.4 s |
| Back after `kill -9` / after a crash, same track and place | 2 s / 5 to 6 s | 2 to 3 s / 5 s |
| Release build, back after `kill -9` | 2 to 3 s | 2 to 3 s |
| Program running again after a restart of the phone, counted from the end of booting | 24 to 36 s | 21 to 34 s |
| Gaps in the first 25 s after that | none | none |

How fast the computer under the emulator is matters a lot. On slower ones earlier the same day, a style that was not prepared took up to 2.6 s and the return after a restart up to 83 s. A weak phone may be closer to those values.
The start is measured to the first audio handed to Android; the speaker follows a fraction of a second later. The first tap is fast because the likely openings are prepared while the first screen is shown.
After a restart of the phone the music gathers 15 seconds before it begins, so that the busy phone does not make it stutter.

An emulator is Android without a maker's battery manager, without Bluetooth and with a fast processor. It proves our code against Android's rules. It proves nothing about Samsung, Xiaomi or the others.

## How the music survives

1. **Foreground service** (`PlaybackService`, type `mediaPlayback`). Swiping the app out of the recent apps does not stop it.
2. **A wake lock** while music sounds and between two tries to make it, renewed every second and running out by itself after one minute if the app hangs.
3. **Audio is made far ahead** (up to 90 seconds in memory), and with the screen off the audio track holds 2.5 seconds. A busy or slow phone does not stutter at once.
4. **The session is saved** every five seconds and at every change, as a file that is either old or new, never half. Track, position, levels, mixer and volume are in it. It lies in storage that is readable before the first unlock.
5. **`START_STICKY`**: Android restarts a killed service by itself, usually within seconds.
6. **Crash handler**: notes the crash and asks for a restart by exact alarm 1.5 seconds later. After three crashes in five minutes the fourth restart leaves out the user's mixer and the track that was playing. After the fifth it stops trying and shows a notification.
7. **Watchdog**: an exact alarm every 12 minutes while music should play. Android allows such alarms even in deep sleep. If the service is gone it is started again.
8. **WorkManager**, every 15 minutes, in case a maker has removed the alarms.
9. **Opening time** is an alarm clock alarm, the one kind that no battery saver postpones.
10. **Restart of the phone, update of the app, change of clock or time zone**: a receiver sets an alarm a few seconds ahead; the alarm starts the music. Without the exact alarm permission, Android 14 and older start directly from the receiver; Android 15 and later show the notification of point 11. Android 15 and later forbid starting media playback from the boot receiver itself.
11. **If Android refuses** every automatic way, the notification "Tap to start the music" appears. It never fails silently, as long as notifications are allowed.

A person always wins: what was paused or stopped by hand is not started again by layers 5 to 8, nor tried again after a failure. Only the next opening time starts the music anew.

### Speakers, calls and other apps

- A phone call, alarm or voice message rests the music, or lowers it if the owner prefers. It returns by itself.
- If a Bluetooth speaker or cable drops, the music pauses instead of coming out of the phone. When the same speaker returns, it goes on. Another device does not start it. After version 1.1.1 a speaker that returns during a call waits for the end of the call, and where Android has ended the app meanwhile the music still waits for a speaker. It no longer knows which one it was, so then any speaker starts it.
- If another app starts its own music, StoreScore stays quiet until somebody presses play.

### Known limits

- **Up to version 1.1.0** music that nobody touches fills the memory that the phone gives to an app. Then it ends, and stays silent until somebody presses play: after 96 minutes on an emulator that gives 192 MB, later on a phone that gives more. Choosing "next" or another style empties the memory. Repaired in 1.1.1.
- **Up to version 1.1.1** the app gives up when music could not be made five times within ten minutes, for whatever reason, and stays silent until somebody presses play. After it, the app says so and tries again by itself: after 5 seconds, 15 seconds, 1 minute, 3 minutes, then every 10 minutes. Where there is no memory for the music at all, one failure is enough. Playing, pausing, stopping, the sleep timer, another app that takes over and closing time end the tries; without a day program so do two hours, as after a restart.
- **Up to version 1.1.1** a program that was paused in the evening, or silenced by a sleep timer or another app, may stay silent the next morning. So does the week's program where other music was paused the day before. Opening the app and pressing play ends that. And a program that was changed in the evening may open the next day as it was before.
- Newer versions of Android 16 and Android 17 take a media service out of the foreground once its player has rested for ten minutes (known from Android's source, not tried on a phone). Between two tries the app therefore reports "loading". A call or a lost speaker of more than ten minutes counts as rest; the watchdog looks after 12 minutes.
- "Force stop" in Android's settings cuts all alarms until the app is opened again. That is Android's rule for every app.
- "Stop" beside StoreScore in Android's list of active apps (Android 13 and later) ends the app without telling it, but leaves its alarms alone. So the watchdog brings the music back within 12 minutes (known from Android's documentation, not tried on a phone). To stop the music, press pause or stop in the app or its notification.
- Without the exact alarm permission, opening time and recovery may come several minutes late, and Android may refuse the start. The notification then appears.
- Before the first unlock after a restart, the music starts, but the widget and layer 8 wait for the unlock.
- The widget's layout direction follows the phone's language, not the language chosen inside the app.

## Settings per maker

The names of menus change between versions. The app opens the closest screen it can find (`Makers` in `RealHealth.kt`) and otherwise its own page in the settings. None of these paths has been checked on a real phone yet.

| Maker | What to set | State |
|---|---|---|
| Samsung | Settings > Battery > Background usage limits: remove StoreScore from "Sleeping apps" and "Deep sleeping apps", add it to "Never sleeping apps". App info > Battery: Unrestricted | not tested |
| Xiaomi, Redmi, Poco | App info > Autostart: on. App info > Battery saver: No restrictions. Lock the app in the list of recent apps | not tested |
| Huawei, Honor | Settings > Battery > App launch: StoreScore to "Manage manually", all three switches on | not tested |
| Oppo, Realme | App info > Battery usage: allow background activity and auto launch | not tested |
| Vivo | Settings > Battery > Background power consumption: allow. App permissions > Autostart: on | not tested |
| OnePlus | App info > Battery usage: allow background activity and auto launch. Lock the app in the list of recent apps | not tested |
| Google Pixel and others close to plain Android | Allow the battery exemption when the app offers it | emulator only |

## Test on a real Samsung phone

Needs a phone with One UI, a Bluetooth speaker, a second phone and one working day. Write down time and result for every step; "Kills in the last seven days" is on the reliability screen of the app.

1. Install the APK, open it, tap a business type. Measure from tap to sound with a second phone's camera. Expected: under 2 seconds.
2. Allow notifications, the battery exemption and exact alarms from the reliability screen. All should show as done.
3. Make a day program that opens in ten minutes and closes in the evening. Turn the screen off and leave the phone. Expected: the music starts within a minute of the opening time.
4. Leave it for four hours without charger, screen off. Expected: music all the time, no repeated track, blocks change on time.
5. Swipe the app out of the recent apps. Expected: no change.
6. Open the camera, a game and a browser one after the other for five minutes. Expected: no gap.
7. Call the phone and hang up after 20 seconds. Expected: rest, then return.
8. Switch the speaker off. Expected: silence, not the phone's own speaker. Switch it on. Expected: the music returns within about ten seconds.
9. Restart the phone and do not unlock it. Expected: music within about a minute of the lock screen appearing.
10. Pull the battery down below 15 percent with power saving on. Expected: music goes on.
11. Leave the program armed overnight. Expected: silence after closing, music at opening the next morning.
12. Settings > Apps > StoreScore > Force stop, then open the app. Expected: "Continue" is offered.
