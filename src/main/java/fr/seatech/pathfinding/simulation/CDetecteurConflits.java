package fr.seatech.pathfinding.simulation;

import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CTrajectoire;
import fr.seatech.pathfinding.model.EEtatPersonnage;

import java.util.ArrayList;
import java.util.List;

/**
 * Détection des conflits entre personnages : collisions sur une même case,
 * croisements (échange de cases) et blocages.
 * <p>
 * Règles retenues :
 * <ul>
 *   <li>un personnage avance d'une case de sa trajectoire par pas de temps ;</li>
 *   <li>un personnage arrivé reste sur sa case but, qui reste donc occupée ;</li>
 *   <li>un personnage est bloqué s'il n'a pas de trajectoire ou si sa
 *       trajectoire ne mène pas à sa case but.</li>
 * </ul>
 * Le détecteur se contente de constater : il ne modifie pas les personnages.
 */
public class CDetecteurConflits {

    /** Types de conflits détectés. */
    public enum ETypeConflit {
        /** Deux personnages sur la même case au même instant. */
        COLLISION,
        /** Deux personnages échangent leurs cases entre t et t+1. */
        CROISEMENT,
        /** Un personnage ne peut plus avancer. */
        BLOCAGE
    }

    /**
     * Conflit détecté à un instant donné.
     *
     * @param type    type de conflit
     * @param p1      premier personnage impliqué
     * @param p2      second personnage impliqué ({@code null} pour un blocage seul)
     * @param instant pas de temps du conflit
     * @param lieu    case concernée
     */
    public record CConflit(ETypeConflit type, CPersonnage p1, CPersonnage p2, int instant, CCase lieu) {

        /** @return une description lisible du conflit */
        @Override
        public String toString() {
            String position = lieu == null ? "?" : "(" + lieu.getLigne() + ", " + lieu.getColonne() + ")";
            return switch (type) {
                case COLLISION -> "t=" + instant + " : collision " + p1.getNom() + " / " + p2.getNom() + " en " + position;
                case CROISEMENT -> "t=" + instant + " : croisement " + p1.getNom() + " / " + p2.getNom() + " vers " + position;
                case BLOCAGE -> "t=" + instant + " : " + p1.getNom() + " bloqué en " + position;
            };
        }
    }

    /**
     * Cherche les conflits au passage de l'instant {@code t} à {@code t + 1}.
     * <p>
     * Les blocages ne sont signalés que pour les personnages qui ne sont pas
     * déjà dans l'état {@link EEtatPersonnage#BLOQUE}, pour ne pas les
     * répéter à chaque pas.
     *
     * @param personnages les personnages de la simulation
     * @param t           pas de temps courant
     * @return la liste des conflits détectés
     */
    public List<CConflit> detecter(List<CPersonnage> personnages, int t) {
        List<CConflit> conflits = new ArrayList<>();

        for (CPersonnage p : personnages) {
            if (p.getEtat() != EEtatPersonnage.BLOQUE && !aUneTrajectoireValide(p)) {
                conflits.add(new CConflit(ETypeConflit.BLOCAGE, p, null, t, p.getPosition()));
            }
        }

        for (int i = 0; i < personnages.size(); i++) {
            CPersonnage p1 = personnages.get(i);
            CCase a0 = caseAuTemps(p1, t);
            CCase a1 = caseAuTemps(p1, t + 1);
            if (a0 == null || a1 == null) {
                continue;
            }
            for (int j = i + 1; j < personnages.size(); j++) {
                CPersonnage p2 = personnages.get(j);
                CCase b0 = caseAuTemps(p2, t);
                CCase b1 = caseAuTemps(p2, t + 1);
                if (b0 == null || b1 == null) {
                    continue;
                }
                if (a1.equals(b1)) {
                    conflits.add(new CConflit(ETypeConflit.COLLISION, p1, p2, t + 1, a1));
                } else if (!a0.equals(a1) && a0.equals(b1) && a1.equals(b0)) {
                    conflits.add(new CConflit(ETypeConflit.CROISEMENT, p1, p2, t + 1, a1));
                }
            }
        }
        return conflits;
    }

    /**
     * Analyse les trajectoires sur toute leur durée, sans lancer de
     * simulation : sert à comparer deux approches de planification.
     * Chaque blocage n'est compté qu'une fois.
     *
     * @param personnages les personnages, avec leur trajectoire
     * @return tous les conflits prévus
     */
    public List<CConflit> analyser(List<CPersonnage> personnages) {
        List<CConflit> conflits = new ArrayList<>();
        for (CPersonnage p : personnages) {
            if (!aUneTrajectoireValide(p)) {
                conflits.add(new CConflit(ETypeConflit.BLOCAGE, p, null, 0, p.getDepart()));
            }
        }
        int duree = dureeMax(personnages);
        for (int t = 0; t < duree; t++) {
            for (CConflit c : detecter(personnages, t)) {
                if (c.type() != ETypeConflit.BLOCAGE) {
                    conflits.add(c);
                }
            }
        }
        return conflits;
    }

    /**
     * Case occupée par un personnage à l'instant {@code t}, d'après sa
     * trajectoire.
     *
     * @param p le personnage
     * @param t le pas de temps
     * @return la case, ou {@code null} si le personnage n'a pas de trajectoire valide
     */
    public static CCase caseAuTemps(CPersonnage p, int t) {
        if (!aUneTrajectoireValide(p)) {
            return null;
        }
        return p.getTrajectoire().getCaseAuTemps(t);
    }

    /**
     * @param p le personnage
     * @return {@code true} si sa trajectoire existe et se termine sur sa case but
     */
    public static boolean aUneTrajectoireValide(CPersonnage p) {
        CTrajectoire trajectoire = p.getTrajectoire();
        if (trajectoire == null || trajectoire.estVide()) {
            return false;
        }
        List<CCase> cases = trajectoire.getCases();
        return cases.get(cases.size() - 1).equals(p.getBut());
    }

    /**
     * @param personnages les personnages
     * @return le nombre de pas nécessaires pour parcourir toutes les trajectoires
     */
    public static int dureeMax(List<CPersonnage> personnages) {
        int duree = 0;
        for (CPersonnage p : personnages) {
            if (aUneTrajectoireValide(p)) {
                duree = Math.max(duree, p.getTrajectoire().getLongueur() - 1);
            }
        }
        return duree;
    }
}
