package com.dasi.presence.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Représente une fiche d'appel avec ses snapshots de référence et ses lignes de présence.
 */
public class FicheAppel {

    private Long id;
    private Long affectationId;
    private Long classeId;
    private String classeNomSnapshot;
    private Long matiereId;
    private String matiereNomSnapshot;
    private Long enseignantId;
    private String enseignantNomSnapshot;
    private LocalDate dateAppel;
    private LocalTime heureAppel;
    private int numeroSeance;
    private StatutFiche statut;
    private LocalDateTime valideeLe;
    private LocalDateTime createdAt;
    private List<LignePresence> lignes = new ArrayList<>();

    public FicheAppel() {
        this.numeroSeance = 1;
        this.statut = StatutFiche.BROUILLON;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAffectationId() {
        return affectationId;
    }

    public void setAffectationId(Long affectationId) {
        this.affectationId = affectationId;
    }

    public Long getClasseId() {
        return classeId;
    }

    public void setClasseId(Long classeId) {
        this.classeId = classeId;
    }

    public String getClasseNomSnapshot() {
        return classeNomSnapshot;
    }

    public void setClasseNomSnapshot(String classeNomSnapshot) {
        this.classeNomSnapshot = classeNomSnapshot;
    }

    public Long getMatiereId() {
        return matiereId;
    }

    public void setMatiereId(Long matiereId) {
        this.matiereId = matiereId;
    }

    public String getMatiereNomSnapshot() {
        return matiereNomSnapshot;
    }

    public void setMatiereNomSnapshot(String matiereNomSnapshot) {
        this.matiereNomSnapshot = matiereNomSnapshot;
    }

    public Long getEnseignantId() {
        return enseignantId;
    }

    public void setEnseignantId(Long enseignantId) {
        this.enseignantId = enseignantId;
    }

    public String getEnseignantNomSnapshot() {
        return enseignantNomSnapshot;
    }

    public void setEnseignantNomSnapshot(String enseignantNomSnapshot) {
        this.enseignantNomSnapshot = enseignantNomSnapshot;
    }

    public LocalDate getDateAppel() {
        return dateAppel;
    }

    public void setDateAppel(LocalDate dateAppel) {
        this.dateAppel = dateAppel;
    }

    public LocalTime getHeureAppel() {
        return heureAppel;
    }

    public void setHeureAppel(LocalTime heureAppel) {
        this.heureAppel = heureAppel;
    }

    public int getNumeroSeance() {
        return numeroSeance;
    }

    public void setNumeroSeance(int numeroSeance) {
        this.numeroSeance = numeroSeance;
    }

    public StatutFiche getStatut() {
        return statut;
    }

    public void setStatut(StatutFiche statut) {
        this.statut = statut;
    }

    public LocalDateTime getValideeLe() {
        return valideeLe;
    }

    public void setValideeLe(LocalDateTime valideeLe) {
        this.valideeLe = valideeLe;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Retourne la liste des lignes de présence (en lecture seule pour protéger l'intégrité de la fiche).
     */
    public List<LignePresence> getLignes() {
        return Collections.unmodifiableList(lignes);
    }

    /**
     * Remplace les lignes de présence de la fiche (en copiant la liste reçue).
     */
    public void setLignes(List<LignePresence> lignes) {
        if (lignes == null) {
            this.lignes = new ArrayList<>();
        } else {
            this.lignes = new ArrayList<>(lignes);
        }
    }

    public boolean isValidee() {
        return statut == StatutFiche.VALIDEE;
    }

    @Override
    public String toString() {
        return "FicheAppel{" +
                "id=" + id +
                ", classeNomSnapshot='" + classeNomSnapshot + '\'' +
                ", matiereNomSnapshot='" + matiereNomSnapshot + '\'' +
                ", dateAppel=" + dateAppel +
                ", heureAppel=" + heureAppel +
                ", numeroSeance=" + numeroSeance +
                ", statut=" + statut +
                '}';
    }
}
