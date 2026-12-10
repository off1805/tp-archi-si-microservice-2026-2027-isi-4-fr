/** Utilitaires d'affichage (dates en français, initiales, couleurs d'avatar). */

const JOURS = ['dim.', 'lun.', 'mar.', 'mer.', 'jeu.', 'ven.', 'sam.'];
const MOIS = ['janv.', 'févr.', 'mars', 'avr.', 'mai', 'juin', 'juil.', 'août', 'sept.', 'oct.', 'nov.', 'déc.'];

/** Date ISO locale « AAAA-MM-JJ » (sans décalage UTC). */
export function isoJour(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const j = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${j}`;
}

export function aujourdhui(): string {
  return isoJour(new Date());
}

export function versDate(iso: string): Date {
  const [a, m, j] = iso.slice(0, 10).split('-').map(Number);
  return new Date(a, m - 1, j);
}

/** « lun. 7 déc. » ; « Aujourd'hui » / « Demain » quand c'est le cas. */
export function jourLisible(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = versDate(iso);
  const ecart = Math.round((d.getTime() - versDate(aujourdhui()).getTime()) / 86_400_000);
  if (ecart === 0) return "Aujourd'hui";
  if (ecart === 1) return 'Demain';
  return `${JOURS[d.getDay()]} ${d.getDate()} ${MOIS[d.getMonth()]}`;
}

export function heureCourte(h: string | null | undefined): string {
  return h ? h.slice(0, 5) : '—';
}

/** « 09:00–09:30 » à partir d'une heure et d'une durée. */
export function plage(h: string, dureeMin = 30): string {
  const [hh, mm] = h.split(':').map(Number);
  const fin = hh * 60 + mm + dureeMin;
  const f = `${String(Math.floor(fin / 60)).padStart(2, '0')}:${String(fin % 60).padStart(2, '0')}`;
  return `${heureCourte(h)}–${f}`;
}

export function horodatage(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return `${d.getDate()} ${MOIS[d.getMonth()]} ${d.getFullYear()} · ${String(d.getHours()).padStart(2, '0')}:${String(
    d.getMinutes(),
  ).padStart(2, '0')}`;
}

export function initiales(prenom?: string | null, nom?: string | null): string {
  return `${(prenom ?? '').charAt(0)}${(nom ?? '').charAt(0)}`.toUpperCase() || '?';
}

const TEINTES = ['#f6d77a', '#c9d8e6', '#ddd0e8', '#cfe5d6', '#f3c9b8', '#d9e1f7'];

export function teinte(cle: string): string {
  let h = 0;
  for (const c of cle) h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return TEINTES[h % TEINTES.length];
}

/** Lundi de la semaine contenant la date donnée. */
export function lundi(iso: string): Date {
  const d = versDate(iso);
  const decalage = (d.getDay() + 6) % 7;
  d.setDate(d.getDate() - decalage);
  return d;
}
