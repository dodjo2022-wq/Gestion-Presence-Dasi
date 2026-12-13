package com.dasi.presence.model;

/**
 * Représente l'attribution unique d'une matière d'une classe à un enseignant.
 */
public class Affectation {

    private Long id;
    private Long classeId;
    private Long matiereId;
    private Long enseignantId;

    // Champs informatifs optionnels (peuplés lors des requêtes avec jointure)
    private String classeNom;
    private String matiereCode;
    private String matiereNom;
    private String enseignantNomComplet;

    public Affectation() {
    }

    public Affectation(Long id, Long classeId, Long matiereId, Long enseignantId) {
        this.id = id;
        this.classeId = classeId;
        this.matiereId = matiereId;
        this.enseignantId = enseignantId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getClasseId() {
        return classeId;
    }

    public void setClasseId(Long classeId) {
        this.classeId = classeId;
    }

    public Long getMatiereId() {
        return matiereId;
    }

    public void setMatiereId(Long matiereId) {
        this.matiereId = matiereId;
    }

    public Long getEnseignantId() {
        return enseignantId;
    }

    public void setEnseignantId(Long enseignantId) {
        this.enseignantId = enseignantId;
    }

    public String getClasseNom() {
        return classeNom;
    }

    public void setClasseNom(String classeNom) {
        this.classeNom = classeNom;
    }

    public String getMatiereCode() {
        return matiereCode;
    }

    public void setMatiereCode(String matiereCode) {
        this.matiereCode = matiereCode;
    }

    public String getMatiereNom() {
        return matiereNom;
    }

    public void setMatiereNom(String matiereNom) {
        this.matiereNom = matiereNom;
    }

    public String getEnseignantNomComplet() {
        return enseignantNomComplet;
    }

    public void setEnseignantNomComplet(String enseignantNomComplet) {
        this.enseignantNomComplet = enseignantNomComplet;
    }

    @Override
    public String toString() {
        return "Affectation{" +
                "id=" + id +
                ", classeId=" + classeId +
                ", matiereId=" + matiereId +
                ", enseignantId=" + enseignantId +
                '}';
    }
}
