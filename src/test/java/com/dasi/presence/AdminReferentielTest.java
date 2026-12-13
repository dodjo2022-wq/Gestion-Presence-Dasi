package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;
import com.dasi.presence.service.AdminService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdminReferentielTest {

    private BackendFacade backend;
    private AdminService adminService;

    @BeforeEach
    void setUp() {
        backend = new BackendFacade(DatabaseManager.IN_MEMORY);
        backend.getAuthService().login("admin@dasi.edu", "Admin123!");
        adminService = backend.getAdminService();
    }

    @AfterEach
    void tearDown() {
        backend.close();
    }

    @Test
    void etudiantShouldBelongToOnlyOneClassAtATime() {
        Classe l3 = adminService.listerClasses().stream()
                .filter(c -> "DASI-L3".equals(c.getNom()))
                .findFirst().orElseThrow();
        Classe m1 = adminService.listerClasses().stream()
                .filter(c -> "DASI-M1".equals(c.getNom()))
                .findFirst().orElseThrow();

        Etudiant etudiant = adminService.creerEtudiant(
                "DASI2026-099", "Koffi", "Jean", "jean.koffi@etudiant.dasi.edu", l3.getId());
        assertEquals(l3.getId(), etudiant.getClasseId());
        assertTrue(adminService.listerEtudiantsParClasse(l3.getId()).stream()
                .anyMatch(e -> e.getId().equals(etudiant.getId())));

        // Changement de classe : doit quitter DASI-L3 et intégrer DASI-M1
        Etudiant deplace = adminService.changerClasseEtudiant(etudiant.getId(), m1.getId());
        assertEquals(m1.getId(), deplace.getClasseId());
        assertFalse(adminService.listerEtudiantsParClasse(l3.getId()).stream()
                .anyMatch(e -> e.getId().equals(etudiant.getId())));
        assertTrue(adminService.listerEtudiantsParClasse(m1.getId()).stream()
                .anyMatch(e -> e.getId().equals(etudiant.getId())));
    }

    @Test
    void duplicateMatriculeShouldThrowBusinessRuleException() {
        assertThrows(BusinessRuleException.class,
                () -> adminService.creerEtudiant("DASI2026-001", "Autre", "Nom", null, 1L));
    }

    @Test
    void sameClasseAndMatiereCannotBeAssignedToTwoTeachers() {
        // Dans seed.sql : (classe=1 DASI-L3, matiere=1 JAVA-POO) est déjà attribuée à enseignant 2
        assertThrows(BusinessRuleException.class,
                () -> adminService.attribuerMatiereEnseignant(1L, 1L, 3L));

        // En revanche, une matière non encore affectée à DASI-L3 (ex: RESEAU id=4) peut être attribuée
        Affectation nouvelle = adminService.attribuerMatiereEnseignant(1L, 4L, 3L);
        assertEquals(1L, nouvelle.getClasseId());
        assertEquals(4L, nouvelle.getMatiereId());
        assertEquals(3L, nouvelle.getEnseignantId());

        // Doublon sur cette nouvelle affectation -> refusé
        assertThrows(BusinessRuleException.class,
                () -> adminService.attribuerMatiereEnseignant(1L, 4L, 2L));

        // Réattribution propre autorisée (remplace l'enseignant sans doublon)
        Affectation reattribuee = adminService.reattribuerMatiere(nouvelle.getId(), 2L);
        assertEquals(2L, reattribuee.getEnseignantId());
    }

    @Test
    void adminCannotBeAssignedAsTeacherAndNewTeacherCanLogin() {
        assertThrows(BusinessRuleException.class,
                () -> adminService.attribuerMatiereEnseignant(1L, 4L, 1L));

        Utilisateur nouveauProf = adminService.creerUtilisateur(
                "Nguessan", "Paul", "enseignant3@dasi.edu", "SecretPass2026!", Role.ENSEIGNANT);
        Classe nouvelleClasse = adminService.creerClasse("DASI-M2", "Master 2", "2026-2027");
        Matiere nouvelleMatiere = adminService.creerMatiere("ARCH-CLOUD", "Architecture Cloud");

        Affectation aff = adminService.attribuerMatiereEnseignant(
                nouvelleClasse.getId(), nouvelleMatiere.getId(), nouveauProf.getId());
        assertEquals(nouveauProf.getId(), aff.getEnseignantId());

        backend.getAuthService().logout();
        Utilisateur logged = backend.getAuthService().login("enseignant3@dasi.edu", "SecretPass2026!");
        assertEquals(nouveauProf.getId(), logged.getId());
        List<Classe> classes = backend.getEnseignantService().listerMesClasses();
        assertEquals(1, classes.size());
        assertEquals("DASI-M2", classes.get(0).getNom());
    }
}
