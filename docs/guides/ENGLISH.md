# StoreScore: the guide

[עברית](HEBREW.md) · [For AI agents](AI_AGENT_GUIDE.md)

StoreScore composes background music for your business: a cafe, a shop, a clinic, a hotel, a wedding. You choose the kind of music and who plays; it composes, and new pieces keep coming. It is free and open source, with no account, no subscription and no advertising.

You can use it in three ways, and mix them:

1. [Let your AI make the music](#1-let-your-ai-make-it) and get a link. The quickest way.
2. [Choose yourself](#2-choose-yourself), in the browser, on the computer or on an Android phone.
3. [Let it run the whole day](#3-music-for-the-whole-day) in your business.

## 1. Let your AI make it

1. Open Claude, ChatGPT or another assistant that can read web pages. In Claude, switch on web search.
2. Paste this, with your own words at the end:

   ```text
   Read https://github.com/office212/storescore and make me background music with it. My place is a small cafe, I like oud and calm evenings.
   ```

3. You get one or more links. Click one: the piece is there. The round button plays it.

**Say more, get closer.** These help: what kind of place it is, the hour, calm or lively, instruments you like, instruments you do not want, a culture or a time. For example:

- "Slow piano and cello for my clinic, no drums."
- "A wedding: clarinet and violin, Hasidic, lively."
- "Something like the last one, but calmer and with flute."
- "Five different links for a clothes shop, and tell me what is different about each."
- "A program for my cafe from 8 to 20: calm in the morning, oud at noon, jazz in the evening. Closed on Saturday."

A program for the day comes as a link too. The page shows it and asks before it is used.

### A music file in the conversation

With the StoreScore skill, Claude makes the MP3 itself and hands it to you in the chat.

1. Download [storescore-skill.zip](https://office212.github.io/storescore/storescore-skill.zip). Do not unpack it.
2. In Claude open **Settings**, **Capabilities**. Creating files has to be on there ("Code execution and file creation"), and so has "Allow network egress".
3. Open claude.ai/plugins, or **Plugins** at the side, choose **Add**, **Upload plugin**, and take the file. In an older Claude it is **Customize**, **Skills**, **+**, **Create skill**, **Upload a skill**. It also works with a free account. In a company, the administrator may have switched this off.
4. Ask: "Make me an MP3 of calm oud music, three minutes, with StoreScore."

Without the skill you get a file as well: open the link and choose **Export**.

### Your AI plays on your computer

From version 1.3, Claude, ChatGPT and other assistants can use the StoreScore program on your computer: "Play something calm", "a bit quieter", "save this one", "stop in an hour". You need [the program](https://office212.github.io/storescore/?lang=en#get) and the assistant's own program on the same computer.

1. In StoreScore open **Settings**, **AI assistants**, and switch on **Let AI assistants play music here**. It is off until you do.
2. **Claude:** choose **Connect Claude**. The Claude program opens and shows StoreScore; choose **Install**. If it does not open, drag `StoreScore.mcpb` from your downloads into **Settings**, **Extensions** in Claude.
3. **ChatGPT and others:** choose **Connect ChatGPT or another assistant**. It shows what has to be entered there. In ChatGPT: **Settings**, **MCP servers**, add one of the kind **STDIO**, and paste the command and the argument.
4. Ask: "Play calm oud music with StoreScore."

An assistant can find and play music, pause it, change the volume, set the sleep timer, save pieces, make files and show you a program for the day. It cannot delete anything, and a program for the day is used only when you agree in the StoreScore window. If StoreScore is closed, it is opened. To end it, switch it off in the same place.

## 2. Choose yourself

| | |
|---|---|
| [In the browser](https://office212.github.io/storescore/app/?lang=en) | Nothing to install. Needs the network |
| [Windows, Mac, Linux, Android](https://office212.github.io/storescore/?lang=en#get) | One file of 610 to 650 MB, then it needs no network. The better choice for all day in a business. How to install it, and why Windows and Mac give a warning, is explained there |

- **Create:** choose a kind of music, and under the piece the players, the scale, the rhythm and the tempo. The arrow brings the next proposal.
- **Styles:** all of them, with a search. Try "calm piano" or "oud".
- **Favorite** puts a piece among your favorites, and **More like this** brings its relatives. **Save** keeps the music under **Mine**.
- **Drag the dot** on the melody line to go to another place in the piece.
- **Export** makes an MP3 or WAV from one minute to four hours, with a certificate of origin in English and Hebrew.
- **To share music,** open the "i" beside the number of the piece and choose **Copy a link to this music**. Whoever opens it hears exactly the same piece.

## 3. Music for the whole day

1. Install the program on the computer that is connected to your loudspeakers, or the app on an Android phone.
2. Under **Day** take a ready day or make your own: which music at which hour, on every day of the week, with a closing time.
3. Press play in the morning. StoreScore changes the music by itself and stops when you close.

On Android, **Counter mode** keeps the screen dark with a large clock. A telephone should stay on its charger. [What keeps the music running](../RELIABILITY.md) has more.

## May I play this in my business?

The makers of StoreScore claim no copyright in the music and no royalties for it. You may play it in your business and use it in advertisements and videos. Every exported file can have a certificate that says where the music came from. It is not legal advice, and it does not cover other music, such as the radio.

## Privacy

StoreScore has no account and no tracking. The Android app has no permission to use the network. The page in the browser fetches itself and the recordings from GitHub and sends nothing that you make; only the amount of data that is loaded in a month is counted, without anything about you. If you talk to an AI assistant, what you write goes to its company, as always. If you let it use the program on your computer, so does what it reads there, such as the names of your saved music. StoreScore itself still opens no network connection.

## If something does not work

| | |
|---|---|
| The assistant says it cannot open the page | Switch on web search, or give it this address: `https://office212.github.io/storescore/llms.txt` |
| It writes about StoreScore, but gives no link | Say: "Follow the part for AI assistants on that page and write me the link." |
| The link opens and nothing plays | Press the round button. The first time, the recordings are fetched, which can take half a minute on a slow line |
| "This browser is too old" | A current Chrome, Edge or Firefox is needed, or Safari 18.2 or newer |
| The assistant says that StoreScore has not allowed it | Switch it on: **Settings**, **AI assistants** in StoreScore |
| The assistant does not know StoreScore on this computer | Close the assistant's program completely and open it again. Moved or installed StoreScore anew? Connect it once more |
| The music does not fit | Tell the assistant what bothers you, or press the arrow for the next piece |

Something else? [Tell us](https://github.com/office212/storescore/issues/new/choose).
