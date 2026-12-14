package com.dasi.presence.ui;

import com.dasi.presence.BackendFacade;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.StatutPresence;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;

/**
 * Fenêtre modale affichant le détail complet d'une fiche d'appel (en-tête figé et lignes de présence).
 */
public class FicheDetailDialog extends JDialog {

    private final BackendFacade backend;
    private final FicheAppel fiche;

    public FicheDetailDialog(Frame proprietaire, BackendFacade backend, long ficheId) {
        this(proprietaire, backend, backend.getAppelService().consulterFiche(ficheId));
    }

    public FicheDetailDialog(Frame proprietaire, BackendFacade backend, FicheAppel fiche) {
        super(proprietaire, "Détail de la fiche d'appel #" + fiche.getId(), true);
        this.backend = backend;
        this.fiche = fiche;

        setSize(760, 520);
        setLocationRelativeTo(proprietaire);

        JPanel panneauPrincipal = new JPanel(new BorderLayout(10, 10));
        panneauPrincipal.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // 1. En-tête figé (snapshots de la fiche)
        panneauPrincipal.add(creerPanneauEntete(), BorderLayout.NORTH);

        // 2. Tableau non éditable des lignes de présence
        String[] colonnes = {"Matricule", "Nom", "Prénom", "Statut", "Commentaire"};
        DefaultTableModel modele = UiUtils.creerModeleLectureSeule(colonnes);

        int presents = 0;
        int absents = 0;
        int retards = 0;
        int excuses = 0;

        for (LignePresence ligne : fiche.getLignes()) {
            modele.addRow(new Object[]{
                    UiUtils.texteOuTiret(ligne.getEtudiantMatriculeSnapshot()),
                    UiUtils.texteOuTiret(ligne.getEtudiantNomSnapshot()),
                    UiUtils.texteOuTiret(ligne.getEtudiantPrenomSnapshot()),
                    ligne.getStatut() != null ? ligne.getStatut().name() : "-",
                    ligne.getCommentaire() != null ? ligne.getCommentaire() : ""
            });

            if (ligne.getStatut() == StatutPresence.PRESENT) {
                presents++;
            } else if (ligne.getStatut() == StatutPresence.ABSENT) {
                absents++;
            } else if (ligne.getStatut() == StatutPresence.RETARD) {
                retards++;
            } else if (ligne.getStatut() == StatutPresence.EXCUSE) {
                excuses++;
            }
        }

        JTable tableLignes = new JTable(modele);
        tableLignes.setRowHeight(24);
        panneauPrincipal.add(new JScrollPane(tableLignes), BorderLayout.CENTER);

        // 3. Bas de fenêtre : résumé + boutons Export et Fermer
        JPanel panneauBas = new JPanel(new BorderLayout(8, 8));

        String resume = String.format(
                "Total : %d   |   Présents : %d   |   Absents : %d   |   Retards : %d   |   Excusés : %d",
                fiche.getLignes().size(), presents, absents, retards, excuses
        );
        JLabel lblResume = new JLabel(resume);
        lblResume.setFont(new Font("SansSerif", Font.BOLD, 12));
        panneauBas.add(lblResume, BorderLayout.WEST);

        JPanel panneauBoutons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnPdf = new JButton("Exporter PDF");
        JButton btnExcel = new JButton("Exporter Excel");
        JButton btnFermer = new JButton("Fermer");

        btnPdf.addActionListener(e -> UiUtils.exporterFiche(this, backend, fiche.getId(), true));
        btnExcel.addActionListener(e -> UiUtils.exporterFiche(this, backend, fiche.getId(), false));
        btnFermer.addActionListener(e -> dispose());

        panneauBoutons.add(btnPdf);
        panneauBoutons.add(btnExcel);
        panneauBoutons.add(btnFermer);
        panneauBas.add(panneauBoutons, BorderLayout.EAST);

        panneauPrincipal.add(panneauBas, BorderLayout.SOUTH);
        setContentPane(panneauPrincipal);
    }

    private JPanel creerPanneauEntete() {
        JPanel panneau = new JPanel(new GridLayout(4, 4, 8, 6));
        panneau.setBorder(BorderFactory.createTitledBorder("Informations de la fiche (snapshots)"));

        ajouterChamp(panneau, "Classe :", UiUtils.texteOuTiret(fiche.getClasseNomSnapshot()));
        ajouterChamp(panneau, "Date :", UiUtils.formaterDate(fiche.getDateAppel()));

        ajouterChamp(panneau, "Matière :", UiUtils.texteOuTiret(fiche.getMatiereNomSnapshot()));
        ajouterChamp(panneau, "Heure :", UiUtils.formaterHeure(fiche.getHeureAppel()));

        ajouterChamp(panneau, "Enseignant :", UiUtils.texteOuTiret(fiche.getEnseignantNomSnapshot()));
        ajouterChamp(panneau, "Séance n° :", String.valueOf(fiche.getNumeroSeance()));

        ajouterChamp(panneau, "Statut :", fiche.getStatut() != null ? fiche.getStatut().name() : "-");
        ajouterChamp(panneau, "Validée le :", UiUtils.formaterDateTime(fiche.getValideeLe()));

        return panneau;
    }

    private void ajouterChamp(JPanel panneau, String libelle, String valeur) {
        JLabel lbl = new JLabel(libelle);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        panneau.add(lbl);
        panneau.add(new JLabel(valeur));
    }
}
