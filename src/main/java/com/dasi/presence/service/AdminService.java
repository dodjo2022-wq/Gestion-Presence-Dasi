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

/**
 * Service d'administration réservé strictement au rôle {@link Role#ADMIN}.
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

    // ------------------------------------------------------------------------
    // Gestion des utilisateurs
    // ------------------------------------------------------------------------

    public Utilisateur creerUtilisateur(String nom, String prenom, String email, String motDePasseClair, Role role) {
        authService.requireAdmin();
        requireNonBlank(nom, "Le nom est obligatoire.");
        requireNonBlank(prenom, "Le prénom est obligatoire.");
        requireNonBlank(email, "L'email est obligatoire.");
        if (role == null) {
            throw new BusinessRuleException("Le rôle est obligatoire.");
        }

        String normalizedEmail = email.trim();
        if (utilisateurDAO.findByEmail(normalizedEmail).isPresent()) {
            throw new BusinessRuleException("Un utilisateur avec cet email existe déjà : " + normalizedEmail);
        }

        Utilisateur u = new Utilisateur();
        u.setNom(nom.trim());
        u.setPrenom(prenom.trim());
        u.setEmail(normalizedEmail);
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

    public void desactiverUtilisateur(long utilisateurId) {
        Utilisateur admin = authService.requireAdmin();
        Utilisateur cible = utilisateurDAO.findById(utilisateurId)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable : " + utilisateurId));
        if (admin.getId().equals(cible.getId())) {
            throw new BusinessRuleException("Impossible de désactiver le compte administrateur actuellement connecté.");
        }
        utilisateurDAO.updateActif(utilisateurId, false);
    }

    public void activerUtilisateur(long utilisateurId) {
        authService.requireAdmin();
        utilisateurDAO.findById(utilisateurId)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable : " + utilisateurId));
        utilisateurDAO.updateActif(utilisateurId, true);
    }

    // ------------------------------------------------------------------------
    // Gestion des classes
    // ------------------------------------------------------------------------

    public Classe creerClasse(String nom, String niveau, String anneeScolaire) {
        authService.requireAdmin();
        requireNonBlank(nom, "Le nom de la classe est obligatoire.");
        requireNonBlank(niveau, "Le niveau de la classe est obligatoire.");
        requireNonBlank(anneeScolaire, "L'année scolaire est obligatoire.");

        String normalizedNom = nom.trim();
        if (classeDAO.findByNom(normalizedNom).isPresent()) {
            throw new BusinessRuleException("Une classe avec ce nom existe déjà : " + normalizedNom);
        }

        Classe classe = new Classe(null, normalizedNom, niveau.trim(), anneeScolaire.trim());
        return classeDAO.insert(classe);
    }

    public List<Classe> listerClasses() {
        authService.requireAdmin();
        return classeDAO.findAll();
    }

    // ------------------------------------------------------------------------
    // Gestion des étudiants (appartenance stricte à une seule classe)
    // ------------------------------------------------------------------------

    public Etudiant creerEtudiant(String matricule, String nom, String prenom, String email, long classeId) {
        authService.requireAdmin();
        requireNonBlank(matricule, "Le matricule est obligatoire.");
        requireNonBlank(nom, "Le nom de l'étudiant est obligatoire.");
        requireNonBlank(prenom, "Le prénom de l'étudiant est obligatoire.");

        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));

        String normalizedMatricule = matricule.trim();
        if (etudiantDAO.findByMatricule(normalizedMatricule).isPresent()) {
            throw new BusinessRuleException("Un étudiant avec ce matricule existe déjà : " + normalizedMatricule);
        }

        Etudiant etudiant = new Etudiant(
                null,
                normalizedMatricule,
                nom.trim(),
                prenom.trim(),
                email != null && !email.isBlank() ? email.trim() : null,
                classeId
        );
        return etudiantDAO.insert(etudiant);
    }

    public Etudiant modifierEtudiant(long etudiantId, String matricule, String nom, String prenom, String email, long classeId) {
        authService.requireAdmin();
        requireNonBlank(matricule, "Le matricule est obligatoire.");
        requireNonBlank(nom, "Le nom de l'étudiant est obligatoire.");
        requireNonBlank(prenom, "Le prénom de l'étudiant est obligatoire.");

        Etudiant existant = etudiantDAO.findById(etudiantId)
                .orElseThrow(() -> new NotFoundException("Étudiant introuvable : " + etudiantId));
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));

        String normalizedMatricule = matricule.trim();
        etudiantDAO.findByMatricule(normalizedMatricule).ifPresent(other -> {
            if (!other.getId().equals(etudiantId)) {
                throw new BusinessRuleException("Un autre étudiant possède déjà ce matricule : " + normalizedMatricule);
            }
        });

        existant.setMatricule(normalizedMatricule);
        existant.setNom(nom.trim());
        existant.setPrenom(prenom.trim());
        existant.setEmail(email != null && !email.isBlank() ? email.trim() : null);
        existant.setClasseId(classeId);
        etudiantDAO.update(existant);
        return etudiantDAO.findById(etudiantId).orElseThrow();
    }

    public void supprimerEtudiant(long etudiantId) {
        authService.requireAdmin();
        etudiantDAO.findById(etudiantId)
                .orElseThrow(() -> new NotFoundException("Étudiant introuvable : " + etudiantId));
        etudiantDAO.deleteById(etudiantId);
    }

    public Etudiant changerClasseEtudiant(long etudiantId, long nouvelleClasseId) {
        authService.requireAdmin();
        etudiantDAO.findById(etudiantId)
                .orElseThrow(() -> new NotFoundException("Étudiant introuvable : " + etudiantId));
        classeDAO.findById(nouvelleClasseId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + nouvelleClasseId));

        etudiantDAO.updateClasse(etudiantId, nouvelleClasseId);
        return etudiantDAO.findById(etudiantId).orElseThrow();
    }

    public List<Etudiant> listerEtudiantsParClasse(long classeId) {
        authService.requireAdmin();
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));
        return etudiantDAO.findByClasseId(classeId);
    }

    public List<Etudiant> listerTousEtudiants() {
        authService.requireAdmin();
        return etudiantDAO.findAll();
    }

    // ------------------------------------------------------------------------
    // Gestion des matières
    // ------------------------------------------------------------------------

    public Matiere creerMatiere(String code, String nom) {
        authService.requireAdmin();
        requireNonBlank(code, "Le code de la matière est obligatoire.");
        requireNonBlank(nom, "Le nom de la matière est obligatoire.");

        String normalizedCode = code.trim();
        if (matiereDAO.findByCode(normalizedCode).isPresent()) {
            throw new BusinessRuleException("Une matière avec ce code existe déjà : " + normalizedCode);
        }

        return matiereDAO.insert(new Matiere(null, normalizedCode, nom.trim()));
    }

    public List<Matiere> listerMatieres() {
        authService.requireAdmin();
        return matiereDAO.findAll();
    }

    // ------------------------------------------------------------------------
    // Gestion des affectations (unicité sur (classe, matière))
    // ------------------------------------------------------------------------

    public Affectation attribuerMatiereEnseignant(long classeId, long matiereId, long enseignantId) {
        authService.requireAdmin();
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));
        matiereDAO.findById(matiereId)
                .orElseThrow(() -> new NotFoundException("Matière introuvable : " + matiereId));
        Utilisateur enseignant = utilisateurDAO.findById(enseignantId)
                .orElseThrow(() -> new NotFoundException("Enseignant introuvable : " + enseignantId));

        validateEnseignantEligible(enseignant);

        if (affectationDAO.findByClasseAndMatiere(classeId, matiereId).isPresent()) {
            throw new BusinessRuleException(
                    "Cette matière est déjà attribuée à un enseignant pour cette classe.");
        }

        return affectationDAO.insert(new Affectation(null, classeId, matiereId, enseignantId));
    }

    public Affectation reattribuerMatiere(long affectationId, long nouvelEnseignantId) {
        authService.requireAdmin();
        affectationDAO.findById(affectationId)
                .orElseThrow(() -> new NotFoundException("Affectation introuvable : " + affectationId));
        Utilisateur enseignant = utilisateurDAO.findById(nouvelEnseignantId)
                .orElseThrow(() -> new NotFoundException("Enseignant introuvable : " + nouvelEnseignantId));

        validateEnseignantEligible(enseignant);

        affectationDAO.updateEnseignant(affectationId, nouvelEnseignantId);
        return affectationDAO.findById(affectationId).orElseThrow();
    }

    public List<Affectation> listerAffectations() {
        authService.requireAdmin();
        return affectationDAO.findAll();
    }

    private void validateEnseignantEligible(Utilisateur utilisateur) {
        if (utilisateur.getRole() != Role.ENSEIGNANT) {
            throw new BusinessRuleException("Seul un utilisateur avec le rôle ENSEIGNANT peut recevoir une affectation.");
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
}
