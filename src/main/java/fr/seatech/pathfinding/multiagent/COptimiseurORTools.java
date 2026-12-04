package fr.seatech.pathfinding.multiagent;

import fr.seatech.pathfinding.model.CPersonnage;
import fr.seatech.pathfinding.model.CCase;
import fr.seatech.pathfinding.model.CPlateau;
import fr.seatech.pathfinding.model.CTrajectoire;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;

import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.LinearExprBuilder;
import com.google.ortools.sat.Literal;
import com.google.ortools.Loader;

/**
 * Modèle de planification coordonnée résolu avec Google OR-Tools (CP-SAT).
 * <p>
 * Variables envisagées : x[p][t][c] = 1 si le personnage p est sur la case c
 * au temps t. Contraintes : une case par personnage et par instant,
 * déplacements entre cases voisines, pas deux personnages sur la même case,
 * pas d'échange de cases (croisement). Objectif : minimiser la somme des
 * temps d'arrivée (ou le makespan).
 */
public class COptimiseurORTools {

    private final CPlateau plateau;
    private final int horizon;

    /**
     * @param plateau le plateau
     * @param horizon nombre maximal de pas de temps T
     */
    public COptimiseurORTools(CPlateau plateau, int horizon) {
        this.plateau = plateau;
        this.horizon = horizon;
    }

    /**
     * Construit le modèle CP-SAT, le résout et extrait les trajectoires.
     * <p>
     * Penser à appeler {@code com.google.ortools.Loader.loadNativeLibraries()}
     * une fois avant d'utiliser le solveur.
     *
     * @param personnages les personnages à planifier
     * @return la trajectoire de chaque personnage, ou {@code null} si aucune solution
     */
    public Map<CPersonnage, CTrajectoire> optimiser(List<CPersonnage> personnages) {
        Objects.requireNonNull(personnages, "personnages");
        if (horizon < 0) return null;
        if (personnages.isEmpty()) return new LinkedHashMap<>();
        Loader.loadNativeLibraries();

        List<CCase> cases = new ArrayList<>();
        Map<CCase, Integer> indexCase = new LinkedHashMap<>();
        for (int l = 0; l < plateau.getNbLignes(); l++) {
            for (int c = 0; c < plateau.getNbColonnes(); c++) {
                CCase cellule = plateau.getCase(l, c);
                if (cellule.estTraversable()) {
                    indexCase.put(cellule, cases.size());
                    cases.add(cellule);
                }
            }
        }
        int n = personnages.size(), m = cases.size();
        if (m == 0) return null;

        CpModel model = new CpModel();
        BoolVar[][][] x = new BoolVar[n][horizon + 1][m];
        BoolVar[][] arrive = new BoolVar[n][horizon + 1];
        for (int p = 0; p < n; p++) {
            CPersonnage perso = Objects.requireNonNull(personnages.get(p), "personnage");
            Integer dep = indexCase.get(perso.getDepart()), but = indexCase.get(perso.getBut());
            if (dep == null || but == null) return null;
            for (int t = 0; t <= horizon; t++) {
                LinearExprBuilder unePosition = LinearExpr.newBuilder();
                for (int c = 0; c < m; c++) {
                    x[p][t][c] = model.newBoolVar("x_" + p + "_" + t + "_" + c);
                    unePosition.add(x[p][t][c]);
                }
                model.addEquality(unePosition, 1);
                arrive[p][t] = model.newBoolVar("arrive_" + p + "_" + t);
            }
            model.addEquality(x[p][0][dep], 1);
            model.addEquality(arrive[p][0], dep.equals(but) ? 1 : 0);
            for (int t = 1; t <= horizon; t++) {
                // arrive[t] = arrive[t-1] OU présence au but à l'instant t.
                model.addGreaterOrEqual(arrive[p][t], arrive[p][t - 1]);
                model.addGreaterOrEqual(arrive[p][t], x[p][t][but]);
                model.addLessOrEqual(arrive[p][t], LinearExpr.sum(new Literal[]{arrive[p][t - 1], x[p][t][but]}));
                for (int c = 0; c < m; c++) {
                    CCase destination = cases.get(c);
                    LinearExprBuilder predecessors = LinearExpr.newBuilder();
                    // L'attente est permise sur toute case pour laisser passer les autres agents.
                    predecessors.add(x[p][t - 1][c]);
                    for (CCase voisin : plateau.getVoisins(destination)) {
                        predecessors.add(x[p][t - 1][indexCase.get(voisin)]);
                    }
                    model.addLessOrEqual(x[p][t][c], predecessors);
                }
                model.addImplication(arrive[p][t - 1], x[p][t][but]);
            }
            model.addEquality(x[p][horizon][but], 1);
        }

        for (int t = 0; t <= horizon; t++) {
            for (int c = 0; c < m; c++) {
                LinearExprBuilder capacite = LinearExpr.newBuilder();
                for (int p = 0; p < n; p++) capacite.add(x[p][t][c]);
                model.addLessOrEqual(capacite, 1);
            }
            if (t > 0) {
                for (int p = 0; p < n; p++) for (int q = p + 1; q < n; q++) {
                    for (CCase a : cases) for (CCase b : plateau.getVoisins(a)) {
                        model.addLessOrEqual(LinearExpr.sum(new Literal[]{
                                x[p][t - 1][indexCase.get(a)], x[q][t - 1][indexCase.get(b)],
                                x[p][t][indexCase.get(b)], x[q][t][indexCase.get(a)]}), 3);
                    }
                }
            }
        }
        LinearExprBuilder objectif = LinearExpr.newBuilder();
        for (int p = 0; p < n; p++) for (int t = 0; t < horizon; t++) objectif.addTerm(arrive[p][t].not(), 1);
        model.minimize(objectif);
        CpSolver solver = new CpSolver();
        CpSolverStatus status = solver.solve(model);
        if (status != CpSolverStatus.OPTIMAL && status != CpSolverStatus.FEASIBLE) return null;

        Map<CPersonnage, CTrajectoire> resultat = new LinkedHashMap<>();
        for (int p = 0; p < n; p++) {
            CTrajectoire trajectoire = new CTrajectoire();
            for (int t = 0; t <= horizon; t++) for (int c = 0; c < m; c++) {
                if (solver.booleanValue(x[p][t][c])) { trajectoire.ajouterCase(cases.get(c)); break; }
            }
            resultat.put(personnages.get(p), trajectoire);
        }
        return resultat;
    }

    /** @return l'horizon temporel T */
    public int getHorizon() {
        return horizon;
    }
}
