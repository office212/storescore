# StoreScore for AI agents

StoreScore composes original instrumental background music on the user's own device, from a style, a choice of players and a number. It is free, open source and has no accounts, keys or server. You choose what the music should be like; the engine composes and plays. The same request always gives the same piece.

For people there are guides in [English](ENGLISH.md) and [Hebrew](HEBREW.md).

## Which way to take

| You can | Then |
|---|---|
| only write text | Write [a link](#the-link). It opens the piece in any browser, also on a phone |
| use tools called `play_music`, `find_music`, ... | You are connected to [the program on the person's computer, or to the page in their browser](#the-program-and-the-page-as-tools-mcp-and-webmcp): play it there |
| run programs (a sandbox, a terminal) | Use [the skill](#the-skill-files-and-exact-answers): exact titles and players, MP3 and WAV files |

Give a link in every case. It is what a person can use at once, and what they can keep.

## The link

```text
https://office212.github.io/storescore/app/?style=cairo-cafe&with=oud,ney&minutes=3
```

Parts are joined by `&`. A space is `+`; percent-encode Hebrew. Order and upper or lower case do not matter. What is not understood is left out and shown to the person as a short note; it is never an error.

| Part | Values | Without it |
|---|---|---|
| `style` | a family or variant from [styles.md](../../skills/storescore/catalog/styles.md), or words in English or Hebrew: `calm+piano` | chosen from `with`, `scale` and `rhythm`, if one of them is there |
| `with` | one to eight instruments, separated by commas: ids from [instruments.md](../../skills/storescore/catalog/instruments.md) or names | the style's own players |
| `scale` | from [options.md](../../skills/storescore/catalog/options.md): `major`, `dorian`, `hijaz`, `rast`, ... | the style's own |
| `rhythm` | from [options.md](../../skills/storescore/catalog/options.md): `bossa`, `waltz`, `maqsum`, `none` (no drums), ... | the style's own |
| `bpm` | 40 to 200 | the style's own range |
| `energy` | 0 (calm) to 1 (lively), or a percentage | the style's own |
| `minutes`, `seconds` | 1 to 240 minutes | 3:30 |
| `seed` | a number, a music code such as those StoreScore shows, or any word | a fixed one that belongs to the other parts |
| `track` | 1, 2, 3, ... | 1 |
| `like` | a seed: more pieces close to that one | none |
| `lang` | `en`, `he` | the browser's language |

`track` and `seed` differ: a link opens an endless list of pieces, and `track` is the place in that list; `seed` is another list of the same kind.

What the person sees: the piece with its title and players, a play button, Favorite, Save, Export (MP3 or WAV, 1 minute to 4 hours, with a certificate of origin) and More like this. The arrow brings the next piece. Under the "i" beside the number of the piece is "Copy a link to this music". Nothing plays, is saved or is replaced by itself. On a phone or computer with the StoreScore app of version 1.3.0 or newer, `storescore://open?` with the same parts opens the app.

### A program for the day

```text
https://office212.github.io/storescore/app/?day=08:00-bossa-cafe,12:00-oud+cafe,17:00-soft-jazz,20:00&fri=08:00-bossa-cafe,14:00&sat=closed&name=My+cafe
```

Each part is an hour and what plays from then on: a style, words, or one of the ready mixes in [options.md](../../skills/storescore/catalog/options.md). The last hour stands alone: it is closing time. `day` is for every day; `mon`, `tue`, `wed`, `thu`, `fri`, `sat`, `sun` replace single days. The page shows the program and asks before it is used. In a browser it plays while the page is open; for a whole working day the app or the program is the better choice.

## Choosing

- **Take the family that fits the place**, then change little. A style is a complete idea: players, harmony, rhythm and tempo that belong together. `with` alone already changes the character a lot.
- **Background means calm.** For most shops energy between 0.2 and 0.5 is right; tempo 60 to 80 for a spa or a clinic, 80 to 115 for a cafe or a shop, 115 to 130 for fashion or a bar in the evening.
- **Fewer players sound clearer.** Two to four are enough: one that sings (oud, flute, violin, clarinet, piano), one that accompanies, a bass, a kit.
- **Middle Eastern, Hasidic and Jewish music have their own modes.** Leave `scale` away unless the person asks for one; the styles know theirs, with quarter tones where they belong.
- If somebody names an artist or a song, say that StoreScore imitates nobody, and propose the kind of music.

| Place or purpose | Begin with |
|---|---|
| Cafe in the morning | `bossa-cafe`, `morning-guitar`, `corner-piano` |
| Restaurant in the evening | `dinner-jazz`, `wine-bar`, `trattoria`, `taverna` |
| Middle Eastern cafe or restaurant | `cairo-cafe`, `court-samai`, `dusk-taqsim` |
| Clothes, design, beauty | `boutique-beat`, `concept-store`, `beauty-counter`, `denim-groove` |
| Spa, yoga, clinic | `still-piano`, `handpan-room`, `yoga-flow`, `calm-clinic` |
| Hotel lobby | `lobby-piano`, `afternoon-tea`, `cocktail-lounge` |
| Office, study, waiting room | `study-hall`, `rainy-window`, `calm-clinic` |
| Jewish wedding, Hasidic shop | `wedding-joy`, `hasidic-dance`, `tish-nigun` |
| Shabbat or quiet Jewish music | `dveykus-nigun`, `hasidic-waltz` |
| Children, families | `ukulele-jump`, `music-box-nap`, `family-outing` |
| Work out, dance | `nu-disco-floor`, `window-house`, `summer-pop` |
| Christmas and winter | `christmas-eve`, `fireside-jazz`, `snow-sleigh` |

## The skill: files and exact answers

[`skills/storescore`](../../skills/storescore/SKILL.md) is a folder of 5 MB with the engine itself, compiled for Node 22 or newer. It composes and renders where you run; only the recordings of the instruments are fetched, 1 to 10 MB for each, once.

```sh
node storescore.mjs find calm oud cafe        # styles and instruments
node storescore.mjs options                   # scales, rhythms, ready mixes, limits
node storescore.mjs about "<link or query>"   # title, players, tempo, scale, the complete link; no network
node storescore.mjs make "<link or query>" piece.mp3 --certificate
```

Every answer is JSON, errors too (`error`, and exit code 1). `about` is the way to check your own link before you give it away: `not_understood` lists what was ignored, `next_pieces` what the arrow will bring.

**Get it**

- Claude in the browser or the desktop app: download [storescore-skill.zip](https://office212.github.io/storescore/storescore-skill.zip), then Plugins, Add, Upload plugin (earlier: Customize, Skills, +, Create skill, Upload a skill). Under Settings, Capabilities, "Code execution and file creation" and "Allow network egress" have to be on; github.com is among the hosts that are allowed as a rule, and that is enough to make files.
- Claude Code: `/plugin marketplace add office212/storescore --sparse .claude-plugin skills`, then `/plugin install storescore@storescore`.
- Codex and other agents that know skills: copy the folder `skills/storescore` to where they keep theirs, for example `~/.agents/skills/storescore`.
- A sandbox without skills: do not clone everything, the recordings are 600 MB. This gets only the folder:

```sh
git clone --depth 1 --filter=blob:none --sparse https://github.com/office212/storescore
cd storescore && git sparse-checkout set skills/storescore && cd skills/storescore
```

**The network.** Recordings come from `office212.github.io` or, where that is blocked, from `github.com` through `git`. If neither is allowed, `find`, `options` and `about` still work, and the link needs nothing. `STORESCORE_PACKS` names a folder with recordings that are already there, `STORESCORE_CACHE` where fetched ones are kept.

## The program and the page as tools: MCP and WebMCP

From version 1.3 the StoreScore program for Windows, Mac and Linux is a server of the Model Context Protocol. It speaks over standard input and output, in the version of July 2026 and in those before it, and opens no network port.

```json
{ "mcpServers": { "storescore": { "command": "<path of the program>", "args": ["--mcp"] } } }
```

| System | Path of the program |
|---|---|
| Windows | `%LOCALAPPDATA%\StoreScore\StoreScore.exe` |
| Mac | `/Applications/StoreScore.app/Contents/MacOS/StoreScore` |
| Linux | `/opt/storescore/bin/StoreScore` |

Claude Code: `claude mcp add --scope user storescore -- "<path>" --mcp`. Codex, and ChatGPT's program, which reads the same settings: `codex mcp add storescore -- "<path>" --mcp`. In Claude's program an extension does it; the person finds the button, and all of these lines with the right path, in StoreScore under Settings, AI assistants.

**The person has to switch it on there first.** Until then only the first three tools answer; the others say how to switch it on. If StoreScore is closed, the first of the others opens it.

| Tool | What it does |
|---|---|
| `find_music` | styles and instruments for everyday words in English or Hebrew |
| `music_options` | all scales, rhythms, ready mixes, limits |
| `make_link` | what the wishes give, and the link to it; nothing plays |
| `get_state` | what plays, volume, sleep timer, the last file |
| `list_saved_music` | names and ids of saved pieces, mixes and playlists |
| `play_music` | plays wishes, a link, something saved, or the person's day program |
| `control_playback` | play, pause, next, stop, volume, place in the piece, sleep timer |
| `save_music` | keeps a piece under "Mine" |
| `save_file` | MP3 or WAV in the person's music folder, with a certificate if wanted |
| `propose_day_program` | shows a program for the day in the window; the person decides there |

None of them deletes anything. `play_music` replaces what plays, and in a shop people hear it at once: do it when you were asked to, not on your own. Files longer than some minutes go on being made after the answer; `get_state` tells when they are ready.

**In a browser that has an assistant,** [the page](https://office212.github.io/storescore/app/) offers the same tools through WebMCP, which is still a draft. There the browser keeps the sound off until the person has touched the page once, and `save_file` goes to the downloads. Without WebMCP, use the page like any other, or open a link in it.

## What to tell people, and what not

- You did not hear the music. Describe what `about` says, or what the link asks for, and let them listen.
- Without the tool you do not know the title. Do not invent one.
- Say that StoreScore composed it. The certificate of origin says so too: composed by the program, from this seed, with this version.
- Rights, in the words of the certificate: the maker of StoreScore claims no copyright in the music and no royalties for it, and grants a perpetual, worldwide, royalty-free right to use it for any purpose, including playing it in business premises and using it in advertisements and videos. This is no legal advice and does not cover other music, such as the radio.
- Privacy: StoreScore has no account and no tracking. The link holds only the music. What a person tells you goes to the company that runs you; do not say otherwise.

## When something goes wrong

| What happens | What to do |
|---|---|
| The page stays empty or old | A current Chrome, Edge, Firefox or Safari (18.2 or newer) is needed |
| The first note takes a while | The recordings are being fetched; the second time they are there |
| `Node 22 or newer is needed` | Give the link; it is in the answer |
| `No file could be made` | The network is closed. Give the link; Export on the page makes the file |
| The style is not what you meant | `find` with fewer words, or an id from the catalog |

Developers of StoreScore itself: [CLAUDE.md](../../CLAUDE.md) and [PROGRAM.md](../../PROGRAM.md).
