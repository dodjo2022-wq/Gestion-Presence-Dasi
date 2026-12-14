package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.exception.AuthenticationException;
import com.dasi.presence.exception.AuthorizationException;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;
import com.dasi.presence.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class AuthAndAuthorizationTest {

    private BackendFacade backend;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        backend = new BackendFacade(DatabaseManager.IN_MEMORY);
        authService = backend.getAuthService();
    }

    @AfterEach
    void tearDown() {
        backend.close();
    }

    @Test
    void loginShouldSucceedForSeededAccountsWithDocumentedPasswords() {
        Utilisateur admin = authService.login("admin@dasi.edu", "Admin123!");
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(authService.getUtilisateurConnecte().isPresent());
        authService.logout();
        assertTrue(authService.getUtilisateurConnecte().isEmpty());

        Utilisateur ens1 = authService.login("enseignant1@dasi.edu", "Enseignant123!");
        assertEquals(Role.ENSEIGNANT, ens1.getRole());
        assertEquals("Traore Moussa", ens1.getNomComplet());
        authService.logout();

        Utilisateur ens2 = authService.login("enseignant2@dasi.edu", "Enseignant123!");
        assertEquals(Role.ENSEIGNANT, ens2.getRole());
        assertEquals("Diallo Fatou", ens2.getNomComplet());
    }

    @Test
    void loginShouldFailOnInvalidCredentialsOrInactiveAccount() {
        assertThrows(AuthenticationException.class,
                () -> authService.login("admin@dasi.edu", "MauvaisMotDePasse"));
        assertThrows(AuthenticationException.class,
                () -> authService.login("inconnu@dasi.edu", "Admin123!"));
        assertThrows(AuthenticationException.class,
                () -> authService.login("", "Admin123!"));

        // Désactivation du compte enseignant1 par l'admin
        authService.login("admin@dasi.edu", "Admin123!");
        backend.getAdminService().desactiverUtilisateur(2L);
        authService.logout();

        assertThrows(AuthenticationException.class,
                () -> authService.login("enseignant1@dasi.edu", "Enseignant123!"));
    }

    @Test
    void unauthenticatedCallsShouldThrowAuthenticationException() {
        assertThrows(AuthenticationException.class, () -> backend.getAdminService().listerClasses());
        assertThrows(AuthenticationException.class, () -> backend.getEnseignantService().listerMesClasses());
        assertThrows(AuthenticationException.class, () -> backend.getAppelService().consulterFiche(1L));
    }

    @Test
    void enseignantShouldNotAccessAdminOperations() {
        authService.login("enseignant1@dasi.edu", "Enseignant123!");

        assertThrows(AuthorizationException.class,
                () -> backend.getAdminService().listerUtilisateurs());
        assertThrows(AuthorizationException.class,
                () -> backend.getAdminService().creerClasse("DASI-M2", "Master 2", "2026-2027"));
        assertThrows(AuthorizationException.class,
                () -> backend.getAdminService().creerEtudiant("MAT-999", "Test", "User", null, 1L));
        assertThrows(AuthorizationException.class,
                () -> backend.getAdminService().attribuerMatiereEnseignant(1L, 4L, 2L));
        assertThrows(AuthorizationException.class,
                () -> backend.getAppelService().listerToutesLesFiches());
    }

    @Test
    void adminShouldNotAccessEnseignantOnlyOperations() {
        authService.login("admin@dasi.edu", "Admin123!");

        assertThrows(AuthorizationException.class,
                () -> backend.getEnseignantService().listerMesClasses());
        assertThrows(AuthorizationException.class,
                () -> backend.getEnseignantService().listerMesAffectations());
        assertThrows(AuthorizationException.class,
                () -> backend.getAppelService().creerFicheAppel(1L, LocalDate.of(2026, 10, 20), LocalTime.of(9, 0)));
        assertThrows(AuthorizationException.class,
                () -> backend.getAppelService().validerFicheAppel(3L));
    }
}
