package com.dasi.presence;

import com.dasi.presence.model.FicheAppel;

import java.nio.file.Path;
import java.util.List;

/**
 * Petit programme utilitaire pour générer des fichiers d'exemple PDF et Excel
 * dans le dossier {@code exemples_export/} à partir des données initiales (seed.sql).
 */
public class ExempleExportGenerator {

    public static void main(String[] args) {
        try (BackendFacade backend = new BackendFacade(":memory:", true)) {
            // 1. Connexion avec le compte enseignant de démonstration
            backend.getAuthService().login("enseignant1@dasi.edu", "Enseignant123!");

            // 2. Recherche de la première fiche validée de l'enseignant
            List<FicheAppel> mesFiches = backend.getAppelService().listerMesFiches();
            FicheAppel ficheValidee = null;
            for (FicheAppel fiche : mesFiches) {
                if (fiche.isValidee()) {
                    ficheValidee = fiche;
                    break;
                }
            }

            if (ficheValidee == null) {
                throw new IllegalStateException("Aucune fiche validée trouvée pour enseignant1@dasi.edu.");
            }

            // 3. Export en PDF et en Excel dans exemples_export/
            Path pdfPath = Path.of("exemples_export", "fiche_appel_exemple.pdf");
            Path xlsxPath = Path.of("exemples_export", "fiche_appel_exemple.xlsx");

            backend.getExportService().exporterEnPdf(ficheValidee.getId(), pdfPath);
            backend.getExportService().exporterEnExcel(ficheValidee.getId(), xlsxPath);

            System.out.println("Exemples générés avec succès :");
            System.out.println(" - " + pdfPath.toAbsolutePath());
            System.out.println(" - " + xlsxPath.toAbsolutePath());
        }
    }
}
