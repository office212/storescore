---
name: storescore
description: Makes original background music for a shop, cafe, spa, office, event or video. Gives a link that plays it, an MP3 or WAV file, or a music program for a whole day. Free, no account.
license: MIT
---

# StoreScore

StoreScore composes original instrumental background music from a style, a choice of players and a number. You decide what the music should be like; the engine composes and plays it, the same way every time for the same link. It is free, open source and made by a community: https://github.com/office212/storescore

There are three things you can give a person:

1. **A link** that opens the piece, ready to play and to save. Works everywhere, also on a phone. You only have to write it.
2. **A file**, MP3 or WAV, made here with the tool beside this file.
3. **A day program**: which music plays at which hour. Also a link.

Give a link in every case. Add a file when the person asked for one or needs it for a video, an advertisement or a playlist.

If you also have tools called `play_music` and `find_music`, you are connected to StoreScore on the person's own computer or page. Use those when music should play there now, and what stands below for links and files.

## Do this

1. Take what you know (kind of place, mood, instruments, culture, hour) and choose. Ask only if you know nothing at all.
2. Find a style: `node storescore.mjs find calm oud cafe`, or look into `catalog/styles.md`.
3. Write the link and look at what it holds: `node storescore.mjs about "style=cairo-cafe&with=oud,ney"`. The answer has the title, the players, the tempo and the complete `link`. This needs no network.
4. Hand over the `link` as a clickable link, with the title and one sentence about the music. Two or three different proposals are better than one.
5. For a file: `node storescore.mjs make "<link>" "Title.mp3" --certificate`. It needs Node 22 or newer and the network, once for each instrument (1 to 10 MB); a piece of three minutes takes a few seconds. Then give the person the file.

Run the commands in this folder, or write the whole path of `storescore.mjs`. All answers are JSON.

## The link

`https://office212.github.io/storescore/app/?` and then, joined by `&`:

| | | |
|---|---|---|
| `style=` | an id (`cairo-cafe`) or words in English or Hebrew (`calm piano`) | the only one that is needed |
| `with=` | one to eight players, `oud,ney,qanun` | replaces the style's own players |
| `bpm=` | 40 to 200 | |
| `energy=` | 0 (calm) to 1 (lively) | |
| `scale=` | `hijaz`, `dorian`, `major`, ... | `catalog/options.md` has all |
| `rhythm=` | `bossa`, `maqsum`, `waltz`, `none`, ... | `catalog/options.md` has all |
| `minutes=` or `seconds=` | 1 to 240 minutes | 3:30 without it |
| `seed=` | any number or word | another one gives other pieces of the same kind |
| `track=` | 1, 2, 3, ... | the piece in the endless list of this link |
| `lang=` | `en` or `he` | language of the page |

Write a space as `+` and Hebrew letters percent-encoded. What the page does not understand is left out, never an error; `about` lists it under `not_understood`.

**Changes the person may ask for:** "another one" is `track=2`, "calmer" is a lower `energy=` and `bpm=`, "without drums" is `rhythm=none` and no kit in `with=`, "with violin" adds it to `with=`.

**A day program:** `?day=08:00-bossa-cafe,12:00-oud+cafe,17:00-soft+jazz,20:00`. The last time is the closing hour. Single days go into `mon=` to `sun=`: `fri=08:00-bossa-cafe,14:00&sat=closed`. The page shows the program and asks before it is used. There is no file for a day.

## Be honest about it

- You cannot hear the music. Say what the tool tells you about it (players, tempo, scale), and let the person listen.
- Without the tool you do not know the title. Do not make one up.
- The music comes from StoreScore, not from you. It is instrumental: there are no words and no imitations of artists or songs. If someone asks for a known song or an artist, say so and propose a style instead.
- Rights: the makers of StoreScore claim no copyright and no royalties for the music, and allow its use in business premises, advertisements and videos. `--certificate` writes that down with the origin of the piece. It is not legal advice, and it does not cover other music such as the radio.

If something fails, the link still works. `docs/guides/AI_AGENT_GUIDE.md` in the repository has more.
