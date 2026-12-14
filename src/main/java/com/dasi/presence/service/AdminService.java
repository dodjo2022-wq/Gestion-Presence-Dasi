package com.dasi.presence.service;

import com.dasi.presence.dao.AffectationDAO;
import com.dasi.presence.dao.ClasseDAO;
import com.dasi.presence.dao.EtudiantDAO;
import com.dasi.presence.dao.MatiereDAO;
import com.dasi.presence.dao.UtilisateurDAO;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.exception.NotFoundException;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;

import java.util.List;
import java.util.Optional;

/**
 * Service d'administration réservé uniquement au rôle {@link Role#ADMIN}.
 * <p>
 * Permet de gérer les utilisateurs, les classes, les étudiants, les matières
 * et les affectations (un seul enseignant par couple classe / matière).
 */
public class AdminService {

    private final AuthService authService;
    private final UtilisateurDAO utilisateurDAO;
    private final ClasseDAO classeDAO;
    private final EtudiantDAO etudiantDAO;
    private final MatiereDAO matiereDAO;
    private final AffectationDAO affectationDAO;

    public AdminService(AuthService authService,
                        UtilisateurDAO utilisateurDAO,
                        ClasseDAO classeDAO,
                        EtudiantDAO etudiantDAO,
                        MatiereDAO matiereDAO,
                        AffectationDAO affectationDAO) {
        this.authService = authService;
        this.utilisateurDAO = utilisateurDAO;
        this.classeDAO = classeDAO;
        this.etudiantDAO = etudiantDAO;
        this.matiereDAO = matiereDAO;
        this.affectationDAO = affectationDAO;
    }

    // ========================================================================
    // 1. Gestion des utilisateurs
    // ========================================================================

    /**
     * Crée un nouvel utilisateur (administrateur ou enseignant) avec un mot de passe haché.
     */
    public Utilisateur creerUtilisateur(String nom, String prenom, String email, String motDePasseClair, Role role) {
        authService.requireAdmin();
        requireNonBlank(nom, "Le nom est obligatoire.");
        requireNonBlank(prenom, "Le prénom est obligatoire.");
        requireNonBlank(email, "L'email est obligatoire.");
        if (role == null) {
            throw new BusinessRuleException("Le rôle est obligatoire.");
        }

        String emailPropre = email.trim();
        if (utilisateurDAO.findByEmail(emailPropre).isPresent()) {
            throw new BusinessRuleException("Un utilisateur avec cet email existe déjà : " + emailPropre);
        }

        Utilisateur u = new Utilisateur();
        u.setNom(nom.trim());
        u.setPrenom(prenom.trim());
        u.setEmail(emailPropre);
        u.setMotDePasseHash(authService.hashPassword(motDePasseClair));
        u.setRole(role);
        u.setActif(true);
        return utilisateurDAO.insert(u);
    }

    public List<Utilisateur> listerUtilisateurs() {
        authService.requireAdmin();
        return utilisateurDAO.findAll();
    }

    public List<Utilisateur> listerEnseignants() {
        authService.requireAdmin();
        return utilisateurDAO.findByRole(Role.ENSEIGNANT);
    }

    /**
     * Désactive un compte utilisateur (sauf le compte administrateur actuellement connecté).
     */
    public void desactiverUtilisateur(long utilisateurId) {
        Utilisateur admin = authService.requireAdmin();
        Utilisateur cible = trouverUtilisateurOuErreur(utilisateurId);

        if (admin.getId().equals(cible.getId())) {
            throw new BusinessRuleException("Impossible de désactiver le compte administrateur actuellement connecté.");
        }
        utilisateurDAO.updateActif(utilisateurId, false);
    }

    /**
     * Réactive un compte utilisateur.
     */
    public void activerUtilisateur(long utilisateurId) {
        authService.requireAdmin();
        trouverUtilisateurOuErreur(utilisateurId);
        utilisateurDAO.updateActif(utilisateurId, true);
    }

    // ========================================================================
    // 2. Gestion des classes
    // ========================================================================

    /**
     * Crée une nouvelle classe si son nom n'existe pas déjà.
     */
    public Classe creerClasse(String nom, String niveau, String anneeScolaire) {
        authService.requireAdmin();
        requireNonBlank(nom, "Le nom de la classe est obligatoire.");
        requireNonBlank(niveau, "Le niveau de la classe est obligatoire.");
        requireNonBlank(anneeScolaire, "L'année scolaire est obligatoire.");

        String nomPropre = nom.trim();
        if (classeDAO.findByNom(nomPropre).isPresent()) {
            throw new BusinessRuleException("Une classe avec ce nom existe déjà : " + nomPropre);
        }

        Classe classe = new Classe(null, nomPropre, niveau.trim(), anneeScolaire.trim());
        return classeDAO.insert(classe);
    }

    public List<Classe> listerClasses() {
        authService.requireAdmin();
        return classeDAO.findAll();
    }

    // ========================================================================
    // 3. Gestion des étudiants (un étudiant appartient à une seule classe)
    // ========================================================================

    /**
     * Inscrit un nouvel étudiant dans une classe existante.
     */
    public Etudiant creerEtudiant(String matricule, String nom, String prenom, String email, long classeId) {
        authService.requireAdmin();
        requireNonBlank(matricule, "Le matricule est obligatoire.");
        requireNonBlank(nom, "Le nom de l'étudiant est obligatoire.");
        requireNonBlank(prenom, "Le prénom de l'étudiant est obligatoire.");

        trouverClasseOuErreur(classeId);

        String matriculePropre = matricule.trim();
        if (etudiantDAO.findByMatricule(matriculePropre).isPresent()) {
            throw new BusinessRuleException("Un étudiant avec ce matricule existe déjà : " + matriculePropre);
        }

        String emailPropre = nettoyerTexteOptionnel(email);
        Etudiant etudiant = new Etudiant(null, matriculePropre, nom.trim(), prenom.trim(), emailPropre, classeId);
        return etudiantDAO.insert(etudiant);
    }

    /**
     * Modifie les informations d'un étudiant existant.
     */
    public Etudiant modifierEtudiant(long etudiantId, String matricule, String nom, String prenom, String email,
                                     long classeId) {
        authService.requireAdmin();
        requireNonBlank(matricule, "Le matricule est obligatoire.");
        requireNonBlank(nom, "Le nom de l'étudiant est obligatoire.");
        requireNonBlank(prenom, "Le prénom de l'étudiant est obligatoire.");

        Etudiant existant = trouverEtudiantOuErreur(etudiantId);
        trouverClasseOuErreur(classeId);

        // Vérifier que le matricule n'est pas déjà utilisé par un autre étudiant
        String matriculePropre = matricule.trim();
        Optional<Etudiant> autreEtudiant = etudiantDAO.findByMatricule(matriculePropre);
        if (autreEtudiant.isPresent() && !autreEtudiant.get().getId().equals(etudiantId)) {
            throw new BusinessRuleException("Un autre étudiant possède déjà ce matricule : " + matriculePropre);
        }

        existant.setMatricule(matriculePropre);
        existant.setNom(nom.trim());
        existant.setPrenom(prenom.trim());
        existant.setEmail(nettoyerTexteOptionnel(email));
        existant.setClasseId(classeId);
        etudiantDAO.update(existant);
        return trouverEtudiantOuErreur(etudiantId);
    }

    /**
     * Supprime un étudiant de la base.
     */
    public void supprimerEtudiant(long etudiantId) {
        authService.requireAdmin();
        trouverEtudiantOuErreur(etudiantId);
        etudiantDAO.deleteById(etudiantId);
    }

    /**
     * Déplace un étudiant vers une nouvelle classe (il quitte son ancienne classe).
     */
    public Etudiant changerClasseEtudiant(long etudiantId, long nouvelleClasseId) {
        authService.requireAdmin();
        trouverEtudiantOuErreur(etudiantId);
        trouverClasseOuErreur(nouvelleClasseId);

        etudiantDAO.updateClasse(etudiantId, nouvelleClasseId);
        return trouverEtudiantOuErreur(etudiantId);
    }

    public List<Etudiant> listerEtudiantsParClasse(long classeId) {
        authService.requireAdmin();
        trouverClasseOuErreur(classeId);
        return etudiantDAO.findByClasseId(classeId);
    }

    public List<Etudiant> listerTousEtudiants() {
        authService.requireAdmin();
        return etudiantDAO.findAll();
    }

    // ========================================================================
    // 4. Gestion des matières
    // ========================================================================

    /**
     * Crée une nouvelle matière si son code n'existe pas déjà.
     */
    public Matiere creerMatiere(String code, String nom) {
        authService.requireAdmin();
        requireNonBlank(code, "Le code de la matière est obligatoire.");
        requireNonBlank(nom, "Le nom de la matière est obligatoire.");

        String codePropre = code.trim();
        if (matiereDAO.findByCode(codePropre).isPresent()) {
            throw new BusinessRuleException("Une matière avec ce code existe déjà : " + codePropre);
        }

        return matiereDAO.insert(new Matiere(null, codePropre, nom.trim()));
    }

    public List<Matiere> listerMatieres() {
        authService.requireAdmin();
        return matiereDAO.findAll();
    }

    // ========================================================================
    // 5. Gestion des affectations (1 seul enseignant par couple classe / matière)
    // ========================================================================

    /**
     * Attribue une matière d'une classe à un enseignant actif.
     */
    public Affectation attribuerMatiereEnseignant(long classeId, long matiereId, long enseignantId) {
        authService.requireAdmin();
        trouverClasseOuErreur(classeId);
        trouverMatiereOuErreur(matiereId);
        Utilisateur enseignant = trouverUtilisateurOuErreur(enseignantId);

        validateEnseignantEligible(enseignant);

        if (affectationDAO.findByClasseAndMatiere(classeId, matiereId).isPresent()) {
            throw new BusinessRuleException(
                    "Cette matière est déjà attribuée à un enseignant pour cette classe.");
        }

        return affectationDAO.insert(new Affectation(null, classeId, matiereId, enseignantId));
    }

    /**
     * Remplace l'enseignant d'une affectation existante sans créer de doublon.
     */
    public Affectation reattribuerMatiere(long affectationId, long nouvelEnseignantId) {
        authService.requireAdmin();
        trouverAffectationOuErreur(affectationId);
        Utilisateur enseignant = trouverUtilisateurOuErreur(nouvelEnseignantId);

        validateEnseignantEligible(enseignant);

        affectationDAO.updateEnseignant(affectationId, nouvelEnseignantId);
        return trouverAffectationOuErreur(affectationId);
    }

    public List<Affectation> listerAffectations() {
        authService.requireAdmin();
        return affectationDAO.findAll();
    }

    // ========================================================================
    // Méthodes privées de vérification
    // ========================================================================

    private Utilisateur trouverUtilisateurOuErreur(long utilisateurId) {
        Optional<Utilisateur> resultat = utilisateurDAO.findById(utilisateurId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Utilisateur introuvable : " + utilisateurId);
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

    private Etudiant trouverEtudiantOuErreur(long etudiantId) {
        Optional<Etudiant> resultat = etudiantDAO.findById(etudiantId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Étudiant introuvable : " + etudiantId);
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

    private Affectation trouverAffectationOuErreur(long affectationId) {
        Optional<Affectation> resultat = affectationDAO.findById(affectationId);
        if (resultat.isEmpty()) {
            throw new NotFoundException("Affectation introuvable : " + affectationId);
        }
        return resultat.get();
    }

    private void validateEnseignantEligible(Utilisateur utilisateur) {
        if (utilisateur.getRole() != Role.ENSEIGNANT) {
            throw new BusinessRuleException(
                    "Seul un utilisateur avec le rôle ENSEIGNANT peut recevoir une affectation.");
        }
        if (!utilisateur.isActif()) {
            throw new BusinessRuleException("Impossible d'affecter une matière à un enseignant désactivé.");
        }
    }

    private void requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(message);
        }
    }

    private String nettoyerTexteOptionnel(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
