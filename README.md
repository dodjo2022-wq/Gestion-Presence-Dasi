# Gestion-Presence-Dasi

Application desktop Java (Java Swing + SQLite) de gestion des présences pour les classes, matières, enseignants et fiches d'appel.

## Présentation de l'application
- **Authentification sécurisée** (`BCrypt`) avec séparation des rôles **Administrateur** et **Enseignant**.
- **Espace Administrateur** : gestion des classes, étudiants, matières, comptes utilisateurs, affectations (un seul enseignant par couple classe/matière) et consultation/export de toutes les fiches d'appel.
- **Espace Enseignant** : accès strictement cloisonné à ses classes et matières attribuées, création et saisie de fiches d'appel (plusieurs séances possibles le même jour), validation définitive avec snapshots figés, historique et export PDF / Excel (`.xlsx`).

## Arborescence du projet
```text
Gestion-Presence-Dasi/
├── pom.xml
├── README.md
├── BACKEND_API.md
├── database/
│   ├── README.md
│   ├── schema.sql
│   └── seed.sql
├── exemples_export/
│   ├── fiche_appel_exemple.pdf
│   └── fiche_appel_exemple.xlsx
└── src/
    ├── main/
    │   ├── java/com/dasi/presence/
    │   │   ├── Main.java                      # Point d'entrée Java Swing
    │   │   ├── BackendFacade.java             # Façade unique du backend
    │   │   ├── ExempleExportGenerator.java    # Générateur des exports d'exemple
    │   │   ├── dao/                           # Couche d'accès SQLite (JDBC)
    │   │   ├── db/                            # DatabaseManager & outils de dates
    │   │   ├── exception/                     # Exceptions métiers et sécurité
    │   │   ├── model/                         # Modèles et énumérations
    │   │   ├── service/                       # Services métiers & export PDF/Excel
    │   │   └── ui/                            # Interface graphique Java Swing
    │   │       ├── LoginFrame.java
    │   │       ├── AdminFrame.java
    │   │       ├── EnseignantFrame.java
    │   │       ├── FicheDetailDialog.java
    │   │       └── UiUtils.java
    │   └── resources/db/
    │       ├── schema.sql
    │       └── seed.sql
    └── test/java/com/dasi/presence/           # Tests unitaires JUnit 5
```

## Prérequis
- **Java 17** (JDK 17+)
- **Apache Maven 3.8+**

## Lancer l'application
```bash
mvn compile exec:java
```
Au premier lancement, la base SQLite (`data/gestion_presence.db`) est créée automatiquement avec les données de démonstration.

## Lancer les tests
```bash
mvn test
```

## Comptes de démonstration (`seed.sql`)
| Email | Rôle | Mot de passe |
| :--- | :--- | :--- |
| `admin@dasi.edu` | `ADMIN` | `Admin123!` |
| `enseignant1@dasi.edu` | `ENSEIGNANT` | `Enseignant123!` |
| `enseignant2@dasi.edu` | `ENSEIGNANT` | `Enseignant123!` |

## Exemples d'export
Des exemples de fiches d'appel exportées en PDF et en Excel (`.xlsx`) sont disponibles dans le dossier `exemples_export/` :
- `exemples_export/fiche_appel_exemple.pdf`
- `exemples_export/fiche_appel_exemple.xlsx`
