# Fiche de soutenance (20 minutes)

À répéter au moins une fois sur le PC qui servira le jour J. Recharger la base le matin (voir README).

## Déroulé conseillé

| Temps | Quoi |
|---|---|
| 0–2 | Le besoin : les deux incidents (mesure modifiée, facture sans verdict) |
| 2–7 | Modèle : dossier, procès-verbal, lignes ; véhicule et règle ; adaptateurs |
| 7–9 | Séquence de clôture, cinq écritures |
| 9–17 | Application et quatre démonstrations |
| 17–20 | Écarts modèle/schéma, limites, conclusion |

## Les quatre démonstrations

Garder ouverte une fenêtre `cmd` dans le dossier du projet, avec la variable `M` du README.

**1. Arrêt du serveur.** Connecté en `hajar`, dossier 41, choisir un point. Arrêter MySQL (XAMPP : *Stop*). Appuyer sur `1` : bandeau « Panne », indicateur rouge, l'écran reste ouvert. Redémarrer MySQL, refaire la saisie : elle passe. La panne apparaît ensuite dans le journal du chef.

**2. Une écriture échoue.** Avant, en `yassine` : saisir tous les points du dossier 40 (l’opacité avec l’appareil, 4 s), sans clôturer.
```
%M% < sql\demo\verifier.sql
%M% < sql\demo\panne-facture.sql
```
Clôturer : refus. Relancer `verifier.sql` : mêmes valeurs qu'avant. Puis `%M% < sql\demo\fin-panne.sql` et clôturer : tout s'enregistre.

**3. Traitement le plus long.** En `hajar`, dossier 41, *Freinage pneumatique*, lancer le relevé (8 à 20 s). Pendant ce temps, ouvrir un autre dossier, trier la liste. Montrer aussi *Interrompre*.

**4. Opération interdite.** En `yassine`, clôturer une seconde fois le dossier 40. En `chef`, onglet *Journal* : ligne « Règle enfreinte ».

## Questions probables

**Pourquoi une composition entre procès-verbal et ligne, et pas avec l'appareil ?** La ligne est créée par le procès-verbal et disparaît avec lui. L'appareil existe avant et sert à d'autres dossiers.

**Pourquoi `Habilitation` est-elle une classe ?** Ses deux dates décrivent un couple inspecteur-appareil, ni l'un ni l'autre seul.

**Pourquoi l'héritage pour les véhicules et une interface pour les appareils ?** Les véhicules partagent des attributs et un tronc commun de points. Les appareils ne partagent que trois opérations.

**Où ajouter une catégorie ?** Une sous-classe de `Vehicule`, un `FournisseurCategorie`, une ligne dans `META-INF/services`. Voir `Motocycle` dans les tests.

**Comment empêche-t-on de modifier un verdict ?** Pas de mutateur ; `arreter()` n'est visible que du paquet et refuse un second appel ; un déclencheur SQL protège les lignes.

**Que se passe-t-il si le courant saute pendant la clôture ?** Rien n'est validé avant le `COMMIT` : le serveur annule au redémarrage.

**Où sont ouvertes et fermées les connexions ?** Seulement dans `SourceConnexions`, avec `try-with-resources`.

**Pourquoi verrouiller avec `FOR UPDATE` ?** Deux agents peuvent lire « aucun dossier » en même temps, puis en ouvrir chacun un. Avec le verrou, le second attend et voit le dossier du premier.

**Injection SQL ?** Toutes les valeurs passent par des paramètres de `PreparedStatement`, jamais par concaténation.

**Que changer pour passer à PostgreSQL ?** L'URL dans `autovisa.properties` et le script de création.

**Comment marche l'interruption ?** L'appareil consulte `SuiviMesure.interruptionDemandee()` pendant la mesure et s'arrête lui-même. On ne tue pas le fil.

**`Comparator`, `HashMap` : où ?** `TriDossiers` et `JourneeDossiers`.

**Qu'avez-vous supposé ?** Voir « Hypothèses » dans le rapport : immobilisation, opacité, barèmes, second échec.

## Classes à savoir expliquer ligne par ligne

`Dossier`, `ProcesVerbal`, `EtatDossier`, `ReglePoidsLourd`, `ServiceControle.cloturer`, `SourceConnexions`, `DaoJdbc`, `AdaptateurBancFreinage`, `Fenetre.executer`.
