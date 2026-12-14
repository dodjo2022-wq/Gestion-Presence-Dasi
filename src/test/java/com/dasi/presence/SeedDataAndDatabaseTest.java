package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.StatutFiche;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SeedDataAndDatabaseTest {

    @Test
    void databaseManagerShouldInitializeFileDbIdempotentlyWithForeignKeysEnabled(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("sub/gestion_presence_test.db");

        try (BackendFacade facade1 = new BackendFacade(dbFile)) {
            assertTrue(Files.exists(dbFile));
            facade1.getAuthService().login("admin@dasi.edu", "Admin123!");

            assertEquals(3, facade1.getAdminService().listerUtilisateurs().size());
            assertEquals(2, facade1.getAdminService().listerClasses().size());
            assertEquals(10, facade1.getAdminService().listerTousEtudiants().size());
            assertEquals(4, facade1.getAdminService().listerMatieres().size());
            assertEquals(6, facade1.getAdminService().listerAffectations().size());

            List<FicheAppel> fiches = facade1.getAppelService().listerToutesLesFiches();
            assertEquals(3, fiches.size());

            List<FicheAppel> seancesL3 = facade1.getAppelService()
                    .listerFichesParClasseEtMatiereEtDate(1L, 1L, LocalDate.of(2026, 10, 12));
            assertEquals(2, seancesL3.size());
            assertEquals(1, seancesL3.get(0).getNumeroSeance());
            assertEquals(StatutFiche.VALIDEE, seancesL3.get(0).getStatut());
            assertEquals(2, seancesL3.get(1).getNumeroSeance());
            assertEquals(StatutFiche.VALIDEE, seancesL3.get(1).getStatut());

            try (Connection conn = facade1.getDatabaseManager().getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1), "PRAGMA foreign_keys doit être activé (1).");
            }
        }

        // Réouverture idempotente sur le même fichier : aucune duplication ni erreur
        try (BackendFacade facade2 = new BackendFacade(dbFile)) {
            facade2.getDatabaseManager().initialize();
            facade2.getAuthService().login("admin@dasi.edu", "Admin123!");
            assertEquals(3, facade2.getAdminService().listerUtilisateurs().size());
            assertEquals(3, facade2.getAppelService().listerToutesLesFiches().size());
        }
    }

    @Test
    void databaseManagerCanInitializeEmptyDatabaseWithoutSeed() {
        try (DatabaseManager db = new DatabaseManager(DatabaseManager.IN_MEMORY)) {
            db.initialize(false);
            assertTrue(db.isDatabaseEmpty());
        }
    }
}
