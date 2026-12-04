package fr.seatech.pathfinding.ui;

import fr.seatech.pathfinding.algo.CAStar;
import fr.seatech.pathfinding.algo.CBFS;
import fr.seatech.pathfinding.algo.CDijkstra;
import fr.seatech.pathfinding.algo.CResultatRecherche;
import fr.seatech.pathfinding.algo.IAlgorithmeRecherche;
import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.ETypeCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.model.EEtatPersonnage;
import fr.seatech.pathfinding.multiagent.CPlanificateurMultiAgents;
import fr.seatech.pathfinding.simulation.CBilanPlanification;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.CConflit;
import fr.seatech.pathfinding.simulation.CSimulation;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Contenu de la fenêtre principale : la grille au centre, le panneau de
 * résultats sur le côté, les menus et les commandes (choix de l'algorithme,
 * lancement, pause...).
 */
public class CFenetrePrincipale extends BorderPane {

    /** Délai entre l'affichage de deux cases explorées, en millisecondes. */
    private static final double DELAI_ANIMATION_MS = 15;

    /** Délai par défaut entre deux pas de simulation, en millisecondes. */
    private static final long DELAI_SIMULATION_MS = 250;

    /** Outils d'édition du plateau à la souris. */
    private enum EOutilEdition {
        /** Pas d'édition. */
        AUCUN("Aucun"),
        /** Pose des obstacles (clic ou glisser). */
        OBSTACLE("Obstacle"),
        /** Pose du terrain difficile (clic ou glisser). */
        TERRAIN_DIFFICILE("Terrain difficile"),
        /** Remet des cases libres (clic ou glisser). */
        CASE_LIBRE("Case libre (gomme)"),
        /** Déplace la case de départ de la recherche simple. */
        DEPART("Départ du calcul"),
        /** Déplace la case d'arrivée de la recherche simple. */
        ARRIVEE("Arrivée du calcul"),
        /** Ajoute un personnage : un clic pour son départ, un clic pour son but. */
        PERSONNAGE("Ajouter un personnage"),
        /** Retire le personnage cliqué (sur son départ, sa position ou son but). */
        RETIRER_PERSONNAGE("Retirer un personnage");

        private final String libelle;

        EOutilEdition(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() {
            return libelle;
        }
    }

    /** Plateaux fournis dans {@code maps/} : nom affiché et chemin de la ressource. */
    private static final String[][] PLATEAUX_PREDEFINIS = {
            {"Labyrinthe", "/maps/labyrinthe.txt"},
            {"Couloir étroit", "/maps/couloir.txt"},
            {"Terrains variés", "/maps/terrains.txt"},
            {"Plateau ouvert", "/maps/ouvert.txt"},
    };

    /** Approches de planification multi-agents proposées. */
    private static final String APPROCHE_INDEPENDANTE = "Indépendante";
    private static final String APPROCHE_COORDONNEE = "Coordonnée (OR-Tools)";

    private CPlateau plateau;
    private CCase depart;
    private CCase arrivee;

    private CGrillePanel grillePanel;
    private CResultatsPanel resultatsPanel;
    private MenuBar menuBar;
    private ComboBox<IAlgorithmeRecherche> choixAlgorithme;
    private Button boutonCalculer;
    private Button boutonEffacer;
    private Spinner<Integer> choixHorizon;
    private Timeline animation;

    private Button boutonComparer;
    private ComboBox<EOutilEdition> choixOutil;
    private ComboBox<String> choixApproche;
    private Button boutonPlanifier;
    private Button boutonLancer;
    private Button boutonPause;
    private Button boutonReprendre;
    private Button boutonPasAPas;
    private Button boutonReinitialiser;
    private Slider choixVitesse;

    private final List<CPersonnage> personnages = new ArrayList<>();
    private CCase departPersonnageEnCours;
    private CSimulation simulation;

    /** Crée le contenu de la fenêtre principale. */
    public CFenetrePrincipale() {
        getStyleClass().add("app-root");
        getStylesheets().add(CFenetrePrincipale.class.getResource("/styles/neumorphism.css").toExternalForm());
        plateau = creerPlateauDemo();
        depart = plateau.getCase(0, 0);
        arrivee = plateau.getCase(plateau.getNbLignes() - 1, plateau.getNbColonnes() - 1);
        initialiserComposants();
        creerMenus();
        ToolBar barreOutils = creerBarreOutils();
        ToolBar barreSimulation = creerBarreSimulation();
        barreOutils.getItems().addAll(new Label("Édition :"), choixOutil);
        appliquerReliefs(barreOutils);
        appliquerReliefs(barreSimulation);
        setTop(new VBox(menuBar, barreOutils, barreSimulation));
        ajouterScenarioDemo();
        mettreAJourCommandesSimulation();
    }

    /** Crée et place les panneaux. */
    private void initialiserComposants() {
        grillePanel = new CGrillePanel(plateau);
        grillePanel.getStyleClass().add("board-canvas");
        grillePanel.setDepart(depart);
        grillePanel.setArrivee(arrivee);
        grillePanel.setEcouteurCase(this::surCaseCliquee);
        resultatsPanel = new CResultatsPanel();
        StackPane cadreGrille = new StackPane(grillePanel);
        cadreGrille.getStyleClass().add("board-card");
        cadreGrille.setPadding(new Insets(16));
        CStyleNeumorphique.appliquerRelief(cadreGrille, 20, 8);
        setCenter(cadreGrille);
        BorderPane.setMargin(cadreGrille, new Insets(24));
        ScrollPane defilementResultats = new ScrollPane(resultatsPanel);
        defilementResultats.setFitToWidth(true);
        defilementResultats.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilementResultats.getStyleClass().add("resultats-cadre");
        CStyleNeumorphique.appliquerRelief(defilementResultats, 18, 7);
        defilementResultats.setMinWidth(395);
        defilementResultats.setPrefWidth(395);
        setRight(defilementResultats);
        BorderPane.setMargin(defilementResultats, new Insets(24, 24, 24, 0));
    }

    /**
     * Met en relief (thème neumorphique) les boutons, listes et champs
     * d'une barre d'outils.
     *
     * @param barre la barre d'outils
     */
    private static void appliquerReliefs(ToolBar barre) {
        for (javafx.scene.Node element : barre.getItems()) {
            if (element instanceof javafx.scene.control.ButtonBase bouton) {
                CStyleNeumorphique.appliquerBouton(bouton);
            } else if (!(element instanceof Label)) {
                CStyleNeumorphique.appliquerRelief(element, 8, 3);
            }
        }
    }

    /** Crée la barre de menus. */
    private void creerMenus() {
        Menu menuFichier = new Menu("Fichier");
        MenuItem itemDemo = new MenuItem("Plateau de démonstration");
        itemDemo.setOnAction(e -> changerPlateau(creerPlateauDemo(), true));
        MenuItem itemVide = new MenuItem("Plateau vide");
        itemVide.setOnAction(e -> changerPlateau(new CPlateau(plateau.getNbLignes(), plateau.getNbColonnes()), false));
        Menu menuPredefinis = new Menu("Plateaux prédéfinis");
        for (String[] carte : PLATEAUX_PREDEFINIS) {
            MenuItem item = new MenuItem(carte[0]);
            item.setOnAction(e -> chargerPlateauPredefini(carte[1]));
            menuPredefinis.getItems().add(item);
        }
        MenuItem itemOuvrir = new MenuItem("Ouvrir un plateau...");
        itemOuvrir.setOnAction(e -> ouvrirPlateau());
        MenuItem itemEnregistrer = new MenuItem("Enregistrer le plateau...");
        itemEnregistrer.setOnAction(e -> enregistrerPlateau());
        MenuItem itemQuitter = new MenuItem("Quitter");
        itemQuitter.setOnAction(e -> Platform.exit());
        menuFichier.getItems().addAll(itemDemo, itemVide, menuPredefinis, new SeparatorMenuItem(),
                itemOuvrir, itemEnregistrer, new SeparatorMenuItem(), itemQuitter);

        Menu menuAlgorithme = new Menu("Algorithme");
        MenuItem itemCalculer = new MenuItem("Calculer le chemin");
        itemCalculer.setOnAction(e -> lancerRecherche());
        MenuItem itemComparer = new MenuItem("Comparer les algorithmes");
        itemComparer.setOnAction(e -> lancerComparaison());
        MenuItem itemEffacer = new MenuItem("Effacer le résultat");
        itemEffacer.setOnAction(e -> effacerRecherche());
        menuAlgorithme.getItems().addAll(itemCalculer, itemComparer, itemEffacer);

        Menu menuSimulation = new Menu("Simulation");
        MenuItem itemPlanifierIndependant = new MenuItem("Planifier (indépendante)");
        itemPlanifierIndependant.setOnAction(e -> lancerPlanification(APPROCHE_INDEPENDANTE));
        MenuItem itemPlanifierCoordonne = new MenuItem("Planifier (coordonnée, OR-Tools)");
        itemPlanifierCoordonne.setOnAction(e -> lancerPlanification(APPROCHE_COORDONNEE));
        MenuItem itemLancer = new MenuItem("Lancer");
        itemLancer.setOnAction(e -> lancerSimulation());
        MenuItem itemPause = new MenuItem("Pause");
        itemPause.setOnAction(e -> mettreEnPause());
        MenuItem itemReprendre = new MenuItem("Reprendre");
        itemReprendre.setOnAction(e -> reprendreSimulation());
        MenuItem itemPas = new MenuItem("Pas à pas");
        itemPas.setOnAction(e -> avancerDUnPas());
        MenuItem itemReinitialiser = new MenuItem("Réinitialiser");
        itemReinitialiser.setOnAction(e -> reinitialiserSimulation());
        MenuItem itemScenario = new MenuItem("Personnages de démonstration");
        itemScenario.setOnAction(e -> {
            retirerTousLesPersonnages();
            ajouterScenarioDemo();
        });
        MenuItem itemRetirerTous = new MenuItem("Retirer tous les personnages");
        itemRetirerTous.setOnAction(e -> retirerTousLesPersonnages());
        menuSimulation.getItems().addAll(itemPlanifierIndependant, itemPlanifierCoordonne,
                new SeparatorMenuItem(), itemLancer, itemPause, itemReprendre, itemPas, itemReinitialiser,
                new SeparatorMenuItem(), itemScenario, itemRetirerTous);

        menuBar = new MenuBar(menuFichier, menuAlgorithme, menuSimulation);
        menuBar.getStyleClass().add("app-menu");
    }

    /**
     * Crée la barre d'outils : choix de l'algorithme et boutons de calcul.
     *
     * @return la barre d'outils
     */
    private ToolBar creerBarreOutils() {
        choixAlgorithme = new ComboBox<>();
        choixAlgorithme.getItems().addAll(new CBFS(), new CDijkstra(), new CAStar());
        choixAlgorithme.setCellFactory(liste -> new CelluleAlgorithme());
        choixAlgorithme.setButtonCell(new CelluleAlgorithme());
        choixAlgorithme.getSelectionModel().selectFirst();

        boutonCalculer = new Button("Calculer");
        boutonCalculer.setOnAction(e -> lancerRecherche());

        boutonEffacer = new Button("Effacer");
        boutonEffacer.setOnAction(e -> effacerRecherche());

        boutonComparer = new Button("Comparer");
        boutonComparer.setOnAction(e -> lancerComparaison());
        boutonComparer.getStyleClass().add("button-secondary");

        choixHorizon = new Spinner<>();
        choixHorizon.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 200, 80));

        ToolBar barre = new ToolBar(new Label("Algorithme :"), choixAlgorithme, boutonCalculer, boutonComparer,
                boutonEffacer, new Label("Horizon :"), choixHorizon);
        barre.getStyleClass().add("app-toolbar");
        boutonCalculer.getStyleClass().add("button-primary");
        boutonEffacer.getStyleClass().add("button-secondary");
        return barre;
    }

    /**
     * Lance l'algorithme choisi dans un thread séparé pour ne pas figer
     * l'interface, puis anime le résultat.
     */
    private void lancerRecherche() {
        IAlgorithmeRecherche algorithme = choixAlgorithme.getValue();
        if (algorithme == null) {
            return;
        }
        arreterAnimation();
        grillePanel.effacerRecherche();
        resultatsPanel.afficherMessage("Calcul en cours...");
        setCommandesActives(false);

        Task<CResultatRecherche> tache = new Task<>() {
            @Override
            protected CResultatRecherche call() {
                return algorithme.rechercher(plateau, depart, arrivee);
            }
        };
        // setOnSucceeded et setOnFailed sont exécutés dans le thread JavaFX
        tache.setOnSucceeded(e -> animerResultat(tache.getValue()));
        tache.setOnFailed(e -> {
            resultatsPanel.afficherMessage("Erreur : " + tache.getException().getMessage());
            setCommandesActives(true);
        });

        Thread thread = new Thread(tache, "recherche-" + algorithme.getNom());
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Affiche les cases explorées une par une, puis le chemin et les métriques.
     *
     * @param resultat le résultat de la recherche
     */
    private void animerResultat(CResultatRecherche resultat) {
        int nbExplorees = resultat.getNbCasesExplorees();
        int[] compteur = {0};

        animation = new Timeline(new KeyFrame(Duration.millis(DELAI_ANIMATION_MS), e -> {
            compteur[0]++;
            grillePanel.afficherExploration(resultat.getCasesExplorees(), compteur[0]);
        }));
        animation.setCycleCount(Math.max(nbExplorees, 1));
        animation.setOnFinished(e -> {
            grillePanel.afficherChemin(resultat.getChemin());
            resultatsPanel.afficherResultat(resultat);
            setCommandesActives(true);
        });
        animation.play();
    }

    /** Efface le résultat affiché sur la grille et dans le panneau. */
    private void effacerRecherche() {
        arreterAnimation();
        grillePanel.effacerRecherche();
        resultatsPanel.effacer();
        setCommandesActives(true);
    }

    /** Arrête l'animation en cours, s'il y en a une. */
    private void arreterAnimation() {
        if (animation != null && animation.getStatus() == Animation.Status.RUNNING) {
            animation.stop();
        }
    }

    /** Active ou désactive les commandes pendant un calcul. */
    private void setCommandesActives(boolean actives) {
        boutonCalculer.setDisable(!actives);
        choixAlgorithme.setDisable(!actives);
        choixHorizon.setDisable(!actives);
        if (boutonComparer != null) {
            boutonComparer.setDisable(!actives);
            boutonPlanifier.setDisable(!actives);
        }
    }

    /** @return {@code true} si un calcul (recherche, comparaison, planification) est en cours */
    private boolean calculEnCours() {
        return boutonCalculer.isDisabled();
    }

    // ------------------------------------------------------------------
    // Comparaison des algorithmes
    // ------------------------------------------------------------------

    /**
     * Lance successivement les trois algorithmes sur le même départ et la
     * même arrivée, puis remplit le tableau de comparaison.
     */
    private void lancerComparaison() {
        arreterAnimation();
        grillePanel.effacerRecherche();
        resultatsPanel.afficherMessage("Comparaison en cours...");
        setCommandesActives(false);

        List<IAlgorithmeRecherche> algorithmes = new ArrayList<>(choixAlgorithme.getItems());
        Task<List<CResultatRecherche>> tache = new Task<>() {
            @Override
            protected List<CResultatRecherche> call() {
                List<CResultatRecherche> resultats = new ArrayList<>();
                for (IAlgorithmeRecherche algorithme : algorithmes) {
                    resultats.add(algorithme.rechercher(plateau, depart, arrivee));
                }
                return resultats;
            }
        };
        tache.setOnSucceeded(e -> {
            List<CResultatRecherche> resultats = tache.getValue();
            for (CResultatRecherche resultat : resultats) {
                resultatsPanel.ajouterComparaison(resultat);
            }
            CResultatRecherche choisi = resultats.get(algorithmes.indexOf(choixAlgorithme.getValue()));
            grillePanel.afficherChemin(choisi.getChemin());
            resultatsPanel.afficherResultat(choisi);
            setCommandesActives(true);
        });
        tache.setOnFailed(e -> {
            resultatsPanel.afficherMessage("Erreur : " + tache.getException().getMessage());
            setCommandesActives(true);
        });
        Thread thread = new Thread(tache, "comparaison");
        thread.setDaemon(true);
        thread.start();
    }

    // ------------------------------------------------------------------
    // Édition du plateau à la souris
    // ------------------------------------------------------------------

    /**
     * Applique l'outil d'édition choisi à la case cliquée.
     *
     * @param c       la case cliquée
     * @param glisser {@code true} si la case est atteinte en faisant glisser la souris
     */
    private void surCaseCliquee(CCase c, boolean glisser) {
        EOutilEdition outil = choixOutil.getValue();
        if (outil == null || outil == EOutilEdition.AUCUN || calculEnCours()) {
            return;
        }
        if (simulation != null && simulation.estEnCours()) {
            resultatsPanel.afficherMessage("Mettez la simulation en pause ou réinitialisez-la avant d'éditer.");
            return;
        }
        switch (outil) {
            case OBSTACLE -> peindre(c, ETypeCase.OBSTACLE);
            case TERRAIN_DIFFICILE -> peindre(c, ETypeCase.COUT_ELEVE);
            case CASE_LIBRE -> peindre(c, ETypeCase.LIBRE);
            case DEPART -> {
                if (!glisser && c.estTraversable()) {
                    depart = c;
                    grillePanel.setDepart(c);
                    effacerRecherche();
                }
            }
            case ARRIVEE -> {
                if (!glisser && c.estTraversable()) {
                    arrivee = c;
                    grillePanel.setArrivee(c);
                    effacerRecherche();
                }
            }
            case PERSONNAGE -> {
                if (!glisser) {
                    placerPersonnage(c);
                }
            }
            case RETIRER_PERSONNAGE -> {
                if (!glisser) {
                    retirerPersonnage(c);
                }
            }
            default -> {
            }
        }
    }

    /**
     * Change le type d'une case. Les cases de départ et d'arrivée (du calcul
     * ou des personnages) ne peuvent pas devenir des obstacles.
     */
    private void peindre(CCase c, ETypeCase type) {
        if (c.getType() == type) {
            return;
        }
        if (type == ETypeCase.OBSTACLE && estCaseReservee(c)) {
            return;
        }
        c.setType(type);
        arreterAnimation();
        grillePanel.effacerRecherche();
        resultatsPanel.effacer();
        resultatsPanel.effacerComparaisons();
        invaliderPlanification();
    }

    /** @return {@code true} si la case sert de départ ou d'arrivée à un calcul ou à un personnage */
    private boolean estCaseReservee(CCase c) {
        if (c.equals(depart) || c.equals(arrivee) || c.equals(departPersonnageEnCours)) {
            return true;
        }
        for (CPersonnage p : personnages) {
            if (c.equals(p.getDepart()) || c.equals(p.getBut())) {
                return true;
            }
        }
        return false;
    }

    /** Premier clic : départ du nouveau personnage ; second clic : son but. */
    private void placerPersonnage(CCase c) {
        if (!c.estTraversable()) {
            resultatsPanel.afficherMessage("Choisissez une case traversable.");
            return;
        }
        if (departPersonnageEnCours == null) {
            for (CPersonnage p : personnages) {
                if (c.equals(p.getDepart())) {
                    resultatsPanel.afficherMessage("Un personnage part déjà de cette case.");
                    return;
                }
            }
            departPersonnageEnCours = c;
            resultatsPanel.afficherMessage("Cliquez maintenant sur le but du personnage.");
            return;
        }
        int id = 1;
        for (CPersonnage p : personnages) {
            id = Math.max(id, p.getId() + 1);
        }
        personnages.add(new CPersonnage(id, "P" + id, departPersonnageEnCours, c, 1));
        departPersonnageEnCours = null;
        resultatsPanel.afficherMessage("Personnage P" + id + " ajouté.");
        invaliderPlanification();
    }

    /** Retire le personnage dont le départ, la position ou le but est la case cliquée. */
    private void retirerPersonnage(CCase c) {
        boolean retire = personnages.removeIf(p -> c.equals(p.getDepart()) || c.equals(p.getPosition())
                || c.equals(p.getBut()));
        if (retire) {
            invaliderPlanification();
        }
    }

    /** Retire tous les personnages. */
    private void retirerTousLesPersonnages() {
        personnages.clear();
        departPersonnageEnCours = null;
        invaliderPlanification();
    }

    /**
     * Remplace le plateau courant.
     *
     * @param nouveau          le nouveau plateau
     * @param avecPersonnages  {@code true} pour placer les personnages de démonstration
     */
    private void changerPlateau(CPlateau nouveau, boolean avecPersonnages) {
        arreterAnimation();
        plateau = nouveau;
        depart = premiereCaseTraversable(false);
        arrivee = premiereCaseTraversable(true);
        grillePanel.setPlateau(plateau);
        grillePanel.setDepart(depart);
        grillePanel.setArrivee(arrivee);
        resultatsPanel.effacer();
        resultatsPanel.effacerComparaisons();
        retirerTousLesPersonnages();
        if (avecPersonnages) {
            ajouterScenarioDemo();
        }
        setCommandesActives(true);
    }

    /**
     * Cherche une case traversable en partant d'un coin du plateau.
     *
     * @param depuisLaFin {@code true} pour partir du coin bas droit, sinon du coin haut gauche
     * @return la première case traversable trouvée (le coin lui-même si aucune)
     */
    private CCase premiereCaseTraversable(boolean depuisLaFin) {
        int nb = plateau.getNbLignes() * plateau.getNbColonnes();
        for (int i = 0; i < nb; i++) {
            int indice = depuisLaFin ? nb - 1 - i : i;
            CCase c = plateau.getCase(indice / plateau.getNbColonnes(), indice % plateau.getNbColonnes());
            if (c.estTraversable()) {
                return c;
            }
        }
        return depuisLaFin ? plateau.getCase(plateau.getNbLignes() - 1, plateau.getNbColonnes() - 1)
                : plateau.getCase(0, 0);
    }

    /**
     * Cherche la case traversable la plus proche (distance de Manhattan
     * croissante) d'une position donnée.
     *
     * @param ligne   ligne visée
     * @param colonne colonne visée
     * @return la case trouvée, ou {@code null} si le plateau n'en a aucune
     */
    private CCase caseTraversableProche(int ligne, int colonne) {
        int distanceMax = plateau.getNbLignes() + plateau.getNbColonnes();
        for (int d = 0; d <= distanceMax; d++) {
            for (int dl = -d; dl <= d; dl++) {
                int dc = d - Math.abs(dl);
                for (int signe : new int[]{1, -1}) {
                    int l = ligne + dl;
                    int c = colonne + signe * dc;
                    if (plateau.estDansPlateau(l, c) && plateau.getCase(l, c).estTraversable()) {
                        return plateau.getCase(l, c);
                    }
                }
            }
        }
        return null;
    }

    /** Charge un plateau fourni avec l'application. */
    private void chargerPlateauPredefini(String ressource) {
        try {
            changerPlateau(CPlateau.chargerDepuisRessource(ressource), true);
        } catch (IllegalArgumentException ex) {
            resultatsPanel.afficherMessage("Erreur : " + ex.getMessage());
        }
    }

    /** Ouvre un plateau enregistré dans un fichier texte. */
    private void ouvrirPlateau() {
        FileChooser choix = creerSelecteurFichier("Ouvrir un plateau");
        File fichier = choix.showOpenDialog(getScene().getWindow());
        if (fichier == null) {
            return;
        }
        try {
            changerPlateau(CPlateau.chargerDepuisFichier(fichier.toPath()), true);
            resultatsPanel.afficherMessage("Plateau « " + fichier.getName() + " » chargé.");
        } catch (IllegalArgumentException ex) {
            resultatsPanel.afficherMessage("Erreur : " + ex.getMessage());
        }
    }

    /** Enregistre le plateau courant (sans les personnages) dans un fichier texte. */
    private void enregistrerPlateau() {
        FileChooser choix = creerSelecteurFichier("Enregistrer le plateau");
        choix.setInitialFileName("plateau.txt");
        File fichier = choix.showSaveDialog(getScene().getWindow());
        if (fichier == null) {
            return;
        }
        try {
            plateau.enregistrer(fichier.toPath());
            resultatsPanel.afficherMessage("Plateau enregistré dans « " + fichier.getName() + " ».");
        } catch (IOException ex) {
            resultatsPanel.afficherMessage("Erreur d'enregistrement : " + ex.getMessage());
        }
    }

    /** @return un sélecteur limité aux fichiers texte */
    private static FileChooser creerSelecteurFichier(String titre) {
        FileChooser choix = new FileChooser();
        choix.setTitle(titre);
        choix.getExtensionFilters().add(new FileChooser.ExtensionFilter("Plateaux (*.txt)", "*.txt"));
        return choix;
    }

    /**
     * Place jusqu'à trois personnages dont les chemins indépendants se gênent
     * (deux d'entre eux se croisent en bas du plateau). Les positions sont
     * décalées vers la case traversable la plus proche si besoin.
     */
    private void ajouterScenarioDemo() {
        int derniereLigne = plateau.getNbLignes() - 1;
        int derniereColonne = plateau.getNbColonnes() - 1;
        int ligneBas = Math.max(0, derniereLigne - 1);
        int[][] couples = {
                {ligneBas, 1, ligneBas, derniereColonne - 1},
                {ligneBas, derniereColonne - 1, ligneBas, 1},
                {2, derniereColonne / 2, derniereLigne, 4},
        };
        for (int[] couple : couples) {
            CCase dep = caseTraversableProche(couple[0], couple[1]);
            CCase but = caseTraversableProche(couple[2], couple[3]);
            boolean departLibre = true;
            for (CPersonnage p : personnages) {
                departLibre &= !p.getDepart().equals(dep) && !p.getBut().equals(but);
            }
            if (dep != null && but != null && !dep.equals(but) && departLibre) {
                int id = personnages.size() + 1;
                personnages.add(new CPersonnage(id, "P" + id, dep, but, 1));
            }
        }
        invaliderPlanification();
    }

    // ------------------------------------------------------------------
    // Planification multi-agents et simulation
    // ------------------------------------------------------------------

    /**
     * Crée la barre d'outils de la simulation, ainsi que la liste des
     * outils d'édition (placée ensuite dans la première barre).
     *
     * @return la barre d'outils
     */
    private ToolBar creerBarreSimulation() {
        choixOutil = new ComboBox<>();
        choixOutil.getItems().addAll(EOutilEdition.values());
        choixOutil.getSelectionModel().select(EOutilEdition.OBSTACLE);
        choixOutil.setOnAction(e -> departPersonnageEnCours = null);

        choixApproche = new ComboBox<>();
        choixApproche.getItems().addAll(APPROCHE_INDEPENDANTE, APPROCHE_COORDONNEE);
        choixApproche.getSelectionModel().selectFirst();

        boutonPlanifier = new Button("Planifier");
        boutonPlanifier.setOnAction(e -> lancerPlanification(choixApproche.getValue()));
        boutonPlanifier.getStyleClass().add("button-primary");

        boutonLancer = new Button("Lancer");
        boutonLancer.setOnAction(e -> lancerSimulation());
        boutonPause = new Button("Pause");
        boutonPause.setOnAction(e -> mettreEnPause());
        boutonReprendre = new Button("Reprendre");
        boutonReprendre.setOnAction(e -> reprendreSimulation());
        boutonPasAPas = new Button("Pas à pas");
        boutonPasAPas.setOnAction(e -> avancerDUnPas());
        boutonReinitialiser = new Button("Réinitialiser");
        boutonReinitialiser.setOnAction(e -> reinitialiserSimulation());
        for (Button b : List.of(boutonLancer, boutonPause, boutonReprendre, boutonPasAPas, boutonReinitialiser)) {
            b.getStyleClass().add("button-secondary");
        }

        choixVitesse = new Slider(30, 800, DELAI_SIMULATION_MS);
        choixVitesse.setPrefWidth(110);
        choixVitesse.valueProperty().addListener((obs, ancien, nouveau) -> {
            if (simulation != null) {
                simulation.setDelaiMs(nouveau.longValue());
            }
        });

        ToolBar barre = new ToolBar(new Label("Approche :"), choixApproche, boutonPlanifier,
                boutonLancer, boutonPause, boutonReprendre, boutonPasAPas, boutonReinitialiser,
                new Label("Délai (ms) :"), choixVitesse);
        barre.getStyleClass().add("app-toolbar");
        return barre;
    }

    /**
     * Calcule les trajectoires des personnages avec l'approche choisie, dans
     * un thread séparé, puis prépare une nouvelle simulation.
     *
     * @param approche {@link #APPROCHE_INDEPENDANTE} ou {@link #APPROCHE_COORDONNEE}
     */
    private void lancerPlanification(String approche) {
        if (personnages.isEmpty()) {
            resultatsPanel.afficherMessage("Ajoutez des personnages (outil « Ajouter un personnage »).");
            return;
        }
        if (calculEnCours()) {
            return;
        }
        arreterAnimation();
        invaliderPlanification();
        grillePanel.effacerRecherche();
        resultatsPanel.afficherMessage("Planification " + approche.toLowerCase() + " en cours...");
        setCommandesActives(false);

        IAlgorithmeRecherche algorithme = choixAlgorithme.getValue();
        int horizon = choixHorizon.getValue();
        List<CPersonnage> aPlanifier = new ArrayList<>(personnages);
        long[] dureeCalculNs = {0};
        Task<Map<CPersonnage, CTrajectoire>> tache = new Task<>() {
            @Override
            protected Map<CPersonnage, CTrajectoire> call() {
                CPlanificateurMultiAgents planificateur = new CPlanificateurMultiAgents(plateau);
                long debut = System.nanoTime();
                Map<CPersonnage, CTrajectoire> resultat = APPROCHE_COORDONNEE.equals(approche)
                        ? planificateur.planifierCoordonne(aPlanifier, horizon)
                        : planificateur.planifierIndependant(aPlanifier, algorithme);
                dureeCalculNs[0] = System.nanoTime() - debut;
                return resultat;
            }
        };
        tache.setOnSucceeded(e -> {
            setCommandesActives(true);
            if (tache.getValue() == null) {
                resultatsPanel.afficherMessage("Aucune solution pour cet horizon (" + horizon + " pas).");
                mettreAJourCommandesSimulation();
                return;
            }
            terminerPlanification(approche, dureeCalculNs[0] / 1_000_000.0);
        });
        tache.setOnFailed(e -> {
            setCommandesActives(true);
            resultatsPanel.afficherMessage("Erreur de planification : " + tache.getException().getMessage());
            mettreAJourCommandesSimulation();
        });
        Thread thread = new Thread(tache, "planification-" + approche);
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Affiche les trajectoires obtenues, remplit le tableau de comparaison
     * multi-agents et crée la simulation correspondante.
     */
    private void terminerPlanification(String approche, double tempsCalculMs) {
        Map<CPersonnage, CTrajectoire> trajectoires = new LinkedHashMap<>();
        for (CPersonnage p : personnages) {
            CTrajectoire t = p.getTrajectoire();
            trajectoires.put(p, t == null ? new CTrajectoire() : t);
        }
        CBilanPlanification bilan = CBilanPlanification.calculer(personnages);
        resultatsPanel.ajouterComparaisonMultiAgents(new CResultatsPanel.CLigneMultiAgents(
                approche, bilan.coutTotal(), bilan.duree(), tempsCalculMs, bilan.nbConflits()));
        grillePanel.afficherCheminsMultiAgents(trajectoires);

        simulation = new CSimulation(plateau, personnages, (long) choixVitesse.getValue());
        simulation.setEcouteur(new CSimulation.IEcouteurSimulation() {
            @Override
            public void pasEffectue(int temps, List<CConflit> conflits) {
                Platform.runLater(() -> afficherPas(conflits));
            }

            @Override
            public void simulationTerminee() {
                Platform.runLater(() -> afficherFinSimulation());
            }
        });
        resultatsPanel.viderJournal();
        for (CPersonnage p : personnages) {
            resultatsPanel.ajouterAuJournal(descriptionTrajectoire(p));
        }
        resultatsPanel.afficherMessage("Trajectoires calculées (" + approche.toLowerCase() + ") : "
                + bilan.nbConflits() + " conflit(s) prévu(s). Lancez la simulation.");
        afficherEtatSimulation();
        grillePanel.afficherPersonnages(personnages);
        mettreAJourCommandesSimulation();
    }

    /**
     * @param p un personnage planifié
     * @return son coût et son instant d'arrivée, ou « bloqué » s'il n'a pas de trajectoire
     */
    private static String descriptionTrajectoire(CPersonnage p) {
        if (p.getTrajectoire() == null || p.getTrajectoire().estVide()
                || !p.getTrajectoire().getCases().get(p.getTrajectoire().getLongueur() - 1).equals(p.getBut())) {
            return p.getNom() + " : aucune trajectoire (bloqué)";
        }
        int arrivee = CBilanPlanification.tempsArrivee(p);
        return p.getNom() + " : coût " + CBilanPlanification.coutJusquA(p.getTrajectoire(), arrivee)
                + ", arrivée à t=" + arrivee;
    }

    /** Démarre (ou relance depuis le début si elle est finie) la simulation. */
    private void lancerSimulation() {
        if (simulation == null) {
            resultatsPanel.afficherMessage("Planifiez d'abord les trajectoires.");
            return;
        }
        if (simulation.estTerminee()) {
            reinitialiserSimulation();
        }
        simulation.demarrer();
        mettreAJourCommandesSimulation();
    }

    /** Met la simulation en pause. */
    private void mettreEnPause() {
        if (simulation != null && simulation.estEnCours()) {
            simulation.pause();
            afficherEtatSimulation();
            mettreAJourCommandesSimulation();
        }
    }

    /** Reprend la simulation après une pause. */
    private void reprendreSimulation() {
        if (simulation != null && simulation.estEnCours()) {
            simulation.reprendre();
            afficherEtatSimulation();
            mettreAJourCommandesSimulation();
        }
    }

    /** Fait avancer la simulation d'un seul pas (elle doit être arrêtée ou en pause). */
    private void avancerDUnPas() {
        if (simulation == null) {
            resultatsPanel.afficherMessage("Planifiez d'abord les trajectoires.");
            return;
        }
        if (simulation.estEnCours() && !simulation.estEnPause()) {
            return;
        }
        simulation.pasSuivant();
    }

    /** Replace les personnages au départ, à l'instant 0. */
    private void reinitialiserSimulation() {
        if (simulation == null) {
            return;
        }
        simulation.reinitialiser();
        resultatsPanel.viderJournal();
        grillePanel.afficherConflits(List.of());
        grillePanel.afficherPersonnages(personnages);
        afficherEtatSimulation();
        mettreAJourCommandesSimulation();
    }

    /**
     * Arrête la simulation et oublie les trajectoires : appelé dès que le
     * plateau ou la liste des personnages change.
     */
    private void invaliderPlanification() {
        if (simulation != null) {
            simulation.arreter();
            simulation = null;
        }
        for (CPersonnage p : personnages) {
            p.setTrajectoire(null);
            p.setPosition(p.getDepart());
            p.setEtat(EEtatPersonnage.EN_ATTENTE);
        }
        grillePanel.afficherCheminsMultiAgents(Map.of());
        grillePanel.afficherConflits(List.of());
        grillePanel.afficherPersonnages(personnages);
        resultatsPanel.viderJournal();
        afficherEtatSimulation();
        if (boutonLancer != null) {
            mettreAJourCommandesSimulation();
        }
    }

    /** Met à jour la grille et le panneau après un pas de simulation. */
    private void afficherPas(List<CConflit> conflits) {
        grillePanel.afficherPersonnages(personnages);
        grillePanel.afficherConflits(conflits);
        for (CConflit c : conflits) {
            resultatsPanel.ajouterAuJournal(c.toString());
        }
        afficherEtatSimulation();
    }

    /** Affiche le bilan quand tous les personnages sont arrivés ou bloqués. */
    private void afficherFinSimulation() {
        if (simulation == null) {
            return;
        }
        resultatsPanel.afficherMessage("Simulation terminée en " + simulation.getTempsCourant() + " pas, "
                + simulation.getHistoriqueConflits().size() + " conflit(s).");
        afficherEtatSimulation();
        mettreAJourCommandesSimulation();
    }

    /** Affiche le temps courant et l'état des personnages. */
    private void afficherEtatSimulation() {
        if (simulation == null) {
            resultatsPanel.afficherEtatSimulation(personnages.size() + " personnage(s), trajectoires non planifiées");
            return;
        }
        int arrives = 0;
        int bloques = 0;
        for (CPersonnage p : personnages) {
            switch (p.getEtat()) {
                case ARRIVE -> arrives++;
                case BLOQUE -> bloques++;
                default -> {
                }
            }
        }
        String etat = simulation.estEnCours() ? (simulation.estEnPause() ? "en pause" : "en cours") : "arrêtée";
        resultatsPanel.afficherEtatSimulation("t = " + simulation.getTempsCourant() + " (" + etat + ")"
                + "\nArrivés : " + arrives + "/" + personnages.size() + "   Bloqués : " + bloques
                + "\nConflits : " + simulation.getHistoriqueConflits().size());
    }

    /** Active les boutons de simulation selon l'état courant. */
    private void mettreAJourCommandesSimulation() {
        boolean prete = simulation != null;
        boolean enCours = prete && simulation.estEnCours();
        boolean enPause = enCours && simulation.estEnPause();
        boutonLancer.setDisable(!prete || (enCours && !enPause));
        boutonPause.setDisable(!enCours || enPause);
        boutonReprendre.setDisable(!enPause);
        boutonPasAPas.setDisable(!prete || (enCours && !enPause));
        boutonReinitialiser.setDisable(!prete);
    }

    /**
     * Crée un plateau de démonstration en attendant le chargement depuis
     * les fichiers de {@code maps/}.
     *
     * @return un plateau 15 x 20 avec un mur et une zone de terrain difficile
     */
    private CPlateau creerPlateauDemo() {
        CPlateau p = new CPlateau(15, 20);
        // Mur vertical avec un passage en bas
        for (int l = 0; l < 12; l++) {
            p.getCase(l, 8).setType(ETypeCase.OBSTACLE);
        }
        // Mur horizontal
        for (int c = 11; c < 18; c++) {
            p.getCase(6, c).setType(ETypeCase.OBSTACLE);
        }
        // Zone de terrain difficile
        for (int l = 9; l < 13; l++) {
            for (int c = 12; c < 16; c++) {
                p.getCase(l, c).setType(ETypeCase.COUT_ELEVE);
            }
        }
        return p;
    }

    /** Affiche le nom de l'algorithme dans la liste déroulante. */
    private static class CelluleAlgorithme extends ListCell<IAlgorithmeRecherche> {
        @Override
        protected void updateItem(IAlgorithmeRecherche algorithme, boolean vide) {
            super.updateItem(algorithme, vide);
            setText(vide || algorithme == null ? null : algorithme.getNom());
        }
    }
}
