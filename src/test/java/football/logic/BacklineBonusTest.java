package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * โบนัสจากแผงหลัง: Shoot เฉลี่ยของ FB+CB ในสนามเหนือค่าเริ่มนับช่วยให้ทั้งทีมจบสกอร์ง่ายขึ้น (ทุกแผน ไม่มีโทษ)
 * และ Heading ของ CB ทีมรับลดโบนัสโหม่งของ ST ในแผน Wide Play
 * (stats = pace, passing, heading, stamina, shoot, defense ผลรวมต้อง 24)
 */
class BacklineBonusTest {
    private static final double EPS = 1e-9;
    private static final int[] BAL = {4, 4, 4, 4, 4, 4};

    private static TeamSetup team(String prefix, Tactic tactic, int[] fullbackStats, int[] centreBackStats) {
        Formation f = new Formation442();
        List<Player> starters = new ArrayList<>();
        starters.add(new GoalKeeper(prefix + "GK", 2, 3, 2, 3, 2, 3, 9));
        int n = 0;
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < f.getSlots().count(pos); i++) {
                int[] q = pos == Position.FULLBACK ? fullbackStats : pos == Position.CENTER_BACK ? centreBackStats : BAL;
                starters.add(new Player(prefix + n++, pos, q[0], q[1], q[2], q[3], q[4], q[5]));
            }
        }
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) bench.add(new Player(prefix + "B" + i, starters.get(1 + 2 * i).getPosition(), 4, 4, 4, 4, 4, 4));
        return TeamSetup.create(tactic, f, Stance.NORMAL, starters, bench);
    }

    private static Player shooterAt(TeamSetup t, Position pos) {
        return t.getStarters().stream().filter(p -> p.getPosition() == pos).findFirst().orElseThrow();
    }

    private static double chance(TeamSetup attacker, TeamSetup defender, Position shooterPos) {
        return MatchEngine.shotConversionChance(attacker, defender, shooterAt(attacker, shooterPos));
    }

    private static final int[] SHOOT_3 = {4, 4, 4, 5, 3, 4};
    private static final int[] SHOOT_2 = {4, 5, 4, 5, 2, 4};
    private static final int[] SHOOT_1 = {5, 5, 4, 5, 1, 4};
    private static final int[] SHOOT_6 = {3, 3, 3, 5, 6, 4};   // Defense 4 เท่ากับ SHOOT_8 (แผน Counter Attack ดู Defense ของแบ็กด้วย)
    private static final int[] SHOOT_8 = {3, 3, 3, 3, 8, 4};

    @Test
    void backlineShootFollowsPerPointRateAboveTheThreshold() {
        TeamSetup defender = team("D", new CounterAttack(), BAL, BAL);
        TeamSetup two = team("T", new CounterAttack(), SHOOT_2, SHOOT_2);   // เฉลี่ย 2 => 0.5 แต้มเหนือค่าเริ่มนับ
        TeamSetup one = team("O", new CounterAttack(), SHOOT_1, SHOOT_1);   // เฉลี่ย 1 => ต่ำกว่าค่าเริ่มนับ ได้ 0

        double diff = chance(two, defender, Position.MIDFIELD) - chance(one, defender, Position.MIDFIELD);

        assertEquals(0.5 * MatchEngine.BACKLINE_SHOOT_PER_POINT, diff, EPS);
    }

    @Test
    void backlineShootBelowTheThresholdIsNotPunished() {
        TeamSetup defender = team("D", new CounterAttack(), BAL, BAL);
        TeamSetup allOne = team("A", new CounterAttack(), SHOOT_1, SHOOT_1);     // เฉลี่ย 1.0
        TeamSetup atThreshold = team("B", new CounterAttack(), SHOOT_1, SHOOT_2); // เฉลี่ย 1.5 = ค่าเริ่มนับ
        assertEquals(chance(allOne, defender, Position.MIDFIELD), chance(atThreshold, defender, Position.MIDFIELD), EPS);
    }

    @Test
    void backlineShootBonusIsCapped() {
        TeamSetup defender = team("D", new CounterAttack(), BAL, BAL);
        TeamSetup eight = team("E", new CounterAttack(), SHOOT_8, SHOOT_8);
        TeamSetup six = team("S", new CounterAttack(), SHOOT_6, SHOOT_6);
        // ทั้งคู่เกินเพดาน ผลต้องเท่ากัน
        assertEquals(chance(six, defender, Position.MIDFIELD), chance(eight, defender, Position.MIDFIELD), EPS);
    }

    @Test
    void backlineShootBonusAppliesToEveryTactic() {
        TeamSetup defender = team("D", new WidePlay(), BAL, BAL);
        for (Tactic tactic : new Tactic[]{new CounterAttack(), new Possession(), new WidePlay()}) {
            TeamSetup high = team("H", tactic, SHOOT_3, SHOOT_3);
            TeamSetup low = team("L", tactic, SHOOT_1, SHOOT_1);
            assertTrue(chance(high, defender, Position.MIDFIELD) > chance(low, defender, Position.MIDFIELD));
        }
    }

    @Test
    void averageShootReadsOnlyTheRequestedPositions() {
        TeamSetup t = team("A", new CounterAttack(), SHOOT_3, SHOOT_1);
        assertEquals(2.0, MatchEngine.averageShoot(t, Position.FULLBACK, Position.CENTER_BACK), EPS);
        assertEquals(0.0, MatchEngine.averageShoot(t, Position.FRONTWING), EPS); // 4-4-2 ไม่มี FRONTWING
    }

    // กองกลาง (MF): Shoot เฉลี่ยเกินค่ากลางช่วยยิงไกล แยกจากแนวหลัง

    private static TeamSetup midfieldTeam(String prefix, int[] midfieldStats) {
        Formation f = new Formation442();
        List<Player> starters = new ArrayList<>();
        starters.add(new GoalKeeper(prefix + "GK", 2, 3, 2, 3, 2, 3, 9));
        int n = 0;
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < f.getSlots().count(pos); i++) {
                int[] q = pos == Position.MIDFIELD ? midfieldStats : BAL;
                starters.add(new Player(prefix + n++, pos, q[0], q[1], q[2], q[3], q[4], q[5]));
            }
        }
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) bench.add(new Player(prefix + "B" + i, starters.get(1 + 2 * i).getPosition(), 4, 4, 4, 4, 4, 4));
        return TeamSetup.create(new CounterAttack(), f, Stance.NORMAL, starters, bench);
    }

    @Test
    void midfieldShootAboveTheNeutralValueHelpsTheWholeTeamAndIsCapped() {
        TeamSetup defender = team("D", new CounterAttack(), BAL, BAL);
        TeamSetup neutral = midfieldTeam("N", SHOOT_3);   // เฉลี่ย 3.0 = ค่ากลาง ไม่ได้โบนัส
        TeamSetup four = midfieldTeam("F", BAL);          // Shoot 4: (4 - 3.0) x 0.03
        TeamSetup eight = midfieldTeam("E", SHOOT_8);     // เกินเพดาน
        TeamSetup low = midfieldTeam("L", SHOOT_1);       // ต่ำกว่าค่ากลางไม่ถูกหัก

        double base = chance(neutral, defender, Position.STRIKER);
        assertEquals(MatchEngine.MIDFIELD_SHOOT_PER_POINT, chance(four, defender, Position.STRIKER) - base, EPS);
        assertEquals(MatchEngine.MIDFIELD_SHOOT_MAX, chance(eight, defender, Position.STRIKER) - base, EPS);
        assertEquals(0.0, chance(low, defender, Position.STRIKER) - base, EPS);
    }

    // Wide Play: Heading ของ CB ทีมรับเกินค่ากลางลดโอกาสยิงเข้าของ ST ต่ำกว่าค่ากลางเพิ่ม (โทษเบากว่าโบนัส)

    private static final int[] CB_HEAD_5 = {4, 4, 5, 4, 3, 4};   // ค่ากลาง ไม่ลด
    private static final int[] CB_HEAD_6 = {4, 4, 6, 4, 2, 4};
    private static final int[] CB_HEAD_8 = {3, 3, 8, 4, 2, 4};

    @Test
    void strongHeadingCentreBacksLowerTheWidePlayStrikerChance() {
        TeamSetup attacker = team("A", new WidePlay(), BAL, BAL);
        double neutral = chance(attacker, team("N", new CounterAttack(), BAL, CB_HEAD_5), Position.STRIKER);
        double six = chance(attacker, team("S", new CounterAttack(), BAL, CB_HEAD_6), Position.STRIKER);

        assertEquals(MatchEngine.WIDE_CB_HEADING_PER_POINT, neutral - six, EPS);
    }

    @Test
    void weakHeadingCentreBacksRaiseTheWidePlayStrikerChanceWithALighterCap() {
        TeamSetup attacker = team("A", new WidePlay(), BAL, BAL);
        double neutral = chance(attacker, team("N", new CounterAttack(), BAL, CB_HEAD_5), Position.STRIKER);
        double weak = chance(attacker, team("W", new CounterAttack(), BAL, BAL), Position.STRIKER); // Heading 4: (4-5) x 0.04 = -0.04 => ชนเพดานโทษ

        assertEquals(MatchEngine.WIDE_CB_HEADING_PENALTY_MAX, weak - neutral, EPS);
        assertTrue(MatchEngine.WIDE_CB_HEADING_PENALTY_MAX < MatchEngine.WIDE_CB_HEADING_MAX);
    }

    @Test
    void centreBackHeadingReductionIsCapped() {
        TeamSetup attacker = team("A", new WidePlay(), BAL, BAL);
        double neutral = chance(attacker, team("N", new CounterAttack(), BAL, CB_HEAD_5), Position.STRIKER);
        double eight = chance(attacker, team("E", new CounterAttack(), BAL, CB_HEAD_8), Position.STRIKER);

        assertEquals(MatchEngine.WIDE_CB_HEADING_MAX, neutral - eight, EPS);
    }

    @Test
    void centreBackHeadingDoesNotMatterWhenTheShooterIsNotAStriker() {
        TeamSetup attacker = team("A", new WidePlay(), BAL, BAL);
        assertEquals(chance(attacker, team("N", new CounterAttack(), BAL, CB_HEAD_5), Position.MIDFIELD),
                chance(attacker, team("E", new CounterAttack(), BAL, CB_HEAD_8), Position.MIDFIELD), EPS);
    }

    @Test
    void centreBackHeadingDoesNotMatterOutsideWidePlay() {
        TeamSetup attacker = team("A", new CounterAttack(), BAL, BAL);
        assertEquals(chance(attacker, team("N", new CounterAttack(), BAL, CB_HEAD_5), Position.STRIKER),
                chance(attacker, team("E", new CounterAttack(), BAL, CB_HEAD_8), Position.STRIKER), EPS);
    }
}
