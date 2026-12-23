<script lang="ts">
  import { t } from './i18n/index.svelte';
  import Icon from './Icon.svelte';
  import type { Presentation } from './api';

  let { p }: { p: Presentation } = $props();
</script>

{#if !p.displays.length}
  <p class="empty">{t('Aucun écran détecté.')}</p>
{/if}
<div class="grid">
  {#each p.displays as d, i (i)}
    <article class="card">
      <header>
        <Icon name="monitor" size={28} />
        <div>
          <h3>{d.name}</h3>
          <p class="sub">{d.connection ?? t('liaison inconnue')}</p>
        </div>
      </header>
      <dl>
        {#if d.mode}<dt>{t('Mode actuel')}</dt><dd>{d.mode}{d.mirrored ? t(' · affichage dupliqué') : ''}</dd>{/if}
        {#if d.native}<dt>{t('Mode natif')}</dt><dd>{d.native}{d.below_native ? t(' · non utilisé') : ''}</dd>{/if}
        {#if d.transport}<dt>{t('Sortie')}</dt><dd>{d.transport}</dd>{/if}
        {#if d.gpu}<dt>{t('Carte graphique')}</dt><dd>{d.gpu}</dd>{/if}
      </dl>
      {#if d.link}
        <div class="link">
          <div class="link-head">
            <span>{t('Lien DisplayPort : ')}<strong>{d.link.label}</strong></span>
            {#if d.link.max}<span class="sub">max. {d.link.max}</span>{/if}
          </div>
          {#if d.link.usage_percent !== null}
            <md-linear-progress value={Math.min(1, d.link.usage_percent / 100)}></md-linear-progress>
            <p class="sub">{t('Le mode actuel occupe {} % du lien.', d.link.usage_percent)}</p>
          {/if}
        </div>
      {/if}
    </article>
  {/each}
</div>

{#if p.usb4.length}
  <section class="card usb4">
    <h3><Icon name="bolt" size={20} /> USB4 / Thunderbolt</h3>
    {#each p.usb4 as r (r.name)}
      <p>{r.name}{t(' : ')}{r.role}</p>
    {/each}
  </section>
{/if}

<style>
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 340px), 1fr));
    gap: 16px;
  }
  .card {
    background: var(--md-sys-color-surface-container-low);
    border: 1px solid var(--md-sys-color-outline-variant);
    border-radius: 16px;
    padding: 16px;
    display: grid;
    gap: 12px;
    align-content: start;
  }
  header {
    display: flex;
    gap: 12px;
    align-items: center;
    color: var(--md-sys-color-primary);
  }
  h3 {
    margin: 0;
    font: 500 18px/24px var(--md-ref-typeface-brand);
    color: var(--md-sys-color-on-surface);
    display: flex;
    gap: 8px;
    align-items: center;
  }
  .sub {
    margin: 0;
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  dl {
    margin: 0;
    display: grid;
    grid-template-columns: max-content 1fr;
    gap: 4px 12px;
    font-size: 14px;
  }
  dt {
    color: var(--md-sys-color-on-surface-variant);
  }
  dd {
    margin: 0;
  }
  .link {
    display: grid;
    gap: 8px;
    padding: 12px;
    border-radius: 12px;
    background: var(--md-sys-color-surface-container);
  }
  .link-head {
    display: flex;
    justify-content: space-between;
    gap: 8px;
    font-size: 14px;
  }
  .usb4 {
    margin-top: 16px;
  }
  .usb4 p {
    margin: 0;
  }
  .empty {
    color: var(--md-sys-color-outline);
  }
</style>
