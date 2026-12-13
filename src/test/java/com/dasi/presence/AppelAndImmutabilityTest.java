package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.StatutFiche;
import com.dasi.presence.model.StatutPresence;
import com.dasi.presence.service.AppelService;
import com.dasi.presence.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AppelAndImmutabilityTest {

    private BackendFacade backend;
    private AuthService authService;
    private AppelService appelService;

    @BeforeEach
    void setUp() {
        backend = new BackendFacade(DatabaseManager.IN_MEMORY);
        authService = backend.getAuthService();
        appelService = backend.getAppelService();
    }

    @AfterEach
    void tearDown() {
        backend.close();
    }

    @Test
    void multipleCallsSameDaySameClassAndSubjectShouldIncrementNumeroSeance() {
        authService.login("enseignant1@dasi.edu", "Enseignant123!");
        LocalDate jour = LocalDate.of(2026, 11, 5);

        FicheAppel seance1 = appelService.creerFicheAppel(1L, jour, LocalTime.of(8, 0));
        FicheAppel seance2 = appelService.creerFicheAppel(1L, jour, LocalTime.of(13, 30));
        FicheAppel seance3 = appelService.creerFicheAppel(1L, jour, LocalTime.of(16, 0));

        assertEquals(1, seance1.getNumeroSeance());
        assertEquals(2, seance2.getNumeroSeance());
        assertEquals(3, seance3.getNumeroSeance());
        assertEquals(StatutFiche.BROUILLON, seance1.getStatut());
        assertEquals(5, seance1.getLignes().size());

        List<FicheAppel> fichesDuJour = appelService.listerFichesParClasseEtMatiereEtDate(1L, 1L, jour);
        assertEquals(3, fichesDuJour.size());
    }

    @Test
    void validatedFicheMustRemainImmutableEvenIfStudentsAreModifiedMovedOrDeleted() throws SQLException {
        authService.login("enseignant1@dasi.edu", "Enseignant123!");
        LocalDate jour = LocalDate.of(2026, 11, 10);

        // 1. Création de la fiche (5 étudiants de DASI-L3 : ids 1..5)
        FicheAppel brouillon = appelService.creerFicheAppel(1L, jour, LocalTime.of(9, 0));
        assertEquals(5, brouillon.getLignes().size());

        // 2. Saisie des présences
        FicheAppel miseAJour = appelService.enregistrerPresences(
                brouillon.getId(),
                Map.of(
                        1L, StatutPresence.PRESENT,
                        2L, StatutPresence.ABSENT,
                        3L, StatutPresence.RETARD,
                        4L, StatutPresence.EXCUSE,
                        5L, StatutPresence.PRESENT
                ),
                Map.of(
                        3L, "Bus en retard",
                        4L, "Justificatif médical"
                )
        );
        assertEquals(StatutFiche.BROUILLON, miseAJour.getStatut());

        // 3. Validation définitive
        FicheAppel validee = appelService.validerFicheAppel(brouillon.getId());
        assertEquals(StatutFiche.VALIDEE, validee.getStatut());
        assertNotNull(validee.getValideeLe());
        assertEquals("DASI-L3", validee.getClasseNomSnapshot());
        assertEquals("Programmation Orientee Objet Java", validee.getMatiereNomSnapshot());
        assertEquals("Traore Moussa", validee.getEnseignantNomSnapshot());

        // 4. Toute modification ultérieure via le service doit échouer
        assertThrows(BusinessRuleException.class,
                () -> appelService.enregistrerPresences(
                        validee.getId(), Map.of(2L, StatutPresence.PRESENT), null));
        assertThrows(BusinessRuleException.class,
                () -> appelService.enregistrerLignePresence(
                        validee.getId(), 1L, StatutPresence.ABSENT, "Test"));
        assertThrows(BusinessRuleException.class,
                () -> appelService.validerFicheAppel(validee.getId()));

        // 5. Les triggers SQLite bloquent également toute tentative SQL directe
        try (Connection conn = backend.getDatabaseManager().getConnection();
             Statement stmt = conn.createStatement()) {
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                    "UPDATE lignes_presence SET statut = 'ABSENT' WHERE fiche_appel_id = " + validee.getId()));
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                    "DELETE FROM fiches_appel WHERE id = " + validee.getId()));
        }

        // 6. L'admin modifie un étudiant, en déplace un autre vers DASI-M1 et en supprime un 3ème
        authService.logout();
        authService.login("admin@dasi.edu", "Admin123!");
        backend.getAdminService().modifierEtudiant(1L, "NEW-MAT-001", "BambaModifie", "IbrahimModifie", null, 1L);
        backend.getAdminService().changerClasseEtudiant(2L, 2L);
        backend.getAdminService().supprimerEtudiant(3L);
        backend.getAdminService().creerEtudiant("DASI2026-999", "Nouveau", "Etudiant", null, 1L);

        // 7. Relecture de la fiche validée : tous les snapshots et statuts sont intacts !
        FicheAppel relue = appelService.consulterFiche(validee.getId());
        assertEquals(5, relue.getLignes().size());

        LignePresence ligne1 = relue.getLignes().stream()
                .filter(l -> "DASI2026-001".equals(l.getEtudiantMatriculeSnapshot()))
                .findFirst().orElseThrow();
        assertEquals("Bamba", ligne1.getEtudiantNomSnapshot());
        assertEquals("Ibrahim", ligne1.getEtudiantPrenomSnapshot());
        assertEquals(StatutPresence.PRESENT, ligne1.getStatut());

        LignePresence ligne2 = relue.getLignes().stream()
                .filter(l -> "DASI2026-002".equals(l.getEtudiantMatriculeSnapshot()))
                .findFirst().orElseThrow();
        assertEquals(StatutPresence.ABSENT, ligne2.getStatut());

        LignePresence ligne3 = relue.getLignes().stream()
                .filter(l -> "DASI2026-003".equals(l.getEtudiantMatriculeSnapshot()))
                .findFirst().orElseThrow();
        assertNull(ligne3.getEtudiantId()); // ON DELETE SET NULL
        assertEquals("Ndiaye", ligne3.getEtudiantNomSnapshot());
        assertEquals("Cheikh", ligne3.getEtudiantPrenomSnapshot());
        assertEquals(StatutPresence.RETARD, ligne3.getStatut());
        assertEquals("Bus en retard", ligne3.getCommentaire());

        // Le nouvel étudiant ajouté après validation ne figure pas dans la fiche validée
        assertFalse(relue.getLignes().stream()
                .anyMatch(l -> "DASI2026-999".equals(l.getEtudiantMatriculeSnapshot())));
    }
}
