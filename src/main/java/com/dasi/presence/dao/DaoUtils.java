package com.dasi.presence.dao;

import com.dasi.presence.exception.BusinessRuleException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Méthodes utilitaires partagées par les DAO JDBC SQLite.
 */
final class DaoUtils {

    private DaoUtils() {
    }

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

    static Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    static RuntimeException translateSqlException(SQLException e, String contextMessage) {
        String msg = e.getMessage() != null ? e.getMessage() : "";
        String upper = msg.toUpperCase();
        if (upper.contains("SQLITE_CONSTRAINT") || upper.contains("SQLITE_ABORT")
                || upper.contains("UNIQUE") || upper.contains("FOREIGN KEY")
                || upper.contains("INTERDITE")) {
            return new BusinessRuleException(contextMessage + " (" + msg + ")", e);
        }
        return new IllegalStateException(contextMessage + " : " + msg, e);
    }
}
