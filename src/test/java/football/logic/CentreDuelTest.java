package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static football.model.Position.*;
import static org.junit.jupiter.api.Assertions.*;

/** duel กลางสนาม: โบนัส Defense ของ CB, กลางสู้กลาง (Passing), และ MW สู้ MF */
class CentreDuelTest {
    private static final double EPS = 1e-9;

    /** ค่าพลังเริ่มต้นของทุกคน: 4 ทุกด้าน (รวม 24) */
    private static Player player(String name, Position pos, int pace, int passing, int heading, int defense) {
        return new Player(name, pos, pace, passing, heading, 4, 24 - pace - passing - heading - 4 - defense, defense);
    }

    private static List<Player> bench() {
        return List.of(new GoalKeeper("BG", 4, 4, 4, 3, 3, 3, 3), player("b1", CENTER_BACK, 4, 4, 4, 4),
                player("b2", MIDFIELD, 4, 4, 4, 4), player("b3", STRIKER, 4, 4, 4, 4), player("b4", MIDWING, 4, 4, 4, 4));
    }

    /** ทีม 4-4-2; override ให้ตำแหน่งที่ระบุใช้ผู้เล่นตามที่สร้าง ที่เหลือใช้ค่า 4 ล้วน */
    private static TeamSetup team(String name, Map<Position, Function<String, Player>> override) {
        Formation f = new Formation442();
        Map<Slot, Player> m = new LinkedHashMap<>();
        for (Slot s : f.getLineupSlots()) {
            Position pos = s.getPosition();
            if (pos == GOALKEEPER) m.put(s, new GoalKeeper(name + "G", 4, 4, 4, 3, 3, 3, 3));
            else if (override.containsKey(pos)) m.put(s, override.get(pos).apply(name + s));
            else m.put(s, player(name + s, pos, 4, 4, 4, 4));
        }
        return TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, m, bench());
    }

    private static TeamSetup plain(String name) {
        return team(name, Map.of());
    }

    private static double share(double pointDiff) {
        return Math.max(-TacticalEdge.DUEL_MAX, Math.min(TacticalEdge.DUEL_MAX, pointDiff * TacticalEdge.DUEL_SHARE_PER_POINT));
    }

    @Test
    void centreBackDefenseIsAnAdditiveBonusForItsOwnTeam() {
        TeamSetup opponent = plain("O");
        TeamSetup solid = team("S", Map.of(CENTER_BACK, n -> player(n, CENTER_BACK, 3, 4, 2, 7)));
        TeamSetup average = team("A", Map.of(CENTER_BACK, n -> player(n, CENTER_BACK, 3, 4, 3, 6)));

        double diff = TacticalEdge.of(solid, opponent).duels() - TacticalEdge.of(average, opponent).duels();

        assertEquals(TacticalEdge.CB_DEFENSE_SHARE_PER_POINT, diff, EPS);
    }

    @Test
    void centreBackDefenseBonusIsCapped() {
        TeamSetup opponent = plain("O");
        TeamSetup wall = team("W", Map.of(CENTER_BACK, n -> player(n, CENTER_BACK, 1, 4, 1, 10)));
        TeamSetup sieve = team("V", Map.of(CENTER_BACK, n -> player(n, CENTER_BACK, 4, 4, 4, 1)));

        double diff = TacticalEdge.of(wall, opponent).duels() - TacticalEdge.of(sieve, opponent).duels();

        assertEquals(2 * TacticalEdge.CB_DEFENSE_MAX, diff, EPS);
    }

    @Test
    void betterMidfieldPassingWinsTheMidfieldDuel() {
        TeamSetup opponent = plain("O");
        TeamSetup passers = team("P", Map.of(MIDFIELD, n -> player(n, MIDFIELD, 4, 6, 2, 4)));
        TeamSetup normal = plain("N");

        double diff = TacticalEdge.of(passers, opponent).duels() - TacticalEdge.of(normal, opponent).duels();

        // MF 2 คน Passing 6 จาก MF+MW 4 คน => Passing เฉลี่ย 5 เทียบ 4 = +1 แต้ม
        assertEquals(TacticalEdge.MIDFIELD_PASSING_WEIGHT * share(1), diff, EPS);
    }

    @Test
    void aMidfieldWithPoorPassingLosesTheDuel() {
        TeamSetup opponent = plain("O");
        TeamSetup runners = team("R", Map.of(MIDFIELD, n -> player(n, MIDFIELD, 6, 2, 2, 6)));
        TeamSetup normal = plain("N");

        double diff = TacticalEdge.of(runners, opponent).duels() - TacticalEdge.of(normal, opponent).duels();

        assertTrue(diff < 0);
    }

    @Test
    void midfieldDuelIsSkippedWhenTheOpponentHasNoMidfield() {
        TeamSetup opponent = plain("O");
        TeamSetup lone = opponent;
        for (Player p : opponent.getStarters()) {
            if (p.getPosition() == MIDFIELD || p.getPosition() == MIDWING) lone = lone.withoutPlayer(p);
        }
        TeamSetup passers = team("P", Map.of(MIDFIELD, n -> player(n, MIDFIELD, 4, 6, 2, 4)));
        TeamSetup normal = plain("N");

        // Passing ของ MF มีผลแค่คู่กลางสู้กลาง ซึ่งถูกข้ามเมื่อฝั่งตรงข้ามไม่มีกองกลาง
        assertEquals(TacticalEdge.of(normal, lone).duels(), TacticalEdge.of(passers, lone).duels(), EPS);
    }

    @Test
    void midfieldDefenseCountsMoreThanPaceAgainstWingers() {
        TeamSetup creative = team("C", Map.of(MIDWING, n -> player(n, MIDWING, 6, 8, 1, 4))); // MW_ATTACK = 0.6x6 + 0.4x8 = 6.8 (ไม่ชนเพดานคู่)
        TeamSetup base = plain("S"); // MF Pace 4 / Defense 4
        TeamSetup tougher = team("T", Map.of(MIDFIELD, n -> player(n, MIDFIELD, 4, 4, 3, 5))); // Defense +1
        TeamSetup faster = team("F", Map.of(MIDFIELD, n -> player(n, MIDFIELD, 5, 4, 3, 4)));  // Pace +1

        double baseDuels = TacticalEdge.of(creative, base).duels();
        double defenseDiff = TacticalEdge.of(creative, tougher).duels() - baseDuels;
        double paceDiff = TacticalEdge.of(creative, faster).duels() - baseDuels;

        // MF_DEFEND = 0.4 Pace + 0.6 Defense : Defense +1 => +0.6 แต้ม, Pace +1 => +0.4 แต้ม (ผลลบต่อฝั่งบุก) น้ำหนัก MW_MF_WEIGHT
        // (Passing ของ MF ฝ่ายรับเท่าเดิม จึงไม่กระทบคู่กลางสู้กลาง)
        assertEquals(-TacticalEdge.MW_MF_WEIGHT * TacticalEdge.MF_DEFEND_DEFENSE_WEIGHT * TacticalEdge.DUEL_SHARE_PER_POINT,
                defenseDiff, EPS);
        assertEquals(-TacticalEdge.MW_MF_WEIGHT * TacticalEdge.MF_DEFEND_PACE_WEIGHT * TacticalEdge.DUEL_SHARE_PER_POINT,
                paceDiff, EPS);
        assertTrue(defenseDiff < paceDiff);
    }

    @Test
    void midfieldDefendWeightsSumToOneWithDefenseHeavier() {
        assertEquals(1.0, TacticalEdge.MF_DEFEND_PACE_WEIGHT + TacticalEdge.MF_DEFEND_DEFENSE_WEIGHT, EPS);
        assertTrue(TacticalEdge.MF_DEFEND_DEFENSE_WEIGHT > TacticalEdge.MF_DEFEND_PACE_WEIGHT);
    }
}
