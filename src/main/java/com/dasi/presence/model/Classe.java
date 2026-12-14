package com.dasi.presence.model;

/**
 * Représente une classe ou promotion d'étudiants.
 */
public class Classe {

    private Long id;
    private String nom;
    private String niveau;
    private String anneeScolaire;

    public Classe() {
    }

    public Classe(Long id, String nom, String niveau, String anneeScolaire) {
        this.id = id;
        this.nom = nom;
        this.niveau = niveau;
        this.anneeScolaire = anneeScolaire;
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

    public String getNiveau() {
        return niveau;
    }

    public void setNiveau(String niveau) {
        this.niveau = niveau;
    }

    public String getAnneeScolaire() {
        return anneeScolaire;
    }

    public void setAnneeScolaire(String anneeScolaire) {
        this.anneeScolaire = anneeScolaire;
    }

    @Override
    public String toString() {
        return "Classe{" +
                "id=" + id +
                ", nom='" + nom + '\'' +
                ", niveau='" + niveau + '\'' +
                ", anneeScolaire='" + anneeScolaire + '\'' +
                '}';
    }
}
