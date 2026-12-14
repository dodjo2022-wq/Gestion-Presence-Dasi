package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.model.Classe;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO d'accès à la table {@code classes}.
 */
public class ClasseDAO {

    private final DatabaseManager databaseManager;

    public ClasseDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche une classe par son identifiant.
     */
    public Optional<Classe> findById(long id) {
        String sql = "SELECT id, nom, niveau, annee_scolaire FROM classes WHERE id = ?";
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
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de la classe " + id);
        }
    }

    /**
     * Recherche une classe par son nom (sans tenir compte de la casse).
     */
    public Optional<Classe> findByNom(String nom) {
        String sql = "SELECT id, nom, niveau, annee_scolaire FROM classes WHERE LOWER(nom) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nom);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la recherche de la classe par nom");
        }
    }

    /**
     * Retourne toutes les classes triées par nom.
     */
    public List<Classe> findAll() {
        String sql = "SELECT id, nom, niveau, annee_scolaire FROM classes ORDER BY nom";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Classe> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des classes");
        }
    }

    /**
     * Enregistre une nouvelle classe et renseigne son identifiant généré.
     */
    public Classe insert(Classe classe) {
        String sql = "INSERT INTO classes (nom, niveau, annee_scolaire) VALUES (?, ?, ?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, classe.getNom());
            ps.setString(2, classe.getNiveau());
            ps.setString(3, classe.getAnneeScolaire());
            ps.executeUpdate();

            long id = DaoUtils.extractGeneratedId(ps);
            classe.setId(id);
            return classe;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de créer la classe");
        }
    }

    /**
     * Met à jour les informations d'une classe existante.
     */
    public boolean update(Classe classe) {
        String sql = "UPDATE classes SET nom = ?, niveau = ?, annee_scolaire = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, classe.getNom());
            ps.setString(2, classe.getNiveau());
            ps.setString(3, classe.getAnneeScolaire());
            ps.setLong(4, classe.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de modifier la classe");
        }
    }

    /**
     * Supprime une classe par son identifiant.
     */
    public boolean deleteById(long id) {
        String sql = "DELETE FROM classes WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de supprimer la classe");
        }
    }

    private Classe mapRow(ResultSet rs) throws SQLException {
        return new Classe(
                rs.getLong("id"),
                rs.getString("nom"),
                rs.getString("niveau"),
                rs.getString("annee_scolaire")
        );
    }
}
