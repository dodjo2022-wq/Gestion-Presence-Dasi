package com.dasi.presence;

import com.dasi.presence.db.DatabaseManager;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ExportServiceTest {

    private BackendFacade backend;

    @BeforeEach
    void setUp() {
        backend = new BackendFacade(DatabaseManager.IN_MEMORY);
    }

    @AfterEach
    void tearDown() {
        backend.close();
    }

    @Test
    void shouldExportValidPdfAndExcelFiles(@TempDir Path tempDir) throws IOException {
        backend.getAuthService().login("enseignant1@dasi.edu", "Enseignant123!");

        Path pdfPath = tempDir.resolve("exports/fiche_1.pdf");
        Path xlsxPath = tempDir.resolve("exports/fiche_1.xlsx");

        backend.getExportService().exporterEnPdf(1L, pdfPath);
        backend.getExportService().exporterEnExcel(1L, xlsxPath);

        assertTrue(Files.exists(pdfPath));
        byte[] pdfBytes = Files.readAllBytes(pdfPath);
        assertTrue(pdfBytes.length > 500, "Le fichier PDF doit être non vide");
        String pdfHeader = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", pdfHeader);

        assertTrue(Files.exists(xlsxPath));
        assertTrue(Files.size(xlsxPath) > 1000, "Le fichier Excel doit être non vide");

        try (InputStream in = Files.newInputStream(xlsxPath);
             XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            assertEquals(1, workbook.getNumberOfSheets());
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("FICHE D'APPEL - GESTION DE PRÉSENCE DASI",
                    sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("DASI-L3", sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals("Matricule", sheet.getRow(7).getCell(0).getStringCellValue());
            assertEquals("DASI2026-001", sheet.getRow(8).getCell(0).getStringCellValue());
        }
    }

    @Test
    void adminShouldExportValidatedFicheEvenAfterStudentDeletion(@TempDir Path tempDir) throws IOException {
        backend.getAuthService().login("admin@dasi.edu", "Admin123!");
        // Suppression de l'étudiant 3 (Ndiaye Cheikh) référencé sur la fiche validée #1
        backend.getAdminService().supprimerEtudiant(3L);

        Path pdfPath = tempDir.resolve("fiche_apres_suppression.pdf");
        Path xlsxPath = tempDir.resolve("fiche_apres_suppression.xlsx");

        backend.getExportService().exporterEnPdf(1L, pdfPath);
        backend.getExportService().exporterEnExcel(1L, xlsxPath);

        assertTrue(Files.size(pdfPath) > 500);
        try (InputStream in = Files.newInputStream(xlsxPath);
             XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            boolean foundNdiayeSnapshot = false;
            for (int r = 8; r <= sheet.getLastRowNum(); r++) {
                if ("DASI2026-003".equals(sheet.getRow(r).getCell(0).getStringCellValue())
                        && "Ndiaye".equals(sheet.getRow(r).getCell(1).getStringCellValue())) {
                    foundNdiayeSnapshot = true;
                    break;
                }
            }
            assertTrue(foundNdiayeSnapshot, "Le snapshot de l'étudiant supprimé doit figurer dans l'export Excel.");
        }
    }
}
