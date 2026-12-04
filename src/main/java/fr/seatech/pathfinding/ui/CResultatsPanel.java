package fr.seatech.pathfinding.ui;

import fr.seatech.pathfinding.algo.CResultatRecherche;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.function.Function;

/**
 * Panneau d'affichage des métriques (longueur, coût, cases explorées, temps),
 * de la comparaison entre algorithmes et entre approches multi-agents, et du
 * suivi de la simulation.
 */
public class CResultatsPanel extends VBox {

    /** Nombre maximal de lignes conservées dans le journal des conflits. */
    private static final int TAILLE_MAX_JOURNAL = 200;

    /**
     * Ligne du tableau de comparaison des algorithmes.
     *
     * @param algorithme nom de l'algorithme
     * @param longueur   nombre de cases du chemin (-1 si aucun chemin)
     * @param cout       coût du chemin (-1 si aucun chemin)
     * @param explorees  nombre de cases explorées
     * @param tempsMs    temps de calcul en millisecondes
     */
    public record CLigneAlgorithme(String algorithme, int longueur, int cout, int explorees, double tempsMs) {
    }

    /**
     * Ligne du tableau de comparaison des approches multi-agents.
     *
     * @param approche   nom de l'approche
     * @param coutTotal  somme des coûts des trajectoires
     * @param duree      nombre de pas avant que le dernier personnage arrive
     * @param tempsMs    temps de calcul en millisecondes
     * @param nbConflits nombre de conflits prévus par l'analyse des trajectoires
     */
    public record CLigneMultiAgents(String approche, int coutTotal, int duree, double tempsMs, int nbConflits) {
    }

    private final Label labelAlgorithme = new Label();
    private final Label labelStatut = new Label();
    private final Label labelLongueur = new Label();
    private final Label labelCout = new Label();
    private final Label labelExplorees = new Label();
    private final Label labelTemps = new Label();

    private final TableView<CLigneAlgorithme> tableAlgorithmes = new TableView<>();
    private final TableView<CLigneMultiAgents> tableMultiAgents = new TableView<>();
    private final Label labelSimulation = new Label();
    private final ListView<String> journal = new ListView<>();

    /** Crée le panneau de résultats. */
    public CResultatsPanel() {
        super(8);
        getStyleClass().add("resultats-panel");
        setPadding(new Insets(12));
        setPrefWidth(360);

        Label titre = new Label("Résultats");
        titre.setFont(Font.font(null, FontWeight.BOLD, 16));

        creerTableAlgorithmes();
        creerTableMultiAgents();
        journal.setPrefHeight(130);
        journal.setPlaceholder(new Label("Aucun conflit"));
        labelSimulation.setWrapText(true);
        labelStatut.setWrapText(true);

        getChildren().addAll(titre, labelAlgorithme, labelStatut,
                labelLongueur, labelCout, labelExplorees, labelTemps,
                sousTitre("Comparaison des algorithmes"), tableAlgorithmes,
                sousTitre("Comparaison multi-agents"), tableMultiAgents,
                sousTitre("Simulation"), labelSimulation, journal);
        effacer();
        afficherEtatSimulation("Aucune simulation");
    }

    /** Prépare les colonnes du tableau de comparaison des algorithmes. */
    private void creerTableAlgorithmes() {
        tableAlgorithmes.getColumns().add(colonne("Algorithme", CLigneAlgorithme::algorithme, 90));
        tableAlgorithmes.getColumns().add(colonne("Long.", l -> l.longueur() < 0 ? "-" : l.longueur(), 50));
        tableAlgorithmes.getColumns().add(colonne("Coût", l -> l.cout() < 0 ? "-" : l.cout(), 50));
        tableAlgorithmes.getColumns().add(colonne("Explorées", CLigneAlgorithme::explorees, 70));
        tableAlgorithmes.getColumns().add(colonne("ms", l -> String.format("%.3f", l.tempsMs()), 60));
        tableAlgorithmes.setPrefHeight(115);
        tableAlgorithmes.setPlaceholder(new Label("Lancez un calcul ou « Comparer »"));
    }

    /** Prépare les colonnes du tableau de comparaison multi-agents. */
    private void creerTableMultiAgents() {
        tableMultiAgents.getColumns().add(colonne("Approche", CLigneMultiAgents::approche, 105));
        tableMultiAgents.getColumns().add(colonne("Coût", CLigneMultiAgents::coutTotal, 50));
        tableMultiAgents.getColumns().add(colonne("Durée", CLigneMultiAgents::duree, 50));
        tableMultiAgents.getColumns().add(colonne("ms", l -> String.format("%.1f", l.tempsMs()), 55));
        tableMultiAgents.getColumns().add(colonne("Conflits", CLigneMultiAgents::nbConflits, 60));
        tableMultiAgents.setPrefHeight(95);
        tableMultiAgents.setPlaceholder(new Label("Planifiez les personnages"));
    }

    /**
     * Crée une colonne en lecture seule.
     *
     * @param titre   titre de la colonne
     * @param valeur  fonction qui extrait la valeur affichée d'une ligne
     * @param largeur largeur préférée en pixels
     * @param <T>     type des lignes du tableau
     * @return la colonne
     */
    private static <T> TableColumn<T, Object> colonne(String titre, Function<T, Object> valeur, double largeur) {
        TableColumn<T, Object> colonne = new TableColumn<>(titre);
        colonne.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(valeur.apply(cellule.getValue())));
        colonne.setPrefWidth(largeur);
        colonne.setSortable(false);
        return colonne;
    }

    /** @return un libellé en gras pour séparer les sections */
    private static Label sousTitre(String texte) {
        Label label = new Label(texte);
        label.setFont(Font.font(null, FontWeight.BOLD, 13));
        label.setPadding(new Insets(8, 0, 0, 0));
        return label;
    }

    /**
     * Affiche les métriques d'une recherche et les ajoute au tableau de
     * comparaison.
     *
     * @param resultat le résultat à afficher
     */
    public void afficherResultat(CResultatRecherche resultat) {
        labelAlgorithme.setText("Algorithme : " + resultat.getNomAlgorithme());
        if (resultat.estCheminTrouve()) {
            labelStatut.setText("Chemin trouvé");
            labelLongueur.setText("Longueur : " + resultat.getChemin().getLongueur() + " cases");
            labelCout.setText("Coût : " + resultat.getCout());
        } else {
            labelStatut.setText("Aucun chemin");
            labelLongueur.setText("Longueur : -");
            labelCout.setText("Coût : -");
        }
        labelExplorees.setText("Cases explorées : " + resultat.getNbCasesExplorees());
        labelTemps.setText(String.format("Temps : %.3f ms", resultat.getTempsExecutionNs() / 1_000_000.0));
        ajouterComparaison(resultat);
    }

    /**
     * Ajoute un résultat au tableau de comparaison ; la ligne d'un même
     * algorithme est remplacée.
     *
     * @param resultat le résultat à ajouter
     */
    public void ajouterComparaison(CResultatRecherche resultat) {
        boolean trouve = resultat.estCheminTrouve();
        CLigneAlgorithme ligne = new CLigneAlgorithme(resultat.getNomAlgorithme(),
                trouve ? resultat.getChemin().getLongueur() : -1,
                trouve ? resultat.getCout() : -1,
                resultat.getNbCasesExplorees(),
                resultat.getTempsExecutionNs() / 1_000_000.0);
        tableAlgorithmes.getItems().removeIf(l -> l.algorithme().equals(ligne.algorithme()));
        tableAlgorithmes.getItems().add(ligne);
    }

    /**
     * Ajoute une ligne au tableau multi-agents ; la ligne d'une même
     * approche est remplacée.
     *
     * @param ligne la ligne à ajouter
     */
    public void ajouterComparaisonMultiAgents(CLigneMultiAgents ligne) {
        tableMultiAgents.getItems().removeIf(l -> l.approche().equals(ligne.approche()));
        tableMultiAgents.getItems().add(ligne);
    }

    /** Vide les deux tableaux de comparaison (par exemple après une modification du plateau). */
    public void effacerComparaisons() {
        tableAlgorithmes.getItems().clear();
        tableMultiAgents.getItems().clear();
    }

    /**
     * @param texte l'état de la simulation à afficher (temps, personnages arrivés...)
     */
    public void afficherEtatSimulation(String texte) {
        labelSimulation.setText(texte);
    }

    /**
     * Ajoute une ligne en tête du journal des conflits.
     *
     * @param ligne la ligne à ajouter
     */
    public void ajouterAuJournal(String ligne) {
        journal.getItems().add(0, ligne);
        if (journal.getItems().size() > TAILLE_MAX_JOURNAL) {
            journal.getItems().remove(TAILLE_MAX_JOURNAL, journal.getItems().size());
        }
    }

    /** Vide le journal des conflits. */
    public void viderJournal() {
        journal.getItems().clear();
    }

    /**
     * Affiche un message (calcul en cours, erreur...).
     *
     * @param message le message à afficher
     */
    public void afficherMessage(String message) {
        effacer();
        labelStatut.setText(message);
    }

    /** Efface les résultats affichés (les tableaux de comparaison sont conservés). */
    public void effacer() {
        labelAlgorithme.setText("Algorithme : -");
        labelStatut.setText("Aucun calcul lancé");
        labelLongueur.setText("Longueur : -");
        labelCout.setText("Coût : -");
        labelExplorees.setText("Cases explorées : -");
        labelTemps.setText("Temps : -");
    }
}
