// The browser that the tests use: Chromium, or what BROWSER names (firefox, webkit). SLOW=1 keeps Chromium from optimising what it runs, and
// the player then needs two to three times as long for everything.
const playwright = require('playwright'), name = process.env.BROWSER || 'chromium';
// Firefox wants a graphics chip before it lets a page draw with it, and the machines of the tests have none.
const GL = { 'webgl.force-enabled': true, 'webgl.forbid-software': false };
/** [free]: sound without a click before it, for tests of the player alone. */
exports.launch = (free = false) => playwright[name].launch({
  chromium: { args: [`--autoplay-policy=${free ? 'no-user-gesture-required' : 'user-gesture-required'}`, '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', ...(process.env.SLOW ? ['--js-flags=--liftoff-only'] : [])] },
  firefox: { firefoxUserPrefs: free ? { ...GL, 'media.autoplay.default': 0, 'media.autoplay.blocking_policy': 0 } : { ...GL, 'media.autoplay.default': 1, 'media.autoplay.blocking_policy': 0 } },
  webkit: {},
}[name]);
exports.phone = playwright.devices[name === 'webkit' ? 'iPhone 15' : 'Pixel 7'];
exports.name = name;
