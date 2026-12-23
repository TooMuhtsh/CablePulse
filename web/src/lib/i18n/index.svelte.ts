// Langue de l'interface. Le français sert de clé partout : une traduction
// oubliée s'affiche en français, jamais en code.
import { client } from './client';
import { server } from './server';

export type Lang = 'fr' | 'en';

const current = $state<{ lang: Lang }>({ lang: document.documentElement.lang === 'en' ? 'en' : 'fr' });

export const lang = () => current.lang;

export function useLang(next: Lang) {
  current.lang = next;
  document.documentElement.lang = next;
}

/** Langue du système, au premier lancement. */
export const systemLang = (): Lang => (navigator.language.toLowerCase().startsWith('fr') ? 'fr' : 'en');

function fill(template: string, values: string[]): string {
  let next = 0;
  return template.replace(/\{(\d*)\}/g, (_, i: string) => values[i === '' ? next++ : Number(i)] ?? '');
}

/** Texte de l'interface ; `{}` y est remplacé par les valeurs, dans l'ordre. */
export function t(text: string, ...values: (string | number)[]): string {
  const template = current.lang === 'en' ? (client[text] ?? server[text] ?? text) : text;
  const out = fill(template, values.map(String));
  // En français, la ponctuation double ne passe pas seule à la ligne.
  return current.lang === 'fr' ? out.replace(/ (?=[:;?!»%])/g, '\u00A0').replace(/« /g, '«\u00A0') : out;
}

/** Les textes à trous du serveur, du plus précis au plus vague. */
const patterns = Object.entries(server)
  .filter(([fr]) => fr.includes('{}'))
  .map(([fr, en]) => ({
    fixed: fr.replaceAll('{}', '').length,
    regex: new RegExp(
      `^${fr
        .split('{}')
        .map((part) => part.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
        .join('(.*?)')}$`,
      's',
    ),
    en,
  }))
  .sort((a, b) => b.fixed - a.fixed);

/** Traduit un texte venu du serveur. Un nom d'appareil, inconnu, reste tel quel. */
export function toEnglish(text: string): string {
  const exact = server[text];
  if (exact !== undefined) return exact;
  for (const { regex, en } of patterns) {
    const found = regex.exec(text);
    if (found) return fill(en, found.slice(1).map(toEnglish));
  }
  // Des constats mis bout à bout : « 2-1 · USB-A · jumeau 1-1 ».
  for (const separator of [' · ', ', ']) {
    if (text.includes(separator)) return text.split(separator).map(toEnglish).join(separator);
  }
  // Majuscule ajoutée ou retirée en début de phrase.
  const first = text.charAt(0);
  const other = first === first.toLowerCase() ? first.toUpperCase() : first.toLowerCase();
  const swapped = server[other + text.slice(1)];
  if (swapped === undefined) return text;
  return (first === first.toLowerCase() ? swapped.charAt(0).toLowerCase() : swapped.charAt(0).toUpperCase()) + swapped.slice(1);
}

/** Champs saisis par l'utilisateur ou techniques : jamais traduits. */
const untouched = new Set(['cards', 'location', 'locations', 'ids', 'id', 'build', 'platform', 'os', 'tool_version', 'code', 'icon']);

/** Traduit une réponse du serveur, sauf en français. */
export function localize<T>(value: T): T {
  if (current.lang === 'fr') return value;
  const walk = (v: unknown, key = ''): unknown => {
    if (untouched.has(key)) return v;
    if (typeof v === 'string') return toEnglish(v);
    if (Array.isArray(v)) return v.map((item) => walk(item));
    if (v && typeof v === 'object') return Object.fromEntries(Object.entries(v).map(([k, item]) => [k, walk(item, k)]));
    return v;
  };
  return walk(value) as T;
}
