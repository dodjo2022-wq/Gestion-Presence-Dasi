package com.dasi.presence.service;

import com.dasi.presence.dao.AffectationDAO;
import com.dasi.presence.dao.ClasseDAO;
import com.dasi.presence.dao.EtudiantDAO;
import com.dasi.presence.dao.FicheAppelDAO;
import com.dasi.presence.dao.MatiereDAO;
import com.dasi.presence.dao.UtilisateurDAO;
import com.dasi.presence.db.DatabaseManager;
import com.dasi.presence.db.SqlDateUtils;
import com.dasi.presence.exception.AuthorizationException;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.exception.NotFoundException;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.StatutFiche;
import com.dasi.presence.model.StatutPresence;
import com.dasi.presence.model.Utilisateur;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Service métier de gestion du cycle de vie des fiches d'appel et des lignes de présence.
 */
public class AppelService {

    private final DatabaseManager databaseManager;
    private final AuthService authService;
    private final AffectationDAO affectationDAO;
    private final ClasseDAO classeDAO;
    private final MatiereDAO matiereDAO;
    private final UtilisateurDAO utilisateurDAO;
    private final EtudiantDAO etudiantDAO;
    private final FicheAppelDAO ficheAppelDAO;

    public AppelService(DatabaseManager databaseManager,
                        AuthService authService,
                        AffectationDAO affectationDAO,
                        ClasseDAO classeDAO,
                        MatiereDAO matiereDAO,
                        UtilisateurDAO utilisateurDAO,
                        EtudiantDAO etudiantDAO,
                        FicheAppelDAO ficheAppelDAO) {
        this.databaseManager = databaseManager;
        this.authService = authService;
        this.affectationDAO = affectationDAO;
        this.classeDAO = classeDAO;
        this.matiereDAO = matiereDAO;
        this.utilisateurDAO = utilisateurDAO;
        this.etudiantDAO = etudiantDAO;
        this.ficheAppelDAO = ficheAppelDAO;
    }

    /**
     * Crée une nouvelle fiche d'appel en statut {@link StatutFiche#BROUILLON} pour une affectation,
     * avec calcul automatique du numéro de séance journalier et initialisation des lignes de présence.
     */
    public FicheAppel creerFicheAppel(long affectationId, LocalDate dateAppel, LocalTime heureAppel) {
        Utilisateur enseignant = authService.requireEnseignant();
        if (dateAppel == null || heureAppel == null) {
            throw new BusinessRuleException("La date et l'heure d'appel sont obligatoires.");
        }

        Affectation affectation = affectationDAO.findById(affectationId)
                .orElseThrow(() -> new NotFoundException("Affectation introuvable : " + affectationId));

        if (!affectation.getEnseignantId().equals(enseignant.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous n'êtes pas l'enseignant titulaire de cette affectation.");
        }

        return databaseManager.inTransaction(conn -> {
            Classe classe = classeDAO.findById(affectation.getClasseId())
                    .orElseThrow(() -> new NotFoundException("Classe introuvable : " + affectation.getClasseId()));
            Matiere matiere = matiereDAO.findById(affectation.getMatiereId())
                    .orElseThrow(() -> new NotFoundException("Matière introuvable : " + affectation.getMatiereId()));

            int numeroSeance = ficheAppelDAO.findNextNumeroSeance(
                    classe.getId(), matiere.getId(), dateAppel);

            List<Etudiant> etudiants = etudiantDAO.findByClasseId(classe.getId());
            List<LignePresence> lignes = new ArrayList<>(etudiants.size());
            for (Etudiant etudiant : etudiants) {
                lignes.add(new LignePresence(
                        null,
                        null,
                        etudiant.getId(),
                        etudiant.getMatricule(),
                        etudiant.getNom(),
                        etudiant.getPrenom(),
                        StatutPresence.PRESENT,
                        null
                ));
            }

            FicheAppel fiche = new FicheAppel();
            fiche.setAffectationId(affectation.getId());
            fiche.setClasseId(classe.getId());
            fiche.setClasseNomSnapshot(classe.getNom());
            fiche.setMatiereId(matiere.getId());
            fiche.setMatiereNomSnapshot(matiere.getNom());
            fiche.setEnseignantId(enseignant.getId());
            fiche.setEnseignantNomSnapshot(enseignant.getNomComplet());
            fiche.setDateAppel(dateAppel);
            fiche.setHeureAppel(heureAppel);
            fiche.setNumeroSeance(numeroSeance);
            fiche.setStatut(StatutFiche.BROUILLON);
            fiche.setLignes(lignes);

            return ficheAppelDAO.insert(fiche);
        });
    }

    /**
     * Surcharge pratique acceptant date ({@code yyyy-MM-dd}) et heure ({@code HH:mm}) sous forme de chaînes.
     */
    public FicheAppel creerFicheAppel(long affectationId, String dateAppel, String heureAppel) {
        return creerFicheAppel(
                affectationId,
                SqlDateUtils.parseDate(dateAppel),
                SqlDateUtils.parseTime(heureAppel)
        );
    }

    /**
     * Enregistre les statuts et commentaires de présence sur une fiche en statut {@link StatutFiche#BROUILLON}.
     */
    public FicheAppel enregistrerPresences(long ficheId,
                                           Map<Long, StatutPresence> statutsParEtudiant,
                                           Map<Long, String> commentaires) {
        Utilisateur enseignant = authService.requireEnseignant();
        FicheAppel fiche = ficheAppelDAO.findById(ficheId)
                .orElseThrow(() -> new NotFoundException("Fiche d'appel introuvable : " + ficheId));

        if (!fiche.getEnseignantId().equals(enseignant.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous ne pouvez modifier que vos propres fiches d'appel.");
        }

        if (fiche.isValidee()) {
            throw new BusinessRuleException(
                    "Modification interdite : la fiche d'appel " + ficheId + " est déjà validée.");
        }

        if (statutsParEtudiant == null || statutsParEtudiant.isEmpty()) {
            throw new BusinessRuleException("Aucune présence à enregistrer.");
        }

        databaseManager.runInTransaction(conn -> {
            for (Map.Entry<Long, StatutPresence> entry : statutsParEtudiant.entrySet()) {
                Long etudiantId = entry.getKey();
                StatutPresence statut = entry.getValue();
                if (etudiantId == null || statut == null) {
                    throw new BusinessRuleException("L'identifiant étudiant et le statut de présence sont obligatoires.");
                }
                String commentaire = commentaires != null ? commentaires.get(etudiantId) : null;
                boolean updated = ficheAppelDAO.updateLignePresenceByEtudiant(ficheId, etudiantId, statut, commentaire);
                if (!updated) {
                    throw new BusinessRuleException(
                            "L'étudiant " + etudiantId + " ne figure pas sur la fiche d'appel " + ficheId + ".");
                }
            }
        });

        return ficheAppelDAO.findById(ficheId).orElseThrow();
    }

    /**
     * Met à jour une seule ligne de présence sur une fiche en statut {@link StatutFiche#BROUILLON}.
     */
    public FicheAppel enregistrerLignePresence(long ficheId, long etudiantId, StatutPresence statut, String commentaire) {
        Map<Long, String> comments = commentaire != null
                ? Collections.singletonMap(etudiantId, commentaire)
                : Collections.emptyMap();
        return enregistrerPresences(ficheId, Collections.singletonMap(etudiantId, statut), comments);
    }

    /**
     * Valide définitivement une fiche d'appel et fige l'ensemble des snapshots.
     * Toute modification ultérieure sera refusée par le service et par les triggers SQLite.
     */
    public FicheAppel validerFicheAppel(long ficheId) {
        Utilisateur enseignant = authService.requireEnseignant();
        FicheAppel fiche = ficheAppelDAO.findById(ficheId)
                .orElseThrow(() -> new NotFoundException("Fiche d'appel introuvable : " + ficheId));

        if (!fiche.getEnseignantId().equals(enseignant.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous ne pouvez valider que vos propres fiches d'appel.");
        }

        if (fiche.isValidee()) {
            throw new BusinessRuleException(
                    "La fiche d'appel " + ficheId + " est déjà validée.");
        }

        String classeNomSnapshot = classeDAO.findById(fiche.getClasseId())
                .map(Classe::getNom)
                .orElse(fiche.getClasseNomSnapshot());
        String matiereNomSnapshot = matiereDAO.findById(fiche.getMatiereId())
                .map(Matiere::getNom)
                .orElse(fiche.getMatiereNomSnapshot());
        String enseignantNomSnapshot = utilisateurDAO.findById(fiche.getEnseignantId())
                .map(Utilisateur::getNomComplet)
                .orElse(fiche.getEnseignantNomSnapshot());

        ficheAppelDAO.validerFiche(
                ficheId,
                classeNomSnapshot,
                matiereNomSnapshot,
                enseignantNomSnapshot,
                LocalDateTime.now()
        );

        return ficheAppelDAO.findById(ficheId).orElseThrow();
    }

    /**
     * Consulte une fiche d'appel complète (en-tête + lignes avec snapshots).
     */
    public FicheAppel consulterFiche(long ficheId) {
        Utilisateur user = authService.requireAuthenticated();
        FicheAppel fiche = ficheAppelDAO.findById(ficheId)
                .orElseThrow(() -> new NotFoundException("Fiche d'appel introuvable : " + ficheId));

        if (user.getRole() == Role.ENSEIGNANT && !fiche.getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous ne pouvez consulter que vos propres fiches d'appel.");
        }
        return fiche;
    }

    /**
     * Liste les fiches d'appel associées à une affectation donnée.
     */
    public List<FicheAppel> listerFichesParAffectation(long affectationId) {
        Utilisateur user = authService.requireAuthenticated();
        Affectation affectation = affectationDAO.findById(affectationId)
                .orElseThrow(() -> new NotFoundException("Affectation introuvable : " + affectationId));

        if (user.getRole() == Role.ENSEIGNANT && !affectation.getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : cette affectation ne vous est pas attribuée.");
        }
        return ficheAppelDAO.findByAffectationId(affectationId);
    }

    /**
     * Liste les fiches d'appel d'une classe à une date donnée (filtrées pour l'enseignant connecté).
     */
    public List<FicheAppel> listerFichesParClasseEtDate(long classeId, LocalDate dateAppel) {
        Utilisateur user = authService.requireAuthenticated();
        if (dateAppel == null) {
            throw new BusinessRuleException("La date d'appel est obligatoire.");
        }
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));

        if (user.getRole() == Role.ADMIN) {
            return ficheAppelDAO.findByClasseAndDate(classeId, dateAppel);
        }

        if (!affectationDAO.existsByEnseignantAndClasse(user.getId(), classeId)) {
            throw new AuthorizationException(
                    "Accès refusé : la classe " + classeId + " ne vous est pas attribuée.");
        }

        return ficheAppelDAO.findByClasseAndDate(classeId, dateAppel).stream()
                .filter(f -> f.getEnseignantId().equals(user.getId()))
                .toList();
    }

    /**
     * Liste les fiches d'appel d'une classe, d'une matière et d'une date données.
     */
    public List<FicheAppel> listerFichesParClasseEtMatiereEtDate(long classeId, long matiereId, LocalDate dateAppel) {
        Utilisateur user = authService.requireAuthenticated();
        if (dateAppel == null) {
            throw new BusinessRuleException("La date d'appel est obligatoire.");
        }
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));
        matiereDAO.findById(matiereId)
                .orElseThrow(() -> new NotFoundException("Matière introuvable : " + matiereId));

        if (user.getRole() == Role.ADMIN) {
            return ficheAppelDAO.findByClasseAndMatiereAndDate(classeId, matiereId, dateAppel);
        }

        Affectation affectation = affectationDAO.findByClasseAndMatiere(classeId, matiereId)
                .orElseThrow(() -> new AuthorizationException(
                        "Accès refusé : cette matière dans cette classe ne vous est pas attribuée."));
        if (!affectation.getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : cette matière dans cette classe ne vous est pas attribuée.");
        }

        return ficheAppelDAO.findByClasseAndMatiereAndDate(classeId, matiereId, dateAppel).stream()
                .filter(f -> f.getEnseignantId().equals(user.getId()))
                .toList();
    }

    /**
     * Liste toutes les fiches d'appel de l'enseignant connecté.
     */
    public List<FicheAppel> listerMesFiches() {
        Utilisateur enseignant = authService.requireEnseignant();
        return ficheAppelDAO.findByEnseignantId(enseignant.getId());
    }

    /**
     * Liste l'ensemble des fiches d'appel (réservé à l'administrateur).
     */
    public List<FicheAppel> listerToutesLesFiches() {
        authService.requireAdmin();
        return ficheAppelDAO.findAll();
    }
}
