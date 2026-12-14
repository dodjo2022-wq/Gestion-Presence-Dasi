package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.db.SqlDateUtils;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO d'accès à la table {@code utilisateurs} (administrateurs et enseignants).
 */
public class UtilisateurDAO {

    private final DatabaseManager databaseManager;

    public UtilisateurDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche un utilisateur par son identifiant.
     */
    public Optional<Utilisateur> findById(long id) {
        String sql = "SELECT id, nom, prenom, email, mot_de_passe_hash, role, actif, created_at "
                + "FROM utilisateurs WHERE id = ?";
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
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de l'utilisateur " + id);
        }
    }

    /**
     * Recherche un utilisateur par son email (sans tenir compte des majuscules/minuscules).
     */
    public Optional<Utilisateur> findByEmail(String email) {
        String sql = "SELECT id, nom, prenom, email, mot_de_passe_hash, role, actif, created_at "
                + "FROM utilisateurs WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la recherche de l'utilisateur par email");
        }
    }

    /**
     * Retourne tous les utilisateurs triés par nom et prénom.
     */
    public List<Utilisateur> findAll() {
        String sql = "SELECT id, nom, prenom, email, mot_de_passe_hash, role, actif, created_at "
                + "FROM utilisateurs ORDER BY nom, prenom";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Utilisateur> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des utilisateurs");
        }
    }

    /**
     * Retourne les utilisateurs ayant un rôle précis ({@code ADMIN} ou {@code ENSEIGNANT}).
     */
    public List<Utilisateur> findByRole(Role role) {
        String sql = "SELECT id, nom, prenom, email, mot_de_passe_hash, role, actif, created_at "
                + "FROM utilisateurs WHERE role = ? ORDER BY nom, prenom";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                List<Utilisateur> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des utilisateurs par rôle");
        }
    }

    /**
     * Insère un nouvel utilisateur en base et retourne l'objet complet avec son identifiant.
     */
    public Utilisateur insert(Utilisateur utilisateur) {
        String sql = "INSERT INTO utilisateurs (nom, prenom, email, mot_de_passe_hash, role, actif) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, utilisateur.getNom());
            ps.setString(2, utilisateur.getPrenom());
            ps.setString(3, utilisateur.getEmail());
            ps.setString(4, utilisateur.getMotDePasseHash());
            ps.setString(5, utilisateur.getRole().name());
            ps.setInt(6, utilisateur.isActif() ? 1 : 0);
            ps.executeUpdate();

            long id = DaoUtils.extractGeneratedId(ps);
            return findById(id).orElseThrow();
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de créer l'utilisateur");
        }
    }

    /**
     * Active ou désactive un compte utilisateur.
     */
    public boolean updateActif(long id, boolean actif) {
        String sql = "UPDATE utilisateurs SET actif = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, actif ? 1 : 0);
            ps.setLong(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de mettre à jour le statut de l'utilisateur");
        }
    }

    private Utilisateur mapRow(ResultSet rs) throws SQLException {
        return new Utilisateur(
                rs.getLong("id"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("email"),
                rs.getString("mot_de_passe_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getInt("actif") == 1,
                SqlDateUtils.parseDateTime(rs.getString("created_at"))
        );
    }
}
