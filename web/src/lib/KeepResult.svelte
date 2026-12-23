<script lang="ts">
  import Icon from './Icon.svelte';
  import { t } from './i18n/index.svelte';
  import type { Card } from './api';

  /** Après un verdict : ranger le test dans la fiche du câble, nouvelle ou connue. */
  let { cards, kept, onkeep }: { cards: Card[]; kept: boolean; onkeep: (name: string) => void } = $props();

  let name = $state('');

  function keep(event: Event) {
    event.preventDefault();
    if (name.trim()) onkeep(name);
  }
</script>

{#if kept}
  <p class="kept" role="status"><Icon name="checkCircle" size={18} /> {t('Test rangé dans « Mes câbles ».')}</p>
{:else}
  <form onsubmit={keep}>
    <label for="cable-name">{t('Garder ce résultat sous le nom du câble')}</label>
    <div class="row">
      <input id="cable-name" list="cable-names" maxlength="200" placeholder={t('Noir 2 m, câble du bureau…')} bind:value={name} />
      <datalist id="cable-names">
        {#each cards as card (card.id)}<option value={card.name}></option>{/each}
      </datalist>
      <md-filled-tonal-button type="submit" disabled={!name.trim()} onclick={keep}>{t('Garder')}</md-filled-tonal-button>
    </div>
  </form>
{/if}

<style>
  form {
    display: grid;
    gap: 6px;
  }
  label {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .row {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
  input {
    flex: 1 1 200px;
    min-width: 0;
    padding: 9px 12px;
    border: 1px solid var(--md-sys-color-outline);
    border-radius: 8px;
    background: transparent;
    color: var(--md-sys-color-on-surface);
    font: inherit;
  }
  .kept {
    display: flex;
    align-items: center;
    gap: 6px;
    margin: 0;
    color: var(--cablepulse-ok);
    font-weight: 500;
  }
</style>
