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
import java.util.Optional;

/**
 * Service métier de gestion des fiches d'appel et des présences.
 * <p>
 * Règles principales :
 * - Plusieurs fiches d'appel sont autorisées le même jour (numéro de séance 1, 2, 3...).
 * - Seul l'enseignant titulaire de l'affectation peut créer, remplir et valider sa fiche.
 * - Une fiche validée ({@link StatutFiche#VALIDEE}) devient immuable et conserve ses snapshots.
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
     * Crée une nouvelle fiche d'appel en statut {@link StatutFiche#BROUILLON}.
     * Tous les étudiants de la classe sont pré-remplis avec le statut {@link StatutPresence#PRESENT}.
     */
    public FicheAppel creerFicheAppel(long affectationId, LocalDate dateAppel, LocalTime heureAppel) {
        Utilisateur enseignant = authService.requireEnseignant();
        if (dateAppel == null || heureAppel == null) {
            throw new BusinessRuleException("La date et l'heure d'appel sont obligatoires.");
        }

        Affectation affectation = trouverAffectationOuErreur(affectationId);
        if (!affectation.getEnseignantId().equals(enseignant.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous n'êtes pas l'enseignant titulaire de cette affectation.");
        }

        return databaseManager.inTransaction(conn -> {
            Classe classe = trouverClasseOuErreur(affectation.getClasseId());
            Matiere matiere = trouverMatiereOuErreur(affectation.getMatiereId());

            // Calculer le numéro de séance du jour (1 pour le 1er appel, 2 pour le 2ème, etc.)
            int numeroSeance = ficheAppelDAO.findNextNumeroSeance(
                    classe.getId(), matiere.getId(), dateAppel);

            // Créer une ligne de présence (snapshot) pour chaque étudiant inscrit dans la classe
            List<Etudiant> etudiants = etudiantDAO.findByClasseId(classe.getId());
            List<LignePresence> lignes = new ArrayList<>();
            for (Etudiant etudiant : etudiants) {
                LignePresence ligne = new LignePresence(
                        null,
                        null,
                        etudiant.getId(),
                        etudiant.getMatricule(),
                        etudiant.getNom(),
                        etudiant.getPrenom(),
                        StatutPresence.PRESENT,
                        null
                );
                lignes.add(ligne);
            }

            // Préparer l'en-tête de la fiche avec les snapshots actuels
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
     * Surcharge acceptant la date ({@code yyyy-MM-dd}) et l'heure ({@code HH:mm}) en texte.
     */
    public FicheAppel creerFicheAppel(long affectationId, String dateAppel, String heureAppel) {
        return creerFicheAppel(
                affectationId,
                SqlDateUtils.parseDate(dateAppel),
                SqlDateUtils.parseTime(heureAppel)
        );
    }

    /**
     * Enregistre les statuts et commentaires de présence sur une fiche encore en brouillon.
     */
    public FicheAppel enregistrerPresences(long ficheId,
                                           Map<Long, StatutPresence> statutsParEtudiant,
                                           Map<Long, String> commentaires) {
        Utilisateur enseignant = authService.requireEnseignant();
        FicheAppel fiche = trouverFicheOuErreur(ficheId);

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
                    throw new BusinessRuleException(
                            "L'identifiant étudiant et le statut de présence sont obligatoires.");
                }

                String commentaire = null;
                if (commentaires != null) {
                    commentaire = commentaires.get(etudiantId);
                }

                boolean updated = ficheAppelDAO.updateLignePresenceByEtudiant(
                        ficheId, etudiantId, statut, commentaire);
                if (!updated) {
                    throw new BusinessRuleException(
                            "L'étudiant " + etudiantId + " ne figure pas sur la fiche d'appel " + ficheId + ".");
                }
            }
        });

        return trouverFicheOuErreur(ficheId);
    }

    /**
     * Met à jour la présence d'un seul étudiant sur une fiche en brouillon.
     */
    public FicheAppel enregistrerLignePresence(long ficheId, long etudiantId, StatutPresence statut, String commentaire) {
        Map<Long, String> comments;
        if (commentaire != null) {
            comments = Collections.singletonMap(etudiantId, commentaire);
        } else {
            comments = Collections.emptyMap();
        }
        return enregistrerPresences(ficheId, Collections.singletonMap(etudiantId, statut), comments);
    }

    /**
     * Valide définitivement une fiche d'appel et fige ses snapshots.
     * Après validation, toute modification est bloquée par le service et par SQLite.
     */
    public FicheAppel validerFicheAppel(long ficheId) {
        Utilisateur enseignant = authService.requireEnseignant();
        FicheAppel fiche = trouverFicheOuErreur(ficheId);

        if (!fiche.getEnseignantId().equals(enseignant.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous ne pouvez valider que vos propres fiches d'appel.");
        }

        if (fiche.isValidee()) {
            throw new BusinessRuleException(
                    "La fiche d'appel " + ficheId + " est déjà validée.");
        }

        // Récupérer les noms à jour pour les figer dans les snapshots de la fiche
        String classeNomSnapshot = fiche.getClasseNomSnapshot();
        Optional<Classe> classeOpt = classeDAO.findById(fiche.getClasseId());
        if (classeOpt.isPresent()) {
            classeNomSnapshot = classeOpt.get().getNom();
        }

        String matiereNomSnapshot = fiche.getMatiereNomSnapshot();
        Optional<Matiere> matiereOpt = matiereDAO.findById(fiche.getMatiereId());
        if (matiereOpt.isPresent()) {
            matiereNomSnapshot = matiereOpt.get().getNom();
        }

        String enseignantNomSnapshot = fiche.getEnseignantNomSnapshot();
        Optional<Utilisateur> enseignantOpt = utilisateurDAO.findById(fiche.getEnseignantId());
        if (enseignantOpt.isPresent()) {
            enseignantNomSnapshot = enseignantOpt.get().getNomComplet();
        }

        ficheAppelDAO.validerFiche(
                ficheId,
                classeNomSnapshot,
                matiereNomSnapshot,
                enseignantNomSnapshot,
                LocalDateTime.now()
        );

        return trouverFicheOuErreur(ficheId);
    }

    /**
     * Consulte une fiche d'appel complète (en-tête + lignes).
     * Un enseignant ne peut consulter que ses propres fiches ; un admin peut tout voir.
     */
    public FicheAppel consulterFiche(long ficheId) {
        Utilisateur user = authService.requireAuthenticated();
        FicheAppel fiche = trouverFicheOuErreur(ficheId);

        if (user.getRole() == Role.ENSEIGNANT && !fiche.getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : vous ne pouvez consulter que vos propres fiches d'appel.");
        }
        return fiche;
    }

    /**
     * Liste les fiches d'appel d'une affectation donnée.
     */
    public List<FicheAppel> listerFichesParAffectation(long affectationId) {
        Utilisateur user = authService.requireAuthenticated();
        Affectation affectation = trouverAffectationOuErreur(affectationId);

        if (user.getRole() == Role.ENSEIGNANT && !affectation.getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : cette affectation ne vous est pas attribuée.");
        }
        return ficheAppelDAO.findByAffectationId(affectationId);
    }

    /**
     * Liste les fiches d'appel d'une classe à une date donnée.
     * Pour un enseignant, seules ses propres fiches sont retournées.
     */
    public List<FicheAppel> listerFichesParClasseEtDate(long classeId, LocalDate dateAppel) {
        Utilisateur user = authService.requireAuthenticated();
        if (dateAppel == null) {
            throw new BusinessRuleException("La date d'appel est obligatoire.");
        }
        trouverClasseOuErreur(classeId);

        if (user.getRole() == Role.ADMIN) {
            return ficheAppelDAO.findByClasseAndDate(classeId, dateAppel);
        }

        if (!affectationDAO.existsByEnseignantAndClasse(user.getId(), classeId)) {
            throw new AuthorizationException(
                    "Accès refusé : la classe " + classeId + " ne vous est pas attribuée.");
        }

        List<FicheAppel> fichesDeLaClasse = ficheAppelDAO.findByClasseAndDate(classeId, dateAppel);
        return filtrerParEnseignant(fichesDeLaClasse, user.getId());
    }

    /**
     * Liste les fiches d'appel d'une classe, d'une matière et d'une date données.
     */
    public List<FicheAppel> listerFichesParClasseEtMatiereEtDate(long classeId, long matiereId, LocalDate dateAppel) {
        Utilisateur user = authService.requireAuthenticated();
        if (dateAppel == null) {
            throw new BusinessRuleException("La date d'appel est obligatoire.");
        }
        trouverClasseOuErreur(classeId);
        trouverMatiereOuErreur(matiereId);

        if (user.getRole() == Role.ADMIN) {
            return ficheAppelDAO.findByClasseAndMatiereAndDate(classeId, matiereId, dateAppel);
        }

        Optional<Affectation> affectationOpt = affectationDAO.findByClasseAndMatiere(classeId, matiereId);
        if (affectationOpt.isEmpty() || !affectationOpt.get().getEnseignantId().equals(user.getId())) {
            throw new AuthorizationException(
                    "Accès refusé : cette matière dans cette classe ne vous est pas attribuée.");
        }

        List<FicheAppel> fichesTrouvees = ficheAppelDAO.findByClasseAndMatiereAndDate(classeId, matiereId, dateAppel);
        return filtrerParEnseignant(fichesTrouvees, user.getId());
    }

    /**
     * Liste toutes les fiches créées par l'enseignant connecté.
     */
    public List<FicheAppel> listerMesFiches() {
        Utilisateur enseignant = authService.requireEnseignant();
        return ficheAppelDAO.findByEnseignantId(enseignant.getId());
    }

    /**
     * Liste toutes les fiches d'appel de l'école (réservé à l'administrateur).
     */
    public List<FicheAppel> listerToutesLesFiches() {
        authService.requireAdmin();
        return ficheAppelDAO.findAll();
    }

    // ========================================================================
    // Méthodes privées utilitaires
    // ========================================================================

    private List<FicheAppel> filtrerParEnseignant(List<FicheAppel> fiches, Long enseignantId) {
        List<FicheAppel> resultat = new ArrayList<>();
        for (FicheAppel fiche : fiches) {
            if (fiche.getEnseignantId().equals(enseignantId)) {
                resultat.add(fiche);
            }
        }
        return resultat;
    }

    private FicheAppel trouverFicheOuErreur(long ficheId) {
        Optional<FicheAppel> resultat = ficheAppelDAO.findById(ficheId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Fiche d'appel introuvable : " + ficheId);
        }
        return resultat.get();
    }

    private Affectation trouverAffectationOuErreur(long affectationId) {
        Optional<Affectation> resultat = affectationDAO.findById(affectationId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Affectation introuvable : " + affectationId);
        }
        return resultat.get();
    }

    private Classe trouverClasseOuErreur(long classeId) {
        Optional<Classe> resultat = classeDAO.findById(classeId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Classe introuvable : " + classeId);
        }
        return resultat.get();
    }

    private Matiere trouverMatiereOuErreur(long matiereId) {
        Optional<Matiere> resultat = matiereDAO.findById(matiereId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Matière introuvable : " + matiereId);
        }
        return resultat.get();
    }
}
