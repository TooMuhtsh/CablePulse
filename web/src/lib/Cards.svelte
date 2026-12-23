<script lang="ts">
  import Icon from './Icon.svelte';
  import Scores from './Scores.svelte';
  import { lang, t, toEnglish } from './i18n/index.svelte';
  import type { Card, CardEdit, Score } from './api';

  let {
    cards,
    onsave,
    ondelete,
  }: { cards: Card[]; onsave: (card: CardEdit) => void; ondelete: (id: number) => void } = $props();

  /** Fiche ouverte en modification : une copie, pour pouvoir annuler. */
  let draft = $state<Required<Omit<CardEdit, 'attach'>> | null>(null);
  let toDelete = $state<Card | null>(null);

  // Les câbles les plus rapides d'abord.
  let sorted = $derived([...cards].sort((a, b) => (b.best_mbps ?? 0) - (a.best_mbps ?? 0) || a.name.localeCompare(b.name)));

  const date = (seconds: number) =>
    new Date(seconds * 1000).toLocaleDateString(lang() === 'fr' ? 'fr-FR' : 'en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

  // Les fiches gardent les textes d'origine : on les traduit à l'affichage.
  const say = (text: string) => (lang() === 'en' ? toEnglish(text) : text);
  const scores = (list: Score[]) => list.map((s) => ({ ...s, rating: say(s.rating), value: s.value && say(s.value) }));

  function edit(card: Card) {
    draft = { id: card.id, name: card.name, length: card.length, price: card.price, note: card.note };
  }

  function save() {
    if (!draft?.name.trim()) return;
    onsave({ ...draft });
    draft = null;
  }
</script>

{#if !cards.length}
  <p class="none">{t("Aucune fiche pour l'instant. Après un test, donnez un nom au câble : son résultat est gardé ici, même après fermeture.")}</p>
{/if}
<div class="grid">
  {#each sorted as card (card.id)}
    {@const last = card.tests.at(-1)}
    <article class="card">
      <header>
        <Icon name="cable" size={24} />
        <div class="title">
          <h3>{card.name}</h3>
          {#if card.length || card.price}<p class="sub">{[card.length, card.price].filter(Boolean).join(' · ')}</p>{/if}
        </div>
        <md-icon-button title={t('Modifier')} aria-label={t('Modifier « {} »', card.name)} onclick={() => edit(card)}><Icon name="edit" size={20} /></md-icon-button>
        <md-icon-button title={t('Supprimer')} aria-label={t('Supprimer « {} »', card.name)} onclick={() => (toDelete = card)}><Icon name="remove" size={20} /></md-icon-button>
      </header>
      {#if card.note}<p class="note">{card.note}</p>{/if}
      <p>{t('Meilleure vitesse')}{t(' : ')}<strong>{card.best_label ? say(card.best_label) : t('inconnue')}</strong></p>
      {#if card.worse}
        <p class="worse"><Icon name="warning" size={18} /> {t('Le dernier test est moins bon que les précédents. Refaites-le sur la même prise pour confirmer.')}</p>
      {/if}
      {#if last}
        <div>
          <p class="sub">{t('Dernier test, le {}', date(last.time))}{last.verdict.device ? ` · ${last.verdict.device}` : ''}</p>
          {#if last.verdict.scores?.length}<Scores scores={scores(last.verdict.scores)} />{/if}
        </div>
      {/if}
      {#if card.tests.length > 1}
        <details>
          <summary>{t('Tests précédents ({})', card.tests.length - 1)}</summary>
          <ol>
            {#each card.tests.slice(0, -1).reverse() as test, i (i)}
              <li><span class="sub">{date(test.time)}</span> {say(test.verdict.title)}</li>
            {/each}
          </ol>
        </details>
      {/if}
    </article>
  {/each}
</div>

<md-dialog open={draft !== null} onclose={() => (draft = null)}>
  <div slot="headline">{t('Modifier la fiche')}</div>
  <div slot="content" class="form">
    {#if draft}
      <label>{t('Nom')}<input maxlength="200" bind:value={draft.name} /></label>
      <label>{t('Longueur')}<input maxlength="200" placeholder="2 m" bind:value={draft.length} /></label>
      <label>{t('Prix')}<input maxlength="200" placeholder="12 €" bind:value={draft.price} /></label>
      <label>{t('Remarque')}<input maxlength="200" bind:value={draft.note} /></label>
    {/if}
  </div>
  <div slot="actions">
    <md-text-button onclick={() => (draft = null)}>{t('Annuler')}</md-text-button>
    <md-filled-button disabled={!draft?.name.trim()} onclick={save}>{t('Enregistrer')}</md-filled-button>
  </div>
</md-dialog>

<md-dialog open={toDelete !== null} onclose={() => (toDelete = null)}>
  <div slot="headline">{t('Supprimer cette fiche ?')}</div>
  <div slot="content">{t('« {} » et ses tests seront effacés de cet ordinateur.', toDelete?.name ?? '')}</div>
  <div slot="actions">
    <md-text-button onclick={() => (toDelete = null)}>{t('Annuler')}</md-text-button>
    <md-filled-button
      onclick={() => {
        if (toDelete) ondelete(toDelete.id);
        toDelete = null;
      }}>{t('Supprimer')}</md-filled-button
    >
  </div>
</md-dialog>

<style>
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 340px), 1fr));
    gap: 16px;
    align-items: start;
  }
  .card {
    display: grid;
    gap: 10px;
    padding: 16px;
    border-radius: 16px;
    background: var(--md-sys-color-surface-container);
    color: var(--md-sys-color-on-surface);
    min-width: 0;
  }
  header {
    display: flex;
    align-items: center;
    gap: 8px;
  }
  .title {
    flex: 1;
    min-width: 0;
  }
  h3 {
    margin: 0;
    font: 500 16px/22px var(--md-ref-typeface-brand);
    overflow-wrap: anywhere;
  }
  p {
    margin: 0;
    font-size: 14px;
  }
  .sub {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .note {
    overflow-wrap: anywhere;
  }
  .card div > .sub {
    margin-bottom: 8px;
  }
  .title > .sub {
    margin-bottom: 0;
  }
  .worse {
    display: flex;
    gap: 8px;
    padding: 10px 12px;
    border-radius: 12px;
    background: var(--cablepulse-warn-container);
    color: var(--cablepulse-on-warn-container);
  }
  summary {
    cursor: pointer;
    font-size: 14px;
    color: var(--md-sys-color-primary);
  }
  ol {
    list-style: none;
    margin: 8px 0 0;
    padding: 0;
    display: grid;
    gap: 6px;
    font-size: 14px;
  }
  .none {
    padding: 24px;
    text-align: center;
    color: var(--md-sys-color-on-surface-variant);
  }
  .form {
    display: grid;
    gap: 12px;
  }
  .form label {
    display: grid;
    gap: 4px;
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .form input {
    padding: 10px 12px;
    border: 1px solid var(--md-sys-color-outline);
    border-radius: 8px;
    background: transparent;
    color: var(--md-sys-color-on-surface);
    font: inherit;
    font-size: 16px;
  }
</style>
