// Accès au serveur local de l'application, et types de la présentation
// calculée côté Rust (crate cablepulse-present). Le futur site web fournira
// les mêmes données à partir d'un rapport déposé.

import { localize, t, type Lang } from './i18n/index.svelte';

export type Level = 'ok' | 'info' | 'warning' | 'problem';
export type SpeedVerdict = 'at_max' | 'below' | 'unknown' | 'problem';

export interface Fact {
  label: string;
  value: string;
}

export interface DeviceView {
  name: string;
  location: string;
  ids: string | null;
  is_hub: boolean;
  speed: string | null;
  speed_mbps: number | null;
  max: string | null;
  max_mbps: number | null;
  verdict: SpeedVerdict;
  verdict_label: string | null;
  facts: Fact[];
  /** Fiche complète, rangée par rubriques. */
  sections: { title: string; icon: string; facts: Fact[] }[];
  children: DeviceView[];
}

export interface PlugView {
  kind: 'usb_c' | 'usb_a';
  label: string;
  capability: string | null;
  capability_mbps: number | null;
  locations: string[];
  display: string | null;
  devices: DeviceView[];
}

export interface ControllerView {
  id: string;
  name: string | null;
  ports: string[];
  internal_ports: number;
  devices: DeviceView[];
}

export interface LinkUsage {
  label: string;
  max: string | null;
  usage_percent: number | null;
  source: string;
}

export interface DisplayView {
  name: string;
  internal: boolean;
  connection: string | null;
  mode: string | null;
  native: string | null;
  below_native: boolean;
  mirrored: boolean;
  transport: string | null;
  gpu: string | null;
  link: LinkUsage | null;
}

export interface FindingView {
  code: string;
  level: Level;
  confidence: string;
  subject: string;
  title: string;
  detail: string;
}

export interface LinkView {
  duration_s: number;
  ports: {
    place: string;
    name: string | null;
    ids: string | null;
    connections: number;
    errors: number;
    detail: string[];
  }[];
  controller_errors: number;
}

export interface Presentation {
  os: string;
  tool_version: string;
  generated_at: number | null;
  summary: { level: Level; problems: number; warnings: number; label: string };
  plugs: PlugView[];
  internal: DeviceView[];
  controllers: ControllerView[];
  displays: DisplayView[];
  usb4: { name: string; role: string }[];
  typec_ports: { id: string; connected: boolean; roles: string | null; cable: string | null }[];
  findings: FindingView[];
  link_diagnostics: LinkView | null;
  notes: string[];
}

export type Outcome =
  | 'no_data'
  | 'not_recognized'
  | 'usb2_limited'
  | 'below_capability'
  | 'port_limited'
  | 'link_dropped'
  | 'ok';

export interface CableVerdict {
  outcome: Outcome;
  severity: 'info' | 'warning' | 'problem';
  title: string;
  detail: string;
  device: string | null;
  speed: string | null;
  /** Notes en bref : transfert, charge (test avec le téléphone), général. */
  scores?: Score[];
  /** Le détail rangé, une ligne par constat. */
  facts?: { label: string; value: string }[];
  /** Le conseil, en une phrase. */
  advice?: string;
}

export type Tone = 'good' | 'fair' | 'bad' | 'unknown';

export interface Score {
  criterion: 'transfer' | 'charge' | 'contacts' | 'overall';
  rating: string;
  tone: Tone;
  value?: string;
}

export const criterionLabel: Record<Score['criterion'], string> = {
  transfer: 'Transfert',
  charge: 'Charge',
  contacts: 'Contacts',
  overall: 'Général',
};

/** Étape de l'assistant « Tester un câble ». */
export type CableStep = 'closed' | 'intro' | 'watch' | 'verdict';
/** Étape de l'assistant « Tester avec mon téléphone ». */
export type PhoneStep = 'closed' | 'intro' | 'running' | 'verdict';

export interface ProbeProgress {
  /** `contacts` : l'utilisateur plie le câble (test des faux contacts). */
  phase: 'searching' | 'approval' | 'measuring' | 'contacts';
  text: string;
  probe: string | null;
  /** Ce que voit la recherche du téléphone. */
  detail: string | null;
  /** Action proposée : ouvrir les connexions réseau de Windows. */
  action: 'network_connections' | null;
  /** Secondes restantes de l'étape en cours. */
  countdown: number | null;
}

/** Fiche d'un câble, gardée d'un lancement à l'autre. */
export interface Card {
  id: number;
  name: string;
  length: string;
  price: string;
  note: string;
  best_label: string | null;
  best_mbps: number | null;
  /** Le dernier test est moins bon qu'un précédent. */
  worse: boolean;
  /** Du plus ancien au plus récent ; `time` en secondes depuis 1970. */
  tests: { time: number; verdict: CableVerdict }[];
}

/** Champs envoyés pour créer ou modifier une fiche ; un champ absent ne change pas. */
export interface CardEdit {
  id?: number;
  name: string;
  length?: string;
  price?: string;
  note?: string;
  /** Ranger le dernier test dans la fiche. */
  attach?: boolean;
}

export type Theme = 'auto' | 'light' | 'dark';

export interface State {
  presentation: Presentation | null;
  error: string | null;
  live: boolean;
  platform: string;
  elevated: boolean;
  build: string;
  cable: { remaining_s: number; detected: string[]; listens_link_errors: boolean } | null;
  cable_results: CableVerdict[];
  deep: { elapsed_s: number; events: number } | null;
  message: { level: 'ok' | 'error' | 'elevation' | 'handoff'; text: string } | null;
  theme: Theme;
  /** Absente au tout premier lancement. */
  lang: Lang | null;
  /** Notification au branchement, fenêtre en arrière-plan. */
  notifications: boolean;
  cards: Card[];
  /** Le dernier test est déjà rangé dans une fiche. */
  result_kept: boolean;
  /** Version du rapport, augmentée à chaque analyse automatique. */
  version: number;
  /** Test avec le téléphone en cours. */
  probe: ProbeProgress | null;
}

// Le jeton arrive dans l'adresse ouverte par l'application ; on le garde
// pour la session et on le retire de la barre d'adresse.
const token: string = (() => {
  const fromUrl = new URLSearchParams(location.search).get('t');
  if (fromUrl) {
    sessionStorage.setItem('cablepulse-token', fromUrl);
    history.replaceState(null, '', location.pathname);
    return fromUrl;
  }
  return sessionStorage.getItem('cablepulse-token') ?? '';
})();

async function call(method: 'GET' | 'POST', path: string, body?: unknown): Promise<State> {
  const response = await fetch(`./api/${path}`, { method, headers: { 'X-Token': token }, body: body === undefined ? undefined : JSON.stringify(body) });
  if (!response.ok) {
    throw new Error(t('Le serveur local a répondu {}', response.status));
  }
  return localize((await response.json()) as State);
}

export const api = {
  state: () => call('GET', 'state'),
  /** Répond au prochain branchement ou débranchement (ou après 25 s). */
  wait: (version: number) => call('GET', `wait?v=${version}`),
  refresh: () => call('POST', 'refresh'),
  exportReport: () => call('POST', 'export'),
  cableStart: () => call('POST', 'cable/start'),
  cableFinish: () => call('POST', 'cable/finish'),
  cableCancel: () => call('POST', 'cable/cancel'),
  cableClear: () => call('POST', 'cable/clear'),
  deepStart: () => call('POST', 'deep/start'),
  deepFinish: () => call('POST', 'deep/finish'),
  elevate: () => call('POST', 'elevate'),
  /** `contacts` : ajoute le test des faux contacts. */
  probeStart: (contacts: boolean) => call('POST', contacts ? 'probe/start-contacts' : 'probe/start'),
  probeCancel: () => call('POST', 'probe/cancel'),
  openNetworkConnections: () => call('POST', 'open/network-connections'),
  setTheme: (theme: Theme) => call('POST', `theme/${theme}`),
  setLang: (lang: Lang) => call('POST', `lang/${lang}`),
  setNotifications: (on: boolean) => call('POST', `notifications/${on ? 'on' : 'off'}`),
  /** Premier plan ou non : le serveur ne notifie que dans le second cas. */
  setFocused: (focused: boolean) => fetch(`/api/window/${focused ? 'focused' : 'away'}`, { method: 'POST', headers: { 'X-Token': token } }),
  saveCard: (card: CardEdit) => call('POST', 'cards/save', card),
  deleteCard: (id: number) => call('POST', `cards/delete/${id}`),
  /** La fenêtre se ferme : le serveur s'arrête s'il n'a plus de nouvelles. */
  bye: () => {
    fetch('./api/bye', { method: 'POST', keepalive: true, headers: { 'X-Token': token } }).catch(() => {});
  },
};

/** Largeur relative d'une vitesse sur une échelle logarithmique (12 Mb/s à 80 Gb/s). */
export function speedRatio(mbps: number | null): number {
  if (!mbps) return 0;
  const min = Math.log10(1);
  const max = Math.log10(80_000);
  return Math.max(0.04, Math.min(1, (Math.log10(mbps) - min) / (max - min)));
}

/** Applique un thème à la page (« auto » suit le système). */
export function applyTheme(theme: Theme) {
  if (theme === 'auto') delete document.documentElement.dataset.theme;
  else document.documentElement.dataset.theme = theme;
}

/** Icône et teinte d'un verdict de câble. */
export function verdictLook(v: CableVerdict): { icon: 'error' | 'warning' | 'checkCircle' | 'info'; tone: string } {
  if (v.severity === 'problem') return { icon: 'error', tone: 'problem' };
  if (v.severity === 'warning') return { icon: 'warning', tone: 'warning' };
  if (v.outcome === 'ok') return { icon: 'checkCircle', tone: 'ok' };
  return { icon: 'info', tone: 'info' };
}
