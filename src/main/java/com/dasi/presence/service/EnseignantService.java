package com.dasi.presence.service;

import com.dasi.presence.dao.AffectationDAO;
import com.dasi.presence.dao.ClasseDAO;
import com.dasi.presence.dao.EtudiantDAO;
import com.dasi.presence.exception.AuthorizationException;
import com.dasi.presence.exception.NotFoundException;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.Utilisateur;

import java.util.List;

/**
 * Service réservé aux enseignants connectés.
 * <p>
 * Garantit le cloisonnement strict : un enseignant ne voit que les classes,
 * matières et étudiants qui correspondent à ses propres affectations.
 */
public class EnseignantService {

    private final AuthService authService;
    private final AffectationDAO affectationDAO;
    private final ClasseDAO classeDAO;
    private final EtudiantDAO etudiantDAO;

    public EnseignantService(AuthService authService,
                             AffectationDAO affectationDAO,
                             ClasseDAO classeDAO,
                             EtudiantDAO etudiantDAO) {
        this.authService = authService;
        this.affectationDAO = affectationDAO;
        this.classeDAO = classeDAO;
        this.etudiantDAO = etudiantDAO;
    }

    /**
     * Retourne uniquement les classes attribuées à l'enseignant connecté.
     */
    public List<Classe> listerMesClasses() {
        Utilisateur enseignant = authService.requireEnseignant();
        return affectationDAO.findClassesByEnseignantId(enseignant.getId());
    }

    /**
     * Retourne les matières que l'enseignant connecté enseigne dans la classe demandée.
     */
    public List<Matiere> listerMesMatieresPourClasse(long classeId) {
        Utilisateur enseignant = authService.requireEnseignant();
        verifierClasseAttribuee(enseignant.getId(), classeId);
        return affectationDAO.findMatieresByEnseignantAndClasse(enseignant.getId(), classeId);
    }

    /**
     * Retourne toutes les affectations (classe + matière) de l'enseignant connecté.
     */
    public List<Affectation> listerMesAffectations() {
        Utilisateur enseignant = authService.requireEnseignant();
        return affectationDAO.findByEnseignantId(enseignant.getId());
    }

    /**
     * Retourne les étudiants d'une classe, uniquement si l'enseignant y intervient.
     */
    public List<Etudiant> listerEtudiantsDeMaClasse(long classeId) {
        Utilisateur enseignant = authService.requireEnseignant();
        verifierClasseAttribuee(enseignant.getId(), classeId);
        return etudiantDAO.findByClasseId(classeId);
    }

    private void verifierClasseAttribuee(long enseignantId, long classeId) {
        if (classeDAO.findById(classeId).isEmpty()) {
            throw new NotFoundException("Classe introuvable : " + classeId);
        }
        if (!affectationDAO.existsByEnseignantAndClasse(enseignantId, classeId)) {
            throw new AuthorizationException(
                    "Accès refusé : la classe " + classeId + " ne vous est pas attribuée.");
        }
    }
}
