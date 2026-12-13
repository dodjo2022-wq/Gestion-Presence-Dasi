-- ============================================================================
-- Jeu de données initiales (seed) - Gestion de Présence DASI
-- ============================================================================
-- Comptes de démonstration (hashes BCrypt $2a$10$...) :
--   - admin@dasi.edu       (ADMIN)      / mot de passe : Admin123!
--   - enseignant1@dasi.edu (ENSEIGNANT) / mot de passe : Enseignant123!
--   - enseignant2@dasi.edu (ENSEIGNANT) / mot de passe : Enseignant123!
-- ============================================================================

PRAGMA foreign_keys = ON;

BEGIN TRANSACTION;

-- ----------------------------------------------------------------------------
-- 1. Utilisateurs (1 Administrateur, 2 Enseignants)
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO utilisateurs (id, nom, prenom, email, mot_de_passe_hash, role, actif, created_at) VALUES
    (1, 'Kouassi', 'Aline',  'admin@dasi.edu',       '$2a$10$Kl9vlKeGI5B.TkeVbqamB.kK0AJCiwnjg9tn9OKF7wnBUWUukw2t6', 'ADMIN',      1, '2026-09-01 08:00:00'),
    (2, 'Traore',  'Moussa', 'enseignant1@dasi.edu', '$2a$10$rDM/n5HOEo70DAusZbwQYujXg9uypc7rxEeVeoJEvvfbl/bkmW7mi', 'ENSEIGNANT', 1, '2026-09-01 08:05:00'),
    (3, 'Diallo',  'Fatou',  'enseignant2@dasi.edu', '$2a$10$gIvFsj3INNreYZ7OpLFVO.UvmT69rxXz4lCVCzwvxuxkaQ7L36pAm', 'ENSEIGNANT', 1, '2026-09-01 08:10:00');

-- ----------------------------------------------------------------------------
-- 2. Classes (2 classes)
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO classes (id, nom, niveau, annee_scolaire) VALUES
    (1, 'DASI-L3', 'Licence 3', '2026-2027'),
    (2, 'DASI-M1', 'Master 1',  '2026-2027');

-- ----------------------------------------------------------------------------
-- 3. Étudiants (10 étudiants : 5 par classe)
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO etudiants (id, matricule, nom, prenom, email, classe_id) VALUES
    -- Classe DASI-L3 (classe_id = 1)
    (1,  'DASI2026-001', 'Bamba',    'Ibrahim',  'ibrahim.bamba@etudiant.dasi.edu',    1),
    (2,  'DASI2026-002', 'Konan',    'Mariam',   'mariam.konan@etudiant.dasi.edu',     1),
    (3,  'DASI2026-003', 'Ndiaye',   'Cheikh',   'cheikh.ndiaye@etudiant.dasi.edu',    1),
    (4,  'DASI2026-004', 'Soro',     'Awa',      'awa.soro@etudiant.dasi.edu',         1),
    (5,  'DASI2026-005', 'Toure',    'Youssef',  'youssef.toure@etudiant.dasi.edu',    1),
    -- Classe DASI-M1 (classe_id = 2)
    (6,  'DASI2026-006', 'Coulibaly', 'Kadiatou', 'kadiatou.coulibaly@etudiant.dasi.edu', 2),
    (7,  'DASI2026-007', 'Diop',      'Amadou',   'amadou.diop@etudiant.dasi.edu',        2),
    (8,  'DASI2026-008', 'Fofana',    'Nadia',    'nadia.fofana@etudiant.dasi.edu',       2),
    (9,  'DASI2026-009', 'Kone',      'Sekou',    'sekou.kone@etudiant.dasi.edu',         2),
    (10, 'DASI2026-010', 'Ouattara',  'Salimata', 'salimata.ouattara@etudiant.dasi.edu',  2);

-- ----------------------------------------------------------------------------
-- 4. Matières (4 matières)
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO matieres (id, code, nom) VALUES
    (1, 'JAVA-POO', 'Programmation Orientee Objet Java'),
    (2, 'BDD-SQL',  'Bases de Donnees et SQL'),
    (3, 'GL-UML',   'Genie Logiciel et UML'),
    (4, 'RESEAU',   'Reseaux et Systemes');

-- ----------------------------------------------------------------------------
-- 5. Affectations (unicité garantie sur (classe_id, matiere_id))
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO affectations (id, classe_id, matiere_id, enseignant_id) VALUES
    (1, 1, 1, 2), -- DASI-L3 / JAVA-POO -> Traore Moussa
    (2, 1, 2, 2), -- DASI-L3 / BDD-SQL  -> Traore Moussa
    (3, 1, 3, 3), -- DASI-L3 / GL-UML   -> Diallo Fatou
    (4, 2, 1, 2), -- DASI-M1 / JAVA-POO -> Traore Moussa
    (5, 2, 3, 3), -- DASI-M1 / GL-UML   -> Diallo Fatou
    (6, 2, 4, 3); -- DASI-M1 / RESEAU   -> Diallo Fatou

-- ----------------------------------------------------------------------------
-- 6. Fiches d'appel
--    Démonstration de 2 appels validés le même jour (2026-10-12) pour la même
--    classe (DASI-L3) et la même matière (JAVA-POO), plus 1 brouillon sur DASI-M1.
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO fiches_appel (
    id, affectation_id,
    classe_id, classe_nom_snapshot,
    matiere_id, matiere_nom_snapshot,
    enseignant_id, enseignant_nom_snapshot,
    date_appel, heure_appel, numero_seance,
    statut, validee_le, created_at
) VALUES
    (
        1, 1,
        1, 'DASI-L3',
        1, 'Programmation Orientee Objet Java',
        2, 'Traore Moussa',
        '2026-10-12', '08:30', 1,
        'VALIDEE', '2026-10-12 08:45:00', '2026-10-12 08:30:00'
    ),
    (
        2, 1,
        1, 'DASI-L3',
        1, 'Programmation Orientee Objet Java',
        2, 'Traore Moussa',
        '2026-10-12', '14:00', 2,
        'VALIDEE', '2026-10-12 14:15:00', '2026-10-12 14:00:00'
    ),
    (
        3, 5,
        2, 'DASI-M1',
        3, 'Genie Logiciel et UML',
        3, 'Diallo Fatou',
        '2026-10-13', '10:00', 1,
        'BROUILLON', NULL, '2026-10-13 10:00:00'
    );

-- ----------------------------------------------------------------------------
-- 7. Lignes de présence (snapshots complets des étudiants)
-- ----------------------------------------------------------------------------
INSERT OR IGNORE INTO lignes_presence (
    id, fiche_appel_id, etudiant_id,
    etudiant_matricule_snapshot, etudiant_nom_snapshot, etudiant_prenom_snapshot,
    statut, commentaire
) VALUES
    -- Fiche 1 : DASI-L3 / JAVA-POO / 2026-10-12 08:30 (Séance 1 - VALIDEE)
    (1,  1, 1, 'DASI2026-001', 'Bamba',  'Ibrahim', 'PRESENT', NULL),
    (2,  1, 2, 'DASI2026-002', 'Konan',  'Mariam',  'PRESENT', NULL),
    (3,  1, 3, 'DASI2026-003', 'Ndiaye', 'Cheikh',  'RETARD',  'Arrivee a 08h42 (transport)'),
    (4,  1, 4, 'DASI2026-004', 'Soro',   'Awa',     'ABSENT',  NULL),
    (5,  1, 5, 'DASI2026-005', 'Toure',  'Youssef', 'EXCUSE',  'Certificat medical remis au secretariat'),

    -- Fiche 2 : DASI-L3 / JAVA-POO / 2026-10-12 14:00 (Séance 2 - VALIDEE)
    (6,  2, 1, 'DASI2026-001', 'Bamba',  'Ibrahim', 'PRESENT', NULL),
    (7,  2, 2, 'DASI2026-002', 'Konan',  'Mariam',  'PRESENT', NULL),
    (8,  2, 3, 'DASI2026-003', 'Ndiaye', 'Cheikh',  'PRESENT', NULL),
    (9,  2, 4, 'DASI2026-004', 'Soro',   'Awa',     'PRESENT', 'Presente a la seance de TP'),
    (10, 2, 5, 'DASI2026-005', 'Toure',  'Youssef', 'EXCUSE',  'Dispense medicale journee complete'),

    -- Fiche 3 : DASI-M1 / GL-UML / 2026-10-13 10:00 (Séance 1 - BROUILLON)
    (11, 3, 6,  'DASI2026-006', 'Coulibaly', 'Kadiatou', 'PRESENT', NULL),
    (12, 3, 7,  'DASI2026-007', 'Diop',      'Amadou',   'PRESENT', NULL),
    (13, 3, 8,  'DASI2026-008', 'Fofana',    'Nadia',    'RETARD',  'Retard de 10 min'),
    (14, 3, 9,  'DASI2026-009', 'Kone',      'Sekou',    'PRESENT', NULL),
    (15, 3, 10, 'DASI2026-010', 'Ouattara',  'Salimata', 'ABSENT',  NULL);

COMMIT;
