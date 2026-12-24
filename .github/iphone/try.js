// Which way leads into the Safari of a simulated iPhone? Only for finding out. Usage: try.js <pictures>
const { spawn, execSync } = require('child_process'), fs = require('fs'), wait = ms => new Promise(f => setTimeout(f, ms)), id = process.env.IPHONE, out = process.argv[2];
const sh = c => { try { return execSync(c + ' 2>&1', { encoding: 'utf8', timeout: 120000 }).trim(); } catch (e) { return 'FAILED ' + (e.stdout || e.message).trim().slice(0, 400); } };
const ways = [
  ['plain', {}], ['udid', { 'safari:deviceUDID': id }], ['type and udid', { 'safari:deviceType': 'iPhone', 'safari:deviceUDID': id }],
];
(async () => {
  const port = 4999, driver = spawn('safaridriver', ['-p', String(port), '--diagnose'], { stdio: 'inherit' });
  const call = async (method, at, body) => { const r = await fetch(`http://127.0.0.1:${port}${at}`, { method, headers: { 'content-type': 'application/json' }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(280000) }), j = await r.json(); if (j.value?.error) throw new Error(`${j.value.error}: ${j.value.message}`); return j.value; };
  for (let i = 0; i < 100; i++) try { await call('GET', '/status'); break; } catch (e) { await wait(300); }
  let won = null;
  for (let round = 0; round < 2 && !won; round++) for (const [name, more] of ways) {
    console.log(sh(`xcrun simctl ${round ? 'terminate ' + id + ' com.apple.mobilesafari; sleep 2; xcrun simctl openurl ' + id + ' http://127.0.0.1/' : 'launch ' + id + ' com.apple.mobilesafari'}`)); await wait(6000);
    const t = Date.now(); try { const s = await call('POST', '/session', { capabilities: { alwaysMatch: { browserName: 'safari', platformName: 'iOS', 'safari:useSimulator': true, ...more } } }); console.log('WON', name, round, Date.now() - t, JSON.stringify(s)); won = s; break; } catch (e) { console.log('lost', name, round, Date.now() - t, e.message.slice(0, 300)); sh(`xcrun simctl io ${id} screenshot ${out}/lost-${round}-${name.replaceAll(' ', '-')}.png`); }
  }
  if (won) { const at = '/session/' + won.sessionId; await call('POST', at + '/url', { url: 'https://example.com/' }).catch(e => console.log(e.message)); console.log(await call('GET', at + '/title').catch(e => e.message)); await call('DELETE', at).catch(() => { }); }
  driver.kill(); console.log(sh('ls -la ~/Library/Logs/com.apple.WebDriver/')); const log = sh('ls -t ~/Library/Logs/com.apple.WebDriver/* | head -1'); console.log(sh(`tail -c 6000 "${log}"`)); process.exit(won ? 0 : 1);
})();
