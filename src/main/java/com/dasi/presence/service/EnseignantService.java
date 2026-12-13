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
 * Service réservé aux enseignants connectés, garantissant le cloisonnement strict
 * sur leurs classes et matières attribuées.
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

    public List<Classe> listerMesClasses() {
        Utilisateur enseignant = authService.requireEnseignant();
        return affectationDAO.findClassesByEnseignantId(enseignant.getId());
    }

    public List<Matiere> listerMesMatieresPourClasse(long classeId) {
        Utilisateur enseignant = authService.requireEnseignant();
        requireClasseExistsAndAssigned(enseignant.getId(), classeId);
        return affectationDAO.findMatieresByEnseignantAndClasse(enseignant.getId(), classeId);
    }

    public List<Affectation> listerMesAffectations() {
        Utilisateur enseignant = authService.requireEnseignant();
        return affectationDAO.findByEnseignantId(enseignant.getId());
    }

    public List<Etudiant> listerEtudiantsDeMaClasse(long classeId) {
        Utilisateur enseignant = authService.requireEnseignant();
        requireClasseExistsAndAssigned(enseignant.getId(), classeId);
        return etudiantDAO.findByClasseId(classeId);
    }

    private void requireClasseExistsAndAssigned(long enseignantId, long classeId) {
        classeDAO.findById(classeId)
                .orElseThrow(() -> new NotFoundException("Classe introuvable : " + classeId));
        if (!affectationDAO.existsByEnseignantAndClasse(enseignantId, classeId)) {
            throw new AuthorizationException(
                    "Accès refusé : la classe " + classeId + " ne vous est pas attribuée.");
        }
    }
}
