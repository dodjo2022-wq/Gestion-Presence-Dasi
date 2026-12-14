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
 * Point d'entrée unique du backend pour l'interface graphique (JavaFX ou Swing).
 * <p>
 * Cette classe crée la base de données SQLite, initialise les DAO (accès aux tables)
 * et met à disposition tous les services métiers de l'application.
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
     * et charge les données de démonstration si la base est vide.
     */
    public BackendFacade() {
        this(DatabaseManager.DEFAULT_DB_PATH, true);
    }

    /**
     * Crée la façade sur un fichier SQLite personnalisé (ou {@code ":memory:"} pour les tests).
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
     * Crée la façade et choisit s'il faut charger les données de démonstration {@code seed.sql}.
     */
    public BackendFacade(String dbPath, boolean loadSeedIfEmpty) {
        // 1. Préparer la base SQLite et créer les tables si nécessaire
        this.databaseManager = new DatabaseManager(dbPath);
        this.databaseManager.initialize(loadSeedIfEmpty);

        // 2. Créer les objets DAO qui lisent et écrivent dans chaque table
        UtilisateurDAO utilisateurDAO = new UtilisateurDAO(databaseManager);
        ClasseDAO classeDAO = new ClasseDAO(databaseManager);
        EtudiantDAO etudiantDAO = new EtudiantDAO(databaseManager);
        MatiereDAO matiereDAO = new MatiereDAO(databaseManager);
        AffectationDAO affectationDAO = new AffectationDAO(databaseManager);
        FicheAppelDAO ficheAppelDAO = new FicheAppelDAO(databaseManager);

        // 3. Assembler les services métiers qui appliquent les règles de gestion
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
