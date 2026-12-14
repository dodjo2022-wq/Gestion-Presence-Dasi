# Guide d'intégration Backend — Gestion de Présence DASI

Ce document explique à l'équipe frontend (JavaFX / Swing) comment intégrer et appeler le backend Java pur via `BackendFacade`.

---

## 1. Point d'entrée unique : `BackendFacade`

Le backend s'instancie via `com.dasi.presence.BackendFacade` (qui implémente `AutoCloseable`).
Au démarrage, `BackendFacade` :
1. Crée/ouvre la base SQLite (par défaut `data/gestion_presence.db`) avec `PRAGMA foreign_keys = ON;`.
2. Exécute de manière idempotente `src/main/resources/db/schema.sql` (tables, index et triggers d'immuabilité).
3. Charge `src/main/resources/db/seed.sql` si la base est vide.

```java
// En production (persistance dans data/gestion_presence.db)
BackendFacade backend = new BackendFacade();

// Ou avec un chemin personnalisé
// BackendFacade backend = new BackendFacade(Path.of("chemin/ma_base.db"));

// À la fermeture de l'application :
backend.close();
```

### Services exposés

- `backend.getAuthService()` → `AuthService` (authentification, session, hash BCrypt)
- `backend.getAdminService()` → `AdminService` (CRUD réservé au rôle `ADMIN`)
- `backend.getEnseignantService()` → `EnseignantService` (consultation cloisonnée pour le rôle `ENSEIGNANT`)
- `backend.getAppelService()` → `AppelService` (création, saisie brouillon, validation, consultation)
- `backend.getExportService()` → `ExportService` (export PDF OpenPDF et Excel `.xlsx` Apache POI)

---

## 2. Comptes de démonstration (`seed.sql`)

| Email | Rôle | Mot de passe |
| :--- | :--- | :--- |
| `admin@dasi.edu` | `ADMIN` | `Admin123!` |
| `enseignant1@dasi.edu` | `ENSEIGNANT` | `Enseignant123!` |
| `enseignant2@dasi.edu` | `ENSEIGNANT` | `Enseignant123!` |

---

## 3. Gestion des exceptions

Toutes les erreurs métiers et de sécurité lèvent des exceptions `RuntimeException` dédiées sous `com.dasi.presence.exception` :

| Exception | Signification | Action UI recommandée |
| :--- | :--- | :--- |
| `AuthenticationException` | Identifiants invalides, compte désactivé ou non connecté | Afficher message d'erreur / rediriger vers écran de connexion |
| `AuthorizationException` | Rôle insuffisant ou accès à une classe/fiche non attribuée | Afficher "Accès refusé" |
| `BusinessRuleException` | Violation de règle métier (doublon matricule, doublon affectation, modification d'une fiche validée, champ manquant) | Afficher le message métier à l'utilisateur |
| `NotFoundException` | Ressource introuvable en base | Rafraîchir la vue / afficher message |

---

## 4. Scénarios d'appels principaux

### A. Authentification
```java
AuthService auth = backend.getAuthService();
Utilisateur user = auth.login("enseignant1@dasi.edu", "Enseignant123!");
if (user.getRole() == Role.ADMIN) {
    // Ouvrir vue administrateur
} else {
    // Ouvrir vue enseignant
}
// Déconnexion :
auth.logout();
```

### B. Espace Administrateur (`AdminService`)
```java
AdminService admin = backend.getAdminService();

// Classes & Matières
Classe classe = admin.creerClasse("DASI-M2", "Master 2", "2026-2027");
Matiere matiere = admin.creerMatiere("SEC-WEB", "Sécurité Web");

// Enseignant & Affectation (1 seul enseignant par couple classe + matière)
Utilisateur prof = admin.creerUtilisateur("Kouame", "Luc", "luc@dasi.edu", "MotDePasse1!", Role.ENSEIGNANT);
Affectation aff = admin.attribuerMatiereEnseignant(classe.getId(), matiere.getId(), prof.getId());
// Ou réattribuer une affectation existante :
admin.reattribuerMatiere(aff.getId(), prof.getId());

// Étudiants (appartenance stricte à une seule classe)
Etudiant etu = admin.creerEtudiant("DASI2026-050", "Yao", "Marc", "marc.yao@etudiant.dasi.edu", classe.getId());
admin.changerClasseEtudiant(etu.getId(), 1L);
admin.supprimerEtudiant(etu.getId()); // Préserve les fiches validées via snapshots
```

### C. Espace Enseignant & Appel (`EnseignantService` / `AppelService`)
```java
EnseignantService ensService = backend.getEnseignantService();
AppelService appelService = backend.getAppelService();

// Lister uniquement ses classes, matières et affectations
List<Classe> mesClasses = ensService.listerMesClasses();
List<Affectation> mesAffectations = ensService.listerMesAffectations();
List<Etudiant> etudiants = ensService.listerEtudiantsDeMaClasse(mesClasses.get(0).getId());

// Créer un appel (plusieurs séances possibles le même jour -> numeroSeance auto-incrémenté)
FicheAppel fiche = appelService.creerFicheAppel(
        mesAffectations.get(0).getId(),
        LocalDate.now(),
        LocalTime.of(8, 30)
);

// Enregistrer les présences (tant que statut == BROUILLON)
Map<Long, StatutPresence> statuts = new HashMap<>();
Map<Long, String> commentaires = new HashMap<>();
statuts.put(etudiants.get(0).getId(), StatutPresence.ABSENT);
commentaires.put(etudiants.get(0).getId(), "Absence non justifiée");
fiche = appelService.enregistrerPresences(fiche.getId(), statuts, commentaires);

// Valider définitivement (fige les snapshots et verrouille toute modification future)
fiche = appelService.validerFicheAppel(fiche.getId());
```

### D. Consultation et Export PDF / Excel (`AppelService` / `ExportService`)
```java
FicheAppel fiche = backend.getAppelService().consulterFiche(ficheId);

// Export PDF et Excel (.xlsx) basés sur les snapshots conservés
backend.getExportService().exporterEnPdf(ficheId, Path.of("exports/fiche_" + ficheId + ".pdf"));
backend.getExportService().exporterEnExcel(ficheId, Path.of("exports/fiche_" + ficheId + ".xlsx"));
```

---

## 5. Compilation et tests

```bash
mvn test
```
