package com.dasi.presence.dao;

import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.db.SqlDateUtils;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.StatutFiche;
import com.dasi.presence.model.StatutPresence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO d'accès aux tables {@code fiches_appel} et {@code lignes_presence}.
 */
public class FicheAppelDAO {

    private static final String SELECT_FICHE =
            "SELECT id, affectation_id, classe_id, classe_nom_snapshot, "
                    + "matiere_id, matiere_nom_snapshot, enseignant_id, enseignant_nom_snapshot, "
                    + "date_appel, heure_appel, numero_seance, statut, validee_le, created_at "
                    + "FROM fiches_appel ";

    private final DatabaseManager databaseManager;

    public FicheAppelDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Recherche une fiche d'appel complète (en-tête + lignes de présence) par son identifiant.
     */
    public Optional<FicheAppel> findById(long id) {
        String sql = SELECT_FICHE + "WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                FicheAppel fiche = mapFicheRow(rs);
                fiche.setLignes(findLignesByFicheId(conn, fiche.getId()));
                return Optional.of(fiche);
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la lecture de la fiche d'appel " + id);
        }
    }

    /**
     * Retourne les fiches d'appel liées à une affectation donnée.
     */
    public List<FicheAppel> findByAffectationId(long affectationId) {
        String sql = SELECT_FICHE + "WHERE affectation_id = ? ORDER BY date_appel DESC, numero_seance DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, affectationId);
            return lireFichesAvecLignes(conn, ps);
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des fiches d'appel");
        }
    }

    /**
     * Retourne les fiches d'appel d'une classe à une date précise.
     */
    public List<FicheAppel> findByClasseAndDate(long classeId, LocalDate dateAppel) {
        String sql = SELECT_FICHE + "WHERE classe_id = ? AND date_appel = ? ORDER BY heure_appel, numero_seance";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, classeId);
            ps.setString(2, SqlDateUtils.formatDate(dateAppel));
            return lireFichesAvecLignes(conn, ps);
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des fiches d'appel");
        }
    }

    /**
     * Retourne les fiches d'appel d'une classe, d'une matière et d'une date données.
     */
    public List<FicheAppel> findByClasseAndMatiereAndDate(long classeId, long matiereId, LocalDate dateAppel) {
        String sql = SELECT_FICHE
                + "WHERE classe_id = ? AND matiere_id = ? AND date_appel = ? ORDER BY numero_seance";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, classeId);
            ps.setLong(2, matiereId);
            ps.setString(3, SqlDateUtils.formatDate(dateAppel));
            return lireFichesAvecLignes(conn, ps);
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des fiches d'appel");
        }
    }

    /**
     * Retourne toutes les fiches d'appel créées par un enseignant.
     */
    public List<FicheAppel> findByEnseignantId(long enseignantId) {
        String sql = SELECT_FICHE
                + "WHERE enseignant_id = ? ORDER BY date_appel DESC, heure_appel DESC, numero_seance DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, enseignantId);
            return lireFichesAvecLignes(conn, ps);
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des fiches d'appel");
        }
    }

    /**
     * Retourne l'ensemble des fiches d'appel de l'établissement.
     */
    public List<FicheAppel> findAll() {
        String sql = SELECT_FICHE + "ORDER BY date_appel DESC, heure_appel DESC, numero_seance DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            return lireFichesAvecLignes(conn, ps);
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors de la récupération des fiches d'appel");
        }
    }

    /**
     * Calcule le prochain numéro de séance pour une classe, une matière et une date données.
     */
    public int findNextNumeroSeance(long classeId, long matiereId, LocalDate dateAppel) {
        String sql = "SELECT COALESCE(MAX(numero_seance), 0) + 1 "
                + "FROM fiches_appel WHERE classe_id = ? AND matiere_id = ? AND date_appel = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, classeId);
            ps.setLong(2, matiereId);
            ps.setString(3, SqlDateUtils.formatDate(dateAppel));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
                return 1;
            }
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Erreur lors du calcul du numéro de séance");
        }
    }

    /**
     * Insère une nouvelle fiche d'appel et toutes ses lignes de présence dans une même transaction.
     */
    public FicheAppel insert(FicheAppel fiche) {
        return databaseManager.inTransaction(conn -> {
            // 1. Insertion de l'en-tête de la fiche d'appel
            String insertFicheSql = "INSERT INTO fiches_appel ("
                    + "affectation_id, classe_id, classe_nom_snapshot, "
                    + "matiere_id, matiere_nom_snapshot, enseignant_id, enseignant_nom_snapshot, "
                    + "date_appel, heure_appel, numero_seance, statut, validee_le"
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            long ficheId;
            try (PreparedStatement ps = conn.prepareStatement(insertFicheSql, Statement.RETURN_GENERATED_KEYS)) {
                if (fiche.getAffectationId() != null) {
                    ps.setLong(1, fiche.getAffectationId());
                } else {
                    ps.setNull(1, Types.INTEGER);
                }
                ps.setLong(2, fiche.getClasseId());
                ps.setString(3, fiche.getClasseNomSnapshot());
                ps.setLong(4, fiche.getMatiereId());
                ps.setString(5, fiche.getMatiereNomSnapshot());
                ps.setLong(6, fiche.getEnseignantId());
                ps.setString(7, fiche.getEnseignantNomSnapshot());
                ps.setString(8, SqlDateUtils.formatDate(fiche.getDateAppel()));
                ps.setString(9, SqlDateUtils.formatTime(fiche.getHeureAppel()));
                ps.setInt(10, fiche.getNumeroSeance());
                ps.setString(11, fiche.getStatut().name());
                if (fiche.getValideeLe() != null) {
                    ps.setString(12, SqlDateUtils.formatDateTime(fiche.getValideeLe()));
                } else {
                    ps.setNull(12, Types.VARCHAR);
                }
                ps.executeUpdate();
                ficheId = DaoUtils.extractGeneratedId(ps);
            }

            // 2. Insertion de toutes les lignes de présence des étudiants
            String insertLigneSql = "INSERT INTO lignes_presence ("
                    + "fiche_appel_id, etudiant_id, etudiant_matricule_snapshot, "
                    + "etudiant_nom_snapshot, etudiant_prenom_snapshot, statut, commentaire"
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement ps = conn.prepareStatement(insertLigneSql)) {
                for (LignePresence ligne : fiche.getLignes()) {
                    ps.setLong(1, ficheId);
                    if (ligne.getEtudiantId() != null) {
                        ps.setLong(2, ligne.getEtudiantId());
                    } else {
                        ps.setNull(2, Types.INTEGER);
                    }
                    ps.setString(3, ligne.getEtudiantMatriculeSnapshot());
                    ps.setString(4, ligne.getEtudiantNomSnapshot());
                    ps.setString(5, ligne.getEtudiantPrenomSnapshot());
                    ps.setString(6, ligne.getStatut().name());
                    if (ligne.getCommentaire() != null) {
                        ps.setString(7, ligne.getCommentaire());
                    } else {
                        ps.setNull(7, Types.VARCHAR);
                    }
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            return findById(ficheId).orElseThrow();
        });
    }

    /**
     * Met à jour le statut et le commentaire d'un étudiant sur une fiche (si elle est encore en brouillon).
     */
    public boolean updateLignePresenceByEtudiant(long ficheId, long etudiantId, StatutPresence statut, String commentaire) {
        String sql = "UPDATE lignes_presence SET statut = ?, commentaire = ? "
                + "WHERE fiche_appel_id = ? AND etudiant_id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            if (commentaire != null && !commentaire.isBlank()) {
                ps.setString(2, commentaire.trim());
            } else {
                ps.setNull(2, Types.VARCHAR);
            }
            ps.setLong(3, ficheId);
            ps.setLong(4, etudiantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw DaoUtils.translateSqlException(e, "Impossible de mettre à jour la ligne de présence");
        }
    }

    /**
     * Rafraîchit une dernière fois les snapshots des étudiants puis passe la fiche au statut {@code VALIDEE}.
     */
    public void validerFiche(long ficheId,
                             String classeNomSnapshot,
                             String matiereNomSnapshot,
                             String enseignantNomSnapshot,
                             LocalDateTime valideeLe) {
        databaseManager.runInTransaction(conn -> {
            // 1. Figer les informations actuelles des étudiants dans les colonnes snapshot
            String refreshLignesSql = "UPDATE lignes_presence "
                    + "SET etudiant_matricule_snapshot = ("
                    + "        SELECT e.matricule FROM etudiants e WHERE e.id = lignes_presence.etudiant_id"
                    + "    ), "
                    + "    etudiant_nom_snapshot = ("
                    + "        SELECT e.nom FROM etudiants e WHERE e.id = lignes_presence.etudiant_id"
                    + "    ), "
                    + "    etudiant_prenom_snapshot = ("
                    + "        SELECT e.prenom FROM etudiants e WHERE e.id = lignes_presence.etudiant_id"
                    + "    ) "
                    + "WHERE fiche_appel_id = ? "
                    + "  AND etudiant_id IS NOT NULL "
                    + "  AND EXISTS (SELECT 1 FROM etudiants e WHERE e.id = lignes_presence.etudiant_id)";
            try (PreparedStatement ps = conn.prepareStatement(refreshLignesSql)) {
                ps.setLong(1, ficheId);
                ps.executeUpdate();
            }

            // 2. Verrouiller la fiche en passant son statut à VALIDEE
            String validateFicheSql = "UPDATE fiches_appel "
                    + "SET classe_nom_snapshot = ?, "
                    + "    matiere_nom_snapshot = ?, "
                    + "    enseignant_nom_snapshot = ?, "
                    + "    statut = 'VALIDEE', "
                    + "    validee_le = ? "
                    + "WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(validateFicheSql)) {
                ps.setString(1, classeNomSnapshot);
                ps.setString(2, matiereNomSnapshot);
                ps.setString(3, enseignantNomSnapshot);
                ps.setString(4, SqlDateUtils.formatDateTime(valideeLe));
                ps.setLong(5, ficheId);
                ps.executeUpdate();
            }
        });
    }

    /**
     * Lit la liste des fiches retournées par une requête et charge leurs lignes de présence.
     */
    private List<FicheAppel> lireFichesAvecLignes(Connection conn, PreparedStatement ps) throws SQLException {
        List<FicheAppel> fiches = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                FicheAppel fiche = mapFicheRow(rs);
                fiche.setLignes(findLignesByFicheId(conn, fiche.getId()));
                fiches.add(fiche);
            }
        }
        return fiches;
    }

    private List<LignePresence> findLignesByFicheId(Connection conn, long ficheId) throws SQLException {
        String sql = "SELECT id, fiche_appel_id, etudiant_id, "
                + "etudiant_matricule_snapshot, etudiant_nom_snapshot, etudiant_prenom_snapshot, "
                + "statut, commentaire "
                + "FROM lignes_presence "
                + "WHERE fiche_appel_id = ? "
                + "ORDER BY etudiant_nom_snapshot, etudiant_prenom_snapshot, etudiant_matricule_snapshot";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, ficheId);
            try (ResultSet rs = ps.executeQuery()) {
                List<LignePresence> lignes = new ArrayList<>();
                while (rs.next()) {
                    lignes.add(mapLigneRow(rs));
                }
                return lignes;
            }
        }
    }

    private FicheAppel mapFicheRow(ResultSet rs) throws SQLException {
        FicheAppel fiche = new FicheAppel();
        fiche.setId(rs.getLong("id"));
        fiche.setAffectationId(DaoUtils.getNullableLong(rs, "affectation_id"));
        fiche.setClasseId(rs.getLong("classe_id"));
        fiche.setClasseNomSnapshot(rs.getString("classe_nom_snapshot"));
        fiche.setMatiereId(rs.getLong("matiere_id"));
        fiche.setMatiereNomSnapshot(rs.getString("matiere_nom_snapshot"));
        fiche.setEnseignantId(rs.getLong("enseignant_id"));
        fiche.setEnseignantNomSnapshot(rs.getString("enseignant_nom_snapshot"));
        fiche.setDateAppel(SqlDateUtils.parseDate(rs.getString("date_appel")));
        fiche.setHeureAppel(SqlDateUtils.parseTime(rs.getString("heure_appel")));
        fiche.setNumeroSeance(rs.getInt("numero_seance"));
        fiche.setStatut(StatutFiche.valueOf(rs.getString("statut")));
        fiche.setValideeLe(SqlDateUtils.parseDateTime(rs.getString("validee_le")));
        fiche.setCreatedAt(SqlDateUtils.parseDateTime(rs.getString("created_at")));
        return fiche;
    }

    private LignePresence mapLigneRow(ResultSet rs) throws SQLException {
        return new LignePresence(
                rs.getLong("id"),
                rs.getLong("fiche_appel_id"),
                DaoUtils.getNullableLong(rs, "etudiant_id"),
                rs.getString("etudiant_matricule_snapshot"),
                rs.getString("etudiant_nom_snapshot"),
                rs.getString("etudiant_prenom_snapshot"),
                StatutPresence.valueOf(rs.getString("statut")),
                rs.getString("commentaire")
        );
    }
}
