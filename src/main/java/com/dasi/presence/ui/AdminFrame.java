package com.dasi.presence.ui;

import com.dasi.presence.BackendFacade;
import com.dasi.presence.model.Affectation;
import com.dasi.presence.model.Classe;
import com.dasi.presence.model.Etudiant;
import com.dasi.presence.model.FicheAppel;
import com.dasi.presence.model.Matiere;
import com.dasi.presence.model.Role;
import com.dasi.presence.model.Utilisateur;
import com.dasi.presence.service.AdminService;
import com.dasi.presence.ui.UiUtils.ChoixItem;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fenêtre principale de l'administrateur avec 6 onglets de gestion.
 */
public class AdminFrame extends JFrame {

    private final BackendFacade backend;
    private final AdminService adminService;

    // Empêche les événements des JComboBox de se déclencher pendant leur remplissage
    private boolean miseAJourCombosEnCours = false;

    // --- Onglet 1 : Classes ---
    private DefaultTableModel modeleClasses;
    private JTable tableClasses;
    private JTextField champClasseNom;
    private JTextField champClasseNiveau;
    private JTextField champClasseAnnee;

    // --- Onglet 2 : Étudiants ---
    private JComboBox<ChoixItem<Classe>> comboFiltreClasseEtudiant;
    private DefaultTableModel modeleEtudiants;
    private JTable tableEtudiants;
    private JTextField champEtuMatricule;
    private JTextField champEtuNom;
    private JTextField champEtuPrenom;
    private JTextField champEtuEmail;
    private JComboBox<ChoixItem<Classe>> comboEtuClasse;

    // --- Onglet 3 : Matières ---
    private DefaultTableModel modeleMatieres;
    private JTable tableMatieres;
    private JTextField champMatiereCode;
    private JTextField champMatiereNom;

    // --- Onglet 4 : Utilisateurs ---
    private DefaultTableModel modeleUtilisateurs;
    private JTable tableUtilisateurs;
    private JTextField champUserNom;
    private JTextField champUserPrenom;
    private JTextField champUserEmail;
    private JPasswordField champUserMotDePasse;
    private JComboBox<Role> comboUserRole;

    // --- Onglet 5 : Affectations ---
    private DefaultTableModel modeleAffectations;
    private JTable tableAffectations;
    private JComboBox<ChoixItem<Classe>> comboAffClasse;
    private JComboBox<ChoixItem<Matiere>> comboAffMatiere;
    private JComboBox<ChoixItem<Utilisateur>> comboAffEnseignant;

    // --- Onglet 6 : Fiches d'appel ---
    private DefaultTableModel modeleFiches;
    private JTable tableFiches;

    // Correspondance id de classe -> nom de classe pour l'affichage des étudiants
    private final Map<Long, String> nomsClassesParId = new HashMap<>();

    public AdminFrame(BackendFacade backend) {
        this.backend = backend;
        this.adminService = backend.getAdminService();

        setTitle("Gestion de Présence DASI - Espace Administrateur");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1020, 680);
        setLocationRelativeTo(null);

        JPanel panneauPrincipal = new JPanel(new BorderLayout(8, 8));
        panneauPrincipal.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        panneauPrincipal.add(creerBarreHaut(), BorderLayout.NORTH);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Classes", creerOngletClasses());
        onglets.addTab("Étudiants", creerOngletEtudiants());
        onglets.addTab("Matières", creerOngletMatieres());
        onglets.addTab("Utilisateurs", creerOngletUtilisateurs());
        onglets.addTab("Affectations", creerOngletAffectations());
        onglets.addTab("Fiches d'appel", creerOngletFiches());

        panneauPrincipal.add(onglets, BorderLayout.CENTER);
        setContentPane(panneauPrincipal);

        chargerToutesLesDonnees();
    }

    /**
     * Barre du haut affichant l'administrateur connecté et le bouton Déconnexion.
     */
    private JPanel creerBarreHaut() {
        JPanel barre = new JPanel(new BorderLayout());
        barre.setBorder(BorderFactory.createEmptyBorder(4, 4, 8, 4));

        Utilisateur user = backend.getAuthService().requireAuthenticated();
        JLabel lblUtilisateur = new JLabel("Connecté : " + user.getNomComplet() + " (ADMIN)");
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
    // Onglet 1 : Classes
    // =========================================================================

    private JPanel creerOngletClasses() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleClasses = UiUtils.creerModeleLectureSeule(new String[]{"ID", "Nom", "Niveau", "Année scolaire"});
        tableClasses = new JTable(modeleClasses);
        tableClasses.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableClasses.setRowHeight(24);
        panel.add(new JScrollPane(tableClasses), BorderLayout.CENTER);

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        formulaire.setBorder(BorderFactory.createTitledBorder("Ajouter une classe"));

        champClasseNom = new JTextField(12);
        champClasseNiveau = new JTextField(12);
        champClasseAnnee = new JTextField(10);
        JButton btnAjouter = new JButton("Ajouter");
        btnAjouter.addActionListener(e -> ajouterClasse());

        formulaire.add(new JLabel("Nom :"));
        formulaire.add(champClasseNom);
        formulaire.add(new JLabel("Niveau :"));
        formulaire.add(champClasseNiveau);
        formulaire.add(new JLabel("Année scolaire :"));
        formulaire.add(champClasseAnnee);
        formulaire.add(btnAjouter);

        panel.add(formulaire, BorderLayout.SOUTH);
        return panel;
    }

    private void ajouterClasse() {
        try {
            adminService.creerClasse(
                    champClasseNom.getText(),
                    champClasseNiveau.getText(),
                    champClasseAnnee.getText()
            );
            champClasseNom.setText("");
            champClasseNiveau.setText("");
            champClasseAnnee.setText("");
            chargerClasses();
            chargerEtudiants();
            UiUtils.afficherInfo(this, "Classe ajoutée avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    // =========================================================================
    // Onglet 2 : Étudiants
    // =========================================================================

    private JPanel creerOngletEtudiants() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        // Filtre par classe en haut
        JPanel panneauFiltre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        comboFiltreClasseEtudiant = new JComboBox<>();
        comboFiltreClasseEtudiant.addActionListener(e -> {
            if (!miseAJourCombosEnCours) {
                chargerEtudiants();
            }
        });
        panneauFiltre.add(new JLabel("Filtrer par classe :"));
        panneauFiltre.add(comboFiltreClasseEtudiant);
        panel.add(panneauFiltre, BorderLayout.NORTH);

        // Tableau des étudiants au centre
        modeleEtudiants = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Matricule", "Nom", "Prénom", "Email", "Classe"}
        );
        tableEtudiants = new JTable(modeleEtudiants);
        tableEtudiants.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableEtudiants.setRowHeight(24);
        tableEtudiants.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                remplirFormulaireEtudiantDepuisSelection();
            }
        });
        panel.add(new JScrollPane(tableEtudiants), BorderLayout.CENTER);

        // Formulaire et boutons en bas
        JPanel panneauBas = new JPanel(new BorderLayout(6, 6));
        panneauBas.setBorder(BorderFactory.createTitledBorder("Gestion de l'étudiant"));

        JPanel champs = new JPanel(new GridLayout(2, 6, 8, 6));
        champEtuMatricule = new JTextField();
        champEtuNom = new JTextField();
        champEtuPrenom = new JTextField();
        champEtuEmail = new JTextField();
        comboEtuClasse = new JComboBox<>();

        champs.add(new JLabel("Matricule :"));
        champs.add(champEtuMatricule);
        champs.add(new JLabel("Nom :"));
        champs.add(champEtuNom);
        champs.add(new JLabel("Prénom :"));
        champs.add(champEtuPrenom);

        champs.add(new JLabel("Email :"));
        champs.add(champEtuEmail);
        champs.add(new JLabel("Classe :"));
        champs.add(comboEtuClasse);
        champs.add(new JLabel(""));
        champs.add(new JLabel(""));

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton btnAjouter = new JButton("Ajouter");
        JButton btnModifier = new JButton("Modifier");
        JButton btnChangerClasse = new JButton("Changer de classe");
        JButton btnSupprimer = new JButton("Supprimer");

        btnAjouter.addActionListener(e -> ajouterEtudiant());
        btnModifier.addActionListener(e -> modifierEtudiant());
        btnChangerClasse.addActionListener(e -> changerClasseEtudiant());
        btnSupprimer.addActionListener(e -> supprimerEtudiant());

        boutons.add(btnAjouter);
        boutons.add(btnModifier);
        boutons.add(btnChangerClasse);
        boutons.add(btnSupprimer);

        panneauBas.add(champs, BorderLayout.CENTER);
        panneauBas.add(boutons, BorderLayout.SOUTH);
        panel.add(panneauBas, BorderLayout.SOUTH);
        return panel;
    }

    private void remplirFormulaireEtudiantDepuisSelection() {
        int ligne = tableEtudiants.getSelectedRow();
        if (ligne < 0) {
            return;
        }
        champEtuMatricule.setText(String.valueOf(modeleEtudiants.getValueAt(ligne, 1)));
        champEtuNom.setText(String.valueOf(modeleEtudiants.getValueAt(ligne, 2)));
        champEtuPrenom.setText(String.valueOf(modeleEtudiants.getValueAt(ligne, 3)));
        Object emailVal = modeleEtudiants.getValueAt(ligne, 4);
        champEtuEmail.setText("-".equals(emailVal) ? "" : String.valueOf(emailVal));

        String classeNom = String.valueOf(modeleEtudiants.getValueAt(ligne, 5));
        for (int i = 0; i < comboEtuClasse.getItemCount(); i++) {
            ChoixItem<Classe> item = comboEtuClasse.getItemAt(i);
            if (item.getValeur() != null && item.getValeur().getNom().equals(classeNom)) {
                comboEtuClasse.setSelectedIndex(i);
                break;
            }
        }
    }

    private void ajouterEtudiant() {
        try {
            Classe classe = recupererClasseSelectionnee(comboEtuClasse);
            adminService.creerEtudiant(
                    champEtuMatricule.getText(),
                    champEtuNom.getText(),
                    champEtuPrenom.getText(),
                    champEtuEmail.getText(),
                    classe.getId()
            );
            viderFormulaireEtudiant();
            chargerEtudiants();
            UiUtils.afficherInfo(this, "Étudiant ajouté avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void modifierEtudiant() {
        Long etudiantId = recupererIdLigneSelectionnee(tableEtudiants, modeleEtudiants, "Veuillez sélectionner un étudiant.");
        if (etudiantId == null) {
            return;
        }
        try {
            Classe classe = recupererClasseSelectionnee(comboEtuClasse);
            adminService.modifierEtudiant(
                    etudiantId,
                    champEtuMatricule.getText(),
                    champEtuNom.getText(),
                    champEtuPrenom.getText(),
                    champEtuEmail.getText(),
                    classe.getId()
            );
            chargerEtudiants();
            UiUtils.afficherInfo(this, "Étudiant modifié avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void changerClasseEtudiant() {
        Long etudiantId = recupererIdLigneSelectionnee(tableEtudiants, modeleEtudiants, "Veuillez sélectionner un étudiant.");
        if (etudiantId == null) {
            return;
        }
        try {
            Classe nouvelleClasse = recupererClasseSelectionnee(comboEtuClasse);
            adminService.changerClasseEtudiant(etudiantId, nouvelleClasse.getId());
            chargerEtudiants();
            UiUtils.afficherInfo(this, "Classe de l'étudiant mise à jour.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void supprimerEtudiant() {
        Long etudiantId = recupererIdLigneSelectionnee(tableEtudiants, modeleEtudiants, "Veuillez sélectionner un étudiant.");
        if (etudiantId == null) {
            return;
        }
        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment supprimer cet étudiant ?",
                "Confirmation de suppression",
                JOptionPane.YES_NO_OPTION
        );
        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            adminService.supprimerEtudiant(etudiantId);
            viderFormulaireEtudiant();
            chargerEtudiants();
            UiUtils.afficherInfo(this, "Étudiant supprimé.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void viderFormulaireEtudiant() {
        champEtuMatricule.setText("");
        champEtuNom.setText("");
        champEtuPrenom.setText("");
        champEtuEmail.setText("");
    }

    // =========================================================================
    // Onglet 3 : Matières
    // =========================================================================

    private JPanel creerOngletMatieres() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleMatieres = UiUtils.creerModeleLectureSeule(new String[]{"ID", "Code", "Nom"});
        tableMatieres = new JTable(modeleMatieres);
        tableMatieres.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableMatieres.setRowHeight(24);
        panel.add(new JScrollPane(tableMatieres), BorderLayout.CENTER);

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        formulaire.setBorder(BorderFactory.createTitledBorder("Ajouter une matière"));

        champMatiereCode = new JTextField(12);
        champMatiereNom = new JTextField(24);
        JButton btnAjouter = new JButton("Ajouter");
        btnAjouter.addActionListener(e -> ajouterMatiere());

        formulaire.add(new JLabel("Code :"));
        formulaire.add(champMatiereCode);
        formulaire.add(new JLabel("Nom :"));
        formulaire.add(champMatiereNom);
        formulaire.add(btnAjouter);

        panel.add(formulaire, BorderLayout.SOUTH);
        return panel;
    }

    private void ajouterMatiere() {
        try {
            adminService.creerMatiere(champMatiereCode.getText(), champMatiereNom.getText());
            champMatiereCode.setText("");
            champMatiereNom.setText("");
            chargerMatieres();
            UiUtils.afficherInfo(this, "Matière ajoutée avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    // =========================================================================
    // Onglet 4 : Utilisateurs
    // =========================================================================

    private JPanel creerOngletUtilisateurs() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleUtilisateurs = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Nom", "Prénom", "Email", "Rôle", "Actif"}
        );
        tableUtilisateurs = new JTable(modeleUtilisateurs);
        tableUtilisateurs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableUtilisateurs.setRowHeight(24);
        panel.add(new JScrollPane(tableUtilisateurs), BorderLayout.CENTER);

        JPanel panneauBas = new JPanel(new BorderLayout(6, 6));
        panneauBas.setBorder(BorderFactory.createTitledBorder("Gestion des comptes utilisateurs"));

        JPanel champs = new JPanel(new GridLayout(2, 6, 8, 6));
        champUserNom = new JTextField();
        champUserPrenom = new JTextField();
        champUserEmail = new JTextField();
        champUserMotDePasse = new JPasswordField();
        comboUserRole = new JComboBox<>(Role.values());

        champs.add(new JLabel("Nom :"));
        champs.add(champUserNom);
        champs.add(new JLabel("Prénom :"));
        champs.add(champUserPrenom);
        champs.add(new JLabel("Email :"));
        champs.add(champUserEmail);

        champs.add(new JLabel("Mot de passe :"));
        champs.add(champUserMotDePasse);
        champs.add(new JLabel("Rôle :"));
        champs.add(comboUserRole);
        champs.add(new JLabel(""));
        champs.add(new JLabel(""));

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton btnCreer = new JButton("Créer");
        JButton btnActiver = new JButton("Activer");
        JButton btnDesactiver = new JButton("Désactiver");

        btnCreer.addActionListener(e -> creerUtilisateur());
        btnActiver.addActionListener(e -> changerEtatUtilisateur(true));
        btnDesactiver.addActionListener(e -> changerEtatUtilisateur(false));

        boutons.add(btnCreer);
        boutons.add(btnActiver);
        boutons.add(btnDesactiver);

        panneauBas.add(champs, BorderLayout.CENTER);
        panneauBas.add(boutons, BorderLayout.SOUTH);
        panel.add(panneauBas, BorderLayout.SOUTH);
        return panel;
    }

    private void creerUtilisateur() {
        try {
            Role role = (Role) comboUserRole.getSelectedItem();
            adminService.creerUtilisateur(
                    champUserNom.getText(),
                    champUserPrenom.getText(),
                    champUserEmail.getText(),
                    new String(champUserMotDePasse.getPassword()),
                    role
            );
            champUserNom.setText("");
            champUserPrenom.setText("");
            champUserEmail.setText("");
            champUserMotDePasse.setText("");
            chargerUtilisateurs();
            UiUtils.afficherInfo(this, "Utilisateur créé avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void changerEtatUtilisateur(boolean activer) {
        Long userId = recupererIdLigneSelectionnee(
                tableUtilisateurs, modeleUtilisateurs, "Veuillez sélectionner un utilisateur.");
        if (userId == null) {
            return;
        }
        try {
            if (activer) {
                adminService.activerUtilisateur(userId);
                UiUtils.afficherInfo(this, "Compte utilisateur activé.");
            } else {
                adminService.desactiverUtilisateur(userId);
                UiUtils.afficherInfo(this, "Compte utilisateur désactivé.");
            }
            chargerUtilisateurs();
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    // =========================================================================
    // Onglet 5 : Affectations
    // =========================================================================

    private JPanel creerOngletAffectations() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleAffectations = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Classe", "Matière", "Enseignant"}
        );
        tableAffectations = new JTable(modeleAffectations);
        tableAffectations.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableAffectations.setRowHeight(24);
        panel.add(new JScrollPane(tableAffectations), BorderLayout.CENTER);

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        formulaire.setBorder(BorderFactory.createTitledBorder("Attribuer / Réattribuer une matière"));

        comboAffClasse = new JComboBox<>();
        comboAffMatiere = new JComboBox<>();
        comboAffEnseignant = new JComboBox<>();

        JButton btnAttribuer = new JButton("Attribuer");
        JButton btnReattribuer = new JButton("Réattribuer");

        btnAttribuer.addActionListener(e -> attribuerMatiere());
        btnReattribuer.addActionListener(e -> reattribuerMatiere());

        formulaire.add(new JLabel("Classe :"));
        formulaire.add(comboAffClasse);
        formulaire.add(new JLabel("Matière :"));
        formulaire.add(comboAffMatiere);
        formulaire.add(new JLabel("Enseignant :"));
        formulaire.add(comboAffEnseignant);
        formulaire.add(btnAttribuer);
        formulaire.add(btnReattribuer);

        panel.add(formulaire, BorderLayout.SOUTH);
        return panel;
    }

    private void attribuerMatiere() {
        try {
            Classe classe = recupererClasseSelectionnee(comboAffClasse);
            ChoixItem<Matiere> matiereItem = comboAffMatiere.getItemAt(comboAffMatiere.getSelectedIndex());
            ChoixItem<Utilisateur> enseignantItem = comboAffEnseignant.getItemAt(comboAffEnseignant.getSelectedIndex());

            if (matiereItem == null || matiereItem.getValeur() == null) {
                UiUtils.afficherErreur(this, "Veuillez choisir une matière.");
                return;
            }
            if (enseignantItem == null || enseignantItem.getValeur() == null) {
                UiUtils.afficherErreur(this, "Veuillez choisir un enseignant.");
                return;
            }

            adminService.attribuerMatiereEnseignant(
                    classe.getId(),
                    matiereItem.getValeur().getId(),
                    enseignantItem.getValeur().getId()
            );
            chargerAffectations();
            UiUtils.afficherInfo(this, "Affectation enregistrée.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    private void reattribuerMatiere() {
        Long affectationId = recupererIdLigneSelectionnee(
                tableAffectations, modeleAffectations, "Veuillez sélectionner une affectation dans le tableau.");
        if (affectationId == null) {
            return;
        }
        try {
            ChoixItem<Utilisateur> enseignantItem = comboAffEnseignant.getItemAt(comboAffEnseignant.getSelectedIndex());
            if (enseignantItem == null || enseignantItem.getValeur() == null) {
                UiUtils.afficherErreur(this, "Veuillez choisir le nouvel enseignant.");
                return;
            }

            adminService.reattribuerMatiere(affectationId, enseignantItem.getValeur().getId());
            chargerAffectations();
            UiUtils.afficherInfo(this, "Affectation réattribuée avec succès.");
        } catch (Exception ex) {
            UiUtils.afficherErreur(this, ex);
        }
    }

    // =========================================================================
    // Onglet 6 : Fiches d'appel
    // =========================================================================

    private JPanel creerOngletFiches() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        modeleFiches = UiUtils.creerModeleLectureSeule(
                new String[]{"ID", "Date", "Heure", "Séance", "Classe", "Matière", "Enseignant", "Statut", "Validée le"}
        );
        tableFiches = new JTable(modeleFiches);
        tableFiches.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableFiches.setRowHeight(24);
        panel.add(new JScrollPane(tableFiches), BorderLayout.CENTER);

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        JButton btnRafraichir = new JButton("Rafraîchir");
        JButton btnConsulter = new JButton("Consulter");
        JButton btnPdf = new JButton("Exporter PDF");
        JButton btnExcel = new JButton("Exporter Excel");

        btnRafraichir.addActionListener(e -> chargerFiches());
        btnConsulter.addActionListener(e -> consulterFicheSelectionnee());
        btnPdf.addActionListener(e -> exporterFicheSelectionnee(true));
        btnExcel.addActionListener(e -> exporterFicheSelectionnee(false));

        boutons.add(btnRafraichir);
        boutons.add(btnConsulter);
        boutons.add(btnPdf);
        boutons.add(btnExcel);

        panel.add(boutons, BorderLayout.SOUTH);
        return panel;
    }

    private void consulterFicheSelectionnee() {
        Long ficheId = recupererIdLigneSelectionnee(
                tableFiches, modeleFiches, "Veuillez sélectionner une fiche d'appel.");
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
        Long ficheId = recupererIdLigneSelectionnee(
                tableFiches, modeleFiches, "Veuillez sélectionner une fiche d'appel.");
        if (ficheId == null) {
            return;
        }
        UiUtils.exporterFiche(this, backend, ficheId, formatPdf);
    }

    // =========================================================================
    // Chargement et rafraîchissement des données
    // =========================================================================

    private void chargerToutesLesDonnees() {
        chargerClasses();
        chargerEtudiants();
        chargerMatieres();
        chargerUtilisateurs();
        chargerAffectations();
        chargerFiches();
    }

    private void chargerClasses() {
        List<Classe> classes = adminService.listerClasses();
        modeleClasses.setRowCount(0);
        nomsClassesParId.clear();

        miseAJourCombosEnCours = true;
        try {
            comboFiltreClasseEtudiant.removeAllItems();
            comboFiltreClasseEtudiant.addItem(new ChoixItem<>(null, "Toutes les classes"));
            comboEtuClasse.removeAllItems();
            comboAffClasse.removeAllItems();

            for (Classe c : classes) {
                modeleClasses.addRow(new Object[]{c.getId(), c.getNom(), c.getNiveau(), c.getAnneeScolaire()});
                nomsClassesParId.put(c.getId(), c.getNom());

                String libelle = c.getNom() + " (" + c.getNiveau() + ")";
                comboFiltreClasseEtudiant.addItem(new ChoixItem<>(c, libelle));
                comboEtuClasse.addItem(new ChoixItem<>(c, libelle));
                comboAffClasse.addItem(new ChoixItem<>(c, libelle));
            }
        } finally {
            miseAJourCombosEnCours = false;
        }
    }

    private void chargerEtudiants() {
        ChoixItem<Classe> filtreItem = comboFiltreClasseEtudiant.getItemAt(
                comboFiltreClasseEtudiant.getSelectedIndex());
        List<Etudiant> etudiants;
        if (filtreItem != null && filtreItem.getValeur() != null) {
            etudiants = adminService.listerEtudiantsParClasse(filtreItem.getValeur().getId());
        } else {
            etudiants = adminService.listerTousEtudiants();
        }

        modeleEtudiants.setRowCount(0);
        for (Etudiant etu : etudiants) {
            String nomClasse = nomsClassesParId.getOrDefault(etu.getClasseId(), "Classe #" + etu.getClasseId());
            modeleEtudiants.addRow(new Object[]{
                    etu.getId(),
                    etu.getMatricule(),
                    etu.getNom(),
                    etu.getPrenom(),
                    UiUtils.texteOuTiret(etu.getEmail()),
                    nomClasse
            });
        }
    }

    private void chargerMatieres() {
        List<Matiere> matieres = adminService.listerMatieres();
        modeleMatieres.setRowCount(0);
        comboAffMatiere.removeAllItems();

        for (Matiere m : matieres) {
            modeleMatieres.addRow(new Object[]{m.getId(), m.getCode(), m.getNom()});
            comboAffMatiere.addItem(new ChoixItem<>(m, m.getCode() + " - " + m.getNom()));
        }
    }

    private void chargerUtilisateurs() {
        List<Utilisateur> utilisateurs = adminService.listerUtilisateurs();
        modeleUtilisateurs.setRowCount(0);
        comboAffEnseignant.removeAllItems();

        for (Utilisateur u : utilisateurs) {
            modeleUtilisateurs.addRow(new Object[]{
                    u.getId(),
                    u.getNom(),
                    u.getPrenom(),
                    u.getEmail(),
                    u.getRole().name(),
                    u.isActif() ? "Oui" : "Non"
            });

            if (u.getRole() == Role.ENSEIGNANT && u.isActif()) {
                comboAffEnseignant.addItem(new ChoixItem<>(u, u.getNomComplet()));
            }
        }
    }

    private void chargerAffectations() {
        List<Affectation> affectations = adminService.listerAffectations();
        modeleAffectations.setRowCount(0);

        for (Affectation aff : affectations) {
            String matiereTexte = aff.getMatiereCode() + " - " + aff.getMatiereNom();
            modeleAffectations.addRow(new Object[]{
                    aff.getId(),
                    aff.getClasseNom(),
                    matiereTexte,
                    aff.getEnseignantNomComplet()
            });
        }
    }

    private void chargerFiches() {
        List<FicheAppel> fiches = backend.getAppelService().listerToutesLesFiches();
        modeleFiches.setRowCount(0);

        for (FicheAppel f : fiches) {
            modeleFiches.addRow(new Object[]{
                    f.getId(),
                    UiUtils.formaterDate(f.getDateAppel()),
                    UiUtils.formaterHeure(f.getHeureAppel()),
                    f.getNumeroSeance(),
                    UiUtils.texteOuTiret(f.getClasseNomSnapshot()),
                    UiUtils.texteOuTiret(f.getMatiereNomSnapshot()),
                    UiUtils.texteOuTiret(f.getEnseignantNomSnapshot()),
                    f.getStatut() != null ? f.getStatut().name() : "-",
                    UiUtils.formaterDateTime(f.getValideeLe())
            });
        }
    }

    // =========================================================================
    // Petits utilitaires de lecture de sélection
    // =========================================================================

    private Classe recupererClasseSelectionnee(JComboBox<ChoixItem<Classe>> combo) {
        ChoixItem<Classe> item = combo.getItemAt(combo.getSelectedIndex());
        if (item == null || item.getValeur() == null) {
            throw new IllegalStateException("Veuillez sélectionner une classe.");
        }
        return item.getValeur();
    }

    private Long recupererIdLigneSelectionnee(JTable table, DefaultTableModel modele, String messageErreur) {
        int ligne = table.getSelectedRow();
        if (ligne < 0) {
            UiUtils.afficherErreur(this, messageErreur);
            return null;
        }
        return ((Number) modele.getValueAt(ligne, 0)).longValue();
    }
}
