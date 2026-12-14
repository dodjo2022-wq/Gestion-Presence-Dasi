package com.dasi.presence;

import com.dasi.presence.ui.LoginFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Point d'entrée principal de l'application Java Swing de gestion de présence DASI.
 */
public class Main {

    public static void main(String[] args) {
        // 1. Initialiser le backend (base SQLite + services métiers)
        BackendFacade backend = new BackendFacade();

        // 2. Fermer proprement la connexion SQLite lorsque l'application se termine
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                backend.close();
            } catch (Exception ignored) {
                // Rien à faire lors de l'arrêt
            }
        }));

        // 3. Lancer l'interface Swing dans le thread graphique (EDT)
        SwingUtilities.invokeLater(() -> {
            activerLookAndFeel();
            LoginFrame fenetreConnexion = new LoginFrame(backend);
            fenetreConnexion.setVisible(true);
        });
    }

    /**
     * Active le thème Nimbus s'il est disponible, sinon le Look & Feel du système.
     */
    private static void activerLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // En cas d'échec, Swing garde le thème par défaut
        }
    }
}
