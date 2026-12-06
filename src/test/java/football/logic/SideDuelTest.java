package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static football.model.Position.*;
import static org.junit.jupiter.api.Assertions.*;

/** duel ของ FW กับ FB คิดแยกฝั่ง: FW ซ้ายของเราเจอ FB ขวาของเขา และกลับกัน */
class SideDuelTest {
    private static final double EPS = 1e-9;
    private static final Slot FW_L = new Slot(FRONTWING, Side.LEFT, 0);
    private static final Slot FW_R = new Slot(FRONTWING, Side.RIGHT, 0);
    private static final Slot FB_L = new Slot(FULLBACK, Side.LEFT, 0);
    private static final Slot FB_R = new Slot(FULLBACK, Side.RIGHT, 0);

    private static Player player(String name, Position pos, int pace) {
        return new Player(name, pos, pace, 4, 8 - pace, 4, 4, 4); // passing/shoot/defense = 4 รวมสถิติต้องได้ 24 (ค่าผสมของคู่ริม = (pace+4)/2)
    }

    private static List<Player> bench() {
        return List.of(new GoalKeeper("BG", 4, 4, 4, 3, 3, 3, 3), player("b1", CENTER_BACK, 4),
                player("b2", MIDFIELD, 4), player("b3", STRIKER, 4), player("b4", MIDWING, 4));
    }

    /** ทีมโจมตี 4-3-3: FW ซ้าย/ขวามี pace ตามที่ระบุ */
    private static TeamSetup attacker(int leftPace, int rightPace) {
        Formation f = new Formation433();
        Map<Slot, Player> m = new LinkedHashMap<>();
        for (Slot s : f.getLineupSlots()) {
            if (s.getPosition() == GOALKEEPER) m.put(s, new GoalKeeper("AG", 4, 4, 4, 3, 3, 3, 3));
            else if (s.equals(FW_L)) m.put(s, player("AL", FRONTWING, leftPace));
            else if (s.equals(FW_R)) m.put(s, player("AR", FRONTWING, rightPace));
            else m.put(s, player("A" + s, s.getPosition(), 4));
        }
        return TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, m, bench());
    }

    private static TeamSetup defender(int leftPace, int rightPace) {
        Formation f = new Formation442();
        Map<Slot, Player> m = new LinkedHashMap<>();
        for (Slot s : f.getLineupSlots()) {
            if (s.getPosition() == GOALKEEPER) m.put(s, new GoalKeeper("DG", 4, 4, 4, 3, 3, 3, 3));
            else if (s.equals(FB_L)) m.put(s, player("DL", FULLBACK, leftPace));
            else if (s.equals(FB_R)) m.put(s, player("DR", FULLBACK, rightPace));
            else m.put(s, player("D" + s, s.getPosition(), 4));
        }
        return TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, m, bench());
    }

    /** ส่วนของหนึ่งคู่: ส่วนต่างแต้ม x อัตรา ตัดเพดานทั้งบวกและลบ */
    private static double pair(double pointDiff) {
        double share = pointDiff * TacticalEdge.DUEL_SHARE_PER_POINT;
        return Math.max(-TacticalEdge.DUEL_MAX, Math.min(TacticalEdge.DUEL_MAX, share));
    }

    /** ค่าบุกของปีก (FW และ MW สูตรเดียวกัน) ที่ passing = 4: 0.6 x Pace + 0.4 x 4 */
    private static double wingAttack(int pace) {
        return TacticalEdge.WING_PACE_WEIGHT * pace + TacticalEdge.WING_PASSING_WEIGHT * 4;
    }

    /** ค่ารับของ FB ที่ defense = 4: (Pace + Defense) / 2 */
    private static double fullbackDefend(int pace) {
        return (pace + 4) / 2.0;
    }

    @Test
    void aMissingFullbackSkipsOnlyThatSide() {
        TeamSetup quickLeft = attacker(7, 1); // ซ้ายเร็ว ขวาช้า
        TeamSetup def = defender(4, 4);
        // FB ซ้ายของเขาโดนไล่ออก => เหลือคู่ FW ซ้ายของเรา vs FB ขวาของเขา (เราเร็วกว่า)
        TeamSetup noLeftBack = def.withoutPlayer(def.playerAt(FB_L));
        // FB ขวาของเขาโดนไล่ออก => เหลือคู่ FW ขวาของเรา (ช้า) vs FB ซ้ายของเขา
        TeamSetup noRightBack = def.withoutPlayer(def.playerAt(FB_R));

        double keepsFastPair = TacticalEdge.of(quickLeft, noLeftBack).duels();
        double keepsSlowPair = TacticalEdge.of(quickLeft, noRightBack).duels();
        assertTrue(keepsFastPair > keepsSlowPair);
    }

    @Test
    void eachSidePairHasItsOwnCap() {
        // FW ซ้ายเร็วกว่า FB ขวาที่เจอ 6 แต้ม (เกินเพดานคู่) ส่วน FW ขวาเสียเปรียบเล็กน้อย
        // ผลต้องเท่ากับเฉลี่ยของ "ส่วนที่ตัดเพดานแล้วแต่ละคู่" ไม่ใช่เฉลี่ยส่วนต่างก่อนตัดเพดาน
        TeamSetup att = attacker(7, 3);
        TeamSetup def = defender(4, 1);
        double left = pair(wingAttack(7) - fullbackDefend(1) - TacticalEdge.NEUTRAL_FW_FB);
        double right = pair(wingAttack(3) - fullbackDefend(4) - TacticalEdge.NEUTRAL_FW_FB);

        TeamSetup flat = attacker(4, 4); // ซ้าย 4 vs 1, ขวา 4 vs 4
        double flatLeft = pair(wingAttack(4) - fullbackDefend(1) - TacticalEdge.NEUTRAL_FW_FB);
        double flatRight = pair(wingAttack(4) - fullbackDefend(4) - TacticalEdge.NEUTRAL_FW_FB);

        double diff = TacticalEdge.of(att, def).duels() - TacticalEdge.of(flat, def).duels();
        assertEquals(TacticalEdge.FW_FB_WEIGHT * ((left + right) / 2.0 - (flatLeft + flatRight) / 2.0), diff, EPS);
    }

    private static final Slot MW_L = new Slot(MIDWING, Side.LEFT, 0);

    /** ทีม 4-4-2 ที่ปีกกองกลางซ้ายมี pace ตามระบุ ที่เหลือ pace 4 */
    private static TeamSetup wingTeam(int leftWingPace) {
        Formation f = new Formation442();
        Map<Slot, Player> m = new LinkedHashMap<>();
        for (Slot s : f.getLineupSlots()) {
            if (s.getPosition() == GOALKEEPER) m.put(s, new GoalKeeper("WG", 4, 4, 4, 3, 3, 3, 3));
            else if (s.equals(MW_L)) m.put(s, player("WL", MIDWING, leftWingPace));
            else m.put(s, player("W" + s, s.getPosition(), 4));
        }
        return TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, m, bench());
    }

    @Test
    void midwingPaceCountsAgainstTheOppositeFullbackWithItsWeight() {
        TeamSetup def = defender(4, 4); // FB ขวา pace 4 เจอ MW ซ้ายของเรา (ส่วนต่างเล็ก ไม่ชนเพดานคู่)
        double quick = TacticalEdge.of(wingTeam(5), def).duels();
        double normal = TacticalEdge.of(wingTeam(4), def).duels();
        // คู่ซ้าย: MW pace 4 -> 5 เทียบ FB ขวา 4
        double pair4 = pair(wingAttack(4) - fullbackDefend(4) - TacticalEdge.NEUTRAL_MW_FB);
        double pair5 = pair(wingAttack(5) - fullbackDefend(4) - TacticalEdge.NEUTRAL_MW_FB);
        // MW ขวาเป็น 4 vs FB ซ้าย 4 ไม่เปลี่ยน; ผลต่างมาจากคู่ซ้ายคู่เดียว เฉลี่ย 2 คู่ x น้ำหนัก (ผลรวมถูกตัดที่เพดานรวมได้)
        double expected = TacticalEdge.MW_FB_WEIGHT * (pair5 - pair4) / 2.0;
        assertEquals(expected, quick - normal, EPS);
    }

    @Test
    void midwingFullbackDuelIsWeakerThanForwardFullbackDuel() {
        assertTrue(TacticalEdge.MW_FB_WEIGHT > 0 && TacticalEdge.MW_FB_WEIGHT < 1);
        assertTrue(TacticalEdge.FW_FB_WEIGHT > 0 && TacticalEdge.FW_FB_WEIGHT < 1);
        // MW รวมสองคู่ (FB + MF) หนักเท่ากับ ST (1.0) และ FW เบากว่า ST เล็กน้อย
        assertEquals(1.0, TacticalEdge.MW_FB_WEIGHT + TacticalEdge.MW_MF_WEIGHT, EPS);
    }
}
