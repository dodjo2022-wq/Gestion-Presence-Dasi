package com.dasi.presence.db;

import org.sqlite.SQLiteConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Gestionnaire simple de la base de données SQLite (connexion unique, transactions
 * et initialisation automatique du schéma et des données de démonstration).
 */
public class DatabaseManager implements AutoCloseable {

    public static final String DEFAULT_DB_PATH = "data/gestion_presence.db";
    public static final String IN_MEMORY = ":memory:";

    private static final String SCHEMA_RESOURCE = "/db/schema.sql";
    private static final String SEED_RESOURCE = "/db/seed.sql";

    private final String jdbcUrl;
    private Connection connexion;
    private boolean enTransaction = false;

    /**
     * Crée un gestionnaire pointant vers la base par défaut ({@code data/gestion_presence.db}).
     */
    public DatabaseManager() {
        this(DEFAULT_DB_PATH);
    }

    /**
     * Crée un gestionnaire pointant vers le fichier indiqué ou vers {@code ":memory:"}.
     */
    public DatabaseManager(String dbPath) {
        Objects.requireNonNull(dbPath, "Le chemin de la base de données ne peut pas être null.");
        String cheminPropre = dbPath.trim();

        if (IN_MEMORY.equalsIgnoreCase(cheminPropre)) {
            this.jdbcUrl = "jdbc:sqlite::memory:";
        } else {
            Path path = Paths.get(cheminPropre);
            Path dossierParent = path.getParent();
            if (dossierParent != null) {
                try {
                    Files.createDirectories(dossierParent);
                } catch (IOException e) {
                    throw new IllegalStateException(
                            "Impossible de créer le dossier de la base de données : " + dossierParent, e);
                }
            }
            this.jdbcUrl = "jdbc:sqlite:" + path.toAbsolutePath();
        }
    }

    /**
     * Crée un gestionnaire pointant vers un fichier SQLite donné.
     */
    public DatabaseManager(Path dbFile) {
        this(Objects.requireNonNull(dbFile, "Le fichier de base de données ne peut pas être null.").toString());
    }

    /**
     * Crée les tables si elles n'existent pas, puis charge les données de test si la base est vide.
     */
    public void initialize() {
        initialize(true);
    }

    /**
     * Crée les tables et charge éventuellement les données de démonstration ({@code seed.sql}).
     */
    public void initialize(boolean loadSeedIfEmpty) {
        executeSqlScriptResource(SCHEMA_RESOURCE, false);
        if (loadSeedIfEmpty && isDatabaseEmpty()) {
            loadSeedData();
        }
    }

    /**
     * Charge le script {@code seed.sql} dans une transaction (sans dupliquer les lignes existantes).
     */
    public void loadSeedData() {
        executeSqlScriptResource(SEED_RESOURCE, true);
    }

    /**
     * Vérifie si la table {@code utilisateurs} est vide.
     */
    public boolean isDatabaseEmpty() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM utilisateurs")) {
            return rs.next() && rs.getInt(1) == 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur lors de la vérification de l'état de la base de données.", e);
        }
    }

    /**
     * Retourne la connexion SQLite unique (avec {@code PRAGMA foreign_keys = ON;}).
     * <p>
     * La connexion retournée est protégée contre la fermeture prématurée pour rester
     * réutilisable pendant toute la durée de vie de l'application ou d'une transaction.
     */
    public synchronized Connection getConnection() throws SQLException {
        Connection conn = obtenirConnexionOuverte();
        return new ConnexionNonFermable(conn);
    }

    /**
     * Exécute un traitement dans une transaction SQLite (commit si tout réussit, rollback si erreur).
     */
    public synchronized <T> T inTransaction(SqlWork<T> work) {
        // Si une transaction est déjà ouverte, on exécute simplement dans la même transaction
        if (enTransaction) {
            try {
                return work.execute(getConnection());
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException("Erreur durant l'exécution dans la transaction existante.", e);
            }
        }

        try {
            Connection conn = obtenirConnexionOuverte();
            demarrerTransaction(conn);

            try {
                T resultat = work.execute(new ConnexionNonFermable(conn));
                validerTransaction(conn);
                return resultat;
            } catch (Throwable erreur) {
                annulerTransaction(conn, erreur);
                if (erreur instanceof RuntimeException re) {
                    throw re;
                }
                throw new IllegalStateException("Transaction annulée suite à une erreur.", erreur);
            } finally {
                enTransaction = false;
                restaurerAutoCommit(conn);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible de démarrer la transaction SQLite.", e);
        }
    }

    /**
     * Exécute un traitement sans valeur de retour dans une transaction SQLite.
     */
    public void runInTransaction(SqlVoidWork work) {
        inTransaction(conn -> {
            work.execute(conn);
            return null;
        });
    }

    /**
     * Ouvre la connexion SQLite si elle n'existe pas encore ou si elle a été fermée.
     */
    private Connection obtenirConnexionOuverte() throws SQLException {
        if (connexion == null || connexion.isClosed()) {
            SQLiteConfig config = new SQLiteConfig();
            config.enforceForeignKeys(true);
            config.setBusyTimeout(5000);

            connexion = DriverManager.getConnection(jdbcUrl, config.toProperties());
            try (Statement stmt = connexion.createStatement()) {
                stmt.execute("PRAGMA foreign_keys = ON;");
            }
        }
        return connexion;
    }

    private void demarrerTransaction(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        enTransaction = true;
    }

    private void validerTransaction(Connection conn) throws SQLException {
        conn.commit();
    }

    private void annulerTransaction(Connection conn, Throwable erreurInitiale) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            erreurInitiale.addSuppressed(rollbackEx);
        }
    }

    private void restaurerAutoCommit(Connection conn) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
            // Ignorer si la connexion est déjà fermée
        }
    }

    /**
     * Lit un fichier SQL dans les ressources et exécute chacune de ses instructions.
     */
    private void executeSqlScriptResource(String resourcePath, boolean transactional) {
        String sqlScript = readResource(resourcePath);
        List<String> instructions = splitSqlStatements(sqlScript);

        if (transactional) {
            runInTransaction(conn -> executeStatements(conn, instructions, true));
        } else {
            try (Connection conn = getConnection()) {
                executeStatements(conn, instructions, false);
            } catch (SQLException e) {
                throw new IllegalStateException("Erreur lors de l'exécution du script SQL : " + resourcePath, e);
            }
        }
    }

    private void executeStatements(Connection conn, List<String> statements, boolean skipTransactionControl)
            throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            for (String raw : statements) {
                String sql = raw.trim();
                if (sql.isEmpty()) {
                    continue;
                }
                String upper = sql.toUpperCase(Locale.ROOT);
                // Dans une transaction Java, on ignore les BEGIN / COMMIT / PRAGMA du fichier seed.sql
                if (skipTransactionControl && (upper.equals("BEGIN")
                        || upper.equals("BEGIN TRANSACTION")
                        || upper.equals("COMMIT")
                        || upper.startsWith("PRAGMA FOREIGN_KEYS"))) {
                    continue;
                }
                stmt.execute(sql);
            }
        }
    }

    private String readResource(String resourcePath) {
        try (InputStream is = DatabaseManager.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Ressource SQL introuvable dans le classpath : " + resourcePath);
            }
            StringBuilder contenu = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String ligne;
                while ((ligne = reader.readLine()) != null) {
                    contenu.append(ligne).append('\n');
                }
            }
            return contenu.toString();
        } catch (IOException e) {
            throw new IllegalStateException("Erreur de lecture de la ressource SQL : " + resourcePath, e);
        }
    }

    /**
     * Découpe un script SQL en instructions exécutables.
     * Gère les commentaires (--), les chaînes ('...') et les blocs BEGIN ... END; des triggers.
     */
    public static List<String> splitSqlStatements(String script) {
        List<String> instructions = new ArrayList<>();
        StringBuilder courante = new StringBuilder();
        boolean dansChaine = false;
        boolean dansTrigger = false;

        for (String ligne : script.split("\\R")) {
            for (int i = 0; i < ligne.length(); i++) {
                char c = ligne.charAt(i);
                char suivant = (i + 1 < ligne.length()) ? ligne.charAt(i + 1) : '\0';

                // Ignorer les commentaires "-- ..." situés en dehors d'une chaîne de texte
                if (!dansChaine && c == '-' && suivant == '-') {
                    break;
                }

                // Gérer les chaînes '...' (avec l'échappement SQL '')
                if (c == '\'') {
                    courante.append(c);
                    if (dansChaine && suivant == '\'') {
                        courante.append(suivant);
                        i++;
                    } else {
                        dansChaine = !dansChaine;
                    }
                    continue;
                }

                courante.append(c);

                // Si on rencontre ";" hors chaîne, on vérifie si l'instruction est terminée
                if (!dansChaine && c == ';') {
                    String texte = courante.toString().trim();
                    String maj = texte.toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
                    if (!dansTrigger && (maj.startsWith("CREATE TRIGGER")
                            || maj.startsWith("CREATE TEMP TRIGGER")
                            || maj.startsWith("CREATE TEMPORARY TRIGGER"))) {
                        dansTrigger = true;
                    }
                    // Un trigger contient des ";" internes : il se termine uniquement sur "END;"
                    if (dansTrigger && !maj.endsWith("END;") && !maj.endsWith("END ;")) {
                        continue;
                    }
                    String sql = texte.substring(0, texte.length() - 1).trim();
                    if (!sql.isEmpty()) {
                        instructions.add(sql);
                    }
                    courante.setLength(0);
                    dansTrigger = false;
                }
            }
            courante.append('\n');
        }

        String reste = courante.toString().trim();
        if (!reste.isEmpty()) {
            instructions.add(reste);
        }
        return instructions;
    }

    /**
     * Ferme proprement la connexion SQLite à l'arrêt de l'application.
     */
    @Override
    public synchronized void close() {
        if (connexion != null) {
            try {
                if (!connexion.isClosed()) {
                    connexion.close();
                }
            } catch (SQLException ignored) {
                // Ignorer les erreurs lors de la fermeture finale
            } finally {
                connexion = null;
                enTransaction = false;
            }
        }
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection connection) throws Exception;
    }

    @FunctionalInterface
    public interface SqlVoidWork {
        void execute(Connection connection) throws Exception;
    }
}
