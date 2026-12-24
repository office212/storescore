# Permissions

StoreScore works offline. It asks for no network access: `INTERNET` and `ACCESS_NETWORK_STATE`, which libraries bring along, are removed in the
manifest, and `MergedManifestTest` fails if either comes back or if a permission is added without being explained here.

Only one permission is asked for in a dialog (notifications). The two that improve reliability are offered in the app with the reason next to them, and the music
works without them, only less dependably.

## `FOREGROUND_SERVICE`

Music has to go on when the screen is off or another app is open. Android allows that only to a foreground service. Granted automatically.

## `FOREGROUND_SERVICE_MEDIA_PLAYBACK`

The type of that service from Android 14 on. It plays audio and does nothing else. Granted automatically.

## `FOREGROUND_SERVICE_MEDIA_PROCESSING`

Saving a day of music as a file takes minutes. This type lets the export finish while the phone does something else (Android 15 and later). Granted automatically.

## `FOREGROUND_SERVICE_DATA_SYNC`

The same purpose on Android 10 to 14, which do not have the type above. Not requested on newer versions. Granted automatically.

## `POST_NOTIFICATIONS`

Shows the player outside the app, and the message "Tap to start the music" when Android does not let the music start by itself. Asked for in a dialog on Android 13 and later. Without it
the music still plays and the player still appears in the system's media controls, but that message cannot be shown.

## `WAKE_LOCK`

Keeps the processor awake while music sounds, while the app waits to try again after a failure, and while a file is being saved. Without it the phone may sleep between two refills of
the audio buffer and the shop goes quiet. Held only then, and it expires by itself if the app hangs. Granted automatically.

## `RECEIVE_BOOT_COMPLETED`

After a power cut the day program continues without anybody touching the phone. Granted automatically.

## `SCHEDULE_EXACT_ALARM`

Opens the shop's music at 08:00 rather than at some point before 08:15, and brings the player back within seconds after a restart of the phone. An exact alarm is also the only event after which Android lets an
app that is not on screen start playing. From Android 14 on it is off until the owner allows it in the settings page the app opens. We do not use `USE_EXACT_ALARM`: that one is reserved for alarm clocks
and calendars. Without the permission the app sets inexact alarms.

## `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`

Lets the app show Android's own question whether StoreScore may run without battery restrictions. A phone that plays all day in a shop is what the exemption exists for. The owner decides, and nothing else depends on it.
