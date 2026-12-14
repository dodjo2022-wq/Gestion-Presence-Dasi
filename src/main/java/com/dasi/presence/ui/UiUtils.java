package com.dasi.presence.ui;

import com.dasi.presence.BackendFacade;
import com.dasi.presence.db.SqlDateUtils;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.Component;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Petites méthodes utilitaires partagées par les fenêtres Swing.
 * Permet d'éviter de recopier le même code pour les messages d'erreur,
 * les tableaux en lecture seule et l'export PDF/Excel.
 */
public final class UiUtils {

    private UiUtils() {
    }

    /**
     * Petit objet pratique pour afficher un texte lisible dans une JComboBox
     * tout en conservant l'objet métier associé (Classe, Matiere, Utilisateur...).
     */
    public static class ChoixItem<T> {
        private final T valeur;
        private final String libelle;

        public ChoixItem(T valeur, String libelle) {
            this.valeur = valeur;
            this.libelle = libelle;
        }

        public T getValeur() {
            return valeur;
        }

        @Override
        public String toString() {
            return libelle;
        }
    }

    /**
     * Crée un modèle de table non éditable par défaut.
     */
    public static DefaultTableModel creerModeleLectureSeule(String[] colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /**
     * Affiche un message d'erreur simple à l'utilisateur.
     */
    public static void afficherErreur(Component parent, Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            message = "Une erreur inattendue est survenue.";
        }
        JOptionPane.showMessageDialog(parent, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Affiche un message d'erreur personnalisé.
     */
    public static void afficherErreur(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Affiche un message d'information simple.
     */
    public static void afficherInfo(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Ouvre un sélecteur de fichier et exporte la fiche d'appel en PDF ou en Excel (.xlsx).
     */
    public static void exporterFiche(Component parent, BackendFacade backend, long ficheId, boolean formatPdf) {
        JFileChooser selecteur = new JFileChooser();
        String extension = formatPdf ? "pdf" : "xlsx";
        String description = formatPdf ? "Fichiers PDF (*.pdf)" : "Fichiers Excel (*.xlsx)";

        selecteur.setDialogTitle(formatPdf ? "Exporter la fiche en PDF" : "Exporter la fiche en Excel");
        selecteur.setFileFilter(new FileNameExtensionFilter(description, extension));
        selecteur.setSelectedFile(new File("fiche_appel_" + ficheId + "." + extension));

        int choix = selecteur.showSaveDialog(parent);
        if (choix != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File fichierChoisi = selecteur.getSelectedFile();
        String cheminTexte = fichierChoisi.getAbsolutePath();
        if (!cheminTexte.toLowerCase().endsWith("." + extension)) {
            cheminTexte = cheminTexte + "." + extension;
        }
        Path destination = Path.of(cheminTexte);

        try {
            if (formatPdf) {
                backend.getExportService().exporterEnPdf(ficheId, destination);
            } else {
                backend.getExportService().exporterEnExcel(ficheId, destination);
            }
            afficherInfo(parent, "Export réussi :\n" + destination.toAbsolutePath());
        } catch (Exception ex) {
            afficherErreur(parent, ex);
        }
    }

    public static String formaterDate(LocalDate date) {
        String texte = SqlDateUtils.formatDate(date);
        return texte != null ? texte : "-";
    }

    public static String formaterHeure(LocalTime heure) {
        String texte = SqlDateUtils.formatTime(heure);
        return texte != null ? texte : "-";
    }

    public static String formaterDateTime(LocalDateTime dateTime) {
        String texte = SqlDateUtils.formatDateTime(dateTime);
        return texte != null ? texte : "-";
    }

    public static String texteOuTiret(String texte) {
        if (texte == null || texte.isBlank()) {
            return "-";
        }
        return texte;
    }
}
