package com.dasi.presence.service;

import com.dasi.presence.dao.UtilisateurDAO;
import com.dasi.presence.exception.AuthenticationException;
import com.dasi.presence.exception.AuthorizationException;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;
import org.mindrot.jbcrypt.BCrypt;

import java.util.Optional;

/**
 * Service responsable de la connexion des utilisateurs, du hachage des mots de passe
 * avec BCrypt et de la vérification des rôles ({@link Role#ADMIN} / {@link Role#ENSEIGNANT}).
 */
public class AuthService {

    private static final int BCRYPT_LOG_ROUNDS = 10;

    private final UtilisateurDAO utilisateurDAO;
    private Utilisateur utilisateurConnecte;

    public AuthService(UtilisateurDAO utilisateurDAO) {
        this.utilisateurDAO = utilisateurDAO;
    }

    /**
     * Connecte un utilisateur avec son email et son mot de passe en clair.
     */
    public Utilisateur login(String email, String motDePasse) {
        // 1. Vérifier que les deux champs sont remplis
        if (email == null || email.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            throw new AuthenticationException("Email et mot de passe sont obligatoires.");
        }

        // 2. Chercher l'utilisateur en base de données
        Optional<Utilisateur> resultat = utilisateurDAO.findByEmail(email.trim());
        if (resultat.isEmpty()) {
            throw new AuthenticationException("Identifiants invalides.");
        }
        Utilisateur utilisateur = resultat.get();

        // 3. Refuser la connexion si le compte est désactivé
        if (!utilisateur.isActif()) {
            throw new AuthenticationException("Ce compte utilisateur est désactivé.");
        }

        // 4. Comparer le mot de passe saisi avec le hash BCrypt stocké en base
        if (!verifyPassword(motDePasse, utilisateur.getMotDePasseHash())) {
            throw new AuthenticationException("Identifiants invalides.");
        }

        this.utilisateurConnecte = utilisateur;
        return utilisateur;
    }

    /**
     * Déconnecte l'utilisateur actuellement connecté.
     */
    public void logout() {
        this.utilisateurConnecte = null;
    }

    /**
     * Retourne l'utilisateur connecté s'il y en a un.
     */
    public Optional<Utilisateur> getUtilisateurConnecte() {
        return Optional.ofNullable(utilisateurConnecte);
    }

    /**
     * Vérifie qu'un utilisateur est bien connecté avant d'exécuter une action.
     */
    public Utilisateur requireAuthenticated() {
        if (utilisateurConnecte == null) {
            throw new AuthenticationException("Aucun utilisateur connecté. Veuillez vous authentifier.");
        }
        return utilisateurConnecte;
    }

    /**
     * Vérifie que l'utilisateur connecté est un administrateur.
     */
    public Utilisateur requireAdmin() {
        Utilisateur user = requireAuthenticated();
        if (user.getRole() != Role.ADMIN) {
            throw new AuthorizationException("Accès refusé : privilèges administrateur requis.");
        }
        return user;
    }

    /**
     * Vérifie que l'utilisateur connecté est un enseignant.
     */
    public Utilisateur requireEnseignant() {
        Utilisateur user = requireAuthenticated();
        if (user.getRole() != Role.ENSEIGNANT) {
            throw new AuthorizationException("Accès refusé : espace réservé aux enseignants.");
        }
        return user;
    }

    /**
     * Transforme un mot de passe en clair en hash sécurisé BCrypt ({@code $2a$10$...}).
     */
    public String hashPassword(String motDePasseClair) {
        if (motDePasseClair == null || motDePasseClair.isBlank()) {
            throw new BusinessRuleException("Le mot de passe ne peut pas être vide.");
        }
        return BCrypt.hashpw(motDePasseClair, BCrypt.gensalt(BCRYPT_LOG_ROUNDS));
    }

    /**
     * Vérifie si un mot de passe en clair correspond à un hash BCrypt.
     */
    public boolean verifyPassword(String motDePasseClair, String hash) {
        if (motDePasseClair == null || hash == null || hash.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(motDePasseClair, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
