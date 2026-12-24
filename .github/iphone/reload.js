// Does Safari hang when a page that plays is loaded again? Only for finding out. Usage: reload.js <site> <rounds> <ring|messages>
const { launch } = require('../../web/test/browser.js'), { spawn, execSync } = require('child_process'), path = require('path'), wait = ms => new Promise(f => setTimeout(f, ms));
const sh = c => { try { return execSync(c + ' 2>&1', { encoding: 'utf8', timeout: 120000, maxBuffer: 1 << 28 }).trim(); } catch (e) { return 'FAILED ' + (e.stdout || e.message).trim().slice(0, 400); } };
const [, , site, rounds, way] = process.argv, soon = (p, ms, what) => Promise.race([p, wait(ms).then(() => { throw new Error('HANGS: ' + what); })]);
(async () => {
  const port = 9400 + process.pid % 500, server = spawn('node', [path.join(__dirname, '../../web/test/server.js'), site, port, '30'], { stdio: 'inherit' }), b = await launch(true); let bad = 0;
  try {
    const p = await b.newPage(); await wait(300);
    for (let i = 0; i < +rounds; i++) {
      const t = Date.now(); await soon(p.goto(`http://127.0.0.1:${port}/test/player.html`), 60000, 'goto ' + i); const went = Date.now() - t;
      await p.waitForFunction(() => window.loaded); await p.evaluate(way => { if (way === 'messages') globalThis.SharedArrayBuffer = undefined; }, way);
      await soon(p.evaluate(() => boot(null, null)), 60000, 'boot'); await p.waitForFunction(() => states.length || log.length, null, { timeout: 40000 }); await p.mouse.click(5, 5);
      await p.evaluate(() => ask({ type: 'play', source: { type: 'endless', item: { type: 'style', id: 'x', styleId: 'bossa-cafe', seed: 7 } }, title: null }));
      await p.waitForFunction(() => told.state.state.status === 'PLAYING' && peak() > .002, null, { timeout: 60000 }); await wait(i % 2 ? 6000 : 500);
      console.log(way, i, 'loaded in', went, 'ms, isolated', await p.evaluate(() => crossOriginIsolated + ' ' + typeof SharedArrayBuffer));
    }
  } catch (e) {
    bad++; console.log(e.message.slice(0, 600));
    if (process.platform === 'darwin') for (const pid of sh("pgrep -f 'com.apple.WebKit.WebContent|Safari.app/Contents/MacOS/Safari$|com.apple.WebKit.GPU'").split('\n')) console.log(sh(`ps -o pid,%cpu,etime,command -p ${pid} | cut -c1-200`), '\n', sh(`sudo sample ${pid} 2 -mayDie | sed -n '/Call graph/,/Binary Images/p' | cut -c1-220 | head -170`));
  }
  setTimeout(() => process.exit(bad), 20000); await b.close(); server.kill(); process.exit(bad);
})();
