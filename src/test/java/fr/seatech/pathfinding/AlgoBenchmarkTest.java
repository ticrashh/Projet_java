package fr.seatech.pathfinding;

import fr.seatech.pathfinding.algo.CAStar;
import fr.seatech.pathfinding.algo.CBFS;
import fr.seatech.pathfinding.algo.CDijkstra;
import fr.seatech.pathfinding.algo.CResultatRecherche;
import fr.seatech.pathfinding.algo.IAlgorithmeRecherche;
import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.ETypeCase;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests et mesures de performance des algorithmes de recherche (BFS,
 * Dijkstra, A*) pour produire les courbes du chapitre 4 du rapport.
 * <p>
 * Les mesures sont écrites dans {@code target/benchmark/benchmark-algorithmes.csv}
 * (séparateur virgule, point décimal).
 */
class AlgoBenchmarkTest {

    /** Côtés des plateaux carrés testés. */
    private static final int[] TAILLES = {10, 20, 40, 60, 80, 100, 150};

    /** Nombre de mesures par algorithme et par taille (on garde la médiane). */
    private static final int NB_MESURES = 5;

    /** Proportions d'obstacles et de terrain difficile des plateaux aléatoires. */
    private static final double TAUX_OBSTACLES = 0.25;
    private static final double TAUX_TERRAIN = 0.15;

    private final List<IAlgorithmeRecherche> algorithmes = List.of(new CBFS(), new CDijkstra(), new CAStar());

    @Test
    void comparerAlgorithmesSurPlateauxCroissants() throws IOException {
        List<String> lignes = new ArrayList<>();
        lignes.add("taille,nb_cases,algorithme,longueur,cout,cases_explorees,temps_ms");

        for (int taille : TAILLES) {
            CPlateau plateau = plateauAleatoireAvecChemin(taille, 42L + taille);
            CCase depart = plateau.getCase(0, 0);
            CCase arrivee = plateau.getCase(taille - 1, taille - 1);

            int coutDijkstra = -1;
            int coutAStar = -1;
            int coutBFS = -1;
            for (IAlgorithmeRecherche algo : algorithmes) {
                algo.rechercher(plateau, depart, arrivee); // échauffement de la JVM
                long[] temps = new long[NB_MESURES];
                CResultatRecherche resultat = null;
                for (int i = 0; i < NB_MESURES; i++) {
                    resultat = algo.rechercher(plateau, depart, arrivee);
                    temps[i] = resultat.getTempsExecutionNs();
                }
                Arrays.sort(temps);
                assertTrue(resultat.estCheminTrouve(), algo.getNom() + " sans chemin en " + taille);
                lignes.add(String.format(Locale.ROOT, "%d,%d,%s,%d,%d,%d,%.4f",
                        taille, taille * taille, algo.getNom(), resultat.getChemin().getLongueur(),
                        resultat.getCout(), resultat.getNbCasesExplorees(), temps[NB_MESURES / 2] / 1_000_000.0));

                if (algo instanceof CDijkstra) {
                    coutDijkstra = resultat.getCout();
                } else if (algo instanceof CAStar) {
                    coutAStar = resultat.getCout();
                } else {
                    coutBFS = resultat.getCout();
                }
            }
            // Dijkstra et A* sont optimaux en coût ; BFS ne minimise que le nombre de cases.
            assertEquals(coutDijkstra, coutAStar, "coûts différents en " + taille);
            assertTrue(coutDijkstra <= coutBFS, "Dijkstra plus cher que BFS en " + taille);
        }

        Path fichier = Path.of("target", "benchmark", "benchmark-algorithmes.csv");
        Files.createDirectories(fichier.getParent());
        Files.write(fichier, lignes, StandardCharsets.UTF_8);
        assertTrue(Files.size(fichier) > 0);
    }

    @Test
    void dijkstraEtAStarTrouventLeMemeCout() {
        CDijkstra dijkstra = new CDijkstra();
        CAStar aStar = new CAStar();
        for (long graine = 1; graine <= 30; graine++) {
            CPlateau plateau = plateauAleatoireAvecChemin(25, graine);
            CCase depart = plateau.getCase(0, 0);
            CCase arrivee = plateau.getCase(24, 24);

            CResultatRecherche rd = dijkstra.rechercher(plateau, depart, arrivee);
            CResultatRecherche ra = aStar.rechercher(plateau, depart, arrivee);

            assertTrue(rd.estCheminTrouve());
            assertTrue(ra.estCheminTrouve());
            assertEquals(rd.getCout(), ra.getCout(), "graine " + graine);
            assertCheminValide(plateau, ra, depart, arrivee);
        }
    }

    @Test
    void aucunCheminQuandLArriveeEstEnfermee() {
        CPlateau plateau = new CPlateau(5, 5);
        plateau.getCase(3, 4).setType(ETypeCase.OBSTACLE);
        plateau.getCase(4, 3).setType(ETypeCase.OBSTACLE);
        for (IAlgorithmeRecherche algo : algorithmes) {
            CResultatRecherche r = algo.rechercher(plateau, plateau.getCase(0, 0), plateau.getCase(4, 4));
            assertFalse(r.estCheminTrouve(), algo.getNom());
        }
    }

    @Test
    void plateauxPredefinisSontResolus() {
        String[] cartes = {"labyrinthe", "couloir", "terrains", "ouvert"};
        for (String carte : cartes) {
            CPlateau plateau = CPlateau.chargerDepuisRessource("/maps/" + carte + ".txt");
            assertEquals(15, plateau.getNbLignes(), carte);
            assertEquals(20, plateau.getNbColonnes(), carte);
            CCase depart = plateau.getCase(0, 0);
            CCase arrivee = plateau.getCase(14, 19);
            for (IAlgorithmeRecherche algo : algorithmes) {
                CResultatRecherche r = algo.rechercher(plateau, depart, arrivee);
                assertTrue(r.estCheminTrouve(), algo.getNom() + " sur " + carte);
                assertCheminValide(plateau, r, depart, arrivee);
            }
        }
    }

    @Test
    void enregistrerPuisRelireUnPlateau() throws IOException {
        CPlateau plateau = plateauAleatoireAvecChemin(12, 7);
        Path fichier = Files.createTempFile("plateau", ".txt");
        try {
            plateau.enregistrer(fichier);
            CPlateau relu = CPlateau.chargerDepuisFichier(fichier);
            for (int l = 0; l < 12; l++) {
                for (int c = 0; c < 12; c++) {
                    assertEquals(plateau.getCase(l, c).getType(), relu.getCase(l, c).getType());
                }
            }
        } finally {
            Files.deleteIfExists(fichier);
        }
    }

    @Test
    void ressourceInexistanteEstRefusee() {
        assertThrows(IllegalArgumentException.class, () -> CPlateau.chargerDepuisRessource("/maps/inexistant.txt"));
    }

    /** Vérifie qu'un chemin relie le départ à l'arrivée par des cases voisines traversables. */
    private static void assertCheminValide(CPlateau plateau, CResultatRecherche r, CCase depart, CCase arrivee) {
        List<CCase> cases = r.getChemin().getCases();
        assertEquals(depart, cases.get(0));
        assertEquals(arrivee, cases.get(cases.size() - 1));
        for (int i = 1; i < cases.size(); i++) {
            assertTrue(cases.get(i).estTraversable());
            assertTrue(plateau.getVoisins(cases.get(i - 1)).contains(cases.get(i)), "saut entre deux cases");
        }
    }

    /**
     * Génère un plateau carré aléatoire (reproductible) dont le coin haut
     * gauche est relié au coin bas droit.
     */
    private static CPlateau plateauAleatoireAvecChemin(int taille, long graine) {
        for (long essai = graine; ; essai += 1000) {
            Random aleatoire = new Random(essai);
            CPlateau plateau = new CPlateau(taille, taille);
            for (int l = 0; l < taille; l++) {
                for (int c = 0; c < taille; c++) {
                    double tirage = aleatoire.nextDouble();
                    if (tirage < TAUX_OBSTACLES) {
                        plateau.getCase(l, c).setType(ETypeCase.OBSTACLE);
                    } else if (tirage < TAUX_OBSTACLES + TAUX_TERRAIN) {
                        plateau.getCase(l, c).setType(ETypeCase.COUT_ELEVE);
                    }
                }
            }
            plateau.getCase(0, 0).setType(ETypeCase.LIBRE);
            plateau.getCase(taille - 1, taille - 1).setType(ETypeCase.LIBRE);
            if (new CBFS().rechercher(plateau, plateau.getCase(0, 0), plateau.getCase(taille - 1, taille - 1))
                    .estCheminTrouve()) {
                return plateau;
            }
        }
    }
}
