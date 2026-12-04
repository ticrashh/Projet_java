package fr.seatech.pathfinding.ui;

import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.effect.InnerShadow;
import javafx.scene.paint.Color;

/**
 * Effets du thème neumorphique : chaque élément reçoit une lumière en haut
 * à gauche et une ombre en bas à droite, ce qui le fait ressortir du fond.
 * <p>
 * Le CSS de JavaFX n'accepte qu'un seul effet par élément : les deux
 * ombres sont donc enchaînées ici, en Java (l'ombre claire prend l'ombre
 * sombre comme entrée).
 */
public final class CStyleNeumorphique {

    /** Couleur de la lumière (haut gauche). */
    private static final Color LUMIERE = Color.rgb(255, 255, 255, 0.95);

    /** Couleur de l'ombre (bas droite), un peu plus foncée que le fond #e9edf4. */
    private static final Color OMBRE = Color.rgb(156, 170, 194, 0.65);

    private CStyleNeumorphique() {
    }

    /**
     * Crée l'effet « en relief » : lumière en haut à gauche, ombre en bas à droite.
     *
     * @param rayon    flou des ombres, en pixels
     * @param decalage décalage des ombres, en pixels
     * @return l'effet à appliquer
     */
    public static Effect relief(double rayon, double decalage) {
        DropShadow ombre = new DropShadow(BlurType.GAUSSIAN, OMBRE, rayon, 0.1, decalage, decalage);
        DropShadow lumiere = new DropShadow(BlurType.GAUSSIAN, LUMIERE, rayon, 0.1, -decalage, -decalage);
        lumiere.setInput(ombre);
        return lumiere;
    }

    /**
     * Crée l'effet « enfoncé » (bouton pressé) : ombre intérieure en haut à
     * gauche et lumière intérieure en bas à droite.
     *
     * @param rayon    flou des ombres, en pixels
     * @param decalage décalage des ombres, en pixels
     * @return l'effet à appliquer
     */
    public static Effect creux(double rayon, double decalage) {
        InnerShadow ombre = new InnerShadow(BlurType.GAUSSIAN, OMBRE, rayon, 0.1, decalage, decalage);
        InnerShadow lumiere = new InnerShadow(BlurType.GAUSSIAN, LUMIERE, rayon, 0.1, -decalage, -decalage);
        lumiere.setInput(ombre);
        return lumiere;
    }

    /**
     * Met un élément en relief.
     *
     * @param noeud    l'élément
     * @param rayon    flou des ombres, en pixels
     * @param decalage décalage des ombres, en pixels
     */
    public static void appliquerRelief(Node noeud, double rayon, double decalage) {
        noeud.setEffect(relief(rayon, decalage));
    }

    /**
     * Met un bouton en relief, et le fait paraître enfoncé tant qu'il est pressé.
     *
     * @param bouton le bouton
     */
    public static void appliquerBouton(ButtonBase bouton) {
        Effect normal = relief(8, 3);
        Effect enfonce = creux(6, 2);
        bouton.setEffect(normal);
        bouton.pressedProperty().addListener((obs, avant, presse) -> bouton.setEffect(presse ? enfonce : normal));
    }
}
