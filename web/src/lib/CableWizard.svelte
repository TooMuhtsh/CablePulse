<script lang="ts">
  import { t } from './i18n/index.svelte';
  import Icon from './Icon.svelte';
  import KeepResult from './KeepResult.svelte';
  import Scores from './Scores.svelte';
  import Verdict from './Verdict.svelte';
  import { verdictLook, type CableStep, type State } from './api';

  let {
    step,
    st,
    onkeep,
    onstart,
    onfinish,
    oncancel,
    onagain,
    onclose,
  }: {
    step: CableStep;
    st: State;
    /** Range le dernier test dans la fiche de ce nom. */
    onkeep: (name: string) => void;
    onstart: () => void;
    onfinish: () => void;
    oncancel: () => void;
    onagain: () => void;
    onclose: () => void;
  } = $props();

  const timeout = 20;
  let last = $derived(st.cable_results.at(-1));

  const look = verdictLook;

  function closed() {
    if (step === 'watch') oncancel();
    else if (step !== 'closed') onclose();
  }
</script>

<md-dialog open={step !== 'closed'} onclose={closed} class="wizard">
  <div slot="headline" class="headline"><Icon name="cable" /> {t('Tester un câble')}</div>
  <div slot="content" class="content">
    {#if step === 'intro'}
      <p class="step">{t('Étape 1 sur 2')}</p>
      <p class="big">{t("Débranchez l'appareil qui servira au test.")}</p>
      <p>{t('Téléphone, clé USB, SSD… Gardez le câble à tester sous la main.')}</p>
      <p class="tip">
        <Icon name="speed" size={18} /> {t("Un appareil USB 3 (SSD, clé USB 3) permet aussi de vérifier si le câble est limité à l'USB 2.")}
      </p>
    {:else if step === 'watch'}
      <p class="step">{t('Étape 2 sur 2')}</p>
      <p class="big">{t("Branchez maintenant l'appareil avec le câble à tester.")}</p>
      <div class="watch">
        <md-circular-progress value={(st.cable?.remaining_s ?? 0) / timeout}></md-circular-progress>
        <div>
          <p><strong>{st.cable?.remaining_s ?? 0} s</strong> {t('restantes')}</p>
          {#if st.cable?.detected.length}
            <p class="detected"><Icon name="checkCircle" size={18} /> {t('Détecté : {}', st.cable.detected.join(', '))}</p>
          {:else}
            <p class="muted">{t("En attente d'un appareil…")}</p>
          {/if}
        </div>
      </div>
      <p class="tip">
        {#if st.cable?.listens_link_errors}
          <Icon name="radar" size={18} /> {t('Mode administrateur : les erreurs de lien sont aussi surveillées.')}
        {:else}
          <Icon name="info" size={18} /> {t('Lancé en administrateur, le test surveillerait aussi les erreurs de lien.')}
        {/if}
      </p>
    {:else if step === 'verdict' && last}
      <Verdict verdict={last} />
      <KeepResult cards={st.cards} kept={st.result_kept} {onkeep} />
      {#if last.outcome === 'no_data'}
        <p class="muted">{t("Si l'appareil était déjà branché à l'étape 1, recommencez le test.")}</p>
      {/if}
    {/if}

    {#if st.cable_results.length > (step === 'verdict' ? 1 : 0)}
      <h4>{t('Câbles testés')}</h4>
      <ol class="results">
        {#each st.cable_results as r, i (i)}
          {@const l = look(r)}
          <li class={l.tone}>
            <Icon name={l.icon} size={18} />
            <span class="result">
              <span>{t('Câble {}', i + 1)}{r.device ? ` · ${r.device}` : ''}</span>
              {#if r.scores?.length}
                <Scores scores={r.scores} compact />
              {:else}
                <span class="muted">{r.title}</span>
              {/if}
            </span>
          </li>
        {/each}
      </ol>
    {/if}
  </div>
  <div slot="actions">
    {#if step === 'intro'}
      <md-text-button onclick={onclose}>{t('Annuler')}</md-text-button>
      <md-filled-button onclick={onstart}>{t("C'est débranché, continuer")}</md-filled-button>
    {:else if step === 'watch'}
      <md-text-button onclick={oncancel}>{t('Annuler')}</md-text-button>
      <md-filled-tonal-button onclick={onfinish}>{t('Terminer maintenant')}</md-filled-tonal-button>
    {:else}
      <md-text-button onclick={onclose}>{t('Fermer')}</md-text-button>
      <md-filled-button onclick={onagain}>{t('Tester un autre câble')}</md-filled-button>
    {/if}
  </div>
</md-dialog>

<style>
  .wizard {
    max-width: 640px;
    width: calc(100vw - 48px);
  }
  .headline {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  .content {
    display: grid;
    gap: 10px;
  }
  .content p {
    margin: 0;
    line-height: 1.45;
  }
  .step {
    color: var(--md-sys-color-primary);
    font-weight: 500;
    font-size: 13px;
    text-transform: uppercase;
    letter-spacing: 0.06em;
  }
  .big {
    font-size: 18px;
    font-weight: 500;
    color: var(--md-sys-color-on-surface);
  }
  .tip {
    display: flex;
    gap: 8px;
    align-items: center;
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .watch {
    display: flex;
    gap: 16px;
    align-items: center;
    padding: 12px 0;
  }
  .detected {
    display: flex;
    gap: 6px;
    align-items: center;
    color: var(--cablepulse-ok);
    font-weight: 500;
  }
  .muted {
    color: var(--md-sys-color-on-surface-variant);
  }
  .verdict {
    display: flex;
    gap: 14px;
    padding: 16px;
    border-radius: 16px;
  }
  .verdict.ok {
    background: var(--cablepulse-ok-container);
    color: var(--cablepulse-on-ok-container);
  }
  .verdict.warning {
    background: var(--cablepulse-warn-container);
    color: var(--cablepulse-on-warn-container);
  }
  .verdict.problem {
    background: var(--md-sys-color-error-container);
    color: var(--md-sys-color-on-error-container);
  }
  .verdict.info {
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
  }
  h4 {
    margin: 8px 0 0;
    font: 500 14px/20px var(--md-ref-typeface-brand);
  }
  .results {
    margin: 0;
    padding: 0;
    list-style: none;
    display: grid;
    gap: 6px;
    font-size: 14px;
  }
  .results li {
    display: flex;
    gap: 8px;
    align-items: flex-start;
  }
  .result {
    display: grid;
    gap: 4px;
    color: var(--md-sys-color-on-surface);
  }
  .results li.ok {
    color: var(--cablepulse-ok);
  }
  .results li.warning {
    color: var(--cablepulse-warn);
  }
  .results li.problem {
    color: var(--md-sys-color-error);
  }
</style>
