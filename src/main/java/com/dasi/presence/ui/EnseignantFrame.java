package com.dasi.presence.ui;

import com.dasi.presence.BackendFacade;
import com.dasi.presence.db.SqlDateUtils;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.StatutPresence;
import com.dasi.presence.model.Utilisateur;
import com.dasi.presence.service.AppelService;
import com.dasi.presence.service.EnseignantService;
import com.dasi.presence.ui.UiUtils.ChoixItem;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fenêtre principale de l'enseignant avec 3 onglets :
 * 1. Mes classes & matières
 * 2. Faire l'appel
 * 3. Historique & Export
 */
public class EnseignantFrame extends JFrame {

    private final BackendFacade backend;
    private final EnseignantService enseignantService;
    private final AppelService appelService;

    private JTabbedPane onglets;

    // --- Onglet 1 : Mes classes & matières ---
    private List<Affectation> mesAffectations = new ArrayList<>();
    private DefaultTableModel modeleMesAffectations;
    private JTable tableMesAffectations;
    private DefaultTableModel modeleEtudiantsClasse;

    // --- Onglet 2 : Faire l'appel ---
    private JComboBox<ChoixItem<Affectation>> comboAffectationAppel;
    private JTextField champDateAppel;
    private JTextField champHeureAppel;
    private JLabel lblInfosFicheActive;
    private DefaultTableModel modeleAppel;
    private JTable tableAppel;
    private JButton btnEnregistrerBrouillon;
    private JButton btnValiderFiche;
    private FicheAppel ficheActive;

    // --- Onglet 3 : Historique & Export ---
    private DefaultTableModel modeleHistorique;
    private JTable tableHistorique;

    public EnseignantFrame(BackendFacade backend) {
        this.backend = backend;
        this.enseignantService = backend.getEnseignantService();
        this.appelService = backend.getAppelService();

        setTitle("Gestion de Présence DASI - Espace Enseignant");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 660);
        setLocationRelativeTo(null);

        JPanel panneauPrincipal = new JPanel(new BorderLayout(8, 8));
        panneauPrincipal.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panneauPrincipal.add(creerBarreHaut(), BorderLayout.NORTH);

        onglets = new JTabbedPane();
        onglets.addTab("Mes classes & matières", creerOngletMesClasses());
        onglets.addTab("Faire l'appel", creerOngletFaireAppel());
        onglets.addTab("Historique & Export", creerOngletHistorique());

        panneauPrincipal.add(onglets, BorderLayout.CENTER);
        setContentPane(panneauPrincipal);

        chargerMesAffectations();
        chargerHistorique();
        mettreAJourEtatEditionAppel();
    }

    /**
     * Barre du haut avec le nom de l'enseignant connecté et le bouton Déconnexion.
     */
    private JPanel creerBarreHaut() {
        JPanel barre = new JPanel(new BorderLayout());
        barre.setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));

        Utilisateur user = backend.getAuthService().requireAuthenticated();
        JLabel lblUtilisateur = new JLabel("Connecté : " + user.getNomComplet() + " (ENSEIGNANT)");
        lblUtilisateur.setFont(new Font("SansSerif", Font.BOLD, 14));

        JButton btnDeconnexion = new JButton("Déconnexion");
        btnDeconnexion.addActionListener(e -> seDeconnecter());

        barre.add(lblUtilisateur, BorderLayout.WEST);
        barre.add(btnDeconnexion, BorderLayout.EAST);
        return barre;
    }

    private void seDeconnecter() {
        backend.getAuthService().logout();
        new LoginFrame(backend).setVisible(true);
        dispose();
    }

    // =========================================================================
    // Onglet 1 : Mes classes & matières
    // =========================================================================

    private JPanel creerOngletMesClasses() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleMesAffectations = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Classe", "Code matière", "Matière"}
        );
        tableMesAffectations = new JTable(modeleMesAffectations);
        tableMesAffectations.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableMesAffectations.setRowHeight(24);

        // Lorsque l'enseignant clique sur une affectation, on charge les étudiants de la classe
        tableMesAffectations.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                afficherEtudiantsDeLAffectationSelectionnee();
            }
        });

        modeleEtudiantsClasse = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Matricule", "Nom", "Prénom", "Email"}
        );
        JTable tableEtudiants = new JTable(modeleEtudiantsClasse);
        tableEtudiants.setRowHeight(24);

        JPanel panneauHaut = new JPanel(new BorderLayout());
        panneauHaut.setBorder(BorderFactory.createTitledBorder("Mes classes et matières attribuées"));
        panneauHaut.add(new JScrollPane(tableMesAffectations), BorderLayout.CENTER);

        JPanel panneauBas = new JPanel(new BorderLayout());
        panneauBas.setBorder(BorderFactory.createTitledBorder("Étudiants de la classe sélectionnée"));
        panneauBas.add(new JScrollPane(tableEtudiants), BorderLayout.CENTER);

        JSplitPane separateur = new JSplitPane(JSplitPane.VERTICAL_SPLIT, panneauHaut, panneauBas);
        separateur.setResizeWeight(0.45);
        panel.add(separateur, BorderLayout.CENTER);

        return panel;
    }

    private void afficherEtudiantsDeLAffectationSelectionnee() {
        int ligne = tableMesAffectations.getSelectedRow();
        modeleEtudiantsClasse.setRowCount(0);
        if (ligne < 0 || ligne >= mesAffectations.size()) {
            return;
        }
        try {
            long classeId = mesAffectations.get(ligne).getClasseId();
            List<Etudiant> etudiants = enseignantService.listerEtudiantsDeMaClasse(classeId);
            for (Etudiant etu : etudiants) {
                modeleEtudiantsClasse.addRow(new Object[]{
                        etu.getId(),
                        etu.getMatricule(),
                        etu.getNom(),
                        etu.getPrenom(),
                        UiUtils.texteOuTiret(etu.getEmail())
                });
            }
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    // =========================================================================
    // Onglet 2 : Faire l'appel
    // =========================================================================

    private JPanel creerOngletFaireAppel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        // Zone du haut : création d'un nouvel appel + résumé de la fiche active
        JPanel zoneHaut = new JPanel(new BorderLayout(6, 6));

        JPanel panneauCreation = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        panneauCreation.setBorder(BorderFactory.createTitledBorder("Démarrer une séance d'appel"));

        comboAffectationAppel = new JComboBox<>();
        champDateAppel = new JTextField(SqlDateUtils.formatDate(LocalDate.now()), 9);
        champHeureAppel = new JTextField(SqlDateUtils.formatTime(LocalTime.now()), 6);
        JButton btnNouvelAppel = new JButton("Nouvel appel");
        btnNouvelAppel.addActionListener(e -> creerNouvelAppel());

        panneauCreation.add(new JLabel("Classe / Matière :"));
        panneauCreation.add(comboAffectationAppel);
        panneauCreation.add(new JLabel("Date (yyyy-MM-dd) :"));
        panneauCreation.add(champDateAppel);
        panneauCreation.add(new JLabel("Heure (HH:mm) :"));
        panneauCreation.add(champHeureAppel);
        panneauCreation.add(btnNouvelAppel);

        lblInfosFicheActive = new JLabel("Aucune fiche active. Créez un nouvel appel ou chargez un brouillon.");
        lblInfosFicheActive.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblInfosFicheActive.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        zoneHaut.add(panneauCreation, BorderLayout.NORTH);
        zoneHaut.add(lblInfosFicheActive, BorderLayout.SOUTH);
        panel.add(zoneHaut, BorderLayout.NORTH);

        // Tableau central : saisie des présences (Statut + Commentaire éditables si BROUILLON)
        String[] colonnes = {"Matricule", "Nom", "Prénom", "Statut", "Commentaire"};
        modeleAppel = new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                if (ficheActive == null || ficheActive.isValidee()) {
                    return false;
                }
                return column == 3 || column == 4;
            }
        };

        tableAppel = new JTable(modeleAppel);
        tableAppel.setRowHeight(26);
        JComboBox<StatutPresence> comboStatutEditeur = new JComboBox<>(StatutPresence.values());
        tableAppel.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(comboStatutEditeur));

        panel.add(new JScrollPane(tableAppel), BorderLayout.CENTER);

        // Boutons en bas : Enregistrer brouillon / Valider définitivement
        JPanel panneauBoutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        btnEnregistrerBrouillon = new JButton("Enregistrer (Brouillon)");
        btnValiderFiche = new JButton("Valider définitivement");

        btnEnregistrerBrouillon.addActionListener(e -> enregistrerBrouillon());
        btnValiderFiche.addActionListener(e -> validerDefinitivement());

        panneauBoutons.add(btnEnregistrerBrouillon);
        panneauBoutons.add(btnValiderFiche);
        panel.add(panneauBoutons, BorderLayout.SOUTH);

        return panel;
    }

    private void creerNouvelAppel() {
        try {
            ChoixItem<Affectation> item = comboAffectationAppel.getItemAt(
                    comboAffectationAppel.getSelectedIndex());
            if (item == null || item.getValeur() == null) {
                UiUtils.afficherErreur(this, "Aucune affectation disponible.");
                return;
            }

            FicheAppel nouvelleFiche = appelService.creerFicheAppel(
                    item.getValeur().getId(),
                    champDateAppel.getText(),
                    champHeureAppel.getText()
            );

            chargerFicheDansOngletAppel(nouvelleFiche);
            chargerHistorique();
            UiUtils.afficherInfo(this, "Fiche d'appel créée (séance n°" + nouvelleFiche.getNumeroSeance() + ").");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void enregistrerBrouillon() {
        if (ficheActive == null) {
            return;
        }
        terminerEditionTableau();

        try {
            if (!ficheActive.getLignes().isEmpty()) {
                Map<Long, StatutPresence> statuts = new HashMap<>();
                Map<Long, String> commentaires = new HashMap<>();
                recupererSaisiesTableau(statuts, commentaires);
                ficheActive = appelService.enregistrerPresences(ficheActive.getId(), statuts, commentaires);
            }
            chargerFicheDansOngletAppel(ficheActive);
            chargerHistorique();
            UiUtils.afficherInfo(this, "Brouillon enregistré.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void validerDefinitivement() {
        if (ficheActive == null) {
            return;
        }
        terminerEditionTableau();

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Attention : après validation, cette fiche sera définitivement figée et ne pourra plus être modifiée.\n"
                        + "Voulez-vous valider la fiche maintenant ?",
                "Confirmation de validation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            // Sauvegarder d'abord les dernières modifications saisies dans le tableau
            if (!ficheActive.getLignes().isEmpty()) {
                Map<Long, StatutPresence> statuts = new HashMap<>();
                Map<Long, String> commentaires = new HashMap<>();
                recupererSaisiesTableau(statuts, commentaires);
                appelService.enregistrerPresences(ficheActive.getId(), statuts, commentaires);
            }

            ficheActive = appelService.validerFicheAppel(ficheActive.getId());
            chargerFicheDansOngletAppel(ficheActive);
            chargerHistorique();
            UiUtils.afficherInfo(this, "Fiche validée définitivement !");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    /**
     * Valide la cellule en cours d'édition si l'enseignant n'a pas encore appuyé sur Entrée.
     */
    private void terminerEditionTableau() {
        if (tableAppel.isEditing() && tableAppel.getCellEditor() != null) {
            tableAppel.getCellEditor().stopCellEditing();
        }
    }

    private void recupererSaisiesTableau(Map<Long, StatutPresence> statuts, Map<Long, String> commentaires) {
        List<LignePresence> lignes = ficheActive.getLignes();
        for (int i = 0; i < lignes.size(); i++) {
            Long etudiantId = lignes.get(i).getEtudiantId();
            Object valStatut = modeleAppel.getValueAt(i, 3);
            StatutPresence statut = (valStatut instanceof StatutPresence)
                    ? (StatutPresence) valStatut
                    : StatutPresence.valueOf(String.valueOf(valStatut));

            Object valCommentaire = modeleAppel.getValueAt(i, 4);
            String commentaire = valCommentaire != null ? valCommentaire.toString() : "";

            statuts.put(etudiantId, statut);
            commentaires.put(etudiantId, commentaire);
        }
    }

    private void chargerFicheDansOngletAppel(FicheAppel fiche) {
        this.ficheActive = fiche;
        modeleAppel.setRowCount(0);

        if (fiche != null) {
            for (LignePresence ligne : fiche.getLignes()) {
                modeleAppel.addRow(new Object[]{
                        UiUtils.texteOuTiret(ligne.getEtudiantMatriculeSnapshot()),
                        UiUtils.texteOuTiret(ligne.getEtudiantNomSnapshot()),
                        UiUtils.texteOuTiret(ligne.getEtudiantPrenomSnapshot()),
                        ligne.getStatut(),
                        ligne.getCommentaire() != null ? ligne.getCommentaire() : ""
                });
            }

            lblInfosFicheActive.setText(String.format(
                    "Fiche #%d  |  %s - %s  |  %s %s (Séance n°%d)  |  Statut : %s",
                    fiche.getId(),
                    fiche.getClasseNomSnapshot(),
                    fiche.getMatiereNomSnapshot(),
                    UiUtils.formaterDate(fiche.getDateAppel()),
                    UiUtils.formaterHeure(fiche.getHeureAppel()),
                    fiche.getNumeroSeance(),
                    fiche.getStatut().name()
            ));
        } else {
            lblInfosFicheActive.setText("Aucune fiche active. Créez un nouvel appel ou chargez un brouillon.");
        }

        mettreAJourEtatEditionAppel();
    }

    private void mettreAJourEtatEditionAppel() {
        boolean modifiable = ficheActive != null && !ficheActive.isValidee();
        btnEnregistrerBrouillon.setEnabled(modifiable);
        btnValiderFiche.setEnabled(modifiable);
    }

    // =========================================================================
    // Onglet 3 : Historique & Export
    // =========================================================================

    private JPanel creerOngletHistorique() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleHistorique = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Date", "Heure", "Séance", "Classe", "Matière", "Statut", "Validée le"}
        );
        tableHistorique = new JTable(modeleHistorique);
        tableHistorique.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableHistorique.setRowHeight(24);
        panel.add(new JScrollPane(tableHistorique), BorderLayout.CENTER);

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        JButton btnRafraichir = new JButton("Rafraîchir");
        JButton btnCharger = new JButton("Charger dans l'onglet Appel");
        JButton btnConsulter = new JButton("Consulter");
        JButton btnPdf = new JButton("Exporter PDF");
        JButton btnExcel = new JButton("Exporter Excel");

        btnRafraichir.addActionListener(e -> chargerHistorique());
        btnCharger.addActionListener(e -> chargerBrouillonDansAppel());
        btnConsulter.addActionListener(e -> consulterFicheSelectionnee());
        btnPdf.addActionListener(e -> exporterFicheSelectionnee(true));
        btnExcel.addActionListener(e -> exporterFicheSelectionnee(false));

        boutons.add(btnRafraichir);
        boutons.add(btnCharger);
        boutons.add(btnConsulter);
        boutons.add(btnPdf);
        boutons.add(btnExcel);

        panel.add(boutons, BorderLayout.SOUTH);
        return panel;
    }

    private void chargerBrouillonDansAppel() {
        Long ficheId = recupererIdFicheHistorique();
        if (ficheId == null) {
            return;
        }
        try {
            FicheAppel fiche = appelService.consulterFiche(ficheId);
            if (fiche.isValidee()) {
                UiUtils.afficherInfo(
                        this,
                        "Cette fiche est déjà validée et figée. Utilisez « Consulter » pour l'afficher."
                );
                return;
            }
            chargerFicheDansOngletAppel(fiche);
            onglets.setSelectedIndex(1);
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void consulterFicheSelectionnee() {
        Long ficheId = recupererIdFicheHistorique();
        if (ficheId == null) {
            return;
        }
        try {
            new FicheDetailDialog(this, backend, ficheId).setVisible(true);
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void exporterFicheSelectionnee(boolean formatPdf) {
        Long ficheId = recupererIdFicheHistorique();
        if (ficheId == null) {
            return;
        }
        UiUtils.exporterFiche(this, backend, ficheId, formatPdf);
    }

    private Long recupererIdFicheHistorique() {
        int ligne = tableHistorique.getSelectedRow();
        if (ligne < 0) {
            UiUtils.afficherErreur(this, "Veuillez sélectionner une fiche d'appel dans l'historique.");
            return null;
        }
        return ((Number) modeleHistorique.getValueAt(ligne, 0)).longValue();
    }

    // =========================================================================
    // Chargement des données de l'enseignant
    // =========================================================================

    private void chargerMesAffectations() {
        mesAffectations = enseignantService.listerMesAffectations();
        modeleMesAffectations.setRowCount(0);
        comboAffectationAppel.removeAllItems();

        for (Affectation aff : mesAffectations) {
            modeleMesAffectations.addRow(new Object[]{
                    aff.getId(),
                    aff.getClasseNom(),
                    aff.getMatiereCode(),
                    aff.getMatiereNom()
            });
            String libelle = aff.getClasseNom() + " - " + aff.getMatiereCode() + " (" + aff.getMatiereNom() + ")";
            comboAffectationAppel.addItem(new ChoixItem<>(aff, libelle));
        }

        if (!mesAffectations.isEmpty()) {
            tableMesAffectations.setRowSelectionInterval(0, 0);
        }
    }

    private void chargerHistorique() {
        List<FicheAppel> fiches = appelService.listerMesFiches();
        modeleHistorique.setRowCount(0);

        for (FicheAppel f : fiches) {
            modeleHistorique.addRow(new Object[]{
                    f.getId(),
                    UiUtils.formaterDate(f.getDateAppel()),
                    UiUtils.formaterHeure(f.getHeureAppel()),
                    f.getNumeroSeance(),
                    UiUtils.texteOuTiret(f.getClasseNomSnapshot()),
                    UiUtils.texteOuTiret(f.getMatiereNomSnapshot()),
                    f.getStatut() != null ? f.getStatut().name() : "-",
                    UiUtils.formaterDateTime(f.getValideeLe())
            });
        }
    }
}
