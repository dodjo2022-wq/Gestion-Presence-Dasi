package com.dasi.presence.dao;

import com.dasi.presence.exception.BusinessRuleException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

/**
 * Méthodes utilitaires partagées par tous les DAO pour SQLite.
 */
final class DaoUtils {

    private DaoUtils() {
    }

    /**
     * Récupère l'identifiant auto-incrémenté généré lors d'un {@code INSERT}.
     */
    static long extractGeneratedId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getLong(1);
            }
        }
        try (Statement stmt = ps.getConnection().createStatement();
             ResultSet rs = stmt.executeQuery("SELECT last_insert_rowid()")) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        throw new SQLException("Impossible de récupérer l'identifiant généré par SQLite.");
    }

    /**
     * Lit une colonne entière qui peut valoir {@code NULL} en base de données.
     */
    static Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        if (rs.wasNull()) {
            return null;
        }
        return value;
    }

    /**
     * Transforme une erreur SQLite en {@link BusinessRuleException} lorsqu'il s'agit
     * d'une contrainte métier (unicité, clé étrangère ou trigger de validation).
     */
    static RuntimeException translateSqlException(SQLException e, String contextMessage) {
        String msg = e.getMessage();
        if (msg == null) {
            msg = "";
        }
        String upper = msg.toUpperCase(Locale.ROOT);
        if (upper.contains("SQLITE_CONSTRAINT")
                || upper.contains("SQLITE_ABORT")
                || upper.contains("UNIQUE")
                || upper.contains("FOREIGN KEY")
                || upper.contains("INTERDITE")) {
            return new BusinessRuleException(contextMessage + " (" + msg + ")", e);
        }
        return new IllegalStateException(contextMessage + " : " + msg, e);
    }
}
