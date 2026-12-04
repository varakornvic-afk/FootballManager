package football.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static football.model.Position.*;
import static org.junit.jupiter.api.Assertions.*;

class TeamSetupTest {

    private static Formation formation442() {
        return new Formation442();
    }

    private static Player gk(String name) {
        return new GoalKeeper(name, 4, 4, 4, 3, 3, 3, 3);
    }

    private static Player outfield(String name, Position position) {
        return new Player(name, position, 4, 4, 4, 4, 4, 4);
    }

    private static List<Player> lineup() {
        return new ArrayList<>(List.of(
                gk("GK1"),
                outfield("CB1", CENTER_BACK), outfield("CB2", CENTER_BACK),
                outfield("FB1", FULLBACK), outfield("FB2", FULLBACK),
                outfield("MF1", MIDFIELD), outfield("MF2", MIDFIELD),
                outfield("MW1", MIDWING), outfield("MW2", MIDWING),
                outfield("ST1", STRIKER), outfield("ST2", STRIKER)));
    }

    private static List<Player> bench() {
        return new ArrayList<>(List.of(
                gk("GK2"), outfield("BCB", CENTER_BACK), outfield("BMF", MIDFIELD),
                outfield("BFW", FRONTWING), outfield("BST", STRIKER)));
    }

    private static TeamSetup setup(List<Player> starters, List<Player> bench) {
        return TeamSetup.create(new CounterAttack(), formation442(), Stance.NORMAL, starters, bench);
    }

    private static Player find(List<Player> players, String name) {
        return players.stream().filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void createRejectsInvalidSquads() {
        // 1. จำนวนตัวจริงไม่ครบ 11 คน (ต้องโยน Exception)
        List<Player> invalidStarters = new ArrayList<>(lineup().subList(0, 10));
        assertThrows(IllegalArgumentException.class, () -> setup(invalidStarters, bench()));

        // 2. จำนวนสำรองไม่ครบ 5 คน (ต้องโยน Exception)
        List<Player> invalidBench = new ArrayList<>(bench().subList(0, 4));
        assertThrows(IllegalArgumentException.class, () -> setup(lineup(), invalidBench));

        // 3. ค่าแผนการเล่น/ตัวผู้เล่นเป็น null (ต้องโยน Exception)
        assertThrows(IllegalArgumentException.class,
                () -> TeamSetup.create(null, formation442(), Stance.NORMAL, lineup(), bench()));
    }

    @Test
    void playersInTheirOwnPositionGetNoPenalty() {
        TeamSetup s = setup(lineup(), bench());
        for (Player p : s.getStarters()) {
            assertEquals(p.getPosition(), s.assignedPosition(p));
        }
    }

    @Test
    void outOfPositionPlayerIsPenalisedByDistance() {
        List<Player> l = lineup();
        l.set(10, outfield("FW1", FRONTWING)); // ไม่มีช่อง Frontwing ใน 4-4-2 ต้องไปลง Striker
        TeamSetup s = setup(l, bench());
        Player fw = find(l, "FW1");
        assertEquals(STRIKER, s.assignedPosition(fw));
    }

    @Test
    void substitutionRulesAreEnforced() {
        List<Player> l = lineup();
        List<Player> b = bench();
        TeamSetup s = setup(l, b);
        Player cb1 = find(l, "CB1");
        Player cb2 = find(l, "CB2");
        Player gk1 = find(l, "GK1");
        Player gk2 = find(b, "GK2");
        Player bcb = find(b, "BCB");
        Player bmf = find(b, "BMF");

        assertThrows(IllegalArgumentException.class, () -> s.withSubstitution(bcb, bmf));
        assertThrows(IllegalArgumentException.class, () -> s.withSubstitution(cb1, cb2));
        assertThrows(IllegalArgumentException.class, () -> s.withSubstitution(gk1, bcb));
        assertThrows(IllegalArgumentException.class, () -> s.withSubstitution(cb1, gk2));
        assertDoesNotThrow(() -> s.withSubstitution(gk1, gk2));
    }

    @Test
    void atMostThreeSubstitutions() {
        List<Player> l = lineup();
        List<Player> b = bench();
        TeamSetup start = setup(l, b);
        TeamSetup s = start
                .withSubstitution(find(l, "CB1"), find(b, "BCB"))
                .withSubstitution(find(l, "MF1"), find(b, "BMF"))
                .withSubstitution(find(l, "ST1"), find(b, "BST"));

        assertTrue(s.getStarters().contains(find(b, "BCB")));
        assertFalse(s.getStarters().contains(find(l, "CB1")));
        assertFalse(s.getBench().contains(find(b, "BCB")));
        assertEquals(2, s.getBench().size());
        assertThrows(IllegalStateException.class,
                () -> s.withSubstitution(find(l, "FB1"), find(b, "BFW")));
    }

    @Test
    void positionFactorsAreOrderedByDistance() {
        assertEquals(1.0, TeamSetup.positionFactor(0), 1e-9);
        assertTrue(TeamSetup.positionFactor(1) > TeamSetup.positionFactor(2));
        assertTrue(TeamSetup.positionFactor(2) > TeamSetup.positionFactor(3));
    }
}