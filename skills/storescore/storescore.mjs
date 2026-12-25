#!/usr/bin/env node
// StoreScore from the command line, for people and for AI assistants. It composes on this machine; only recordings of the instruments are fetched.
import { existsSync, mkdirSync, renameSync, writeFileSync } from 'node:fs';
import { basename, dirname, extname, join, resolve } from 'node:path';

const HELP = `StoreScore: original background music, composed on this machine. Free, no account.

  node storescore.mjs find <words>          styles and instruments, for example: find calm oud cafe
  node storescore.mjs options               all scales, rhythms, kinds of music and ready mixes
  node storescore.mjs about "<link>"        what a link holds: title, players, tempo. Nothing is made
  node storescore.mjs make "<link>" [file]  the piece as a file: .mp3 (as a rule) or .wav

<link> is a whole address or only its query: "style=cairo-cafe&with=oud,ney&minutes=3"
make also takes --certificate (where the music comes from, as text beside it) and --hebrew (names in Hebrew).
All answers are JSON. Node 22 or newer. Recordings that were fetched are kept in ~/.cache/storescore`;

const args = process.argv.slice(2), flags = new Set(args.filter(a => a.startsWith('--'))), [what, ...rest] = args.filter(a => !a.startsWith('--'));
/** One line for each thing: short enough for an assistant to read, clear enough for a person. */
const lines = o => '{\n' + Object.entries(o).map(([k, v]) => `  ${JSON.stringify(k)}: ` + (v && typeof v[0] === 'object' ? '[\n' + v.map(x => '    ' + JSON.stringify(x)).join(',\n') + '\n  ]' : JSON.stringify(v))).join(',\n') + '\n}\n';
const end = (o, code = 0) => { process.stdout.write(lines(o), () => process.exit(code)); };
if (!['find', 'options', 'about', 'make'].includes(what) || (what !== 'options' && !rest.length)) { console.log(HELP); process.exit(what && what !== 'help' ? 2 : 0); }
if (+process.versions.node.split('.')[0] < 22) end({ error: `Node 22 or newer is needed; this is ${process.versions.node}. A link needs nothing: https://office212.github.io/storescore/app/?${rest[0]}` }, 1);
else {
  const glue = await import('./engine/glue.mjs');
  let hear; const ask = o => new Promise(ok => { hear = ok; glue.say(o); });
  glue.listen.told = t => {
    if (t.type === 'progress') { if (process.stderr.isTTY) process.stderr.write(`\r${Math.round(t.part * 100)}% `); } else hear?.(t);
  };
  await import('./engine/player.mjs');
  glue.say({ type: 'start', library: '{}', session: null, packs: '', safe: false, play: false });
  const guide = async (what, words = '') => JSON.parse((await ask({ type: 'guide', what, words })).text);
  if (what === 'find') end(await guide('find', rest.join(' ')));
  else if (what === 'options') end(await guide('options'));
  else {
    const about = await guide('about', rest[0]);
    if (what === 'about' || about.error) end(about, about.error ? 1 : 0);
    else if (about.days) end({ ...about, error: 'This link holds a day program, not one piece. Give the person the link; the page shows the program and asks before it is used.' }, 1);
    else {
      const to = rest[1] && resolve(rest[1]), wav = to ? extname(to).toLowerCase() === '.wav' : flags.has('--wav'), folder = to ? (extname(to) ? dirname(to) : to) : process.cwd();
      mkdirSync(folder, { recursive: true }); glue.folder.path = folder; const t = Date.now();
      const made = await ask({ type: 'make', link: rest[0], mp3: !wav, certificate: flags.has('--certificate'), hebrew: flags.has('--hebrew') });
      if (made.type !== 'files') end({ ...about, error: `No file could be made: ${made.noSpace ? 'the disk is full' : glue.problem?.message?.split('\n')[0] ?? 'unknown'}. The link works all the same.` }, 1);
      else {
        const paths = [];
        for (const f of made.files) {
          if (f.paper) { const p = f.paper.text, path = join(folder, f.name.replace(/\.pdf$/, '.txt')); glue.forget(f.at); writeFileSync(path, [p.heading, '', ...p.fields.map(x => `${x.label}: ${x.value}`), '', p.termsHeading, ...p.terms, '', p.verification].join('\n') + '\n'); paths.push(path); continue; }
          let path = f.at; if (to && extname(to)) { renameSync(path, to); path = to; } paths.push(path);
        }
        end({ files: paths, ...about, made_in_seconds: Math.round((Date.now() - t) / 100) / 10, fetched_mb: Math.round(glue.loaded() / 1e5) / 10 });
      }
    }
  }
}
