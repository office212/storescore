// Opens the page as a person would. Usage: page.js <site folder> <picture folder> [he|en] [phone]
const { chromium, devices } = require('playwright'), { spawn } = require('child_process'), path = require('path'), fs = require('fs');
const [, , folder, out, lang = 'en', phone] = process.argv;
(async () => {
  const port = 8200 + process.pid % 700, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port, '20'], { stdio: 'inherit' });
  const b = await chromium.launch({ args: ['--autoplay-policy=user-gesture-required', '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  try {
    const c = await b.newContext({ ...(phone ? devices['Pixel 7'] : { viewport: { width: 1280, height: 800 } }), locale: lang === 'he' ? 'he-IL' : 'en-US' }), p = await c.newPage();
    p.on('console', m => console.log('console', m.type(), m.text().slice(0, 900))); p.on('pageerror', e => console.log('error', (e.stack || e.message).slice(0, 1500)));
    await new Promise(f => setTimeout(f, 300)); const t = Date.now(); await p.goto(`http://127.0.0.1:${port}/`);
    await p.waitForFunction(() => !document.getElementById('hello') || document.getElementById('act'), null, { timeout: 45000 }).catch(e => console.log('not ready', e.message.split('\n')[0]));
    console.log('ready after', Date.now() - t, 'ms'); await p.waitForTimeout(1500); await p.screenshot({ path: path.join(out, `first-${lang}${phone ? '-phone' : ''}.png`) });
  } finally { await b.close(); server.kill(); }
})();
