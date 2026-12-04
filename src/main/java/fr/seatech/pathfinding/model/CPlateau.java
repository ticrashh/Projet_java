package fr.seatech.pathfinding.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Plateau de jeu : grille rectangulaire de cases, vue comme un graphe dont
 * les sommets sont les cases traversables et les arêtes relient les cases
 * voisines.
 */
public class CPlateau {

    /** Déplacements en 4-connexité : haut, bas, gauche, droite. */
    private static final int[][] DIRECTIONS_4 = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private final int nbLignes;
    private final int nbColonnes;
    private final CCase[][] cases;

    /**
     * Crée un plateau dont toutes les cases sont libres.
     *
     * @param nbLignes   nombre de lignes
     * @param nbColonnes nombre de colonnes
     */
    public CPlateau(int nbLignes, int nbColonnes) {
        this.nbLignes = nbLignes;
        this.nbColonnes = nbColonnes;
        this.cases = new CCase[nbLignes][nbColonnes];
        for (int l = 0; l < nbLignes; l++) {
            for (int c = 0; c < nbColonnes; c++) {
                cases[l][c] = new CCase(l, c, ETypeCase.LIBRE);
            }
        }
    }

    /** @return le nombre de lignes */
    public int getNbLignes() {
        return nbLignes;
    }

    /** @return le nombre de colonnes */
    public int getNbColonnes() {
        return nbColonnes;
    }

    /**
     * @param ligne   indice de ligne
     * @param colonne indice de colonne
     * @return la case aux coordonnées données
     */
    public CCase getCase(int ligne, int colonne) {
        return cases[ligne][colonne];
    }

    /**
     * @param ligne   indice de ligne
     * @param colonne indice de colonne
     * @return {@code true} si les coordonnées sont dans le plateau
     */
    public boolean estDansPlateau(int ligne, int colonne) {
        return ligne >= 0 && ligne < nbLignes && colonne >= 0 && colonne < nbColonnes;
    }

    /**
     * Retourne les voisins traversables d'une case (4-connexité : haut, bas,
     * gauche, droite).
     *
     * @param c la case dont on cherche les voisins
     * @return la liste des cases voisines traversables
     */
    public List<CCase> getVoisins(CCase c) {
        List<CCase> voisins = new ArrayList<>();
        for (int[] d : DIRECTIONS_4) {
            int l = c.getLigne() + d[0];
            int col = c.getColonne() + d[1];
            if (estDansPlateau(l, col) && cases[l][col].estTraversable()) {
                voisins.add(cases[l][col]);
            }
        }
        return voisins;
    }

    /**
     * Charge un plateau depuis un fichier de ressources (dossier {@code maps/}).
     * <p>
     * Format : une ligne de texte par ligne du plateau, un caractère par
     * case : {@code .} libre, {@code #} obstacle, {@code ~} terrain difficile.
     * Les lignes vides et celles qui commencent par {@code %} (commentaires)
     * sont ignorées. Toutes les lignes doivent avoir la même longueur.
     *
     * @param cheminRessource chemin de la ressource, par ex. {@code "/maps/plateau1.txt"}
     * @return le plateau chargé
     * @throws IllegalArgumentException si la ressource est introuvable ou mal formée
     */
    public static CPlateau chargerDepuisRessource(String cheminRessource) {
        InputStream flux = CPlateau.class.getResourceAsStream(cheminRessource);
        if (flux == null) {
            throw new IllegalArgumentException("Plateau introuvable : " + cheminRessource);
        }
        try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(flux, StandardCharsets.UTF_8))) {
            return lire(lecteur);
        } catch (IOException e) {
            throw new IllegalArgumentException("Lecture impossible : " + cheminRessource, e);
        }
    }

    /**
     * Charge un plateau depuis un fichier texte, au même format que
     * {@link #chargerDepuisRessource(String)}.
     *
     * @param fichier le fichier à lire
     * @return le plateau chargé
     * @throws IllegalArgumentException si le fichier est illisible ou mal formé
     */
    public static CPlateau chargerDepuisFichier(Path fichier) {
        try (BufferedReader lecteur = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            return lire(lecteur);
        } catch (IOException e) {
            throw new IllegalArgumentException("Lecture impossible : " + fichier.getFileName(), e);
        }
    }

    /**
     * Enregistre le plateau dans un fichier texte, au format lu par
     * {@link #chargerDepuisFichier(Path)}.
     *
     * @param fichier le fichier à écrire
     * @throws IOException si l'écriture échoue
     */
    public void enregistrer(Path fichier) throws IOException {
        List<String> lignes = new ArrayList<>();
        lignes.add("% Plateau " + nbLignes + " x " + nbColonnes + " : . libre, # obstacle, ~ terrain difficile");
        for (int l = 0; l < nbLignes; l++) {
            StringBuilder ligne = new StringBuilder();
            for (int c = 0; c < nbColonnes; c++) {
                ligne.append(symbole(cases[l][c].getType()));
            }
            lignes.add(ligne.toString());
        }
        Files.write(fichier, lignes, StandardCharsets.UTF_8);
    }

    /**
     * Lit un plateau au format texte.
     *
     * @param lecteur la source du texte
     * @return le plateau lu
     * @throws IOException en cas d'erreur de lecture
     */
    private static CPlateau lire(BufferedReader lecteur) throws IOException {
        List<String> lignes = new ArrayList<>();
        String ligne;
        while ((ligne = lecteur.readLine()) != null) {
            String nettoyee = ligne.strip();
            if (!nettoyee.isEmpty() && !nettoyee.startsWith("%")) {
                lignes.add(nettoyee);
            }
        }
        if (lignes.isEmpty()) {
            throw new IllegalArgumentException("Le plateau est vide");
        }
        int largeur = lignes.get(0).length();
        CPlateau plateau = new CPlateau(lignes.size(), largeur);
        for (int l = 0; l < lignes.size(); l++) {
            String texte = lignes.get(l);
            if (texte.length() != largeur) {
                throw new IllegalArgumentException("Ligne " + (l + 1) + " : " + texte.length()
                        + " cases au lieu de " + largeur);
            }
            for (int c = 0; c < largeur; c++) {
                plateau.cases[l][c].setType(typeDepuisSymbole(texte.charAt(c), l + 1));
            }
        }
        return plateau;
    }

    /** @return le type de case correspondant à un caractère du fichier */
    private static ETypeCase typeDepuisSymbole(char symbole, int numeroLigne) {
        return switch (symbole) {
            case '.' -> ETypeCase.LIBRE;
            case '#' -> ETypeCase.OBSTACLE;
            case '~' -> ETypeCase.COUT_ELEVE;
            default -> throw new IllegalArgumentException("Ligne " + numeroLigne
                    + " : caractère inconnu '" + symbole + "'");
        };
    }

    /** @return le caractère qui représente un type de case dans un fichier */
    private static char symbole(ETypeCase type) {
        return switch (type) {
            case LIBRE -> '.';
            case OBSTACLE -> '#';
            case COUT_ELEVE -> '~';
        };
    }
}
