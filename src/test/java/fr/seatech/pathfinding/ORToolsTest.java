package fr.seatech.pathfinding;

import org.junit.jupiter.api.Test;
import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.multiagent.COptimiseurORTools;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Vérification du modèle OR-Tools sur de petits plateaux : absence de
 * collisions et de croisements dans les trajectoires produites.
 */
class ORToolsTest {

    @Test
    void aucuneCollisionNiCroisement() {
        CPlateau plateau = new CPlateau(3, 3);
        CPersonnage a = new CPersonnage(1, "A", plateau.getCase(0, 0), plateau.getCase(2, 2), 1);
        CPersonnage b = new CPersonnage(2, "B", plateau.getCase(0, 2), plateau.getCase(2, 0), 1);

        Map<CPersonnage, CTrajectoire> resultat = new COptimiseurORTools(plateau, 8).optimiser(List.of(a, b));

        assertNotNull(resultat);
        assertEquals(2, resultat.size());
        assertEquals(a.getBut(), resultat.get(a).getCaseAuTemps(8));
        assertEquals(b.getBut(), resultat.get(b).getCaseAuTemps(8));
        for (int t = 0; t <= 8; t++) {
            CCase aCourante = resultat.get(a).getCaseAuTemps(t);
            CCase bCourante = resultat.get(b).getCaseAuTemps(t);
            assertNotEquals(aCourante, bCourante, "collision au temps " + t);
            if (t > 0) {
                assertFalse(resultat.get(a).getCaseAuTemps(t - 1).equals(bCourante)
                                && resultat.get(b).getCaseAuTemps(t - 1).equals(aCourante),
                        "croisement au temps " + t);
            }
        }
    }

    @Test
    void plateauSansSolutionRetourneNull() {
        CPlateau plateau = new CPlateau(1, 3);
        CPersonnage a = new CPersonnage(1, "A", plateau.getCase(0, 0), plateau.getCase(0, 2), 1);
        CPersonnage b = new CPersonnage(2, "B", plateau.getCase(0, 2), plateau.getCase(0, 0), 1);

        assertNull(new COptimiseurORTools(plateau, 5).optimiser(List.of(a, b)));
    }
}
