# Base de données — Gestion de Présence DASI

Ce dossier contient le schéma relationnel SQLite (`schema.sql`), le jeu de données initiales (`seed.sql`) ainsi que la documentation d'architecture de la persistance pour l'application **Gestion-Presence-Dasi**.

---

## 1. Justification du choix de SQLite

Pour une application Java monoposte à persistance locale, **SQLite** est le SGBD le mieux adapté :

- **Zéro serveur externe** : aucune installation, aucun démon ou service réseau à administrer sur le poste utilisateur.
- **Fichier unique portable** : l'ensemble des données (tables, index, contraintes, triggers) tient dans un seul fichier `.db` facilement sauvegardable et transférable.
- **Fiabilité transactionnelle (ACID)** : garantit l'intégrité des écritures lors de l'enregistrement et de la validation des fiches d'appel.
- **Intégration JDBC complète** : pris en charge nativement côté Java via le driver standard `org.xerial:sqlite-jdbc`.
- **Contraintes d'intégrité et triggers natifs** : avec `PRAGMA foreign_keys = ON;`, SQLite applique strictement les clés étrangères, les contraintes `CHECK` / `UNIQUE`, ainsi que les triggers de verrouillage post-validation.

---

## 2. Architecture du schéma (`schema.sql`)

```mermaid
erDiagram
    utilisateurs ||--o{ affectations : "enseigne (enseignant_id)"
    classes ||--|{ etudiants : "contient (classe_id)"
    classes ||--o{ affectations : "concerne (classe_id)"
    matieres ||--o{ affectations : "est enseignee (matiere_id)"
    affectations ||--o{ fiches_appel : "genere (affectation_id)"
    fiches_appel ||--|{ lignes_presence : "contient (fiche_appel_id)"
    etudiants ||--o{ lignes_presence : "reference (etudiant_id)"
```

### 2.1 Description des tables

| Table | Rôle | Clés et contraintes principales |
| :--- | :--- | :--- |
| `utilisateurs` | Comptes d'accès (`ADMIN`, `ENSEIGNANT`) | `email UNIQUE`, `role IN ('ADMIN', 'ENSEIGNANT')`, `actif IN (0, 1)`, hash BCrypt |
| `classes` | Promotions / groupes d'étudiants | `nom UNIQUE`, `niveau`, `annee_scolaire` |
| `etudiants` | Étudiants inscrits | `matricule UNIQUE`, `classe_id NOT NULL REFERENCES classes(id) ON UPDATE CASCADE ON DELETE RESTRICT` |
| `matieres` | Unités d'enseignement | `code UNIQUE`, `nom` |
| `affectations` | Attribution classe + matière -> enseignant | `UNIQUE (classe_id, matiere_id)`, FKs vers `classes`, `matieres`, `utilisateurs` |
| `fiches_appel` | En-tête d'une séance d'appel | `affectation_id` (`ON DELETE SET NULL`), colonnes `*_snapshot`, `statut IN ('BROUILLON', 'VALIDEE')`, index `(classe_id, matiere_id, date_appel)` |
| `lignes_presence` | Statut individuel de chaque étudiant sur une fiche | `UNIQUE (fiche_appel_id, etudiant_matricule_snapshot)`, `etudiant_id` (`ON DELETE SET NULL`), `statut IN ('PRESENT', 'ABSENT', 'RETARD', 'EXCUSE')` |

### 2.2 Correspondance avec les contraintes fonctionnelles (section 3.1)

1. **Un étudiant appartient à une seule classe**  
   La table `etudiants` porte directement la colonne `classe_id INTEGER NOT NULL REFERENCES classes(id) ON UPDATE CASCADE ON DELETE RESTRICT`. Aucune table de jointure N-N n'existe : un étudiant est rattaché à exactement une classe.
2. **Pour une classe donnée, une matière est attribuée à un seul enseignant**  
   La table `affectations` impose `UNIQUE (classe_id, matiere_id)`. Il est impossible d'affecter deux enseignants différents à la même matière au sein d'une même classe.
3. **Plusieurs appels possibles dans une même journée pour une même classe et une même matière**  
   La table `fiches_appel` ne définit aucune contrainte `UNIQUE` sur `(classe_id, matiere_id, date_appel)`. Plusieurs séances (distinguées par `heure_appel` et `numero_seance`) peuvent donc être créées le même jour, tout en conservant des performances optimales grâce à l'index `idx_fiches_appel_classe_matiere_date`.
4. **Conservation exacte de l'historique après validation (même si la liste des étudiants ou les référentiels évoluent)**  
   - `fiches_appel` enregistre `classe_nom_snapshot`, `matiere_nom_snapshot` et `enseignant_nom_snapshot`, avec `affectation_id ON DELETE SET NULL`.
   - `lignes_presence` enregistre `etudiant_matricule_snapshot`, `etudiant_nom_snapshot` et `etudiant_prenom_snapshot`, avec `etudiant_id ON DELETE SET NULL` et `UNIQUE (fiche_appel_id, etudiant_matricule_snapshot)`.
   - Ainsi, l'ajout, la réaffectation ou la suppression ultérieure d'un étudiant ou d'une affectation n'altère jamais les fiches validées.
5. **Verrouillage strict après validation au niveau SGBD (en complément du backend)**  
   Des triggers SQLite protègent toute fiche dont le statut est `'VALIDEE'` :
   - `trg_fiches_appel_prevent_update_when_validated` : interdit toute modification des colonnes métier (`classe_id`, `*_snapshot`, `date_appel`, `heure_appel`, `numero_seance`, `statut`, `validee_le`, `created_at`) une fois `OLD.statut = 'VALIDEE'`.
   - `trg_fiches_appel_prevent_affectation_rebind_when_validated` : interdit la réaffectation manuelle de `affectation_id` vers une valeur non nulle tout en autorisant `ON DELETE SET NULL`.
   - `trg_fiches_appel_prevent_delete_when_validated` : interdit la suppression d'une fiche d'appel validée.
   - `trg_lignes_presence_prevent_update_when_validated` : interdit la modification des colonnes métier (`statut`, `commentaire`, snapshots, `fiche_appel_id`) des lignes liées à une fiche validée.
   - `trg_lignes_presence_prevent_etudiant_rebind_when_validated` : interdit la modification manuelle de `etudiant_id` vers une valeur non nulle tout en autorisant `ON DELETE SET NULL`.
   - `trg_lignes_presence_prevent_delete_when_validated` : interdit la suppression des lignes de présence d'une fiche validée.

---

## 3. Jeu de données de démonstration (`seed.sql`)

Le fichier `seed.sql` initialise :
- **3 utilisateurs** (1 administrateur et 2 enseignants) ;
- **2 classes** (`DASI-L3` et `DASI-M1`) ;
- **10 étudiants** (5 par classe) ;
- **4 matières** (`JAVA-POO`, `BDD-SQL`, `GL-UML`, `RESEAU`) ;
- **6 affectations** respectant l'unicité `(classe_id, matiere_id)` ;
- **3 fiches d'appel** avec leurs 15 lignes de présence complètes, dont **2 fiches `VALIDEE` le même jour (`2026-10-12`)** pour la classe `DASI-L3` et la matière `JAVA-POO` (séance 1 à `08:30` et séance 2 à `14:00`), et **1 fiche `BROUILLON`** pour `DASI-M1` / `GL-UML`.

### Comptes utilisateurs inclus

| Email | Rôle | Nom complet | Mot de passe (clair) | Format du hash |
| :--- | :--- | :--- | :--- | :--- |
| `admin@dasi.edu` | `ADMIN` | Aline Kouassi | `Admin123!` | BCrypt (`$2a$10$...`) |
| `enseignant1@dasi.edu` | `ENSEIGNANT` | Moussa Traore | `Enseignant123!` | BCrypt (`$2a$10$...`) |
| `enseignant2@dasi.edu` | `ENSEIGNANT` | Fatou Diallo | `Enseignant123!` | BCrypt (`$2a$10$...`) |

---

## 4. Initialisation et vérification en local

> **Note importante** : En exécution normale, le backend Java crée et initialise automatiquement la base SQLite locale (tables, triggers et données initiales si la base est vide) au démarrage. Les commandes ci-dessous servent uniquement à inspecter ou tester manuellement le schéma SQL.

### Avec l'outil `sqlite3` (CLI)

```bash
sqlite3 presence_dasi.db < database/schema.sql
sqlite3 presence_dasi.db < database/seed.sql
```

### Avec Python (sans installation supplémentaire)

```powershell
python -c "import sqlite3; c=sqlite3.connect('presence_dasi.db'); c.executescript(open('database/schema.sql', encoding='utf-8').read()); c.executescript(open('database/seed.sql', encoding='utf-8').read()); print('OK:', c.execute('SELECT COUNT(*) FROM fiches_appel').fetchone())"
```
