package com.dasi.presence.ui;

import com.dasi.presence.BackendFacade;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Fenêtre de connexion à l'application Gestion de Présence DASI.
 */
public class LoginFrame extends JFrame {

    private final BackendFacade backend;
    private final JTextField champEmail;
    private final JPasswordField champMotDePasse;

    public LoginFrame(BackendFacade backend) {
        this.backend = backend;

        setTitle("Gestion de Présence DASI - Connexion");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(450, 340);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel panneauPrincipal = new JPanel(new BorderLayout(10, 10));
        panneauPrincipal.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // Titre en haut
        JLabel lblTitre = new JLabel("Gestion de Présence DASI", SwingConstants.CENTER);
        lblTitre.setFont(new Font("SansSerif", Font.BOLD, 18));
        panneauPrincipal.add(lblTitre, BorderLayout.NORTH);

        // Formulaire au centre
        JPanel panneauFormulaire = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        champEmail = new JTextField(22);
        champMotDePasse = new JPasswordField(22);
        JButton btnConnexion = new JButton("Se connecter");

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.0;
        panneauFormulaire.add(new JLabel("Email :"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panneauFormulaire.add(champEmail, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        panneauFormulaire.add(new JLabel("Mot de passe :"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panneauFormulaire.add(champMotDePasse, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 6, 6, 6);
        panneauFormulaire.add(btnConnexion, gbc);

        panneauPrincipal.add(panneauFormulaire, BorderLayout.CENTER);

        // Petit encadré d'aide en bas avec les comptes de démonstration
        JPanel panneauAide = new JPanel(new BorderLayout());
        panneauAide.setBorder(BorderFactory.createTitledBorder("Comptes de démonstration"));
        panneauAide.setBackground(new Color(245, 247, 250));

        JLabel lblAide = new JLabel(
                "<html>"
                        + "<b>Admin :</b> admin@dasi.edu / Admin123!<br>"
                        + "<b>Enseignant :</b> enseignant1@dasi.edu / Enseignant123!"
                        + "</html>"
        );
        lblAide.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        panneauAide.add(lblAide, BorderLayout.CENTER);
        panneauPrincipal.add(panneauAide, BorderLayout.SOUTH);

        setContentPane(panneauPrincipal);

        // Permettre de valider avec la touche Entrée
        getRootPane().setDefaultButton(btnConnexion);
        btnConnexion.addActionListener(e -> seConnecter());
    }

    /**
     * Vérifie les identifiants auprès du backend et ouvre l'espace adapté au rôle.
     */
    private void seConnecter() {
        String email = champEmail.getText();
        String motDePasse = new String(champMotDePasse.getPassword());

        try {
            Utilisateur utilisateur = backend.getAuthService().login(email, motDePasse);
            if (utilisateur.getRole() == Role.ADMIN) {
                new AdminFrame(backend).setVisible(true);
            } else {
                new EnseignantFrame(backend).setVisible(true);
            }
            dispose();
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }
}
