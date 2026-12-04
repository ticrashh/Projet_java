package fr.seatech.pathfinding.ui;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.model.EEtatPersonnage;
import fr.seatech.pathfinding.model.ETypeCase;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.CConflit;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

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
    private static final Color COULEUR_CONFLIT = Color.RED;

    private List<CPersonnage> personnages = new ArrayList<>();
    private List<CConflit> conflits = new ArrayList<>();
    private BiConsumer<CCase, Boolean> ecouteurCase;
    private CCase derniereCaseGlissee;

    /**
     * @param plateau le plateau à afficher
     */
    public CGrillePanel(CPlateau plateau) {
        setPlateau(plateau);
        addEventHandler(MouseEvent.MOUSE_PRESSED, this::surClic);
        addEventHandler(MouseEvent.MOUSE_DRAGGED, this::surGlissement);
        addEventHandler(MouseEvent.MOUSE_RELEASED, e -> derniereCaseGlissee = null);
    }

    /**
     * Définit l'action à exécuter quand l'utilisateur clique sur une case
     * (édition du plateau). Le booléen vaut {@code true} quand la case est
     * atteinte en faisant glisser la souris bouton enfoncé.
     *
     * @param ecouteurCase l'action à exécuter, ou {@code null} pour aucune
     */
    public void setEcouteurCase(BiConsumer<CCase, Boolean> ecouteurCase) {
        this.ecouteurCase = ecouteurCase;
    }

    /** Clic sur la grille : transmet la case visée. */
    private void surClic(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }
        CCase c = caseSous(e.getX(), e.getY());
        if (c != null && ecouteurCase != null) {
            derniereCaseGlissee = c;
            ecouteurCase.accept(c, false);
        }
    }

    /** Glissement bouton enfoncé : transmet chaque nouvelle case survolée. */
    private void surGlissement(MouseEvent e) {
        if (!e.isPrimaryButtonDown()) {
            return;
        }
        CCase c = caseSous(e.getX(), e.getY());
        if (c != null && !c.equals(derniereCaseGlissee) && ecouteurCase != null) {
            derniereCaseGlissee = c;
            ecouteurCase.accept(c, true);
        }
    }

    /**
     * @param x abscisse en pixels
     * @param y ordonnée en pixels
     * @return la case sous ce point, ou {@code null} en dehors du plateau
     */
    private CCase caseSous(double x, double y) {
        int ligne = (int) (y / TAILLE);
        int colonne = (int) (x / TAILLE);
        if (x < 0 || y < 0 || !plateau.estDansPlateau(ligne, colonne)) {
            return null;
        }
        return plateau.getCase(ligne, colonne);
    }

    /**
     * Affiche les personnages à leur position courante, avec leur but.
     *
     * @param personnages les personnages à afficher (liste vide pour aucun)
     */
    public void afficherPersonnages(List<CPersonnage> personnages) {
        this.personnages = new ArrayList<>(personnages);
        dessiner();
    }

    /**
     * Met en évidence les cases où des conflits viennent d'être détectés.
     *
     * @param conflits les conflits à afficher (liste vide pour aucun)
     */
    public void afficherConflits(List<CConflit> conflits) {
        this.conflits = new ArrayList<>(conflits);
        dessiner();
    }

    /**
     * @param index position du personnage dans la liste affichée
     * @return la couleur utilisée pour ce personnage et sa trajectoire
     */
    public static Color couleurPersonnage(int index) {
        return COULEURS_AGENTS[index % COULEURS_AGENTS.length];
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
            couleursMultiAgents.add(couleurPersonnage(i));
        }
        dessiner();
    }

    /** Efface les cases explorées, les chemins et les conflits affichés. */
    public void effacerRecherche() {
        casesExplorees = new ArrayList<>();
        nbExploreesAffichees = 0;
        chemin = new ArrayList<>();
        cheminsMultiAgents.clear();
        couleursMultiAgents.clear();
        conflits = new ArrayList<>();
        dessiner();
    }

    /** Redessine la grille, les cases explorées, les chemins et les personnages. */
    public void dessiner() {
        GraphicsContext gc = getGraphicsContext2D();
        gc.setLineWidth(1);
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
        dessinerPersonnages(gc);
        dessinerConflits(gc);
    }

    /** Dessine le but (losange) puis la position (disque numéroté) de chaque personnage. */
    private void dessinerPersonnages(GraphicsContext gc) {
        for (int i = 0; i < personnages.size(); i++) {
            CPersonnage p = personnages.get(i);
            Color couleur = couleurPersonnage(i);
            if (p.getBut() != null) {
                dessinerMarqueur(gc, p.getBut(), couleur.deriveColor(0, 1, 1, 0.6), false);
            }
        }
        gc.setFont(Font.font(null, FontWeight.BOLD, 12));
        gc.setTextAlign(TextAlignment.CENTER);
        for (int i = 0; i < personnages.size(); i++) {
            CPersonnage p = personnages.get(i);
            CCase position = p.getPosition();
            if (position == null) {
                continue;
            }
            double x = position.getColonne() * TAILLE;
            double y = position.getLigne() * TAILLE;
            gc.setFill(couleurPersonnage(i));
            gc.fillOval(x + 3, y + 3, TAILLE - 6, TAILLE - 6);
            gc.setStroke(p.getEtat() == EEtatPersonnage.BLOQUE ? COULEUR_CONFLIT : Color.WHITE);
            gc.setLineWidth(2);
            gc.strokeOval(x + 3, y + 3, TAILLE - 6, TAILLE - 6);
            gc.setFill(Color.WHITE);
            gc.fillText(String.valueOf(p.getId()), x + TAILLE / 2.0, y + TAILLE / 2.0 + 4);
        }
        gc.setLineWidth(1);
    }

    /** Entoure en rouge les cases où un conflit vient d'être détecté. */
    private void dessinerConflits(GraphicsContext gc) {
        gc.setStroke(COULEUR_CONFLIT);
        gc.setLineWidth(3);
        for (CConflit c : conflits) {
            if (c.lieu() != null) {
                gc.strokeRect(c.lieu().getColonne() * TAILLE + 1.5, c.lieu().getLigne() * TAILLE + 1.5,
                        TAILLE - 3, TAILLE - 3);
            }
        }
        gc.setLineWidth(1);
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
