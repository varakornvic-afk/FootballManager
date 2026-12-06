package football.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static football.model.Position.*;
import static org.junit.jupiter.api.Assertions.*;

class TeamSetupSlotsTest {

    private static Player gk(String name) {
        return new GoalKeeper(name, 4, 4, 4, 3, 3, 3, 3);
    }

    private static Player p(String name, Position position) {
        return new Player(name, position, 4, 4, 4, 4, 4, 4);
    }

    private static List<Player> starters() {
        return new ArrayList<>(List.of(
                gk("GK1"),
                p("CB1", CENTER_BACK), p("CB2", CENTER_BACK),
                p("FB1", FULLBACK), p("FB2", FULLBACK),
                p("MF1", MIDFIELD), p("MF2", MIDFIELD),
                p("MW1", MIDWING), p("MW2", MIDWING),
                p("ST1", STRIKER), p("ST2", STRIKER)));
    }

    private static List<Player> bench() {
        return new ArrayList<>(List.of(gk("GK2"), p("BCB", CENTER_BACK), p("BMF", MIDFIELD),
                p("BFW", FRONTWING), p("BST", STRIKER)));
    }

    private static TeamSetup auto() {
        return TeamSetup.create(new CounterAttack(), new Formation442(), Stance.NORMAL, starters(), bench());
    }

    private static Player named(TeamSetup t, String name) {
        return t.getStarters().stream().filter(x -> x.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void everyFormationHasElevenSlotsAndWideOnesSplitLeftRight() {
        for (Formation f : List.of(new Formation442(), new Formation433(), new Formation343(), new Formation532())) {
            List<Slot> slots = f.getLineupSlots();
            assertEquals(11, slots.size(), f.getName());
            for (Position pos : Position.values()) {
                if (pos.isWide() && f.getSlots().count(pos) == 2) {
                    assertTrue(slots.contains(new Slot(pos, Side.LEFT, 0)), f.getName() + pos);
                    assertTrue(slots.contains(new Slot(pos, Side.RIGHT, 0)), f.getName() + pos);
                }
            }
        }
    }

    @Test
    void autoAssignFillsLeftBeforeRight() {
        TeamSetup t = auto();
        assertEquals(Side.LEFT, t.slotOf(named(t, "FB1")).getSide());
        assertEquals(Side.RIGHT, t.slotOf(named(t, "FB2")).getSide());
        assertEquals(Side.LEFT, t.slotOf(named(t, "MW1")).getSide());
        assertEquals(Side.RIGHT, t.slotOf(named(t, "MW2")).getSide());
    }

    @Test
    void substituteTakesTheSlotOfThePlayerWhoLeaves() {
        TeamSetup t = auto();
        Player out = named(t, "FB2");
        Slot slot = t.slotOf(out);
        Player in = t.getBench().get(1); // BCB
        TeamSetup after = t.withSubstitution(out, in);

        assertEquals(slot, after.slotOf(in));
        assertEquals(in, after.playerAt(slot));
        assertThrows(IllegalArgumentException.class, () -> after.slotOf(out));
    }

    @Test
    void sendingAPlayerOffLeavesTheSlotEmpty() {
        TeamSetup t = auto();
        Player off = named(t, "FB1");
        Slot slot = t.slotOf(off);
        TeamSetup after = t.withoutPlayer(off);

        assertNull(after.playerAt(slot));
        assertEquals(10, after.getLineup().size());
    }

    @Test
    void customLineupKeepsTheChosenSides() {
        Formation f = new Formation442();
        TeamSetup t = auto();
        Map<Slot, Player> custom = new LinkedHashMap<>(t.getLineup());
        Slot left = new Slot(FULLBACK, Side.LEFT, 0);
        Slot right = new Slot(FULLBACK, Side.RIGHT, 0);
        Player a = custom.get(left);
        Player b = custom.get(right);
        custom.put(left, b);
        custom.put(right, a);

        TeamSetup swapped = TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, custom, bench());
        assertEquals(b, swapped.playerAt(left));
        assertEquals(a, swapped.playerAt(right));
        assertEquals(FULLBACK, swapped.slotOf(a).getPosition());
    }

    @Test
    void customLineupRejectsAnOutfielderInTheGoalkeeperSlot() {
        Formation f = new Formation442();
        Map<Slot, Player> custom = new LinkedHashMap<>(auto().getLineup());
        Slot gkSlot = new Slot(GOALKEEPER, Side.CENTER, 0);
        Slot st = new Slot(STRIKER, Side.CENTER, 0);
        Player keeper = custom.get(gkSlot);
        custom.put(gkSlot, custom.get(st));
        custom.put(st, keeper);

        assertThrows(IllegalArgumentException.class,
                () -> TeamSetup.createWithLineup(new CounterAttack(), f, Stance.NORMAL, custom, bench()));
    }

    @Test
    void changingFormationReassignsEveryoneToTheNewSlots() {
        TeamSetup t = auto().withFormation(new Formation532());
        assertEquals(11, t.getLineup().size());
        for (Player pl : t.getStarters()) {
            assertNotNull(t.slotOf(pl));
        }
    }

    @Test
    void autoAssignWorksWithAPartialLineup() {
        Map<Slot, Player> partial = TeamSetup.autoAssign(new Formation433(),
                List.of(gk("G"), p("F1", FRONTWING), p("C1", CENTER_BACK)));
        assertEquals(3, partial.size());
        assertEquals(Side.LEFT, partial.keySet().stream()
                .filter(s -> s.getPosition() == FRONTWING).findFirst().orElseThrow().getSide());
    }

    @Test
    void withLineupSlotsKeepsTheChosenSlotsForTheSameFormation() {
        TeamSetup t = auto();
        Slot fbRight = new Slot(FULLBACK, Side.RIGHT, 0);
        Player out = t.playerAt(fbRight);
        Player in = t.getBench().get(1); // BCB
        Map<Slot, Player> working = new LinkedHashMap<>(t.getLineup());
        working.put(fbRight, in);
        List<Player> newBench = new ArrayList<>(t.getBench());
        newBench.set(1, out);

        TeamSetup after = t.withLineupSlots(new Formation442(), Stance.NORMAL, working, newBench);

        assertEquals(in, after.playerAt(fbRight));
        assertEquals(Side.RIGHT, after.slotOf(in).getSide());
        assertTrue(after.getStarters().contains(in));
        assertFalse(after.getStarters().contains(out));
    }

    @Test
    void bestFitLineupUsesNaturalPlayersWhenTheyExist() {
        List<Player> all = new ArrayList<>(starters());
        all.addAll(bench());
        for (int run = 0; run < 50; run++) {
            Map<Slot, Player> lineup = TeamSetup.bestFitLineup(new Formation442(), all, new java.util.Random(run));
            assertEquals(11, lineup.size());
            for (Map.Entry<Slot, Player> e : lineup.entrySet()) {
                assertEquals(e.getKey().getPosition(), e.getValue().getPosition(), e.getKey().toString());
            }
        }
    }

    @Test
    void bestFitLineupFallsBackToTheNearestPositionAndKeepsOneGoalkeeper() {
        // ไม่มี FRONTWING ในกลุ่มเลย แต่ 4-3-3 ต้องการ 2 ช่อง => ต้องใช้คนแถวหน้า/ริมที่ใกล้สุด (MIDWING ห่าง 2, ST ห่าง 1)
        List<Player> all = new ArrayList<>(starters());
        all.addAll(bench());
        Map<Slot, Player> lineup = TeamSetup.bestFitLineup(new Formation433(), all, new java.util.Random(1));
        assertEquals(11, lineup.size());
        long keepers = lineup.values().stream().filter(x -> x.getPosition() == GOALKEEPER).count();
        assertEquals(1L, keepers);
        for (Map.Entry<Slot, Player> e : lineup.entrySet()) {
            if (e.getKey().getPosition() == FRONTWING && e.getValue().getPosition() != FRONTWING) {
                assertEquals(STRIKER, e.getValue().getPosition()); // ST ใกล้ FW ที่สุด (ระยะ 1) ต้องมาก่อนคนอื่น
            }
        }
    }
}
