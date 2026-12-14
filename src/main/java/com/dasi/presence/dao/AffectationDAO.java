package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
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
 * DAO d'accès à la table {@code affectations}.
 * Relie une classe et une matière à un unique enseignant.
 */
public class AffectationDAO {

    private static final String BASE_SELECT =
            "SELECT a.id, a.classe_id, a.matiere_id, a.enseignant_id, "
                    + "c.nom AS classe_nom, m.code AS matiere_code, m.nom AS matiere_nom, "
                    + "u.nom || ' ' || u.prenom AS enseignant_nom_complet "
                    + "FROM affectations a "
                    + "JOIN classes c ON c.id = a.classe_id "
                    + "JOIN matieres m ON m.id = a.matiere_id "
                    + "JOIN utilisateurs u ON u.id = a.enseignant_id ";

    private final DatabaseManager databaseManager;

    public AffectationDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche une affectation par son identifiant.
     */
    public Optional<Affectation> findById(long id) {
        String sql = BASE_SELECT + "WHERE a.id = ?";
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
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de l'affectation " + id);
        }
    }

    /**
     * Recherche l'affectation correspondant au couple (classe, matière).
     */
    public Optional<Affectation> findByClasseAndMatiere(long classeId, long matiereId) {
        String sql = BASE_SELECT + "WHERE a.classe_id = ? AND a.matiere_id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, classeId);
            ps.setLong(2, matiereId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la recherche d'affectation (classe, matière)");
        }
    }

    /**
     * Retourne toutes les affectations triées par classe puis par code matière.
     */
    public List<Affectation> findAll() {
        String sql = BASE_SELECT + "ORDER BY c.nom, m.code";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Affectation> list = new ArrayList<>();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des affectations");
        }
    }

    /**
     * Retourne toutes les affectations d'un enseignant donné.
     */
    public List<Affectation> findByEnseignantId(long enseignantId) {
        String sql = BASE_SELECT + "WHERE a.enseignant_id = ? ORDER BY c.nom, m.code";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enseignantId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Affectation> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(
                    e, "Erreur lors de la récupération des affectations de l'enseignant");
        }
    }

    /**
     * Retourne les classes distinctes dans lesquelles un enseignant intervient.
     */
    public List<Classe> findClassesByEnseignantId(long enseignantId) {
        String sql = "SELECT DISTINCT c.id, c.nom, c.niveau, c.annee_scolaire "
                + "FROM classes c "
                + "JOIN affectations a ON a.classe_id = c.id "
                + "WHERE a.enseignant_id = ? "
                + "ORDER BY c.nom";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enseignantId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Classe> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new Classe(
                            rs.getLong("id"),
                            rs.getString("nom"),
                            rs.getString("niveau"),
                            rs.getString("annee_scolaire")
                    ));
                }
                return list;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(
                    e, "Erreur lors de la récupération des classes de l'enseignant");
        }
    }

    /**
     * Retourne les matières enseignées par un enseignant dans une classe précise.
     */
    public List<Matiere> findMatieresByEnseignantAndClasse(long enseignantId, long classeId) {
        String sql = "SELECT m.id, m.code, m.nom "
                + "FROM matieres m "
                + "JOIN affectations a ON a.matiere_id = m.id "
                + "WHERE a.enseignant_id = ? AND a.classe_id = ? "
                + "ORDER BY m.code";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enseignantId);
            ps.setLong(2, classeId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Matiere> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new Matiere(
                            rs.getLong("id"),
                            rs.getString("code"),
                            rs.getString("nom")
                    ));
                }
                return list;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(
                    e, "Erreur lors de la récupération des matières de l'enseignant");
        }
    }

    /**
     * Indique si un enseignant possède au moins une affectation dans une classe donnée.
     */
    public boolean existsByEnseignantAndClasse(long enseignantId, long classeId) {
        String sql = "SELECT 1 FROM affectations WHERE enseignant_id = ? AND classe_id = ? LIMIT 1";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enseignantId);
            ps.setLong(2, classeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la vérification d'accès à la classe");
        }
    }

    /**
     * Insère une nouvelle affectation en base et retourne l'objet complet avec les libellés.
     */
    public Affectation insert(Affectation affectation) {
        String sql = "INSERT INTO affectations (classe_id, matiere_id, enseignant_id) VALUES (?, ?, ?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, affectation.getClasseId());
            ps.setLong(2, affectation.getMatiereId());
            ps.setLong(3, affectation.getEnseignantId());
            ps.executeUpdate();

            long id = DaoUtils.extractGeneratedId(ps);
            return findById(id).orElseThrow();
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de créer l'affectation");
        }
    }

    /**
     * Change l'enseignant titulaire d'une affectation existante.
     */
    public boolean updateEnseignant(long affectationId, long nouvelEnseignantId) {
        String sql = "UPDATE affectations SET enseignant_id = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, nouvelEnseignantId);
            ps.setLong(2, affectationId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de réattribuer l'affectation");
        }
    }

    /**
     * Supprime une affectation par son identifiant.
     */
    public boolean deleteById(long id) {
        String sql = "DELETE FROM affectations WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de supprimer l'affectation");
        }
    }

    private Affectation mapRow(ResultSet rs) throws SQLException {
        Affectation a = new Affectation(
                rs.getLong("id"),
                rs.getLong("classe_id"),
                rs.getLong("matiere_id"),
                rs.getLong("enseignant_id")
        );
        a.setClasseNom(rs.getString("classe_nom"));
        a.setMatiereCode(rs.getString("matiere_code"));
        a.setMatiereNom(rs.getString("matiere_nom"));
        a.setEnseignantNomComplet(rs.getString("enseignant_nom_complet"));
        return a;
    }
}
