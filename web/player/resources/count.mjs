// How much does this page load in a month? GitHub Pages asks its projects to stay below 100 GB, and tells nobody how much it was. But GitHub counts how often a
// file of a release is fetched. So for about every ten megabytes the page asks for a tiny one that has the name of the month; .github/counter.py reads how often
// that was. No cookies, not a word about the visitor, and nobody hears of it but GitHub, which sends the page as well. Every thread that loads something brings
// this file along and counts for itself.

/** Where the project is published. A copy of it counts for itself, a test and a computer of one's own not at all. */
const [, who] = /^([\w-]+)\.github\.io$/.exec(location.hostname) ?? [], what = location.pathname.split('/')[1];
// Safari's page is set apart and may ask no other server for anything. Its service worker may: see sw.js.
const at = globalThis.crossOriginIsolated ? new URL('../../counter/', import.meta.url).href : `https://github.com/${who}/${what}/releases/download/counter/`;
const EACH = 10e6;
// Where the first step falls is left to chance. Or whoever loads less than one step would never count.
let left = Math.random() * EACH;
const count = bytes => {
  for (left -= bytes; left <= 0; left += EACH) {
    fetch(`${at}${new Date().toISOString().slice(0, 7)}.txt`, { mode: 'no-cors', credentials: 'omit', referrerPolicy: 'no-referrer', cache: 'no-store' }).catch(() => { });
  }
};
// What came out of the browser's own store has no size here, nor has what comes from elsewhere.
if (who && what) try { new PerformanceObserver(l => { for (const e of l.getEntries()) count(e.transferSize || 0); }).observe({ type: 'resource', buffered: true }); } catch (e) { }
