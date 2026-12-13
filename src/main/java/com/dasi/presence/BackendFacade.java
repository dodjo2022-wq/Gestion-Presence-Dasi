package com.dasi.presence;

import com.dasi.presence.dao.AffectationDAO;
import com.dasi.presence.dao.ClasseDAO;
import com.dasi.presence.dao.EtudiantDAO;
import com.dasi.presence.dao.FicheAppelDAO;
import com.dasi.presence.dao.MatiereDAO;
import com.dasi.presence.dao.UtilisateurDAO;
import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.service.AdminService;
import com.dasi.presence.service.AppelService;
import com.dasi.presence.service.AuthService;
import com.dasi.presence.service.EnseignantService;
import com.dasi.presence.service.ExportService;

import java.nio.file.Path;

/**
 * Façade unique du backend pour l'intégration par l'interface graphique (JavaFX/Swing).
 * <p>
 * Initialise automatiquement la base de données SQLite (schéma + données initiales si vide)
 * et expose l'ensemble des services métiers.
 */
public class BackendFacade implements AutoCloseable {

    private final DatabaseManager databaseManager;
    private final AuthService authService;
    private final AdminService adminService;
    private final EnseignantService enseignantService;
    private final AppelService appelService;
    private final ExportService exportService;

    /**
     * Crée la façade avec la base SQLite par défaut ({@code data/gestion_presence.db})
     * et charge {@code seed.sql} si la base est vide.
     */
    public BackendFacade() {
        this(DatabaseManager.DEFAULT_DB_PATH, true);
    }

    /**
     * Crée la façade sur un fichier SQLite personnalisé (ex: {@code ":memory:"} ou chemin de fichier).
     */
    public BackendFacade(String dbPath) {
        this(dbPath, true);
    }

    /**
     * Crée la façade sur un fichier SQLite donné.
     */
    public BackendFacade(Path dbFile) {
        this(dbFile.toString(), true);
    }

    /**
     * Crée la façade avec contrôle explicite du chargement des données de démonstration {@code seed.sql}.
     */
    public BackendFacade(String dbPath, boolean loadSeedIfEmpty) {
        this.databaseManager = new DatabaseManager(dbPath);
        this.databaseManager.initialize(loadSeedIfEmpty);

        UtilisateurDAO utilisateurDAO = new UtilisateurDAO(databaseManager);
        ClasseDAO classeDAO = new ClasseDAO(databaseManager);
        EtudiantDAO etudiantDAO = new EtudiantDAO(databaseManager);
        MatiereDAO matiereDAO = new MatiereDAO(databaseManager);
        AffectationDAO affectationDAO = new AffectationDAO(databaseManager);
        FicheAppelDAO ficheAppelDAO = new FicheAppelDAO(databaseManager);

        this.authService = new AuthService(utilisateurDAO);
        this.adminService = new AdminService(
                authService, utilisateurDAO, classeDAO, etudiantDAO, matiereDAO, affectationDAO);
        this.enseignantService = new EnseignantService(
                authService, affectationDAO, classeDAO, etudiantDAO);
        this.appelService = new AppelService(
                databaseManager, authService, affectationDAO, classeDAO, matiereDAO,
                utilisateurDAO, etudiantDAO, ficheAppelDAO);
        this.exportService = new ExportService(appelService);
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public AdminService getAdminService() {
        return adminService;
    }

    public EnseignantService getEnseignantService() {
        return enseignantService;
    }

    public AppelService getAppelService() {
        return appelService;
    }

    public ExportService getExportService() {
        return exportService;
    }

    @Override
    public void close() {
        databaseManager.close();
    }
}
