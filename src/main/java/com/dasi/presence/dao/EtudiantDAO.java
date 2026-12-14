package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.model.Etudiant;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO d'accès à la table {@code etudiants}.
 * Chaque étudiant appartient à une seule classe ({@code classe_id}).
 */
public class EtudiantDAO {

    private final DatabaseManager databaseManager;

    public EtudiantDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche un étudiant par son identifiant.
     */
    public Optional<Etudiant> findById(long id) {
        String sql = "SELECT id, matricule, nom, prenom, email, classe_id FROM etudiants WHERE id = ?";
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
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de l'étudiant " + id);
        }
    }

    /**
     * Recherche un étudiant par son numéro de matricule.
     */
    public Optional<Etudiant> findByMatricule(String matricule) {
        String sql = "SELECT id, matricule, nom, prenom, email, classe_id FROM etudiants WHERE matricule = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, matricule);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la recherche de l'étudiant par matricule");
        }
    }

    /**
     * Retourne les étudiants inscrits dans une classe donnée, triés par nom et prénom.
     */
    public List<Etudiant> findByClasseId(long classeId) {
        String sql = "SELECT id, matricule, nom, prenom, email, classe_id "
                + "FROM etudiants WHERE classe_id = ? ORDER BY nom, prenom, matricule";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, classeId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Etudiant> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(
                    e, "Erreur lors de la récupération des étudiants de la classe " + classeId);
        }
    }

    /**
     * Retourne tous les étudiants triés par nom et prénom.
     */
    public List<Etudiant> findAll() {
        String sql = "SELECT id, matricule, nom, prenom, email, classe_id FROM etudiants ORDER BY nom, prenom";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Etudiant> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des étudiants");
        }
    }

    /**
     * Enregistre un nouvel étudiant et renseigne son identifiant généré.
     */
    public Etudiant insert(Etudiant etudiant) {
        String sql = "INSERT INTO etudiants (matricule, nom, prenom, email, classe_id) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, etudiant.getMatricule());
            ps.setString(2, etudiant.getNom());
            ps.setString(3, etudiant.getPrenom());
            ps.setString(4, etudiant.getEmail());
            ps.setLong(5, etudiant.getClasseId());
            ps.executeUpdate();

            long id = DaoUtils.extractGeneratedId(ps);
            etudiant.setId(id);
            return etudiant;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de créer l'étudiant");
        }
    }

    /**
     * Met à jour toutes les informations d'un étudiant existant.
     */
    public boolean update(Etudiant etudiant) {
        String sql = "UPDATE etudiants SET matricule = ?, nom = ?, prenom = ?, email = ?, classe_id = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, etudiant.getMatricule());
            ps.setString(2, etudiant.getNom());
            ps.setString(3, etudiant.getPrenom());
            ps.setString(4, etudiant.getEmail());
            ps.setLong(5, etudiant.getClasseId());
            ps.setLong(6, etudiant.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de modifier l'étudiant");
        }
    }

    /**
     * Déplace un étudiant vers une autre classe.
     */
    public boolean updateClasse(long etudiantId, long nouvelleClasseId) {
        String sql = "UPDATE etudiants SET classe_id = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, nouvelleClasseId);
            ps.setLong(2, etudiantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de changer la classe de l'étudiant");
        }
    }

    /**
     * Supprime un étudiant par son identifiant.
     */
    public boolean deleteById(long etudiantId) {
        String sql = "DELETE FROM etudiants WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, etudiantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de supprimer l'étudiant");
        }
    }

    private Etudiant mapRow(ResultSet rs) throws SQLException {
        return new Etudiant(
                rs.getLong("id"),
                rs.getString("matricule"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("email"),
                rs.getLong("classe_id")
        );
    }
}
