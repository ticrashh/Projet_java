package fr.seatech.pathfinding;

import fr.seatech.pathfinding.algo.CAStar;
import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.multiagent.CPlanificateurMultiAgents;
import fr.seatech.pathfinding.simulation.CBilanPlanification;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comparaison de l'approche indépendante (A* pour chaque personnage) et de
 * la planification coordonnée (CP-SAT) sur le plateau « couloir » et sur un
 * plateau ouvert, avec un nombre croissant de personnages.
 * <p>
 * Les mesures sont écrites dans {@code target/benchmark/comparaison-approches.csv}.
 * Une ligne « coordonnee » sans valeurs signifie que le solveur n'a pas
 * trouvé de solution dans l'horizon donné.
 */
class ComparaisonApprochesTest {

    /** Horizon donné au solveur, en pas de temps. */
    private static final int HORIZON = 30;

    @Test
    void comparerIndependantEtCoordonne() throws IOException {
        List<String> lignes = new ArrayList<>();
        lignes.add("plateau,nb_personnages,approche,cout_total,duree,conflits,bloques,temps_ms");

        for (String carte : new String[]{"couloir", "ouvert"}) {
            for (int n = 2; n <= 4; n++) {
                CPlateau plateau = CPlateau.chargerDepuisRessource("/maps/" + carte + ".txt");
                CPlanificateurMultiAgents planificateur = new CPlanificateurMultiAgents(plateau);

                List<CPersonnage> personnages = scenario(plateau, n);
                long debut = System.nanoTime();
                planificateur.planifierIndependant(personnages, new CAStar());
                double tempsA = (System.nanoTime() - debut) / 1_000_000.0;
                CBilanPlanification bilanA = CBilanPlanification.calculer(personnages);
                lignes.add(ligne(carte, n, "independante", bilanA, tempsA));

                personnages = scenario(plateau, n);
                debut = System.nanoTime();
                boolean solution = planificateur.planifierCoordonne(personnages, HORIZON) != null;
                double tempsB = (System.nanoTime() - debut) / 1_000_000.0;
                if (!solution) {
                    // Cas prévu par l'énoncé : pas de solution dans l'horizon donné.
                    lignes.add(String.format(Locale.ROOT, "%s,%d,coordonnee,,,,,%.1f", carte, n, tempsB));
                    assertTrue(n > 2, "aucune solution OR-Tools pour " + carte + " avec 2 personnages");
                    continue;
                }
                CBilanPlanification bilanB = CBilanPlanification.calculer(personnages);
                lignes.add(ligne(carte, n, "coordonnee", bilanB, tempsB));

                assertEquals(0, bilanB.nbConflits(), "conflit dans la solution coordonnée");
                assertEquals(0, bilanB.nbBloques());
            }
        }
        // Dans le couloir, deux personnages en sens inverse se gênent forcément en planification indépendante.
        assertTrue(lignes.stream().anyMatch(l -> l.startsWith("couloir,2,independante") && !l.contains(",0,0,")),
                "aucun conflit détecté dans le couloir");

        Path fichier = Path.of("target", "benchmark", "comparaison-approches.csv");
        Files.createDirectories(fichier.getParent());
        Files.write(fichier, lignes, StandardCharsets.UTF_8);
    }

    /**
     * Personnages qui traversent le plateau de gauche à droite et de droite à
     * gauche, sur des lignes différentes.
     */
    private static List<CPersonnage> scenario(CPlateau plateau, int n) {
        int[] lignesDepart = {7, 3, 11, 1};
        int derniere = plateau.getNbColonnes() - 1;
        List<CPersonnage> personnages = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int l = lignesDepart[i];
            CCase gauche = plateau.getCase(l, 0);
            CCase droite = plateau.getCase(l, derniere);
            boolean versLaDroite = i % 2 == 0;
            personnages.add(new CPersonnage(i + 1, "P" + (i + 1),
                    versLaDroite ? gauche : droite, versLaDroite ? droite : gauche, 1));
        }
        // Le personnage 2 part en sens inverse sur la même ligne que le premier : conflit garanti.
        if (n >= 2) {
            personnages.set(1, new CPersonnage(2, "P2", plateau.getCase(7, derniere - 1),
                    plateau.getCase(7, 1), 1));
        }
        return personnages;
    }

    private static String ligne(String carte, int n, String approche, CBilanPlanification b, double tempsMs) {
        return String.format(Locale.ROOT, "%s,%d,%s,%d,%d,%d,%d,%.1f", carte, n, approche,
                b.coutTotal(), b.duree(), b.nbConflits(), b.nbBloques(), tempsMs);
    }
}
