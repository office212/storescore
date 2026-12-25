// An AI assistant's end of the installed program: whether the program answers over standard input and output, and whether it opens when it is needed.
// Usage: node assistant.mjs <program>. It uses the program's real data folder, so it is for test machines.
import { spawn } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

const [program, ...before] = process.argv.slice(2), home = homedir();
const data = process.platform === 'win32' ? join(process.env.APPDATA, 'StoreScore') : process.platform === 'darwin' ? join(home, 'Library/Application Support/StoreScore') : join(process.env.XDG_DATA_HOME || join(home, '.local/share'), 'storescore');
let bad = 0; const ok = (what, yes, more = '') => { console.log(yes ? 'ok  ' : 'BAD ', what, more); if (!yes) bad++; };
const connect = () => {
  const p = spawn(program, [...before, '--mcp'], { stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true }), wait = new Map(); let rest = '', n = 0, noise = '', errors = '';
  p.stderr.on('data', d => { errors += d; });
  p.stdout.on('data', d => { rest += d; const l = rest.split('\n'); rest = l.pop(); for (const x of l) try { const m = JSON.parse(x); wait.get(m.id)?.(m); } catch (e) { noise += x + '\n'; } });
  const ask = (method, params = {}, sec = 60) => new Promise((yes, no) => { const id = ++n, t = setTimeout(() => no(new Error(`${method}: no answer in ${sec} s. ${errors.slice(-500)}`)), sec * 1000); wait.set(id, m => { clearTimeout(t); yes(m); }); p.stdin.write(JSON.stringify({ jsonrpc: '2.0', id, method, params }) + '\n'); });
  return { p, ask, call: async (name, args = {}) => (await ask('tools/call', { name, arguments: args })).result, noise: () => noise + rest, ends: () => new Promise(yes => { const t = setTimeout(() => yes(false), 15000); p.on('exit', () => { clearTimeout(t); yes(true); }); p.stdin.end(); }) };
};
try {
  let t = Date.now(), c = connect();
  const hello = await c.ask('initialize', { protocolVersion: '2025-11-25', capabilities: {}, clientInfo: { name: 'test', version: '1' } });
  ok('it greets', hello.result?.serverInfo?.name === 'storescore', `${hello.result?.serverInfo?.version}, after ${Date.now() - t} ms`);
  ok('it has its tools', (await c.ask('tools/list')).result.tools.length === 10);
  t = Date.now(); const found = await c.call('find_music', { words: 'עוד רגוע' }); ok('it finds music, asked in Hebrew', found.structuredContent?.styles?.length > 3 && found.structuredContent.styles.some(s => /[א-ת]/.test(s.name.he)), `after ${Date.now() - t} ms`);
  const shut = await c.call('get_state'); ok('it does not let anybody in unasked', shut.isError && /has not allowed/.test(shut.content[0].text));
  // As if the person had switched it on and closed the program again.
  mkdirSync(data, { recursive: true }); writeFileSync(join(data, 'library.json'), JSON.stringify({ v: 1, data: { settings: { assistants: true, businessType: 'CAFE' } } })); writeFileSync(join(data, 'assistant'), join(data, 'assistant.socket'));
  t = Date.now(); const s = await c.call('get_state'); ok('the program opens when it is needed', s.structuredContent?.status === 'idle', `after ${Date.now() - t} ms ${s.isError ? s.content[0].text : ''}`);
  const v = await c.call('control_playback', { volume_percent: 30 }); ok('and does what is asked', v.structuredContent?.volume_percent === 30, v.isError ? v.content[0].text : '');
  ok('nothing else is written between the answers', !c.noise().trim(), c.noise().slice(0, 300)); ok('it ends with the assistant', await c.ends());
  c = connect(); const again = await c.call('get_state'); ok('the program stays open for the next one', again.structuredContent?.volume_percent === 30); await c.ends();
} catch (e) { ok(e.message, false); }
process.exit(bad ? 1 : 0);
