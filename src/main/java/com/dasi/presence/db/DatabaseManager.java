package com.dasi.presence.db;

import org.sqlite.SQLiteConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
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
import java.util.stream.Collectors;

/**
 * Gestionnaire centralisé des connexions SQLite, des transactions et de l'initialisation
 * idempotente du schéma ({@code schema.sql}) et des données de démonstration ({@code seed.sql}).
 */
public class DatabaseManager implements AutoCloseable {

    public static final String DEFAULT_DB_PATH = "data/gestion_presence.db";
    public static final String IN_MEMORY = ":memory:";

    private static final String SCHEMA_RESOURCE = "/db/schema.sql";
    private static final String SEED_RESOURCE = "/db/seed.sql";

    private final String jdbcUrl;
    private final boolean inMemory;
    private Connection inMemoryConnection;
    private final ThreadLocal<Connection> transactionConnection = new ThreadLocal<>();

    /**
     * Crée un gestionnaire pointant vers la base par défaut ({@code data/gestion_presence.db}).
     */
    public DatabaseManager() {
        this(DEFAULT_DB_PATH);
    }

    /**
     * Crée un gestionnaire pointant vers le chemin donné ou {@code ":memory:"}.
     */
    public DatabaseManager(String dbPath) {
        Objects.requireNonNull(dbPath, "Le chemin de la base de données ne peut pas être null.");
        String trimmed = dbPath.trim();
        if (IN_MEMORY.equalsIgnoreCase(trimmed)) {
            this.inMemory = true;
            this.jdbcUrl = "jdbc:sqlite::memory:";
        } else {
            this.inMemory = false;
            Path path = Paths.get(trimmed);
            Path parent = path.getParent();
            if (parent != null) {
                try {
                    Files.createDirectories(parent);
                } catch (IOException e) {
                    throw new IllegalStateException("Impossible de créer le dossier de la base de données : " + parent, e);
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
     * Initialise le schéma (idempotent) et charge {@code seed.sql} si la base est vide.
     */
    public void initialize() {
        initialize(true);
    }

    /**
     * Initialise le schéma (idempotent) et charge optionnellement {@code seed.sql} si la base est vide.
     */
    public void initialize(boolean loadSeedIfEmpty) {
        executeSqlScriptResource(SCHEMA_RESOURCE, false);
        if (loadSeedIfEmpty && isDatabaseEmpty()) {
            loadSeedData();
        }
    }

    /**
     * Charge explicitement {@code seed.sql} (idempotent via {@code INSERT OR IGNORE}).
     */
    public void loadSeedData() {
        executeSqlScriptResource(SEED_RESOURCE, true);
    }

    /**
     * Indique si la base est vide (aucun utilisateur enregistré).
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
     * Retourne une connexion SQLite avec {@code PRAGMA foreign_keys = ON;} activé.
     * En mode {@code :memory:} ou au sein d'une transaction active, la méthode {@code close()}
     * de la connexion retournée est sans effet afin de préserver la session.
     */
    public Connection getConnection() throws SQLException {
        Connection txConn = transactionConnection.get();
        if (txConn != null) {
            return nonClosingProxy(txConn);
        }
        if (inMemory) {
            synchronized (this) {
                if (inMemoryConnection == null || inMemoryConnection.isClosed()) {
                    inMemoryConnection = openPhysicalConnection();
                }
                return nonClosingProxy(inMemoryConnection);
            }
        }
        return openPhysicalConnection();
    }

    /**
     * Exécute un bloc de travail dans une transaction ACID SQLite.
     */
    public <T> T inTransaction(SqlWork<T> work) {
        Connection existing = transactionConnection.get();
        if (existing != null) {
            try {
                return work.execute(nonClosingProxy(existing));
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException("Erreur durant l'exécution dans la transaction existante.", e);
            }
        }

        Connection physical = null;
        boolean mustClose = false;
        try {
            if (inMemory) {
                synchronized (this) {
                    if (inMemoryConnection == null || inMemoryConnection.isClosed()) {
                        inMemoryConnection = openPhysicalConnection();
                    }
                    physical = inMemoryConnection;
                }
            } else {
                physical = openPhysicalConnection();
                mustClose = true;
            }

            boolean previousAutoCommit = physical.getAutoCommit();
            physical.setAutoCommit(false);
            transactionConnection.set(physical);
            try {
                T result = work.execute(nonClosingProxy(physical));
                physical.commit();
                return result;
            } catch (Throwable t) {
                try {
                    physical.rollback();
                } catch (SQLException rollbackEx) {
                    t.addSuppressed(rollbackEx);
                }
                if (t instanceof RuntimeException re) {
                    throw re;
                }
                throw new IllegalStateException("Transaction annulée suite à une erreur.", t);
            } finally {
                transactionConnection.remove();
                try {
                    physical.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // Ignore restore failure
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible de démarrer la transaction SQLite.", e);
        } finally {
            if (mustClose && physical != null) {
                try {
                    physical.close();
                } catch (SQLException ignored) {
                    // Ignore close failure
                }
            }
        }
    }

    /**
     * Exécute un bloc sans valeur de retour dans une transaction ACID SQLite.
     */
    public void runInTransaction(SqlVoidWork work) {
        inTransaction(conn -> {
            work.execute(conn);
            return null;
        });
    }

    private Connection openPhysicalConnection() throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        Connection conn = DriverManager.getConnection(jdbcUrl, config.toProperties());
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    private void executeSqlScriptResource(String resourcePath, boolean transactional) {
        String sqlScript = readResource(resourcePath);
        List<String> statements = splitSqlStatements(sqlScript);

        if (transactional) {
            runInTransaction(conn -> executeStatements(conn, statements, true));
        } else {
            try (Connection conn = getConnection()) {
                executeStatements(conn, statements, false);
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
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Erreur de lecture de la ressource SQL : " + resourcePath, e);
        }
    }

    /**
     * Découpe un script SQL SQLite en instructions exécutables, en gérant les chaînes,
     * les commentaires et les blocs {@code CREATE TRIGGER ... BEGIN ... END;}.
     */
    public static List<String> splitSqlStatements(String script) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        boolean inTrigger = false;
        int triggerBeginDepth = 0;

        int len = script.length();
        for (int i = 0; i < len; i++) {
            char c = script.charAt(i);
            char next = (i + 1 < len) ? script.charAt(i + 1) : '\0';

            if (inLineComment) {
                if (c == '\n') {
                    inLineComment = false;
                }
                continue;
            }

            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }

            if (inSingleQuote) {
                current.append(c);
                if (c == '\'' && next == '\'') {
                    current.append(next);
                    i++;
                } else if (c == '\'') {
                    inSingleQuote = false;
                }
                continue;
            }

            if (inDoubleQuote) {
                current.append(c);
                if (c == '"' && next == '"') {
                    current.append(next);
                    i++;
                } else if (c == '"') {
                    inDoubleQuote = false;
                }
                continue;
            }

            if (c == '-' && next == '-') {
                inLineComment = true;
                i++;
                continue;
            }

            if (c == '/' && next == '*') {
                inBlockComment = true;
                i++;
                continue;
            }

            if (c == '\'') {
                inSingleQuote = true;
                current.append(c);
                continue;
            }

            if (c == '"') {
                inDoubleQuote = true;
                current.append(c);
                continue;
            }

            current.append(c);

            // Détecter les mots-clés SQL hors chaînes/commentaires
            if (!inTrigger && isStatementTriggerHeader(current)) {
                inTrigger = true;
            }

            if (inTrigger && isWordBoundaryEnd(script, i)) {
                String tailWord = extractTrailingWord(current);
                if ("BEGIN".equalsIgnoreCase(tailWord) || "CASE".equalsIgnoreCase(tailWord)) {
                    triggerBeginDepth++;
                } else if ("END".equalsIgnoreCase(tailWord) && triggerBeginDepth > 0) {
                    triggerBeginDepth--;
                }
            }

            if (c == ';') {
                if (!inTrigger || triggerBeginDepth == 0) {
                    String statement = current.toString().trim();
                    if (statement.endsWith(";")) {
                        statement = statement.substring(0, statement.length() - 1).trim();
                    }
                    if (!statement.isEmpty()) {
                        result.add(statement);
                    }
                    current.setLength(0);
                    inTrigger = false;
                    triggerBeginDepth = 0;
                }
            }
        }

        String remaining = current.toString().trim();
        if (remaining.endsWith(";")) {
            remaining = remaining.substring(0, remaining.length() - 1).trim();
        }
        if (!remaining.isEmpty()) {
            result.add(remaining);
        }

        return result;
    }

    private static boolean isStatementTriggerHeader(StringBuilder current) {
        String normalized = current.toString().trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        return normalized.startsWith("CREATE TRIGGER")
                || normalized.startsWith("CREATE TEMP TRIGGER")
                || normalized.startsWith("CREATE TEMPORARY TRIGGER");
    }

    private static boolean isWordBoundaryEnd(String script, int index) {
        char c = script.charAt(index);
        if (!Character.isLetterOrDigit(c) && c != '_') {
            return false;
        }
        if (index + 1 >= script.length()) {
            return true;
        }
        char next = script.charAt(index + 1);
        return !Character.isLetterOrDigit(next) && next != '_';
    }

    private static String extractTrailingWord(StringBuilder sb) {
        int end = sb.length();
        int start = end;
        while (start > 0) {
            char c = sb.charAt(start - 1);
            if (Character.isLetterOrDigit(c) || c == '_') {
                start--;
            } else {
                break;
            }
        }
        return sb.substring(start, end);
    }

    private static Connection nonClosingProxy(Connection delegate) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && (args == null || args.length == 0)) {
                        return null;
                    }
                    try {
                        return method.invoke(delegate, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                }
        );
    }

    @Override
    public void close() {
        if (inMemoryConnection != null) {
            try {
                if (!inMemoryConnection.isClosed()) {
                    inMemoryConnection.close();
                }
            } catch (SQLException ignored) {
                // Ignore close failure
            } finally {
                inMemoryConnection = null;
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
