package fr.seatech.pathfinding;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.model.EEtatPersonnage;
import fr.seatech.pathfinding.simulation.CDetecteurConflits;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.CConflit;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.ETypeConflit;
import fr.seatech.pathfinding.simulation.CSimulation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Vérification de la détection des conflits et du déroulement de la
 * simulation sur de petits plateaux, avec des trajectoires écrites à la main.
 */
class SimulationTest {

    private final CPlateau plateau = new CPlateau(3, 3);

    /** Crée un personnage qui suit les cases données ({ligne, colonne}). */
    private CPersonnage personnage(int id, int[]... cases) {
        CTrajectoire trajectoire = new CTrajectoire();
        for (int[] c : cases) {
            trajectoire.ajouterCase(plateau.getCase(c[0], c[1]));
        }
        CCase depart = plateau.getCase(cases[0][0], cases[0][1]);
        CCase but = plateau.getCase(cases[cases.length - 1][0], cases[cases.length - 1][1]);
        CPersonnage p = new CPersonnage(id, "P" + id, depart, but, 1);
        p.setTrajectoire(trajectoire);
        return p;
    }

    @Test
    void collisionSurLaMemeCase() {
        CPersonnage a = personnage(1, new int[]{0, 0}, new int[]{0, 1}, new int[]{0, 2});
        CPersonnage b = personnage(2, new int[]{1, 1}, new int[]{0, 1}, new int[]{0, 0});

        List<CConflit> conflits = new CDetecteurConflits().detecter(List.of(a, b), 0);

        assertEquals(1, conflits.size());
        assertEquals(ETypeConflit.COLLISION, conflits.get(0).type());
        assertEquals(plateau.getCase(0, 1), conflits.get(0).lieu());
    }

    @Test
    void croisementQuandDeuxPersonnagesEchangentLeursCases() {
        CPersonnage a = personnage(1, new int[]{0, 0}, new int[]{0, 1});
        CPersonnage b = personnage(2, new int[]{0, 1}, new int[]{0, 0});

        List<CConflit> conflits = new CDetecteurConflits().detecter(List.of(a, b), 0);

        assertEquals(1, conflits.size());
        assertEquals(ETypeConflit.CROISEMENT, conflits.get(0).type());
    }

    @Test
    void aucunConflitSurDesCheminsSepares() {
        CPersonnage a = personnage(1, new int[]{0, 0}, new int[]{0, 1}, new int[]{0, 2});
        CPersonnage b = personnage(2, new int[]{2, 0}, new int[]{2, 1}, new int[]{2, 2});

        assertTrue(new CDetecteurConflits().analyser(List.of(a, b)).isEmpty());
    }

    @Test
    void personnageSansTrajectoireEstBloque() {
        CPersonnage a = new CPersonnage(1, "P1", plateau.getCase(0, 0), plateau.getCase(2, 2), 1);

        List<CConflit> conflits = new CDetecteurConflits().detecter(List.of(a), 0);

        assertEquals(1, conflits.size());
        assertEquals(ETypeConflit.BLOCAGE, conflits.get(0).type());
    }

    @Test
    void pasAPasJusquALArrivee() {
        CPersonnage a = personnage(1, new int[]{0, 0}, new int[]{0, 1}, new int[]{0, 2});
        CPersonnage b = new CPersonnage(2, "P2", plateau.getCase(2, 0), plateau.getCase(2, 2), 1);
        CSimulation simulation = new CSimulation(plateau, List.of(a, b), 0);

        simulation.pasSuivant();
        assertEquals(plateau.getCase(0, 1), a.getPosition());
        assertEquals(EEtatPersonnage.EN_DEPLACEMENT, a.getEtat());
        assertEquals(EEtatPersonnage.BLOQUE, b.getEtat());

        simulation.pasSuivant();
        assertEquals(EEtatPersonnage.ARRIVE, a.getEtat());
        assertTrue(simulation.estTerminee());
        assertEquals(2, simulation.getTempsCourant());

        simulation.reinitialiser();
        assertEquals(plateau.getCase(0, 0), a.getPosition());
        assertEquals(0, simulation.getTempsCourant());
    }

    @Test
    void threadDeSimulationVaJusquAuBout() throws InterruptedException {
        CPersonnage a = personnage(1, new int[]{0, 0}, new int[]{1, 0}, new int[]{2, 0}, new int[]{2, 1});
        CSimulation simulation = new CSimulation(plateau, List.of(a), 5);

        simulation.demarrer();
        long limite = System.currentTimeMillis() + 2000;
        while (!simulation.estTerminee() && System.currentTimeMillis() < limite) {
            Thread.sleep(10);
        }

        assertTrue(simulation.estTerminee());
        assertEquals(plateau.getCase(2, 1), a.getPosition());
    }
}
