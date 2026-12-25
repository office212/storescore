// The tool of skills/storescore: whether it makes files, and whether the engine that lies beside it still is the one of this repository. Usage: skill.js <site folder>
const { execFileSync } = require('child_process'), fs = require('fs'), os = require('os'), path = require('path'), crypto = require('crypto');
const site = process.argv[2], root = path.join(__dirname, '../..'), skill = path.join(root, 'skills/storescore'), dir = fs.mkdtempSync(path.join(os.tmpdir(), 'skill-'));
const LINK = 'style=wedding-joy&with=clarinet,violin,qanun&seed=7&track=2&minutes=1'; let bad = 0;
const ok = (what, yes) => { console.log(yes ? 'ok  ' : 'BAD ', what); if (!yes) bad++; };
const run = (from, ...args) => { try { return JSON.parse(execFileSync('node', [path.join(from, 'storescore.mjs'), ...args], { env: { ...process.env, STORESCORE_PACKS: path.join(root, 'sounds/packs'), STORESCORE_CACHE: path.join(dir, 'cache') }, encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit'] })); } catch (e) { return e.stdout ? JSON.parse(e.stdout) : { error: e.message }; } };
const sum = f => crypto.createHash('sha256').update(fs.readFileSync(f)).digest('hex');
ok('it finds music for everyday words', run(skill, 'find', 'calm', 'oud').styles?.length > 4); ok('and says what it knows', Object.keys(run(skill, 'options').scales ?? {}).length > 30);
const a = run(skill, 'make', LINK, path.join(dir, 'a.wav')), m = run(skill, 'make', LINK, path.join(dir, 'a.mp3'), '--certificate');
ok(`a file: ${a.title?.en}, made in ${a.made_in_seconds} s`, !a.error && fs.statSync(a.files[0]).size > 1e7); ok('an MP3 with its certificates', !m.error && m.files.length === 3 && fs.statSync(m.files[0]).size > 1e6);
ok('a day program is no file, and it says so', /day program/.test(run(skill, 'make', 'day=8:00-jazz,20:00').error)); ok('no music, no file', !!run(skill, 'make', 'style=qqqq').error);
// The same with the engine that was built just now.
const now = path.join(dir, 'now'), built = path.join(site, fs.readdirSync(site).find(n => /^[0-9a-f]{12}$/.test(n)), 'player'); fs.cpSync(skill, now, { recursive: true });
for (const f of ['player.mjs', 'player.uninstantiated.mjs', 'player.wasm', 'heads.bin']) fs.copyFileSync(path.join(built, f), path.join(now, 'engine', f));
const b = run(now, 'make', LINK, path.join(dir, 'b.wav'));
ok('the engine beside the skill makes the same sound as this repository. If not: sh skills/storescore/build.sh', !b.error && sum(a.files[0]) === sum(b.files[0]));
fs.rmSync(dir, { recursive: true }); process.exit(bad ? 1 : 0);
