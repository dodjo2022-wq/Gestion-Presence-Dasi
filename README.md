# Gestion-Presence-Dasi

Application Java de gestion de présence (Backend & Base de données SQLite).

## Structure des branches
- `main` : Racine du dépôt et documentation générale
- `database` : Schéma SQL SQLite (`database/schema.sql`), jeu de données (`database/seed.sql`) et documentation de la base de données
- `backend` : Backend Java 17 (Maven, JDBC SQLite, BCrypt, services métiers, export PDF & Excel, tests JUnit 5)

## Architecture Backend (`backend`)
- `com.dasi.presence.BackendFacade` : Point d'entrée unique pour l'interface frontend
- `com.dasi.presence.model` : Modèles POJO et énumérations (`Role`, `StatutPresence`, `StatutFiche`)
- `com.dasi.presence.exception` : Exceptions métiers et sécurité
- `com.dasi.presence.db` : `DatabaseManager` (SQLite, `PRAGMA foreign_keys = ON`, init idempotente)
- `com.dasi.presence.dao` : Couche d'accès JDBC
- `com.dasi.presence.service` : `AuthService`, `AdminService`, `EnseignantService`, `AppelService`, `ExportService`

Voir [BACKEND_API.md](BACKEND_API.md) pour le guide complet d'intégration frontend et la liste des comptes de démonstration.

## Lancer les tests
```bash
mvn test
```
