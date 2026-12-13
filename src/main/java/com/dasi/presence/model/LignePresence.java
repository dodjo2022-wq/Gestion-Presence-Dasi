package com.dasi.presence.model;

/**
 * Représente la ligne de présence d'un étudiant sur une fiche d'appel, avec snapshots d'identité.
 */
public class LignePresence {

    private Long id;
    private Long ficheAppelId;
    private Long etudiantId;
    private String etudiantMatriculeSnapshot;
    private String etudiantNomSnapshot;
    private String etudiantPrenomSnapshot;
    private StatutPresence statut;
    private String commentaire;

    public LignePresence() {
        this.statut = StatutPresence.PRESENT;
    }

    public LignePresence(Long id, Long ficheAppelId, Long etudiantId,
                         String etudiantMatriculeSnapshot, String etudiantNomSnapshot,
                         String etudiantPrenomSnapshot, StatutPresence statut, String commentaire) {
        this.id = id;
        this.ficheAppelId = ficheAppelId;
        this.etudiantId = etudiantId;
        this.etudiantMatriculeSnapshot = etudiantMatriculeSnapshot;
        this.etudiantNomSnapshot = etudiantNomSnapshot;
        this.etudiantPrenomSnapshot = etudiantPrenomSnapshot;
        this.statut = statut;
        this.commentaire = commentaire;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getFicheAppelId() {
        return ficheAppelId;
    }

    public void setFicheAppelId(Long ficheAppelId) {
        this.ficheAppelId = ficheAppelId;
    }

    public Long getEtudiantId() {
        return etudiantId;
    }

    public void setEtudiantId(Long etudiantId) {
        this.etudiantId = etudiantId;
    }

    public String getEtudiantMatriculeSnapshot() {
        return etudiantMatriculeSnapshot;
    }

    public void setEtudiantMatriculeSnapshot(String etudiantMatriculeSnapshot) {
        this.etudiantMatriculeSnapshot = etudiantMatriculeSnapshot;
    }

    public String getEtudiantNomSnapshot() {
        return etudiantNomSnapshot;
    }

    public void setEtudiantNomSnapshot(String etudiantNomSnapshot) {
        this.etudiantNomSnapshot = etudiantNomSnapshot;
    }

    public String getEtudiantPrenomSnapshot() {
        return etudiantPrenomSnapshot;
    }

    public void setEtudiantPrenomSnapshot(String etudiantPrenomSnapshot) {
        this.etudiantPrenomSnapshot = etudiantPrenomSnapshot;
    }

    public StatutPresence getStatut() {
        return statut;
    }

    public void setStatut(StatutPresence statut) {
        this.statut = statut;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public void setCommentaire(String commentaire) {
        this.commentaire = commentaire;
    }

    @Override
    public String toString() {
        return "LignePresence{" +
                "id=" + id +
                ", ficheAppelId=" + ficheAppelId +
                ", etudiantId=" + etudiantId +
                ", etudiantMatriculeSnapshot='" + etudiantMatriculeSnapshot + '\'' +
                ", statut=" + statut +
                '}';
    }
}
