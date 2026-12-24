// The browser that the tests use: Chromium, or what BROWSER names (firefox, webkit).
const playwright = require('playwright'), name = process.env.BROWSER || 'chromium';
/** [free]: sound without a click before it, for tests of the player alone. */
exports.launch = (free = false) => playwright[name].launch({
  chromium: { args: [`--autoplay-policy=${free ? 'no-user-gesture-required' : 'user-gesture-required'}`, '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] },
  firefox: { firefoxUserPrefs: free ? { 'media.autoplay.default': 0, 'media.autoplay.blocking_policy': 0 } : { 'media.autoplay.default': 1, 'media.autoplay.blocking_policy': 0 } },
  webkit: {},
}[name]);
exports.phone = playwright.devices[name === 'webkit' ? 'iPhone 15' : 'Pixel 7'];
exports.name = name;
