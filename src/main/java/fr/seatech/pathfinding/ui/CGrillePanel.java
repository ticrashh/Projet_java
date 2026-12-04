package fr.seatech.pathfinding.ui;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.model.ETypeCase;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

/**
 * Zone de dessin du plateau : cases, obstacles, cases explorées, chemins
 * et personnages.
 */
public class CGrillePanel extends Canvas {

    private static final int TAILLE = 30;
    private static final Color COULEUR_EXPLOREE = Color.rgb(173, 216, 230);
    private static final Color COULEUR_CHEMIN = Color.GOLD;
    private static final Color COULEUR_DEPART = Color.LIMEGREEN;
    private static final Color COULEUR_ARRIVEE = Color.CRIMSON;

    private CPlateau plateau;
    private CCase depart;
    private CCase arrivee;
    private List<CCase> casesExplorees = new ArrayList<>();
    private int nbExploreesAffichees;
    private List<CCase> chemin = new ArrayList<>();
    private List<CTrajectoire> cheminsMultiAgents = new ArrayList<>();
    private List<Color> couleursMultiAgents = new ArrayList<>();
    private static final Color[] COULEURS_AGENTS = {Color.DODGERBLUE, Color.ORCHID, Color.DARKORANGE, Color.DARKCYAN};

    /**
     * @param plateau le plateau à afficher
     */
    public CGrillePanel(CPlateau plateau) {
        setPlateau(plateau);
        // TODO [Étape 3] écouteurs souris pour éditer le plateau
    }

    /** @param plateau le nouveau plateau à afficher */
    public void setPlateau(CPlateau plateau) {
        this.plateau = plateau;
        setWidth(plateau.getNbColonnes() * TAILLE);
        setHeight(plateau.getNbLignes() * TAILLE);
        effacerRecherche();
    }

    /** @param depart la case de départ à afficher */
    public void setDepart(CCase depart) {
        this.depart = depart;
        dessiner();
    }

    /** @param arrivee la case d'arrivée à afficher */
    public void setArrivee(CCase arrivee) {
        this.arrivee = arrivee;
        dessiner();
    }

    /**
     * Affiche les premières cases explorées d'une recherche (utilisé pour
     * l'animation).
     *
     * @param explorees     cases explorées, dans l'ordre d'exploration
     * @param nbAffichees   nombre de cases à afficher depuis le début de la liste
     */
    public void afficherExploration(List<CCase> explorees, int nbAffichees) {
        this.casesExplorees = explorees;
        this.nbExploreesAffichees = Math.min(nbAffichees, explorees.size());
        dessiner();
    }

    /**
     * Affiche le chemin trouvé.
     *
     * @param trajectoire le chemin ({@code null} ou vide si aucun)
     */
    public void afficherChemin(CTrajectoire trajectoire) {
        cheminsMultiAgents.clear();
        this.chemin = trajectoire == null ? new ArrayList<>() : trajectoire.getCases();
        dessiner();
    }

    /** Affiche les trajectoires calculées pour plusieurs personnages. */
    public void afficherCheminsMultiAgents(Map<?, CTrajectoire> trajectoires) {
        chemin = new ArrayList<>();
        cheminsMultiAgents = new ArrayList<>(trajectoires.values());
        couleursMultiAgents = new ArrayList<>();
        for (int i = 0; i < cheminsMultiAgents.size(); i++) {
            couleursMultiAgents.add(COULEURS_AGENTS[i % COULEURS_AGENTS.length]);
        }
        dessiner();
    }

    /** Efface les cases explorées et le chemin. */
    public void effacerRecherche() {
        casesExplorees = new ArrayList<>();
        nbExploreesAffichees = 0;
        chemin = new ArrayList<>();
        cheminsMultiAgents.clear();
        couleursMultiAgents.clear();
        dessiner();
    }

    /** Redessine la grille, les cases explorées, les chemins et les personnages. */
    public void dessiner() {
        GraphicsContext gc = getGraphicsContext2D();
        for (int l = 0; l < plateau.getNbLignes(); l++) {
            for (int c = 0; c < plateau.getNbColonnes(); c++) {
                remplir(gc, plateau.getCase(l, c), couleur(plateau.getCase(l, c).getType()));
            }
        }
        for (int i = 0; i < nbExploreesAffichees; i++) {
            remplir(gc, casesExplorees.get(i), COULEUR_EXPLOREE);
        }
        for (CCase c : chemin) {
            remplir(gc, c, COULEUR_CHEMIN);
        }
        for (int i = 0; i < cheminsMultiAgents.size(); i++) {
            int taille = Math.max(8, TAILLE - 6 - i * 7);
            int marge = (TAILLE - taille) / 2;
            gc.setStroke(couleursMultiAgents.get(i));
            gc.setLineWidth(3);
            for (CCase c : cheminsMultiAgents.get(i).getCases()) {
                double x = c.getColonne() * TAILLE + marge;
                double y = c.getLigne() * TAILLE + marge;
                gc.setFill(couleursMultiAgents.get(i));
                gc.fillRect(x + 2, y + 2, taille - 4, taille - 4);
                gc.strokeRect(x, y, taille, taille);
            }
            CTrajectoire trajectoire = cheminsMultiAgents.get(i);
            if (!trajectoire.estVide()) {
                dessinerMarqueur(gc, trajectoire.getCases().get(0), couleursMultiAgents.get(i), true);
                dessinerMarqueur(gc, trajectoire.getCases().get(trajectoire.getLongueur() - 1), couleursMultiAgents.get(i), false);
            }
        }
        if (depart != null) {
            remplir(gc, depart, COULEUR_DEPART);
        }
        if (arrivee != null) {
            remplir(gc, arrivee, COULEUR_ARRIVEE);
        }
    }

    /** Colore une case et trace son contour. */
    private void remplir(GraphicsContext gc, CCase c, Color couleur) {
        double x = c.getColonne() * TAILLE;
        double y = c.getLigne() * TAILLE;
        gc.setFill(couleur);
        gc.fillRect(x, y, TAILLE, TAILLE);
        gc.setStroke(Color.LIGHTGRAY);
        gc.strokeRect(x, y, TAILLE, TAILLE);
    }

    /** Dessine un marqueur circulaire de départ ou d'arrivée d'un agent. */
    private void dessinerMarqueur(GraphicsContext gc, CCase c, Color couleur, boolean depart) {
        double x = c.getColonne() * TAILLE;
        double y = c.getLigne() * TAILLE;
        gc.setFill(couleur);
        if (depart) {
            gc.fillRect(x + 8, y + 8, TAILLE - 16, TAILLE - 16);
        } else {
            double centreX = x + TAILLE / 2.0;
            double centreY = y + TAILLE / 2.0;
            double rayon = TAILLE / 2.0 - 7;
            gc.fillPolygon(new double[]{centreX, centreX + rayon, centreX, centreX - rayon},
                    new double[]{centreY - rayon, centreY, centreY + rayon, centreY}, 4);
        }
        gc.setStroke(Color.WHITE);
        if (depart) {
            gc.strokeRect(x + 8, y + 8, TAILLE - 16, TAILLE - 16);
        } else {
            double centreX = x + TAILLE / 2.0;
            double centreY = y + TAILLE / 2.0;
            double rayon = TAILLE / 2.0 - 7;
            gc.strokePolygon(new double[]{centreX, centreX + rayon, centreX, centreX - rayon},
                    new double[]{centreY - rayon, centreY, centreY + rayon, centreY}, 4);
        }
    }

    /**
     * Couleur d'affichage d'un type de case.
     *
     * @param t le type de case
     * @return la couleur correspondante
     */
    private Color couleur(ETypeCase t) {
        return switch (t) {
            case LIBRE -> Color.WHITE;
            case OBSTACLE -> Color.BLACK;
            case COUT_ELEVE -> Color.BURLYWOOD;
        };
    }
}
