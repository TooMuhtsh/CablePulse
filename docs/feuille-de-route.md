# Feuille de route

Ce qui est prévu pour les prochaines versions, par ordre de priorité.

## Diagnostic réseau

- **Ethernet** : vitesse négociée comparée à la capacité de la carte (une carte
  1 Gb/s connectée à 100 Mb/s trahit un câble abîmé ou à 4 fils), duplex,
  compteurs d'erreurs ; notes Transfert / Général comme pour l'USB.
- **Wi-Fi** : norme et bande obtenues comparées aux capacités de la carte
  (Wi-Fi 6 capable mais connecté en Wi-Fi 4 sur 2,4 GHz), signal, canal,
  largeur, débits négociés ; débit réel mesurable avec le téléphone (même
  protocole de sonde).

## Publication

### Versions publiées (GitHub Releases)

- En place : une étiquette (`v0.1.2`…) publie l'exécutable Windows,
  l'exécutable Linux et l'APK, une fois la CI passée. Rien n'est signé.
- À faire : APK signé, exécutable Windows signé, version Linux ARM64.

### CablePulse Probe sur le Play Store

- Compte développeur Google Play : fait.
- Fiche en français, icône et bannière : `fastlane/metadata/android/fr-FR`.
- Politique de confidentialité : `docs/confidentialite.md`.
- Paquet signé : `./gradlew :app:bundleRelease` avec `CABLEPULSE_SIGNING`, qui désigne un
  fichier de propriétés hors du dépôt (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
- À faire : test interne, puis test fermé obligatoire pour un compte personnel (12 testeurs
  inscrits pendant 14 jours d'affilée), puis demande d'accès à la production.
- Version Android visée : à relever chaque année (API 36 exigée depuis le
  31 août 2026).

### Dans le logiciel

- **QR code vers la fiche Play Store** dans l'assistant « Tester avec mon
  téléphone » (`https://play.google.com/store/apps/details?id=io.github.toomuhtsh.cablepulse`),
  à activer dès la publication ; lien vers l'APK en second choix.
- Généré hors ligne (bibliothèque embarquée), comme le reste de l'interface.

## Plus tard

- Site web qui lit et explique un rapport JSON (même interface, présentation
  compilée en WebAssembly).
- Validation sur matériel : lien DisplayPort via Intel IGCL, USB4.
