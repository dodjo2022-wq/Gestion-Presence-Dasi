package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.exception.AuthorizationException;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.StatutPresence;
import com.dasi.presence.service.AppelService;
import com.dasi.presence.service.AuthService;
import com.dasi.presence.service.EnseignantService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CloisonnementTest {

    private BackendFacade backend;
    private AuthService authService;
    private EnseignantService enseignantService;
    private AppelService appelService;

    @BeforeEach
    void setUp() {
        backend = new BackendFacade(DatabaseManager.IN_MEMORY);
        authService = backend.getAuthService();
        enseignantService = backend.getEnseignantService();
        appelService = backend.getAppelService();
    }

    @AfterEach
    void tearDown() {
        backend.close();
    }

    @Test
    void teacherShouldOnlySeeAssignedClassesAndSubjects() {
        // Admin crée une 3ème classe sans aucune affectation pour enseignant1
        authService.login("admin@dasi.edu", "Admin123!");
        Classe classeIsolee = backend.getAdminService().creerClasse("DASI-L2", "Licence 2", "2026-2027");
        authService.logout();

        authService.login("enseignant1@dasi.edu", "Enseignant123!");

        List<Classe> mesClasses = enseignantService.listerMesClasses();
        assertEquals(2, mesClasses.size());
        assertFalse(mesClasses.stream().anyMatch(c -> c.getId().equals(classeIsolee.getId())));

        // Matières de DASI-L3 pour enseignant1 : JAVA-POO et BDD-SQL (pas GL-UML attribuée à enseignant2)
        List<Matiere> matieresL3 = enseignantService.listerMesMatieresPourClasse(1L);
        assertEquals(2, matieresL3.size());
        assertTrue(matieresL3.stream().noneMatch(m -> "GL-UML".equals(m.getCode())));

        // Accès interdit à une classe non attribuée
        assertThrows(AuthorizationException.class,
                () -> enseignantService.listerMesMatieresPourClasse(classeIsolee.getId()));
        assertThrows(AuthorizationException.class,
                () -> enseignantService.listerEtudiantsDeMaClasse(classeIsolee.getId()));
    }

    @Test
    void teacherCannotCreateConsultModifyValidateOrExportAnotherTeachersFiche(@TempDir Path tempDir) {
        // enseignant1 (id=2) a affectation id=1 (DASI-L3 / JAVA-POO)
        // enseignant2 (id=3) a affectation id=3 (DASI-L3 / GL-UML) et id=5 (DASI-M1 / GL-UML)
        authService.login("enseignant1@dasi.edu", "Enseignant123!");
        FicheAppel ficheEns1 = appelService.creerFicheAppel(
                1L, LocalDate.of(2026, 10, 15), LocalTime.of(8, 30));
        authService.logout();

        // Connexion de enseignant2
        authService.login("enseignant2@dasi.edu", "Enseignant123!");

        // Ne peut pas faire l'appel sur l'affectation de enseignant1
        assertThrows(AuthorizationException.class,
                () -> appelService.creerFicheAppel(1L, LocalDate.of(2026, 10, 15), LocalTime.of(10, 0)));

        // Ne peut pas consulter, modifier, valider ou exporter la fiche de enseignant1
        assertThrows(AuthorizationException.class,
                () -> appelService.consulterFiche(ficheEns1.getId()));
        assertThrows(AuthorizationException.class,
                () -> appelService.enregistrerPresences(
                        ficheEns1.getId(), Map.of(1L, StatutPresence.ABSENT), null));
        assertThrows(AuthorizationException.class,
                () -> appelService.validerFicheAppel(ficheEns1.getId()));
        assertThrows(AuthorizationException.class,
                () -> appelService.listerFichesParAffectation(1L));
        assertThrows(AuthorizationException.class,
                () -> backend.getExportService().exporterEnPdf(ficheEns1.getId(), tempDir.resolve("interdit.pdf")));
        assertThrows(AuthorizationException.class,
                () -> backend.getExportService().exporterEnExcel(ficheEns1.getId(), tempDir.resolve("interdit.xlsx")));

        // Même sur une classe partagée (DASI-L3), listerFichesParClasseEtDate ne doit retourner
        // que les fiches de enseignant2 (pas celle de enseignant1 créée le 2026-10-15)
        List<FicheAppel> visiblesEns2 = appelService.listerFichesParClasseEtDate(1L, LocalDate.of(2026, 10, 15));
        assertTrue(visiblesEns2.isEmpty());

        // Par contre l'admin peut consulter les fiches de tout le monde
        authService.logout();
        authService.login("admin@dasi.edu", "Admin123!");
        FicheAppel vueAdmin = appelService.consulterFiche(ficheEns1.getId());
        assertEquals(ficheEns1.getId(), vueAdmin.getId());
        assertEquals(1, appelService.listerFichesParClasseEtDate(1L, LocalDate.of(2026, 10, 15)).size());
    }
}
