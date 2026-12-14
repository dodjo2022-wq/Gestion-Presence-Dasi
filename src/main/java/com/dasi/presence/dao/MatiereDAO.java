package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.model.Matiere;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO d'accès à la table {@code matieres}.
 */
public class MatiereDAO {

    private final DatabaseManager databaseManager;

    public MatiereDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche une matière par son identifiant.
     */
    public Optional<Matiere> findById(long id) {
        String sql = "SELECT id, code, nom FROM matieres WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de la matière " + id);
        }
    }

    /**
     * Recherche une matière par son code unique (sans tenir compte de la casse).
     */
    public Optional<Matiere> findByCode(String code) {
        String sql = "SELECT id, code, nom FROM matieres WHERE LOWER(code) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la recherche de la matière par code");
        }
    }

    /**
     * Retourne toutes les matières triées par code.
     */
    public List<Matiere> findAll() {
        String sql = "SELECT id, code, nom FROM matieres ORDER BY code";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Matiere> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des matières");
        }
    }

    /**
     * Enregistre une nouvelle matière et renseigne son identifiant généré.
     */
    public Matiere insert(Matiere matiere) {
        String sql = "INSERT INTO matieres (code, nom) VALUES (?, ?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, matiere.getCode());
            ps.setString(2, matiere.getNom());
            ps.executeUpdate();

            long id = DaoUtils.extractGeneratedId(ps);
            matiere.setId(id);
            return matiere;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de créer la matière");
        }
    }

    private Matiere mapRow(ResultSet rs) throws SQLException {
        return new Matiere(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("nom")
        );
    }
}
