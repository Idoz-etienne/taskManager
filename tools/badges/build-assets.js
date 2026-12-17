// Génère les images et les données d'animation des badges pour l'app (incrément 11).
//
// Usage : node tools/badges/build-assets.js <dossier badges du projet> <dossier de sortie>
//   ex. node tools/badges/build-assets.js /mnt/project-files/badges /tmp/badges-png
// puis : python3 tools/badges/to-webp.py /tmp/badges-png app/src/main/assets/badges
//
// Les SVG validés (generer_*.py) restent la source ; ce script les rend en PNG transparents
// (Chromium, comme les prototypes validés) et traduit les animations des prototypes
// (prototype_animation*.js) en JSON : unités du viewBox 120, une piste par calque.
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const SIZE = 480; // px : fiche 200 dp en xxhdpi ≈ 600 px, légèrement agrandie sans flou visible
const K = 160 / 120; // échelle des prototypes (badges affichés à 160 px)

const src = process.argv[2];
const out = process.argv[3];
fs.mkdirSync(out, { recursive: true });

// ------------------------------------------------------------ Specs des prototypes

function loadSpec(file) {
  const text = fs.readFileSync(path.join(src, file), 'utf8');
  const start = text.indexOf('const K');
  const end = text.indexOf('(async () =>');
  // eslint-disable-next-line no-new-func
  return new Function(text.slice(start, end) + '\nreturn spec;')();
}

const num = (s) => {
  s = String(s).trim();
  if (s.endsWith('deg')) return parseFloat(s);
  if (s.endsWith('px')) return parseFloat(s) / K;
  return parseFloat(s);
};

/** "translate(-40px,40px) scale(1.1) rotate(4deg)" -> composantes (viewBox). */
function parseTransform(t) {
  const r = { tx: 0, ty: 0, sx: 1, sy: 1, r: 0 };
  const re = /(\w+)\(([^)]*)\)/g;
  let m;
  while ((m = re.exec(t))) {
    const args = m[2].split(/[ ,]+/).filter(Boolean);
    switch (m[1]) {
      case 'translate': r.tx = num(args[0]); r.ty = args[1] ? num(args[1]) : 0; break;
      case 'translateX': r.tx = num(args[0]); break;
      case 'translateY': r.ty = num(args[0]); break;
      case 'scale': r.sx = num(args[0]); r.sy = args[1] !== undefined ? num(args[1]) : r.sx; break;
      case 'scaleX': r.sx = num(args[0]); break;
      case 'scaleY': r.sy = num(args[0]); break;
      case 'rotate': r.r = num(args[0]); break;
      default: throw new Error('transform inconnu : ' + m[1]);
    }
  }
  return r;
}

/** "inset(0 10px 0 0)" ou "circle(40px at 60px 60px)" -> découpe (viewBox). */
function parseClip(c) {
  let m = /^inset\(([^)]*)\)$/.exec(c.trim());
  if (m) {
    const v = m[1].split(/\s+/).map(num);
    while (v.length < 4) v.push(v[v.length === 3 ? 1 : 0]);
    return { t: 'inset', top: v[0], right: v[1], bottom: v[2], left: v[3] };
  }
  m = /^circle\((\S+) at (\S+) (\S+)\)$/.exec(c.trim());
  if (m) return { t: 'circle', r: num(m[1]), cx: num(m[2]), cy: num(m[3]) };
  throw new Error('découpe inconnue : ' + c);
}

const pivot = (p) => (p ? p.split(/\s+/).map(num) : null);

/** Keyframes Web Animations -> keyframes JSON (offsets complétés comme le navigateur). */
function keyframes(kfs) {
  const n = kfs.length;
  const offsets = kfs.map((k) => (k.offset !== undefined ? k.offset : null));
  if (offsets[0] === null) offsets[0] = 0;
  if (offsets[n - 1] === null) offsets[n - 1] = 1;
  for (let i = 1; i < n - 1; i++) {
    if (offsets[i] === null) {
      let j = i;
      while (offsets[j] === null) j++;
      const a = offsets[i - 1];
      const b = offsets[j];
      for (let k = i; k < j; k++) offsets[k] = a + ((b - a) * (k - i + 1)) / (j - i + 1);
    }
  }
  return kfs.map((k, i) => {
    const o = { o: +offsets[i].toFixed(4) };
    if (k.transform !== undefined) Object.assign(o, parseTransform(k.transform));
    if (k.opacity !== undefined) o.a = k.opacity;
    if (k.clipPath !== undefined) o.clip = parseClip(k.clipPath);
    if (k.easing === 'step-end') o.step = true;
    return o;
  });
}

const track = (kf, delay, dur, piv, easing) => ({ delay, dur, easing: easing || 'ease-out', pivot: pivot(piv), kf: keyframes(kf) });

// ------------------------------------------------------------------ Rendu

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: SIZE, height: SIZE }, deviceScaleFactor: 1 });

  async function render(svgText, file, hideExcept) {
    await page.setContent(
      `<html><body style="margin:0;background:transparent"><div id="s" style="width:${SIZE}px;height:${SIZE}px">${svgText}</div>
      <style>#s svg{width:${SIZE}px;height:${SIZE}px;display:block;overflow:visible}</style></body></html>`,
    );
    if (hideExcept !== undefined) {
      await page.evaluate((keep) => {
        [...document.querySelectorAll('#s svg > g')].forEach((g, i) => { if (i !== keep) g.style.display = 'none'; });
      }, hideExcept);
    }
    await page.screenshot({ path: path.join(out, file + '.png'), omitBackground: true, clip: { x: 0, y: 0, width: SIZE, height: SIZE } });
  }

  const read = (...p) => fs.readFileSync(path.join(src, ...p), 'utf8').replace(/<metadata>[\s\S]*?<\/metadata>/g, '');
  const anims = {};

  /** Rend final, verrouillé, fond et éléments d'un badge ; renvoie l'ordre d'empilement des éléments. */
  async function base(dir, name) {
    await render(read(dir, name + '.svg'), name);
    await render(read(dir, name + '-verrouille.svg'), name + '-verrouille');
    await render(read(dir, 'calques', name + '-fond.svg'), name + '-fond');
    const finalSvg = fs.readFileSync(path.join(src, dir, name + '.svg'), 'utf8');
    const layers = fs.readdirSync(path.join(src, dir, 'calques'))
      .filter((f) => f.startsWith(name + '-element'))
      .map((f) => f.slice(name.length + 1, -4));
    for (const l of layers) await render(read(dir, 'calques', `${name}-${l}.svg`), `${name}-${l}`);
    // Même règle que les prototypes : ordre des calques = position dans le badge final.
    return layers
      .map((l) => [l, finalSvg.indexOf(fs.readFileSync(path.join(src, dir, 'calques', `${name}-${l}.svg`), 'utf8').split('\n')[1])])
      .sort((a, b) => a[1] - b[1])
      .map((a) => a[0]);
  }

  // ---------------------------------------------------------- Socle (S01–S12)
  const socle = loadSpec('prototype_animation.js');
  for (const name of Object.keys(socle)) {
    await base('.', name);
    const sp = socle[name];
    const element = { img: name + '-element', track: track(sp[0], 950, 600, sp[1], 'ease-out') };
    const layers = [element];
    if (sp[2]) {
      const el2 = { img: name + '-element2', track: track(sp[2], sp[3], sp[4], null, 'ease-out') };
      if (sp[5]) layers.unshift(el2); else layers.push(el2);
    }
    anims[name.slice(0, 3)] = { name, layers };
  }

  // ------------------------------------------------------ Surprises (R01–R30)
  const surprises = loadSpec('prototype_animation_surprises.js');
  for (const name of Object.keys(surprises)) {
    const order = await base('surprises', name);
    const sp = surprises[name];
    const layers = order.map((l) => {
      const t = (sp.layers || {})[l];
      const layer = { img: `${name}-${l}` };
      if (t) {
        layer.track = track(t[0], t[1], t[2], t[3], t[4]);
        if (t[5]) layer.clip = parseClip(t[5]);
      }
      return layer;
    });
    const anim = { name, layers };
    if (sp.group) anim.group = track(sp.group[0], 950, 600, sp.group[1], 'ease-out');
    anims[name.slice(0, 3)] = anim;
  }

  // ------------------------------------------------------- Héritage (H01–H08)
  const heritage = loadSpec('prototype_animation_heritage.js');
  let seed = 7;
  const rnd = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
  for (const name of Object.keys(heritage)) {
    await base('heritage', name);
    const sp = heritage[name];
    const starsSvg = read('heritage', 'calques', name + '-element2.svg');
    await page.setContent(`<div id="s" style="width:120px;height:120px">${starsSvg}</div><style>#s svg{width:120px;height:120px}</style>`);
    const boxes = await page.evaluate(() => [...document.querySelectorAll('#s svg > g')].map((g) => {
      const b = g.getBBox();
      return [b.x + b.width / 2, b.y + b.height / 2];
    }));
    for (let i = 0; i < boxes.length; i++) await render(starsSvg, `${name}-star${i + 1}`, i);
    // Même tirage que le prototype validé (graine 7, badges dans cet ordre).
    const ts = boxes.map(() => sp[2] + rnd() * sp[3]).sort((a, b) => a - b);
    const order = boxes.map((g, i) => [i, rnd()]).sort((a, b) => a[1] - b[1]).map((a) => a[0]);
    const starTracks = new Array(boxes.length);
    order.forEach((gi, i) => {
      const big = 1.2 + rnd() * 0.4;
      const kf = [{ transform: 'scale(0)', opacity: 0 }, { transform: `scale(${big})`, opacity: 1, offset: 0.55 }, { transform: 'scale(0.9)', offset: 0.8 }, { transform: 'scale(1)', opacity: 1 }];
      const t = track(kf, Math.round(ts[i]), 380, null, 'ease-out');
      t.pivot = boxes[gi].map((v) => +v.toFixed(2));
      starTracks[gi] = { img: `${name}-star${gi + 1}`, track: t };
    });
    const main = { img: name + '-element', track: track(sp[0], 950, 600, sp[1], 'ease-out') };
    // Lune au-dessus des étoiles (badges de tâches) ; planète sous ses lunes et étoiles (années).
    const layers = sp[2] === 1350 ? [...starTracks, main] : [main, ...starTracks];
    anims[name.slice(0, 3)] = { name, layers };
  }

  await browser.close();
  fs.writeFileSync(path.join(out, 'animations.json'), JSON.stringify(anims));
  console.log(Object.keys(anims).length + ' badges');
})();
