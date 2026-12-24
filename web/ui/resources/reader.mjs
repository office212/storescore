// What a screen reader is told. The page is one drawing; over it lies an unseen copy of plain elements, whose lines come from WebReader.kt.

const made = new Map(); let copy, news, lines, act, before = '', timer = 0, since = 0, known = '';
const set = (e, name, value) => { if (value == null) { if (e.hasAttribute(name)) e.removeAttribute(name); } else if (e.getAttribute(name) !== value) e.setAttribute(name, value); };
const text = (e, words) => { if (e.textContent !== words) e.textContent = words; };

const element = (key, tag, id, does) => {
  let e = made.get(key); if (e?.localName === tag) return e;
  e?.remove(); e = document.createElement(tag); made.set(key, e);
  if (tag === 'input') {
    e.type = 'range'; e.tabIndex = -1; const moved = () => { e.moved = performance.now(); }; e.oninput = moved;
    // The browser has rounded what it was told to one of its steps. From where things really are it goes on by as much as it went.
    e.onchange = () => { moved(); const to = +e.value; act(id, 'set', to <= +e.min || to >= +e.max ? to : e.at + to - e.from); };
  }
  else e.onclick = x => { x.stopPropagation(); act(id, does, 0); };
  // Writing happens in a field of the page itself, which a press on this one opens.
  e.onfocus = () => { if (e.getAttribute('role') === 'textbox') act(id, 'press', 0); };
  return e;
};

const CHECKED = ['checkbox', 'radio', 'switch'], WHOLE = [...CHECKED, 'button', 'heading', 'img', 'textbox', 'slider', 'progressbar'];
const tell = () => {
  timer = since = 0; const now = lines(); if (now === before) return; before = now;
  const [first, ...rest] = now.trimEnd().split('\n').map(l => l.split('\t')), seen = new Set(), way = [{ e: copy, last: null }], tops = [], later = [], fresh = [];
  const put = (up, key, e) => { const next = up.last ? up.last.nextSibling : up.e.firstChild; if (e !== next) up.e.insertBefore(e, next); up.last = e; seen.add(key); };
  const button = (up, id, does, name) => { const e = element(id + does, 'div', id, does); set(e, 'role', 'button'); text(e, name); put(up, id + does, e); };
  /** What stands behind an element and everything in it. */
  const close = depth => { while (later.length && later.at(-1).depth >= depth) later.pop().f(); };
  rest.forEach(([d, id, kind, state, x, y, w, h, value, name = '', deeds = ''], i) => {
    const depth = +d, has = f => state.includes(f), words = name.replaceAll('\r', '\n'), slider = kind === 'slider', holds = +(rest[i + 1]?.[0] ?? 0) > depth || has('+') || has('-');
    close(depth); const e = element(id, slider ? 'input' : 'div', id, 'press'), up = way[depth], old = e.dataset.said;
    set(e, 'role', slider ? null : kind || (holds && words ? 'group' : null));
    if (kind === 'textbox') { text(e, value); set(e, 'aria-label', words || null); e.tabIndex = -1; }
    else if (kind === 'img' || slider || kind === 'progressbar' || kind === 'dialog' || !WHOLE.includes(kind) && holds) set(e, 'aria-label', words || null);
    else { set(e, 'aria-label', null); text(e, words); }
    if (slider || kind === 'progressbar') {
      const [at, least, most, ...said] = value.split(' '), mine = performance.now() - (e.moved ?? -1e9) < 2000;
      // Twenty steps, as with the keys. With "any" one key leads to the end in Firefox, and with VoiceOver nothing moves.
      if (slider) { e.min = least; e.max = most; e.step = (most - least) / 20; if (!mine) { e.value = at; e.at = +at; e.from = +e.value; } set(e, 'dir', has('>') ? 'ltr' : null); }
      else { set(e, 'aria-valuemin', least); set(e, 'aria-valuemax', most); set(e, 'aria-valuenow', at); }
      // What moves by itself would be read out again and again to whoever rests on it.
      if (!slider || mine || document.activeElement !== e || !e.hasAttribute('aria-valuetext')) set(e, 'aria-valuetext', said.join(' ') || null);
    }
    set(e, 'aria-level', kind === 'heading' ? '2' : null); set(e, 'aria-modal', kind === 'dialog' ? 'true' : null); set(e, 'aria-disabled', has('d') ? 'true' : null);
    set(e, 'aria-checked', CHECKED.includes(kind) ? String(has('c')) : null); set(e, 'aria-current', has('s') ? 'true' : null);
    if (has('l') && words && words !== old) fresh.push(words); if (has('l')) e.dataset.said = words;
    const box = `left:${x}px;top:${y}px;width:${w}px;height:${h}px`; if (e.dataset.box !== box) { e.dataset.box = box; e.style.cssText = box; }
    put(up, id, e);
    // Nothing inside a button exists for a reader. What can be pressed on its own there stands behind it.
    const inside = WHOLE.includes(kind) ? up : { e, last: null }; way.length = depth + 1; way.push(inside);
    if (!depth) tops.push({ e, over: false, title: '' });
    const top = tops.at(-1); if (kind === 'dialog' || kind === 'button') top.over = true; if (kind === 'heading') top.title ||= words;
    if (has('-')) button(inside, id, 'back', first[1]);
    if (has('+')) later.push({ depth, f: () => button(inside, id, 'further', first[0]) });
    if (deeds) later.push({ depth, f: () => deeds.split('\r').forEach((n, i) => button(up, id, 'deed' + i, n)) });
  });
  close(0); for (const [key, e] of made) if (!seen.has(key)) { e.remove(); made.delete(key); }
  // Under an open dialog or menu nothing can be reached, for nobody.
  tops.forEach((t, i) => { t.e.inert = tops.slice(i + 1).some(o => o.over); });
  // A new screen or dialog is announced by its heading.
  const title = tops.at(-1)?.title ?? ''; if (title && title !== known) fresh.unshift(title); known = title; if (fresh.length) news.textContent = fresh.join('\n');
};

/** Something has changed. It is told when things have settled for a moment, but not later than a second from now. */
export const readerSoon = () => { if (!lines) return; const now = performance.now(); since ||= now; clearTimeout(timer); timer = setTimeout(tell, Math.max(0, Math.min(100, since + 1000 - now))); };

export const reader = (ask, press) => {
  copy = document.createElement('div'); copy.id = 'reader'; news = document.createElement('div'); news.id = 'news'; news.setAttribute('aria-live', 'polite'); document.body.append(copy, news);
  lines = ask; act = press; readerSoon();
  // Whoever scrolls changes nothing but places. Moving things have to come to rest first.
  for (const e of ['wheel', 'pointerup', 'touchend', 'keyup', 'resize']) addEventListener(e, () => { readerSoon(); setTimeout(readerSoon, 500); }, { capture: true, passive: true });
};
