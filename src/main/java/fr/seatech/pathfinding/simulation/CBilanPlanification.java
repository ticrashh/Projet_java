package fr.seatech.pathfinding.simulation;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CTrajectoire;

import java.util.List;

/**
 * Indicateurs d'une planification multi-agents, utilisés pour comparer
 * l'approche indépendante et l'approche coordonnée.
 *
 * @param coutTotal  somme des coûts des trajectoires jusqu'à l'arrivée
 * @param duree      instant d'arrivée du dernier personnage (makespan)
 * @param nbConflits nombre de conflits prévus (collisions, croisements, blocages)
 * @param nbBloques  nombre de personnages sans trajectoire valide
 */
public record CBilanPlanification(int coutTotal, int duree, int nbConflits, int nbBloques) {

    /**
     * Calcule le bilan des trajectoires actuellement affectées aux personnages.
     *
     * @param personnages les personnages, avec leur trajectoire
     * @return le bilan
     */
    public static CBilanPlanification calculer(List<CPersonnage> personnages) {
        int cout = 0;
        int duree = 0;
        int bloques = 0;
        for (CPersonnage p : personnages) {
            if (!CDetecteurConflits.aUneTrajectoireValide(p)) {
                bloques++;
                continue;
            }
            int arrivee = tempsArrivee(p);
            cout += coutJusquA(p.getTrajectoire(), arrivee);
            duree = Math.max(duree, arrivee);
        }
        int conflits = new CDetecteurConflits().analyser(personnages).size();
        return new CBilanPlanification(cout, duree, conflits, bloques);
    }

    /**
     * @param p un personnage dont la trajectoire est valide
     * @return l'instant à partir duquel il reste sur son but
     */
    public static int tempsArrivee(CPersonnage p) {
        List<CCase> cases = p.getTrajectoire().getCases();
        int t = cases.size() - 1;
        while (t > 0 && cases.get(t - 1).equals(p.getBut())) {
            t--;
        }
        return t;
    }

    /**
     * Coût d'une trajectoire jusqu'à l'arrivée : l'attente sur la case but
     * après l'arrivée (trajectoires OR-Tools) n'est pas comptée.
     *
     * @param trajectoire la trajectoire
     * @param arrivee     l'instant d'arrivée
     * @return la somme des coûts des cases entrées jusqu'à cet instant
     */
    public static int coutJusquA(CTrajectoire trajectoire, int arrivee) {
        int cout = 0;
        List<CCase> cases = trajectoire.getCases();
        for (int t = 1; t <= arrivee; t++) {
            cout += cases.get(t).getCout();
        }
        return cout;
    }
}
