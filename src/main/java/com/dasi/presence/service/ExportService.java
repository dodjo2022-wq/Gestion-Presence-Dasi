package com.dasi.presence.service;

import com.dasi.presence.db.SqlDateUtils;
import com.dasi.presence.exception.BusinessRuleException;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.LignePresence;
import com.dasi.presence.model.StatutPresence;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Service d'exportation des fiches d'appel en PDF (OpenPDF) et en Excel (.xlsx via Apache POI).
 * <p>
 * Utilise les champs {@code snapshot} de la fiche pour que les documents exportés restent
 * exacts même si les étudiants, classes ou matières sont modifiés plus tard.
 */
public class ExportService {

    private final AppelService appelService;

    public ExportService(AppelService appelService) {
        this.appelService = appelService;
    }

    /**
     * Exporte une fiche d'appel au format PDF vers le fichier cible.
     */
    public Path exporterEnPdf(long ficheId, Path destination) {
        Objects.requireNonNull(destination, "Le chemin de destination PDF est obligatoire.");
        // consulterFiche vérifie aussi les droits d'accès de l'utilisateur connecté
        FicheAppel fiche = appelService.consulterFiche(ficheId);
        prepareParentDirectory(destination);

        Document document = new Document(PageSize.A4, 36, 36, 40, 36);
        try (OutputStream out = Files.newOutputStream(destination)) {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(25, 55, 109));
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font tableHeaderFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);

            // 1. Titre principal
            Paragraph title = new Paragraph("FICHE D'APPEL - GESTION DE PRÉSENCE DASI", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(14f);
            document.add(title);

            // 2. Tableau d'informations générales (snapshots)
            Color fondLabel = new Color(240, 244, 250);
            String dateValidation = "-";
            if (fiche.getValideeLe() != null) {
                dateValidation = SqlDateUtils.formatDateTime(fiche.getValideeLe());
            }

            PdfPTable metaTable = new PdfPTable(new float[]{1.4f, 2.6f, 1.4f, 2.6f});
            metaTable.setWidthPercentage(100);
            metaTable.setSpacingAfter(12f);

            ajouterCellulePdf(metaTable, "Classe :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, safe(fiche.getClasseNomSnapshot()), valueFont, Color.WHITE);
            ajouterCellulePdf(metaTable, "Date :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, SqlDateUtils.formatDate(fiche.getDateAppel()), valueFont, Color.WHITE);

            ajouterCellulePdf(metaTable, "Matière :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, safe(fiche.getMatiereNomSnapshot()), valueFont, Color.WHITE);
            ajouterCellulePdf(metaTable, "Heure :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, SqlDateUtils.formatTime(fiche.getHeureAppel()), valueFont, Color.WHITE);

            ajouterCellulePdf(metaTable, "Enseignant :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, safe(fiche.getEnseignantNomSnapshot()), valueFont, Color.WHITE);
            ajouterCellulePdf(metaTable, "Séance n° :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, String.valueOf(fiche.getNumeroSeance()), valueFont, Color.WHITE);

            ajouterCellulePdf(metaTable, "Statut fiche :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, fiche.getStatut().name(), valueFont, Color.WHITE);
            ajouterCellulePdf(metaTable, "Validée le :", labelFont, fondLabel);
            ajouterCellulePdf(metaTable, dateValidation, valueFont, Color.WHITE);

            document.add(metaTable);

            // 3. Résumé chiffré des présences
            Map<StatutPresence, Long> stats = computeStats(fiche);
            Paragraph summary = new Paragraph(
                    String.format("Total : %d   |   Présents : %d   |   Absents : %d   |   Retards : %d   |   Excusés : %d",
                            fiche.getLignes().size(),
                            stats.get(StatutPresence.PRESENT),
                            stats.get(StatutPresence.ABSENT),
                            stats.get(StatutPresence.RETARD),
                            stats.get(StatutPresence.EXCUSE)),
                    subtitleFont
            );
            summary.setSpacingAfter(10f);
            document.add(summary);

            // 4. Tableau détaillé des étudiants
            PdfPTable table = new PdfPTable(new float[]{1.8f, 2.0f, 2.0f, 1.3f, 3.0f});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);

            String[] headers = {"Matricule", "Nom", "Prénom", "Statut", "Commentaire"};
            Color headerBg = new Color(25, 55, 109);
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, tableHeaderFont));
                cell.setBackgroundColor(headerBg);
                cell.setPadding(6f);
                cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(cell);
            }

            boolean ligneAlternee = false;
            for (LignePresence ligne : fiche.getLignes()) {
                Color rowBg = ligneAlternee ? new Color(248, 250, 253) : Color.WHITE;
                ajouterCellulePdf(table, safe(ligne.getEtudiantMatriculeSnapshot()), valueFont, rowBg);
                ajouterCellulePdf(table, safe(ligne.getEtudiantNomSnapshot()), valueFont, rowBg);
                ajouterCellulePdf(table, safe(ligne.getEtudiantPrenomSnapshot()), valueFont, rowBg);
                ajouterCellulePdf(table, ligne.getStatut().name(), valueFont, rowBg);
                ajouterCellulePdf(table, safe(ligne.getCommentaire()), valueFont, rowBg);
                ligneAlternee = !ligneAlternee;
            }

            document.add(table);
            document.close();
            return destination;
        } catch (DocumentException | IOException e) {
            throw new BusinessRuleException("Erreur lors de la génération du PDF : " + e.getMessage(), e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    /**
     * Exporte une fiche d'appel au format Excel (.xlsx) vers le fichier cible.
     */
    public Path exporterEnExcel(long ficheId, Path destination) {
        Objects.requireNonNull(destination, "Le chemin de destination Excel est obligatoire.");
        // consulterFiche vérifie aussi les droits d'accès de l'utilisateur connecté
        FicheAppel fiche = appelService.consulterFiche(ficheId);
        prepareParentDirectory(destination);

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             OutputStream out = Files.newOutputStream(destination)) {

            Sheet sheet = workbook.createSheet("Fiche Appel S" + fiche.getNumeroSeance());

            // 1. Styles Excel
            CellStyle titleStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle.setFont(titleFont);

            CellStyle metaLabelStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            metaLabelStyle.setFont(boldFont);

            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            applyThinBorders(headerStyle);

            CellStyle cellStyle = workbook.createCellStyle();
            applyThinBorders(cellStyle);

            int rowIdx = 0;

            // 2. Titre principal (ligne 0)
            Row titleRow = sheet.createRow(rowIdx++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("FICHE D'APPEL - GESTION DE PRÉSENCE DASI");
            titleCell.setCellStyle(titleStyle);

            rowIdx++; // Ligne vide (ligne 1)

            // 3. Informations d'en-tête (lignes 2 à 5)
            String dateValidation = "-";
            if (fiche.getValideeLe() != null) {
                dateValidation = SqlDateUtils.formatDateTime(fiche.getValideeLe());
            }

            rowIdx = writeMetaRow(sheet, rowIdx, metaLabelStyle,
                    "Classe", safe(fiche.getClasseNomSnapshot()),
                    "Date", SqlDateUtils.formatDate(fiche.getDateAppel()));
            rowIdx = writeMetaRow(sheet, rowIdx, metaLabelStyle,
                    "Matière", safe(fiche.getMatiereNomSnapshot()),
                    "Heure", SqlDateUtils.formatTime(fiche.getHeureAppel()));
            rowIdx = writeMetaRow(sheet, rowIdx, metaLabelStyle,
                    "Enseignant", safe(fiche.getEnseignantNomSnapshot()),
                    "Séance n°", String.valueOf(fiche.getNumeroSeance()));
            rowIdx = writeMetaRow(sheet, rowIdx, metaLabelStyle,
                    "Statut", fiche.getStatut().name(),
                    "Validée le", dateValidation);

            rowIdx++; // Ligne vide (ligne 6)

            // 4. En-têtes du tableau des étudiants (ligne 7)
            Row tableHeader = sheet.createRow(rowIdx++);
            String[] columns = {"Matricule", "Nom", "Prénom", "Statut", "Commentaire"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = tableHeader.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            // 5. Lignes des étudiants (à partir de la ligne 8)
            for (LignePresence ligne : fiche.getLignes()) {
                Row row = sheet.createRow(rowIdx++);
                createStyledCell(row, 0, safe(ligne.getEtudiantMatriculeSnapshot()), cellStyle);
                createStyledCell(row, 1, safe(ligne.getEtudiantNomSnapshot()), cellStyle);
                createStyledCell(row, 2, safe(ligne.getEtudiantPrenomSnapshot()), cellStyle);
                createStyledCell(row, 3, ligne.getStatut().name(), cellStyle);
                createStyledCell(row, 4, safe(ligne.getCommentaire()), cellStyle);
            }

            // 6. Ajustement de la largeur des colonnes
            int[] defaultWidths = {18 * 256, 20 * 256, 20 * 256, 14 * 256, 36 * 256};
            for (int i = 0; i < columns.length; i++) {
                try {
                    sheet.autoSizeColumn(i);
                    int width = Math.max(sheet.getColumnWidth(i) + 512, defaultWidths[i]);
                    sheet.setColumnWidth(i, Math.min(width, 60 * 256));
                } catch (Exception ignored) {
                    sheet.setColumnWidth(i, defaultWidths[i]);
                }
            }

            workbook.write(out);
            return destination;
        } catch (IOException e) {
            throw new BusinessRuleException("Erreur lors de la génération du fichier Excel : " + e.getMessage(), e);
        }
    }

    private void prepareParentDirectory(Path destination) {
        Path parent = destination.toAbsolutePath().getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new BusinessRuleException("Impossible de créer le dossier d'export : " + parent, e);
            }
        }
    }

    private void ajouterCellulePdf(PdfPTable table, String text, Font font, Color bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setPadding(5f);
        table.addCell(cell);
    }

    private int writeMetaRow(Sheet sheet, int rowIdx, CellStyle labelStyle,
                             String label1, String val1, String label2, String val2) {
        Row row = sheet.createRow(rowIdx);
        Cell c0 = row.createCell(0);
        c0.setCellValue(label1 + " :");
        c0.setCellStyle(labelStyle);
        row.createCell(1).setCellValue(val1);

        Cell c2 = row.createCell(3);
        c2.setCellValue(label2 + " :");
        c2.setCellStyle(labelStyle);
        row.createCell(4).setCellValue(val2);
        return rowIdx + 1;
    }

    private void createStyledCell(Row row, int colIdx, String value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void applyThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    /**
     * Compte le nombre d'étudiants par statut (PRESENT, ABSENT, RETARD, EXCUSE).
     */
    private Map<StatutPresence, Long> computeStats(FicheAppel fiche) {
        Map<StatutPresence, Long> stats = new EnumMap<>(StatutPresence.class);
        for (StatutPresence s : StatutPresence.values()) {
            stats.put(s, 0L);
        }
        for (LignePresence ligne : fiche.getLignes()) {
            StatutPresence statut = ligne.getStatut();
            long total = stats.get(statut);
            stats.put(statut, total + 1L);
        }
        return stats;
    }

    private String safe(String value) {
        if (value == null) {
            return "";
        }
        return value;
    }
}
