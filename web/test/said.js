// Runs in the player's worker before the player. What a worker writes on the console does not get out of Safari, so the page is told as well.
const warn = console.warn;
console.warn = (...a) => { if (a[0] === 'late') postMessage({ late: a.slice(1).join(' ') }); warn.apply(console, a); };
