// The browser that the tests use: Chromium, or what BROWSER names: firefox, webkit, safari and iphone (on a Mac), gtk (WebKitGTK). SLOW=1 keeps Chromium from optimising
// what it runs, and the player then needs two to three times as long for everything. FIREFOX is the program of a Firefox as people have it; it needs a screen,
// for example that of xvfb-run.
const playwright = require('playwright'), fs = require('fs'), os = require('os'), path = require('path'), name = process.env.BROWSER || 'chromium';
// Firefox wants a graphics chip before it lets a page draw with it, and the machines of the tests have none.
const FIREFOX = { 'webgl.force-enabled': true, 'webgl.forbid-software': false, 'media.autoplay.blocking_policy': 0 };
/** [free]: sound without a click before it, for tests of the player alone. */
exports.launch = (free = false) => playwright[name] ? playwright[name].launch({
  chromium: { args: [`--autoplay-policy=${free ? 'no-user-gesture-required' : 'user-gesture-required'}`, '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', ...(process.env.SLOW ? ['--js-flags=--liftoff-only'] : [])] },
  firefox: { ...(process.env.FIREFOX ? { channel: 'moz-firefox', executablePath: process.env.FIREFOX } : {}), headless: !process.env.DISPLAY, firefoxUserPrefs: { ...FIREFOX, 'media.autoplay.default': free ? 0 : 1 } },
  webkit: {},
}[name]) : require(name === 'iphone' ? './iphone.js' : './webdriver.js').launch(name);
/** A browser and somebody who uses it. WebKit keeps files only for a person who has a place of their own on the disk. */
exports.visitor = async options => {
  const b = await exports.launch(); if (name !== 'webkit') return { b, c: await b.newContext(options), close: () => b.close() };
  const home = fs.mkdtempSync(path.join(os.tmpdir(), 'visitor-')), c = await playwright.webkit.launchPersistentContext(home, options);
  return { b, c, close: async () => { await c.close(); await b.close(); fs.rmSync(home, { recursive: true, force: true }); } };
};
exports.phone = playwright.devices[name === 'webkit' ? 'iPhone 15' : 'Pixel 7'];
exports.name = name;
