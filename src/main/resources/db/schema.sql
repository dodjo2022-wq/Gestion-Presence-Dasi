-- ============================================================================
-- Schéma SQLite - Gestion de Présence DASI
-- ============================================================================
-- Ce script initialise la structure complète de la base de données SQLite :
-- tables, contraintes d'intégrité, index et triggers de verrouillage après
-- validation des fiches d'appel.
-- ============================================================================

PRAGMA foreign_keys = ON;

-- ----------------------------------------------------------------------------
-- 1. Utilisateurs (Administrateurs et Enseignants)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS utilisateurs (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    nom               TEXT    NOT NULL,
    prenom            TEXT    NOT NULL,
    email             TEXT    NOT NULL UNIQUE,
    mot_de_passe_hash TEXT    NOT NULL,
    role              TEXT    NOT NULL CHECK (role IN ('ADMIN', 'ENSEIGNANT')),
    actif             INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1)),
    created_at        TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ----------------------------------------------------------------------------
-- 2. Classes
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS classes (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    nom            TEXT NOT NULL UNIQUE,
    niveau         TEXT NOT NULL,
    annee_scolaire TEXT NOT NULL
);

-- ----------------------------------------------------------------------------
-- 3. Étudiants (appartenance stricte à une seule classe via classe_id NOT NULL)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS etudiants (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    matricule TEXT    NOT NULL UNIQUE,
    nom       TEXT    NOT NULL,
    prenom    TEXT    NOT NULL,
    email     TEXT,
    classe_id INTEGER NOT NULL REFERENCES classes(id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_etudiants_classe_id
    ON etudiants (classe_id);

-- ----------------------------------------------------------------------------
-- 4. Matières
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS matieres (
    id   INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE,
    nom  TEXT NOT NULL
);

-- ----------------------------------------------------------------------------
-- 5. Affectations (classe, matière) -> un seul enseignant par couple
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS affectations (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    classe_id     INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    matiere_id    INTEGER NOT NULL REFERENCES matieres(id) ON DELETE CASCADE,
    enseignant_id INTEGER NOT NULL REFERENCES utilisateurs(id) ON DELETE RESTRICT,
    UNIQUE (classe_id, matiere_id)
);

CREATE INDEX IF NOT EXISTS idx_affectations_enseignant_id
    ON affectations (enseignant_id);

CREATE INDEX IF NOT EXISTS idx_affectations_matiere_id
    ON affectations (matiere_id);

-- ----------------------------------------------------------------------------
-- 6. Fiches d'appel (plusieurs appels possibles par jour pour une même séance)
--    Les champs *_snapshot figent l'historique même si les référentiels changent.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fiches_appel (
    id                      INTEGER PRIMARY KEY AUTOINCREMENT,
    affectation_id          INTEGER REFERENCES affectations(id) ON DELETE SET NULL,
    classe_id               INTEGER NOT NULL,
    classe_nom_snapshot     TEXT    NOT NULL,
    matiere_id              INTEGER NOT NULL,
    matiere_nom_snapshot    TEXT    NOT NULL,
    enseignant_id           INTEGER NOT NULL,
    enseignant_nom_snapshot TEXT    NOT NULL,
    date_appel              TEXT    NOT NULL,
    heure_appel             TEXT    NOT NULL,
    numero_seance           INTEGER NOT NULL DEFAULT 1,
    statut                  TEXT    NOT NULL DEFAULT 'BROUILLON'
        CHECK (statut IN ('BROUILLON', 'VALIDEE')),
    validee_le              TEXT,
    created_at              TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Index principal de recherche (aucune contrainte UNIQUE journalière)
CREATE INDEX IF NOT EXISTS idx_fiches_appel_classe_matiere_date
    ON fiches_appel (classe_id, matiere_id, date_appel);

CREATE INDEX IF NOT EXISTS idx_fiches_appel_enseignant_date
    ON fiches_appel (enseignant_id, date_appel);

CREATE INDEX IF NOT EXISTS idx_fiches_appel_affectation_id
    ON fiches_appel (affectation_id);

-- ----------------------------------------------------------------------------
-- 7. Lignes de présence (snapshots des étudiants au moment de l'appel)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lignes_presence (
    id                          INTEGER PRIMARY KEY AUTOINCREMENT,
    fiche_appel_id              INTEGER NOT NULL REFERENCES fiches_appel(id) ON DELETE CASCADE,
    etudiant_id                 INTEGER REFERENCES etudiants(id) ON DELETE SET NULL,
    etudiant_matricule_snapshot TEXT    NOT NULL,
    etudiant_nom_snapshot       TEXT    NOT NULL,
    etudiant_prenom_snapshot    TEXT    NOT NULL,
    statut                      TEXT    NOT NULL
        CHECK (statut IN ('PRESENT', 'ABSENT', 'RETARD', 'EXCUSE')),
    commentaire                 TEXT,
    UNIQUE (fiche_appel_id, etudiant_matricule_snapshot)
);

CREATE INDEX IF NOT EXISTS idx_lignes_presence_fiche_appel_id
    ON lignes_presence (fiche_appel_id);

CREATE INDEX IF NOT EXISTS idx_lignes_presence_etudiant_id
    ON lignes_presence (etudiant_id);

-- ============================================================================
-- Triggers d'immuabilité après validation (statut = 'VALIDEE')
-- ============================================================================

-- Empêche la modification des colonnes métier d'une fiche d'appel déjà validée.
-- La colonne affectation_id est exclue pour permettre le ON DELETE SET NULL
-- lors de la suppression ultérieure d'une affectation.
CREATE TRIGGER IF NOT EXISTS trg_fiches_appel_prevent_update_when_validated
BEFORE UPDATE OF
    classe_id,
    classe_nom_snapshot,
    matiere_id,
    matiere_nom_snapshot,
    enseignant_id,
    enseignant_nom_snapshot,
    date_appel,
    heure_appel,
    numero_seance,
    statut,
    validee_le,
    created_at
ON fiches_appel
FOR EACH ROW
WHEN OLD.statut = 'VALIDEE'
BEGIN
    SELECT RAISE(ABORT, 'Modification interdite : la fiche d''appel est deja validee.');
END;

-- Empêche la réaffectation manuelle d'une fiche d'appel validée vers un nouvel id,
-- tout en autorisant affectation_id = NULL via ON DELETE SET NULL.
CREATE TRIGGER IF NOT EXISTS trg_fiches_appel_prevent_affectation_rebind_when_validated
BEFORE UPDATE OF affectation_id
ON fiches_appel
FOR EACH ROW
WHEN OLD.statut = 'VALIDEE' AND NEW.affectation_id IS NOT NULL
BEGIN
    SELECT RAISE(ABORT, 'Modification interdite : impossible de reaffecter une fiche d''appel validee.');
END;

-- Empêche la suppression d'une fiche d'appel validée.
CREATE TRIGGER IF NOT EXISTS trg_fiches_appel_prevent_delete_when_validated
BEFORE DELETE
ON fiches_appel
FOR EACH ROW
WHEN OLD.statut = 'VALIDEE'
BEGIN
    SELECT RAISE(ABORT, 'Suppression interdite : une fiche d''appel validee ne peut pas etre supprimee.');
END;

-- Empêche la modification des lignes de présence liées à une fiche validée
-- (y compris le déplacement d'une ligne vers une fiche validée).
-- etudiant_id est géré séparément afin de préserver ON DELETE SET NULL.
CREATE TRIGGER IF NOT EXISTS trg_lignes_presence_prevent_update_when_validated
BEFORE UPDATE OF
    fiche_appel_id,
    etudiant_matricule_snapshot,
    etudiant_nom_snapshot,
    etudiant_prenom_snapshot,
    statut,
    commentaire
ON lignes_presence
FOR EACH ROW
WHEN EXISTS (
    SELECT 1
    FROM fiches_appel f
    WHERE (f.id = OLD.fiche_appel_id OR f.id = NEW.fiche_appel_id)
      AND f.statut = 'VALIDEE'
)
BEGIN
    SELECT RAISE(ABORT, 'Modification interdite : la fiche d''appel associee est validee.');
END;

-- Empêche le rattachement manuel de etudiant_id à un autre étudiant sur une fiche validée,
-- tout en autorisant etudiant_id = NULL via ON DELETE SET NULL.
CREATE TRIGGER IF NOT EXISTS trg_lignes_presence_prevent_etudiant_rebind_when_validated
BEFORE UPDATE OF etudiant_id
ON lignes_presence
FOR EACH ROW
WHEN NEW.etudiant_id IS NOT NULL
 AND EXISTS (
    SELECT 1
    FROM fiches_appel f
    WHERE f.id = OLD.fiche_appel_id
      AND f.statut = 'VALIDEE'
)
BEGIN
    SELECT RAISE(ABORT, 'Modification interdite : impossible de modifier etudiant_id sur une fiche validee.');
END;

-- Empêche la suppression des lignes de présence d'une fiche d'appel validée.
CREATE TRIGGER IF NOT EXISTS trg_lignes_presence_prevent_delete_when_validated
BEFORE DELETE
ON lignes_presence
FOR EACH ROW
WHEN EXISTS (
    SELECT 1
    FROM fiches_appel f
    WHERE f.id = OLD.fiche_appel_id
      AND f.statut = 'VALIDEE'
)
BEGIN
    SELECT RAISE(ABORT, 'Suppression interdite : les lignes d''une fiche d''appel validee sont immuables.');
END;
