// Not part of the app: runs the real page script (app/src/main/assets/web/index.html) in a
// small fake browser and feeds it every view the fuzz test saved, the way a phone gets them.
// It reports script errors and screens that show "undefined", "NaN", "[object ...]" or "null",
// and taps random buttons to try the click handlers too.
//
//   1. Save views:  $env:CLEAN_PAGE_CORPUS = "<folder>"; .\gradlew.bat :app:testDebugUnitTest --tests '*FuzzTest*' --rerun
//   2. Check them:  node app/src/test/js/page-check.mjs <folder>
//
// Plain Node, no packages. Exit code 1 if anything was found.
import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const html = fs.readFileSync(path.join(here, "../../main/assets/web/index.html"), "utf8");
const script = html.slice(html.indexOf("<script>") + 8, html.lastIndexOf("</script>"));
const dir = process.argv[2];
if (!dir) { console.error("usage: node page-check.mjs <corpus folder>"); process.exit(2); }

// ---------------- a fake browser, just enough for this page ----------------
function makeWindow(sent) {
  class Node {}
  class Text extends Node {
    constructor(t) { super(); this.data = String(t); this.parentNode = null; }
    get textContent() { return this.data; }
    set textContent(t) { this.data = String(t); }
  }
  class ClassList {
    constructor(el) { this.el = el; }
    get set() { return new Set(this.el.className.split(/\s+/).filter(Boolean)); }
    add(...c) { const s = this.set; c.forEach(x => s.add(x)); this.el.className = [...s].join(" "); }
    remove(...c) { const s = this.set; c.forEach(x => s.delete(x)); this.el.className = [...s].join(" "); }
    toggle(c, force) { const on = force === undefined ? !this.set.has(c) : !!force; on ? this.add(c) : this.remove(c); return on; }
    contains(c) { return this.set.has(c); }
  }
  let root = null;
  class Element extends Node {
    constructor(tag) {
      super();
      this.tagName = tag.toUpperCase(); this.childNodes = []; this.parentNode = null; this.attrs = {};
      this.className = ""; this.listeners = {}; this.style = { setProperty() {} }; this.dataset = {};
      this.classList = new ClassList(this); this.value = ""; this.disabled = false; this.hidden = false;
      this.width = 300; this.height = 150; this.selectionStart = 0; this.selectionEnd = 0;
    }
    get children() { return this.childNodes.filter(c => c instanceof Element); }
    get firstChild() { return this.childNodes[0] || null; }
    get lastChild() { return this.childNodes[this.childNodes.length - 1] || null; }
    get parentElement() { return this.parentNode; }
    get id() { return this.attrs.id || ""; }
    get isConnected() { let n = this; while (n) { if (n === root) return true; n = n.parentNode; } return false; }
    get textContent() { return this.childNodes.map(c => c.textContent).join(""); }
    set textContent(t) { this.childNodes.forEach(c => { c.parentNode = null; }); this.childNodes = [new Text(t)]; this.childNodes[0].parentNode = this; }
    setAttribute(k, v) { this.attrs[k] = String(v); if (k === "class") this.className = String(v); if (k === "value") this.value = String(v); }
    getAttribute(k) { return k in this.attrs ? this.attrs[k] : null; }
    removeAttribute(k) { delete this.attrs[k]; }
    toggleAttribute(k, on) { on ? (this.attrs[k] = "") : delete this.attrs[k]; }
    addEventListener(type, fn) { (this.listeners[type] ||= []).push(fn); }
    removeEventListener(type, fn) { this.listeners[type] = (this.listeners[type] || []).filter(f => f !== fn); }
    adopt(c) {
      const node = c instanceof Node ? c : new Text(c);
      if (node.parentNode) node.parentNode.childNodes = node.parentNode.childNodes.filter(x => x !== node);
      node.parentNode = this;
      return node;
    }
    append(...cs) { cs.forEach(c => this.childNodes.push(this.adopt(c))); }
    appendChild(c) { this.append(c); return c; }
    prepend(...cs) { this.childNodes.unshift(...cs.map(c => this.adopt(c))); }
    insertBefore(c, ref) { const n = this.adopt(c); const i = this.childNodes.indexOf(ref); i < 0 ? this.childNodes.push(n) : this.childNodes.splice(i, 0, n); return c; }
    replaceChildren(...cs) { this.childNodes.forEach(c => { c.parentNode = null; }); this.childNodes = []; this.append(...cs); }
    replaceWith(c) { const p = this.parentNode; if (!p) return; const i = p.childNodes.indexOf(this); const n = p.adopt(c); p.childNodes.splice(p.childNodes.indexOf(this), 1, n); this.parentNode = null; void i; }
    remove() { if (this.parentNode) { this.parentNode.childNodes = this.parentNode.childNodes.filter(x => x !== this); this.parentNode = null; } }
    before(c) { this.parentNode && this.parentNode.insertBefore(c, this); }
    after(c) { const p = this.parentNode; if (!p) return; const i = p.childNodes.indexOf(this); p.childNodes.splice(i + 1, 0, p.adopt(c)); }
    contains(n) { while (n) { if (n === this) return true; n = n.parentNode; } return false; }
    closest(sel) { let n = this; while (n) { if (n instanceof Element && matches(n, sel)) return n; n = n.parentNode; } return null; }
    focus() { doc.activeElement = this; }
    blur() { if (doc.activeElement === this) doc.activeElement = doc.body; }
    select() {}
    setSelectionRange(a, b) { this.selectionStart = a; this.selectionEnd = b; }
    scrollIntoView() {}
    setPointerCapture() {}
    releasePointerCapture() {}
    getBoundingClientRect() { return { left: 0, top: 0, width: 300, height: 300, right: 300, bottom: 300, x: 0, y: 0 }; }
    get clientWidth() { return 300; }
    get clientHeight() { return 300; }
    get offsetWidth() { return 300; }
    getContext() { return new Proxy({}, { get: (t, k) => (k in t ? t[k] : () => {}), set: (t, k, v) => { t[k] = v; return true; } }); }
    querySelectorAll(sel) { const out = []; const walk = n => n.children.forEach(c => { if (matches(c, sel)) out.push(c); walk(c); }); walk(this); return out; }
    querySelector(sel) { return this.querySelectorAll(sel)[0] || null; }
    get innerHTML() { return ""; }
  }
  function matches(el, sel) {
    if (sel.startsWith(".")) return el.classList.contains(sel.slice(1));
    if (sel.startsWith("#")) return el.id === sel.slice(1);
    return el.tagName === sel.toUpperCase();
  }
  const doc = {
    createElement: t => new Element(t),
    createElementNS: (ns, t) => new Element(t),
    createTextNode: t => new Text(t),
    documentElement: new Element("html"),
    body: new Element("body"),
    visibilityState: "visible",
    addEventListener() {},
    getElementById: id => (id === "app" ? root : id === "rules" ? rules : root.querySelectorAll("#" + id)[0] || null),
    querySelector: sel => root.querySelector(sel),
    querySelectorAll: sel => root.querySelectorAll(sel),
  };
  root = new Element("div"); root.setAttribute("id", "app");
  // The page's own body: <div id="app"> and <dialog id="rules">.
  const rules = new Element("dialog"); rules.setAttribute("id", "rules");
  rules.showModal = () => { rules.open = true; }; rules.close = () => { rules.open = false; };
  doc.body.append(root, rules);
  doc.activeElement = doc.body;
  const storage = () => { const m = new Map(); return { getItem: k => (m.has(k) ? m.get(k) : null), setItem: (k, v) => m.set(k, String(v)), removeItem: k => m.delete(k) }; };
  class WebSocket {
    constructor() { this.readyState = 1; }
    send(data) { sent.push(data); }
    close() {}
  }
  const win = {
    document: doc, Node, Element, Text,
    location: { hash: "#1234", host: "page.test", reload() {} },
    localStorage: storage(), sessionStorage: storage(),
    WebSocket,
    navigator: { vibrate(p) { buzzes.push(Array.isArray(p) ? p.join(",") : String(p)); return true; }, userAgent: "page-check" },
    performance: { now: () => Date.now() },
    crypto: { getRandomValues: a => { for (let i = 0; i < a.length; i++) a[i] = (i * 37) & 255; return a; } },
    setTimeout: () => 0, clearTimeout() {}, setInterval: () => 0, clearInterval() {},
    requestAnimationFrame: () => 0, cancelAnimationFrame() {},
    matchMedia: () => ({ matches: false, addEventListener() {} }),
    getComputedStyle: () => ({ getPropertyValue: () => "" }),
    addEventListener() {}, removeEventListener() {},
    confirm: () => false, alert() {},
    devicePixelRatio: 2, innerWidth: 390, innerHeight: 844,
    console,
  };
  win.window = win; win.self = win; win.globalThis = win;
  return { win, root };
}

// ---------------- checking ----------------
const BAD = /\bundefined\b|\bNaN\b|\[object |\bnull\b|\bInfinity\b/;
const problems = new Map();
let views = 0, clicks = 0, sequences = 0;
const buzzes = [];
const BUZZ = { "60,60,60": "turn", "25": "tick", "400": "time", "100,60,100,60,100": "alert", "150": "pause" };

function note(game, kind, detail) {
  const key = game + " " + kind;
  if (!problems.has(key)) problems.set(key, { count: 0, detail });
  problems.get(key).count++;
}

function textsOf(el, out = []) {
  for (const c of el.childNodes) {
    if (c.childNodes === undefined) out.push(c.data);
    else {
      for (const k of ["aria-label", "placeholder", "title", "alt"]) if (c.attrs[k]) out.push(c.attrs[k]);
      if (c.tagName === "INPUT" && c.value) out.push(c.value);
      textsOf(c, out);
    }
  }
  return out;
}

function lobby(players, away) {
  const f = ["L", String(players.length)];
  players.forEach((id, i) => f.push(id, i === 0 ? "Host" : `Player ${i}`, "0", id === away ? "0" : "1", i === 0 ? "1" : "0"));
  return f.concat(["", "0"]);
}

let seed = 1;
const rnd = n => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed % n; };

function runSequence(game, me, steps) {
  sequences++;
  const sent = [];
  const { win, root } = makeWindow(sent);
  const ctx = vm.createContext(win);
  try {
    vm.runInContext(script + "\n;globalThis.__t = { s, receive, render };", ctx, { filename: "index.html" });
  } catch (e) {
    note(game, "page script failed to load", String(e && e.stack || e));
    return;
  }
  const t = win.__t;
  const call = (what, fn, view) => {
    try { fn(); return true; } catch (e) {
      note(game, `${what} threw ${e && e.message}`, `${(e && e.stack || "").split("\n").slice(0, 3).join(" | ")}\n    view: ${view}`);
      return false;
    }
  };
  call("welcome", () => t.receive(["W", me]), "");
  for (const step of steps) {
    views++;
    const away = rnd(6) === 0 ? step.players[1 + rnd(step.players.length - 1)] : null;
    if (!call("lobby message", () => t.receive(lobby(step.players, away)), step.v)) continue;
    if (!call("drawing", () => t.receive(["G", game, step.v]), step.v)) continue;
    const check = when => {
      const bad = textsOf(root).find(x => BAD.test(x));
      if (bad) note(game, `screen shows "${bad.match(BAD)[0]}" ${when}`, `text: ${JSON.stringify(bad).slice(0, 160)}\n    view (${me}): ${step.v.slice(0, 400)}`);
    };
    check("after a new view");
    // Tap something now and then, as a player would.
    if (rnd(3) === 0) {
      const all = root.querySelectorAll("button").filter(b => !b.disabled && b.listeners.click);
      const inputs = root.querySelectorAll("input").filter(i => i.listeners.input);
      if (inputs.length && rnd(2) === 0) {
        const input = inputs[rnd(inputs.length)];
        input.value = ["a cat", "Zebra", "x", "café; ok", ""][rnd(5)];
        call("typing", () => input.listeners.input.forEach(fn => fn({ target: input, currentTarget: input, preventDefault() {} })), step.v);
      }
      // Hold buttons and the drawing pad: press, move, let go.
      const pressable = [];
      const walk = n => n.children.forEach(c => { if (c.listeners.pointerdown) pressable.push(c); walk(c); });
      walk(root);
      if (pressable.length && rnd(2) === 0) {
        const el = pressable[rnd(pressable.length)];
        const ev = (x, y) => ({ target: el, currentTarget: el, pointerId: 1, clientX: x, clientY: y, buttons: 1, preventDefault() {}, stopPropagation() {} });
        clicks++;
        call(`pressing ${el.tagName.toLowerCase()}.${el.className}`, () => {
          (el.listeners.pointerdown || []).forEach(fn => fn(ev(20, 20)));
          (el.listeners.pointermove || []).forEach(fn => fn(ev(80, 120)));
          (el.listeners.pointerup || []).forEach(fn => fn(ev(80, 120)));
          (el.listeners.pointercancel || []).forEach(fn => fn(ev(80, 120)));
        }, step.v);
      }
      if (all.length) {
        const b = all[rnd(all.length)];
        clicks++;
        const label = b.textContent.slice(0, 30);
        if (call(`tapping "${label}"`, () => b.listeners.click.forEach(fn => fn({ target: b, currentTarget: b, preventDefault() {}, stopPropagation() {}, clientX: 10, clientY: 10 })), step.v)) check(`after tapping "${label}"`);
      }
    }
  }
  for (const m of sent) {
    if (/[^ -~\u001F]/.test(m)) note(game, "sent a message with characters the host drops", JSON.stringify(m).slice(0, 200));
  }
}

const files = fs.readdirSync(dir).filter(f => f.endsWith(".jsonl"));
if (!files.length) { console.error("no .jsonl files in " + dir); process.exit(2); }
for (const file of files) {
  const seqs = new Map();
  for (const line of fs.readFileSync(path.join(dir, file), "utf8").split("\n")) {
    if (!line.trim()) continue;
    const e = JSON.parse(line);
    const key = `${e.run}|${e.me}`;
    if (!seqs.has(key)) seqs.set(key, { game: e.g, me: e.me, steps: [] });
    seqs.get(key).steps.push(e);
  }
  for (const q of seqs.values()) runSequence(q.game, q.me, q.steps);
}

console.log(`${sequences} phones, ${views} views drawn, ${clicks} taps`);
const cueCount = {};
buzzes.forEach(b => { const k = BUZZ[b] || "other " + b; cueCount[k] = (cueCount[k] || 0) + 1; });
console.log("cues (by buzz):", JSON.stringify(cueCount));
if (!problems.size) { console.log("No problems."); process.exit(0); }
for (const [k, p] of problems) console.log(`\n${k}  (x${p.count})\n    ${p.detail}`);
process.exit(1);
