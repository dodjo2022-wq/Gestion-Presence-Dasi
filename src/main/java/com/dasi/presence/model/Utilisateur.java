package com.dasi.presence.model;

import java.time.LocalDateTime;

/**
 * Représente un compte utilisateur (administrateur ou enseignant).
 */
public class Utilisateur {

    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private String motDePasseHash;
    private Role role;
    private boolean actif;
    private LocalDateTime createdAt;

    public Utilisateur() {
        this.actif = true;
    }

    public Utilisateur(Long id, String nom, String prenom, String email,
                       String motDePasseHash, Role role, boolean actif, LocalDateTime createdAt) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.motDePasseHash = motDePasseHash;
        this.role = role;
        this.actif = actif;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMotDePasseHash() {
        return motDePasseHash;
    }

    public void setMotDePasseHash(String motDePasseHash) {
        this.motDePasseHash = motDePasseHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Retourne le nom complet au format "Nom Prenom" (utilisé notamment pour les snapshots).
     */
    public String getNomComplet() {
        String nomPropre = "";
        if (nom != null) {
            nomPropre = nom;
        }
        String prenomPropre = "";
        if (prenom != null) {
            prenomPropre = prenom;
        }
        return (nomPropre + " " + prenomPropre).trim();
    }

    @Override
    public String toString() {
        return "Utilisateur{" +
                "id=" + id +
                ", nom='" + nom + '\'' +
                ", prenom='" + prenom + '\'' +
                ", email='" + email + '\'' +
                ", role=" + role +
                ", actif=" + actif +
                '}';
    }
}
