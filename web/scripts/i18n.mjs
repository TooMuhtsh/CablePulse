// Vérifie que tout texte visible a sa traduction anglaise : ceux de
// l'interface (appels à `t`) et ceux de l'exécutable (littéraux Rust).
//   npm run i18n
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { client } from '../src/lib/i18n/client.ts';
import { server } from '../src/lib/i18n/server.ts';

const root = join(import.meta.dirname, '../..');
const missing = [];

// --- Traductions elles-mêmes : autant de trous des deux côtés.
for (const [fr, en] of [...Object.entries(client), ...Object.entries(server)]) {
  const holes = (s) => (s.match(/\{\d*\}/g) ?? []).length;
  if (holes(fr) !== holes(en)) missing.push(`trous différents : ${fr}`);
}

// --- Interface.
const files = readdirSync(join(root, 'web/src'), { recursive: true }).filter((f) => /\.(svelte|ts)$/.test(f) && !f.includes('i18n'));
const literal = `'(?:[^'\\\\]|\\\\.)*'|"(?:[^"\\\\]|\\\\.)*"`;
const known = (text) => text in client || text in server;
for (const file of files) {
  const source = readFileSync(join(root, 'web/src', file), 'utf8');
  const call = new RegExp(`(?<![\\w.])t\\(\\s*(?:[^'"()\`]*(?:'[a-z]+'\\s*)?\\?\\s*)?(${literal})(?:\\s*:\\s*(${literal}))?`, 'g');
  for (const found of source.matchAll(call))
    for (const text of found.slice(1)) if (text && !known(text.slice(1, -1).replace(/\\(.)/g, '$1'))) missing.push(`${file} : ${text}`);
  // Tables de textes passées à `t` par variable.
  for (const [, text] of source.matchAll(/(?:(?:label|name): |run\(api\.\w+, )('[^']*')/g)) if (!known(text.slice(1, -1))) missing.push(`${file} : ${text}`);
}

// --- Exécutable. Les textes de la console restent en français.
const rust = [
  ...['present', 'audit', 'model'].flatMap((c) => sources(`crates/cablepulse-${c}/src`)),
  ...['error', 'windows', 'linux', 'network', 'windows_etw', 'windows_gpu', 'lib', 'watch', 'deep', 'windows_display'].map(
    (f) => `crates/cablepulse-collect/src/${f}.rs`,
  ),
  ...['gui', 'probe', 'session', 'cards'].map((f) => `crates/cablepulse/src/${f}.rs`),
];
function sources(dir) {
  return readdirSync(join(root, dir), { recursive: true }).filter((f) => f.endsWith('.rs')).map((f) => join(dir, f));
}

/** Littéraux de chaîne d'un fichier Rust, hors commentaires et tests. */
function literals(source) {
  const out = [];
  const end = source.search(/^#\[cfg\(test\)\]\s*\nmod /m);
  const s = end < 0 ? source : source.slice(0, end);
  for (let i = 0; i < s.length; i++) {
    if (s.startsWith('//', i)) i = s.indexOf('\n', i);
    else if (/^'(?:\\.[^']*|[^'\\])'/.test(s.slice(i, i + 12))) i = s.indexOf("'", i + 2);
    else if (/^r#*"/.test(s.slice(i, i + 6)) && !/\w/.test(s[i - 1] ?? '')) {
      const close = `"${s.slice(i + 1).match(/^#*/)[0]}`;
      const from = s.indexOf('"', i) + 1;
      i = s.indexOf(close, from) + close.length - 1;
    } else if (s[i] === '"') {
      let j = i + 1;
      while (s[j] !== '"') j += s[j] === '\\' ? 2 : 1;
      const before = s.slice(0, i);
      out.push({ text: s.slice(i + 1, j).replace(/\\\n\s*/g, '').replace(/\\"/g, '"'), before: before.slice(-40), line: before.split('\n').length });
      i = j;
    }
    if (i < 0) break;
  }
  return out;
}

// Jamais affichés dans la fenêtre : réponses HTTP, page d'attente, et les
// explications longues d'un verdict, remplacées par ses mesures (`facts`).
const hidden = [
  /^(Forbidden|Not found|Unauthorized|Bad request|Thunderbolt|Ports|Loopback|cet ordinateur|<html .*|Ouvrez cette adresse .*)$/s,
  /^ (Attention|Quand on plie|Le câble a été plié|Débit mesuré|Plus de 480|Le débit est resté|Charge :|Le téléphone est alimenté)/,
  /^(\{\} (a été détecté|sait faire|fonctionne en)|Le câble transporte les données \(|La connexion avec \{\} a lâché|\{\} n'a pas été retrouvé).*\{\}$/,
];
const french = /[éèêàùçîôÉÀ«]|[a-z]{2,} [a-z]{2,}|^[A-Z][a-zé]{4,}$|\b(le|la|les|de|du|des|un|une|et)\b/;
for (const file of rust) {
  let source;
  try {
    source = readFileSync(join(root, file), 'utf8');
  } catch {
    continue;
  }
  for (const { text, before, line } of literals(source)) {
    if (!french.test(text) || /(expect\(|eprintln!\(|println!\(|serde\([^)]*|doc = |feature = |allow\()\s*$/.test(before)) continue;
    const key = text.replace(/\{\{/g, '{').replace(/\{[^{}]*\}/g, '{}');
    if (hidden.some((h) => h.test(key))) continue;
    // Un nom compté : « {n} » est ajouté devant.
    if (![key, key.trim(), `{} ${key}`, `{}${key}{}`].some(known)) missing.push(`${file}:${line} : ${key}`);
  }
}

if (missing.length) {
  console.error(`${missing.length} texte(s) sans traduction :\n${missing.join('\n')}`);
  process.exit(1);
}
console.log(`Traduction complète : ${Object.keys(client).length + Object.keys(server).length} textes.`);
