<script lang="ts">
  import { t } from './i18n/index.svelte';
  import Icon from './Icon.svelte';
  import Scores from './Scores.svelte';
  import { verdictLook, type CableVerdict } from './api';

  /** Verdict d'un test de câble : notes d'abord, détail rangé et replié. */
  let { verdict }: { verdict: CableVerdict } = $props();

  let look = $derived(verdictLook(verdict));
  /** Critères, leurs notes et ce qu'elles veulent dire. */
  const legend: [string, [string, string][]][] = [
    [
      'Transfert',
      [
        ['Excellent', "vitesse maximale de l'appareil (USB 3)"],
        ['Bon', "l'appareil n'est pas USB 3"],
        ['Moyen', 'USB 3 sous le maximum'],
        ['Limité', 'bloqué en USB 2.0'],
        ['Instable, Défaillant', 'coupures ou erreurs'],
        ['Aucun', 'pas de données'],
      ],
    ],
    [
      'Charge',
      [
        ['Rapide', "à partir de 1,5 A, mesuré par le téléphone"],
        ['Normale', 'de 0,5 à 1,5 A'],
        ['Lente', 'moins de 0,5 A'],
        ['', 'Elle dépend aussi de la prise et du niveau de batterie. Comparez les câbles dans les mêmes conditions.'],
      ],
    ],
    [
      'Contacts',
      [
        ['Solides', 'rien ne bouge quand on plie le câble'],
        ['Fragiles', 'le débit ou la charge faiblit un instant'],
        ['Faux contact', 'la charge ou la liaison se coupe'],
      ],
    ],
    [
      'Général',
      [
        ['Bon câble', 'données et charge'],
        ['Usage limité', 'charge et petits appareils'],
        ['À surveiller', 'contacts fragiles'],
        ['Charge seulement', 'pas de données'],
        ['À éviter', 'liaison défaillante ou faux contact'],
      ],
    ],
  ];

  let scored = $derived((verdict.scores?.length ?? 0) > 0);
</script>

<article class="verdict">
  <header class={look.tone}>
    <Icon name={look.icon} size={28} />
    <h3>{verdict.title}</h3>
  </header>

  {#if scored}
    <Scores scores={verdict.scores ?? []} />
    {#if verdict.advice}
      <p class="advice"><Icon name="info" size={18} /> {verdict.advice}</p>
    {/if}
    <details>
      <summary>{t('Détails')}</summary>
      {#if verdict.facts?.length}
        <dl>
          {#each verdict.facts as f, i (i)}
            <dt>{f.label}</dt>
            <dd>{f.value}</dd>
          {/each}
        </dl>
      {:else}
        <p>{verdict.detail}</p>
      {/if}
    </details>
  {:else}
    <p>{verdict.detail}</p>
  {/if}
</article>

<details class="legend">
  <summary>{t('Comment lire ces notes')}</summary>
  <dl>
    {#each legend as [criterion, ratings] (criterion)}
      <dt>{t(criterion)}</dt>
      <dd>
        {#each ratings as [rating, meaning], i (i)}
          {i ? ' · ' : ''}{#if rating}<strong>{rating.split(', ').map((r) => t(r)).join(', ')}</strong>{t(' : ')}{/if}{t(meaning)}
        {/each}
      </dd>
    {/each}
  </dl>
</details>

<style>
  .verdict {
    display: grid;
    gap: 14px;
    padding: 16px;
    border-radius: 16px;
    background: var(--md-sys-color-surface-container-high);
  }
  header {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  header.ok {
    color: var(--cablepulse-ok);
  }
  header.warning {
    color: var(--cablepulse-warn);
  }
  header.problem {
    color: var(--md-sys-color-error);
  }
  h3 {
    margin: 0;
    font: 500 18px/24px var(--md-ref-typeface-brand);
    color: var(--md-sys-color-on-surface);
  }
  p {
    margin: 0;
    line-height: 1.45;
  }
  .advice {
    display: flex;
    gap: 8px;
    align-items: flex-start;
    font-size: 14px;
  }
  details summary {
    cursor: pointer;
    color: var(--md-sys-color-primary);
    font-size: 14px;
    font-weight: 500;
  }
  dl {
    display: grid;
    grid-template-columns: max-content 1fr;
    gap: 6px 16px;
    margin: 10px 0 0;
    font-size: 14px;
  }
  dt {
    color: var(--md-sys-color-on-surface-variant);
  }
  dd {
    margin: 0;
  }
  .legend {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .legend dl {
    grid-template-columns: 80px 1fr;
    font-size: 13px;
  }
  .legend strong {
    color: var(--md-sys-color-on-surface);
    font-weight: 500;
  }
</style>
