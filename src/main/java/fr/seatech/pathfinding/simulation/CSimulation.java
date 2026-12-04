package fr.seatech.pathfinding.simulation;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.EEtatPersonnage;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.CConflit;
import fr.seatech.pathfinding.simulation.CDetecteurConflits.ETypeConflit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Moteur de simulation temporelle : fait avancer les personnages pas à pas
 * dans un thread dédié, avec pause, reprise et exécution pas-à-pas.
 * <p>
 * À chaque pas, chaque personnage avance d'une case le long de sa
 * trajectoire planifiée. Les conflits sont détectés et signalés, mais les
 * personnages suivent quand même leur trajectoire : on observe ainsi les
 * conflits que produit une planification indépendante.
 * <p>
 * Les notifications de l'écouteur sont émises depuis le thread de
 * simulation : l'interface doit les reporter dans son propre thread.
 */
public class CSimulation implements Runnable {

    /** Écouteur des événements de la simulation. */
    public interface IEcouteurSimulation {

        /**
         * Appelé après chaque pas de temps.
         *
         * @param temps    le nouveau pas de temps courant
         * @param conflits les conflits détectés pendant ce pas
         */
        void pasEffectue(int temps, List<CConflit> conflits);

        /** Appelé quand tous les personnages sont arrivés ou bloqués. */
        void simulationTerminee();
    }

    private final CPlateau plateau;
    private final List<CPersonnage> personnages;
    private final CDetecteurConflits detecteur;
    private final List<CConflit> historiqueConflits = new ArrayList<>();
    private final Object verrou = new Object();

    private volatile boolean enCours;
    private volatile boolean enPause;
    private int tempsCourant;
    private volatile long delaiMs;
    private Thread thread;
    private IEcouteurSimulation ecouteur;

    /**
     * @param plateau     le plateau
     * @param personnages les personnages (avec leur trajectoire planifiée)
     * @param delaiMs     délai entre deux pas de temps, en millisecondes
     */
    public CSimulation(CPlateau plateau, List<CPersonnage> personnages, long delaiMs) {
        this.plateau = plateau;
        this.personnages = personnages;
        this.delaiMs = delaiMs;
        this.detecteur = new CDetecteurConflits();
        reinitialiser();
    }

    /** @param ecouteur l'objet à prévenir à chaque pas et en fin de simulation */
    public void setEcouteur(IEcouteurSimulation ecouteur) {
        this.ecouteur = ecouteur;
    }

    /** Démarre la simulation dans un nouveau thread. */
    public void demarrer() {
        if (thread != null && thread.isAlive()) {
            reprendre();
            return;
        }
        if (estTerminee()) {
            return;
        }
        enCours = true;
        enPause = false;
        thread = new Thread(this, "simulation");
        thread.setDaemon(true);
        thread.start();
    }

    /** Met la simulation en pause. */
    public void pause() {
        enPause = true;
    }

    /** Reprend la simulation après une pause. */
    public void reprendre() {
        synchronized (verrou) {
            enPause = false;
            verrou.notifyAll();
        }
    }

    /** Arrête définitivement la simulation. */
    public void arreter() {
        enCours = false;
        reprendre();
        if (thread != null) {
            thread.interrupt();
        }
    }

    /**
     * Arrête la simulation et replace les personnages sur leur case de
     * départ, à l'instant 0.
     */
    public synchronized void reinitialiser() {
        arreter();
        tempsCourant = 0;
        historiqueConflits.clear();
        for (CPersonnage p : personnages) {
            p.setPosition(p.getDepart());
            p.setEtat(p.estArrive() ? EEtatPersonnage.ARRIVE : EEtatPersonnage.EN_ATTENTE);
        }
    }

    /** Exécute un seul pas de temps (mode pas-à-pas). */
    public void pasSuivant() {
        List<CConflit> conflits;
        boolean terminee;
        int temps;
        synchronized (this) {
            if (estTerminee()) {
                return;
            }
            conflits = detecteur.detecter(personnages, tempsCourant);
            for (CConflit c : conflits) {
                if (c.type() == ETypeConflit.BLOCAGE) {
                    c.p1().setEtat(EEtatPersonnage.BLOQUE);
                }
            }
            tempsCourant++;
            for (CPersonnage p : personnages) {
                if (p.getEtat() == EEtatPersonnage.BLOQUE) {
                    continue;
                }
                CCase suivante = CDetecteurConflits.caseAuTemps(p, tempsCourant);
                if (suivante != null) {
                    p.setPosition(suivante);
                }
                p.setEtat(p.estArrive() ? EEtatPersonnage.ARRIVE : EEtatPersonnage.EN_DEPLACEMENT);
            }
            historiqueConflits.addAll(conflits);
            terminee = estTerminee();
            if (terminee) {
                enCours = false;
            }
            temps = tempsCourant;
        }
        if (ecouteur != null) {
            ecouteur.pasEffectue(temps, conflits);
            if (terminee) {
                ecouteur.simulationTerminee();
            }
        }
    }

    /** Boucle principale du thread de simulation. */
    @Override
    public void run() {
        try {
            while (enCours && !estTerminee()) {
                synchronized (verrou) {
                    while (enPause && enCours) {
                        verrou.wait();
                    }
                }
                if (!enCours) {
                    break;
                }
                pasSuivant();
                Thread.sleep(delaiMs);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            enCours = false;
        }
    }

    /**
     * @return {@code true} quand chaque personnage est arrivé (et n'a plus à
     *         bouger) ou bloqué
     */
    public synchronized boolean estTerminee() {
        for (CPersonnage p : personnages) {
            if (p.getEtat() == EEtatPersonnage.BLOQUE) {
                continue;
            }
            // Un personnage n'a fini que s'il est sur son but et n'a plus à en bouger.
            if (!p.estArrive() || !CDetecteurConflits.aUneTrajectoireValide(p) || !resteSurSonBut(p)) {
                return false;
            }
        }
        return true;
    }

    /** @return {@code true} si le personnage ne quitte plus sa case but jusqu'à la fin de sa trajectoire */
    private boolean resteSurSonBut(CPersonnage p) {
        List<CCase> cases = p.getTrajectoire().getCases();
        for (int t = tempsCourant; t < cases.size(); t++) {
            if (!cases.get(t).equals(p.getBut())) {
                return false;
            }
        }
        return true;
    }

    /** @return le plateau simulé */
    public CPlateau getPlateau() {
        return plateau;
    }

    /** @return les personnages simulés */
    public List<CPersonnage> getPersonnages() {
        return Collections.unmodifiableList(personnages);
    }

    /** @return une copie de tous les conflits détectés depuis le début */
    public synchronized List<CConflit> getHistoriqueConflits() {
        return new ArrayList<>(historiqueConflits);
    }

    /** @return le pas de temps courant */
    public synchronized int getTempsCourant() {
        return tempsCourant;
    }

    /** @param delaiMs nouveau délai entre deux pas, en millisecondes */
    public void setDelaiMs(long delaiMs) {
        this.delaiMs = delaiMs;
    }

    /** @return {@code true} si la simulation tourne */
    public boolean estEnCours() {
        return enCours;
    }

    /** @return {@code true} si la simulation est en pause */
    public boolean estEnPause() {
        return enPause;
    }
}
