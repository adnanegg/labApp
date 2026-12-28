# AUTO-VISA

Logiciel de gestion d'un centre de contrôle technique. Java 17, JavaFX, MySQL ou MariaDB (PostgreSQL aussi).

## Installer sous Windows

Il faut **Java 17 ou plus** (`java -version`) et **MySQL ou MariaDB** (XAMPP convient).

**1. Démarrer la base** (XAMPP : bouton *Start* de MySQL).

**2. Créer la base.** Dans l'invite de commandes `cmd` (pas PowerShell, qui refuse `<`), depuis le dossier du projet :

```
set M=C:\xampp\mysql\bin\mysql --default-character-set=utf8mb4 -u root
%M% < sql\schema-mysql.sql
%M% autovisa < sql\donnees-demo.sql
%M% < sql\compte-application.sql
```

Si `root` a un mot de passe, ajouter `-p` à la première ligne. Avec MySQL seul, remplacer le chemin par celui de votre `mysql.exe`.

**3. Configurer.** Copier `autovisa.properties.exemple` sous le nom `autovisa.properties`, au même endroit. Il contient l'adresse de la base, le compte et le mot de passe ; il n'est jamais livré avec le code.

**4. Lancer**, au choix, toujours depuis le dossier qui contient `autovisa.properties` :

- `java -jar auto-visa-windows.jar` (le jar n'est pas dans le dépôt : voir ci-dessous pour le fabriquer)
- avec Maven : `mvn javafx:run`
- dans IntelliJ : ouvrir `pom.xml`, puis exécuter la classe `ma.autovisa.ihm.Lanceur`

Pour fabriquer le jar Windows : `mvn package -Pwindows` (résultat dans `target`, à copier à côté de `autovisa.properties`).

## Comptes de démonstration

Mot de passe de tous : `demo1234`

| Identifiant | Poste |
|---|---|
| `salma`, `karim` | Accueil |
| `yassine`, `hajar`, `mehdi`, `nadia`, `omar`, `sara` | Inspecteurs |
| `chef` | Chef de centre |

Dossiers ouverts au départ : 40 (véhicule léger, yassine), 41 (poids lourd, hajar), 42 (mehdi, dont l'habilitation à l'opacimètre a expiré).

## Repartir de zéro

Les dates de démonstration sont calculées le jour du chargement : **recharger la base le matin de la soutenance.**

```
%M% -e "DROP DATABASE autovisa"
```

puis reprendre l'étape 2.

## Organisation

| Dossier | Contenu |
|---|---|
| `src/main/java/ma/autovisa/domaine` | Règles du métier, sans interface ni base |
| `.../appareil` | Interface commune et pilotes simulés |
| `.../service` | Droits, transactions, journal, PDF |
| `.../persistance` | Interfaces DAO ; `jdbc` contient tout le SQL |
| `.../ihm` | Écrans JavaFX |
| `sql` | Schémas, données, scripts de démonstration |
| `uml` | Diagrammes (sources PlantUML et images) |

Les PDF produits vont dans `documents`, le journal local dans `journal`.

## Tests

`mvn test` lance les 13 tests du domaine. Les 14 tests d'intégration demandent une **base séparée** (ils y écrivent), chargée avec le schéma et les données de démonstration, et trois variables d'environnement : `AUTOVISA_TEST_URL`, `AUTOVISA_TEST_USER`, `AUTOVISA_TEST_PASSWORD`. Sans elles, ils sont ignorés.
