# Politique de confidentialité de CablePulse Probe

En vigueur depuis le 23 décembre 2026.

CablePulse Probe est l'application Android du projet CablePulse, publiée par TooMuhtsh. Elle mesure la charge
d'un téléphone et teste les câbles USB.

**L'application n'envoie aucune donnée à son auteur ni à un tiers.** Elle ne contient ni publicité, ni mesure
d'audience, ni compte utilisateur.

## Ce que l'application lit sur le téléphone

- L'état de la batterie, soit le niveau, le courant, la tension, la température, la santé et le nombre de cycles.
- L'état de la connexion USB.
- Le nom et l'adresse IP des interfaces réseau du téléphone, pour repérer le partage de connexion USB.
- Le fabricant, le modèle et la version d'Android.

## Ce que l'application garde sur le téléphone

- Les 100 dernières mesures, avec leur date et leur résultat.
- Les noms que vous donnez à vos chargeurs et à vos câbles.
- Le nom de l'ordinateur, quand le test est fait avec un ordinateur.

Ces informations restent dans l'espace privé de l'application et sont exclues de la sauvegarde Android.
L'onglet Mesures permet d'effacer une mesure ou toutes les mesures. Désinstaller l'application efface tout.

## Le test avec un ordinateur

Quand le partage de connexion USB est actif, l'application attend une connexion du logiciel CablePulse sur
cette liaison USB. L'ordinateur qui s'y connecte reçoit le fabricant, le modèle, la version d'Android et la
version de l'application. Le test ne commence qu'après votre accord sur le téléphone.

Pendant le test, le téléphone transmet à cet ordinateur l'état de la batterie et les coupures relevées. Les
données qui servent à mesurer le débit sont des octets sans contenu. L'échange passe directement par le câble,
sans serveur sur internet, et n'est pas chiffré.

## La permission réseau

L'application demande la permission Android `INTERNET`, nécessaire pour ouvrir la liaison avec l'ordinateur.
Elle ne s'en sert pas pour contacter un serveur. Le lien vers cette page s'ouvre dans votre navigateur.

## Contact

Pour toute question, ouvrez un ticket sur <https://github.com/TooMuhtsh/CablePulse/issues> ou écrivez à
l'adresse indiquée sur la fiche Play Store. Toute modification de cette page est visible dans
l'historique du dépôt.
