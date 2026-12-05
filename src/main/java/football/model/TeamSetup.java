package football.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** ทีมหนึ่งฝั่ง: แทคติก (ล็อก) + ฟอร์เมชัน + โหมด + ตัวจริง 11 + สำรอง immutable ทุกการเปลี่ยนคืนอ็อบเจ็กต์ใหม่ */
public final class TeamSetup {
    public static final int LINEUP_SIZE = 11;
    public static final int MAX_SUBSTITUTIONS = 3;

    private final Tactic tactic;
    private final Formation formation;
    private final Stance stance;
    private final List<Player> starters;
    private final List<Player> bench;
    private final int substitutionsUsed;
    private final Map<Slot, Player> lineup;

    // ในไฟล์ football/model/TeamSetup.java

    public static TeamSetup create(Tactic tactic, Formation formation, Stance stance, List<Player> starters, List<Player> bench) {
        if (tactic == null || formation == null || stance == null || starters == null || bench == null) {
            throw new IllegalArgumentException("Arguments cannot be null");
        }
        if (starters.size() != 11) {
            throw new IllegalArgumentException("Starters must contain exactly 11 players");
        }
        if (bench.size() != 5) {
            throw new IllegalArgumentException("Bench must contain exactly 5 players");
        }

        // เช็กว่าตัวจริงต้องมีผู้รักษาประตู (GK) เพียง 1 คนเท่านั้น
        long gkCount = starters.stream()
                .filter(p -> p.getPosition() == Position.GOALKEEPER || p instanceof GoalKeeper)
                .count();
        if (gkCount != 1) {
            throw new IllegalArgumentException("Starters must contain exactly 1 Goalkeeper");
        }

        return new TeamSetup(tactic, formation, stance, starters, bench, 0, null);
    }

    /** สร้างทีมจากการจัดช่องเอง (ช่อง -> ผู้เล่น) ต้องครบ 11 ช่อง GK ลงได้เฉพาะช่อง GK */
    public static TeamSetup createWithLineup(Tactic tactic, Formation formation, Stance stance,
                                             Map<Slot, Player> lineup, List<Player> bench) {
        if (tactic == null || formation == null || stance == null || lineup == null || bench == null) {
            throw new IllegalArgumentException("Arguments cannot be null");
        }
        if (lineup.size() != 11) {
            throw new IllegalArgumentException("Starters must contain exactly 11 players");
        }
        if (bench.size() != 5) {
            throw new IllegalArgumentException("Bench must contain exactly 5 players");
        }
        List<Player> starters = new ArrayList<>();
        for (Slot slot : formation.getLineupSlots()) {
            if (lineup.containsKey(slot)) starters.add(lineup.get(slot));
        }
        return new TeamSetup(tactic, formation, stance, starters, bench, 0, lineup);
    }

    private TeamSetup(Tactic tactic, Formation formation, Stance stance,
                      List<Player> starters, List<Player> bench,
                      int substitutionsUsed, Map<Slot, Player> explicitLineup) {
        this.tactic = Objects.requireNonNull(tactic, "tactic");
        this.formation = Objects.requireNonNull(formation, "formation");
        this.stance = Objects.requireNonNull(stance, "stance");
        Objects.requireNonNull(starters, "starters");
        Objects.requireNonNull(bench, "bench");

        if (starters.size() > LINEUP_SIZE) {
            throw new IllegalArgumentException("lineup cannot exceed " + LINEUP_SIZE + " players");
        }
        long keepers = starters.stream().filter(p -> p.getPosition() == Position.GOALKEEPER).count();
        if (keepers != 1) {
            throw new IllegalArgumentException("lineup needs exactly one goalkeeper");
        }
        Set<Player> all = new HashSet<>(starters);
        all.addAll(bench);
        if (all.size() != starters.size() + bench.size()) {
            throw new IllegalArgumentException("a player appears more than once");
        }
        this.starters = List.copyOf(starters);
        this.bench = List.copyOf(bench);
        this.substitutionsUsed = substitutionsUsed;
        this.lineup = Collections.unmodifiableMap(explicitLineup == null
                ? autoAssign(formation, this.starters)
                : checkedLineup(formation, explicitLineup, this.starters));
    }

    // การจัดคนลงช่อง

    /**
     * จัดผู้เล่นลงช่องของฟอร์เมชันอัตโนมัติ: GK ลงช่อง GK คนตำแหน่งตรงช่องลงช่องนั้นก่อน
     * (ตำแหน่งริมเติมซ้ายก่อนขวา) ที่เหลือลงช่องว่างที่ใกล้ตำแหน่งจริงที่สุด
     * รับผู้เล่นได้ไม่เกินจำนวนช่อง และมี GK ได้ไม่เกิน 1 คน
     */
    public static Map<Slot, Player> autoAssign(Formation formation, List<Player> players) {
        List<Slot> free = new ArrayList<>(formation.getLineupSlots());
        Map<Slot, Player> placed = new LinkedHashMap<>();
        List<Player> pool = new ArrayList<>();
        for (Player p : players) {
            if (p.getPosition() == Position.GOALKEEPER) {
                Slot gkSlot = free.get(0); // ช่อง GK อยู่ลำดับแรกเสมอ
                if (gkSlot.getPosition() != Position.GOALKEEPER || placed.containsKey(gkSlot)) {
                    throw new IllegalArgumentException("lineup needs at most one goalkeeper");
                }
                placed.put(gkSlot, p);
                free.remove(gkSlot);
            } else {
                pool.add(p);
            }
        }
        for (Player p : new ArrayList<>(pool)) {
            for (Slot slot : free) {
                if (slot.getPosition() == p.getPosition()) {
                    pool.remove(p);
                    placed.put(slot, p);
                    free.remove(slot);
                    break;
                }
            }
        }
        for (Player p : pool) {
            Slot best = null;
            int bestDistance = Integer.MAX_VALUE;
            for (Slot slot : free) {
                if (slot.getPosition() == Position.GOALKEEPER) continue;
                int d = fitCost(p, slot.getPosition());
                if (d < bestDistance) {
                    best = slot;
                    bestDistance = d;
                }
            }
            if (best == null) throw new IllegalArgumentException("more players than slots");
            placed.put(best, p);
            free.remove(best);
        }
        Map<Slot, Player> ordered = new LinkedHashMap<>();
        for (Slot slot : formation.getLineupSlots()) {
            if (placed.containsKey(slot)) ordered.put(slot, placed.get(slot));
        }
        return ordered;
    }

    /**
     * เลือกตัวจริงที่ลงตำแหน่งใกล้ช่องของฟอร์เมชันที่สุดจากผู้เล่นที่มี (ไม่ดูค่าพลัง)
     * GK สุ่มมา 1 คน ส่วนสนามจับคู่ (ช่อง, ผู้เล่น) ที่ระยะห่างตำแหน่งน้อยสุดก่อน เท่ากันสุ่ม
     * ถ้าผู้เล่นสนามไม่พอ จะได้ตัวจริงน้อยกว่า 11 คน ถ้าไม่มี GK เลยจะไม่มีใครลงช่อง GK
     */
    public static Map<Slot, Player> bestFitLineup(Formation formation, List<Player> candidates, java.util.Random rnd) {
        List<Player> shuffled = new ArrayList<>(candidates);
        java.util.Collections.shuffle(shuffled, rnd);

        Map<Slot, Player> placed = new LinkedHashMap<>();
        List<Slot> outfieldSlots = new ArrayList<>();
        for (Slot slot : formation.getLineupSlots()) {
            if (slot.getPosition() == Position.GOALKEEPER) {
                for (Player p : shuffled) {
                    if (p.getPosition() == Position.GOALKEEPER) {
                        placed.put(slot, p);
                        break;
                    }
                }
            } else {
                outfieldSlots.add(slot);
            }
        }

        List<Object[]> pairs = new ArrayList<>(); // {slot, player, distance}
        for (Player p : shuffled) {
            if (p.getPosition() == Position.GOALKEEPER) continue;
            for (Slot slot : outfieldSlots) {
                pairs.add(new Object[]{slot, p, fitCost(p, slot.getPosition())});
            }
        }
        java.util.Collections.shuffle(pairs, rnd);
        pairs.sort(java.util.Comparator.comparingInt(a -> (Integer) a[2])); // เรียงแบบเสถียร: เท่ากันคงลำดับสุ่ม

        Set<Player> used = new HashSet<>();
        Map<Slot, Player> chosen = new java.util.HashMap<>();
        for (Object[] pair : pairs) {
            Slot slot = (Slot) pair[0];
            Player p = (Player) pair[1];
            if (!chosen.containsKey(slot) && !used.contains(p)) {
                chosen.put(slot, p);
                used.add(p);
            }
        }
        placed.putAll(chosen);

        Map<Slot, Player> ordered = new LinkedHashMap<>();
        for (Slot slot : formation.getLineupSlots()) {
            if (placed.containsKey(slot)) ordered.put(slot, placed.get(slot));
        }
        return ordered;
    }

    /** ต้นทุนการวางผู้เล่นลงช่อง: เรียงตามความเหมาะ (เขียว ส้ม แดง) ก่อน แล้วค่อยตามระยะห่างตำแหน่ง */
    private static int fitCost(Player p, Position slot) {
        return p.fitAt(slot).ordinal() * 10 + p.getPosition().distanceTo(slot);
    }

    private static Map<Slot, Player> checkedLineup(Formation formation, Map<Slot, Player> given,
                                                   List<Player> starters) {
        List<Slot> valid = formation.getLineupSlots();
        Map<Slot, Player> ordered = new LinkedHashMap<>();
        for (Slot slot : valid) {
            Player p = given.get(slot);
            if (p == null) continue;
            if ((slot.getPosition() == Position.GOALKEEPER) != (p.getPosition() == Position.GOALKEEPER)) {
                throw new IllegalArgumentException("only the goalkeeper can stand in the goalkeeper slot");
            }
            ordered.put(slot, p);
        }
        if (ordered.size() != given.size()) {
            throw new IllegalArgumentException("lineup uses a slot that is not in the formation");
        }
        if (!new HashSet<>(ordered.values()).equals(new HashSet<>(starters))
                || ordered.size() != starters.size()) {
            throw new IllegalArgumentException("lineup must hold exactly the starters");
        }
        return ordered;
    }

    // ค่าที่ใช้คำนวณ

    /**
     * ตัวคูณค่าพลังของผู้เล่นตามช่องที่ยืน (ดู Player.fitAt และ PositionFit):
     * ตำแหน่งหลักหรือสำรองเต็มที่ 1.0, เล่นได้แต่ไม่ถนัด 0.90, ไม่ตรงอย่างมาก 0.75
     * GK และคนที่ไม่ได้อยู่ในสนามคือ 1.0
     */
    public double performanceFactor(Player player) {
        for (Map.Entry<Slot, Player> e : lineup.entrySet()) {
            if (!e.getValue().equals(player)) continue;
            return player.fitAt(e.getKey().getPosition()).factor();
        }
        return 1.0;
    }

    /** ตำแหน่งของช่องที่ผู้เล่นยืนอยู่ ถ้าไม่ได้อยู่ในสนามคืนตำแหน่งจริงของเขา */
    public Position currentPosition(Player player) {
        for (Map.Entry<Slot, Player> e : lineup.entrySet()) {
            if (e.getValue().equals(player)) return e.getKey().getPosition();
        }
        return player.getPosition();
    }

    /** ช่องที่ผู้เล่นยืนอยู่ (ตำแหน่ง + ฝั่ง) */
    public Slot slotOf(Player player) {
        for (Map.Entry<Slot, Player> e : lineup.entrySet()) {
            if (e.getValue().equals(player)) return e.getKey();
        }
        throw new IllegalArgumentException("player is not in the lineup");
    }

    /** ผู้เล่นในช่องนั้น หรือ null ถ้าช่องว่าง (เช่น ใบแดง) */
    public Player playerAt(Slot slot) { return lineup.get(slot); }

    /** ช่อง -> ผู้เล่น ตามลำดับช่องของฟอร์เมชัน แก้ไขไม่ได้ */
    public Map<Slot, Player> getLineup() { return lineup; }

    // การเปลี่ยนแปลง (คืนอ็อบเจ็กต์ใหม่)

    public TeamSetup withFormation(Formation newFormation) {
        return new TeamSetup(tactic, newFormation, stance, starters, bench,
                substitutionsUsed, null);
    }

    public TeamSetup withStance(Stance newStance) {
        return new TeamSetup(tactic, formation, newStance, starters, bench,
                substitutionsUsed, lineup);
    }

    public TeamSetup withSubstitution(Player out, Player in) {
        if (substitutionsUsed >= MAX_SUBSTITUTIONS) {
            throw new IllegalStateException("no substitutions left");
        }
        int index = starters.indexOf(out);
        if (index < 0) {
            throw new IllegalArgumentException("player to replace is not on the pitch");
        }
        if (!bench.contains(in)) {
            throw new IllegalArgumentException("incoming player is not on the bench");
        }
        if ((out.getPosition() == Position.GOALKEEPER) != (in.getPosition() == Position.GOALKEEPER)) {
            throw new IllegalArgumentException("goalkeeper can only be swapped with a goalkeeper");
        }
        List<Player> newStarters = new ArrayList<>(starters);
        newStarters.set(index, in);
        List<Player> newBench = new ArrayList<>(bench);
        newBench.remove(in);
        Map<Slot, Player> newLineup = new LinkedHashMap<>(lineup);
        newLineup.put(slotOf(out), in); // ตัวสำรองลงช่องเดิมของคนที่ออก
        return new TeamSetup(tactic, formation, stance, newStarters, newBench,
                substitutionsUsed + 1, newLineup);
    }
    /** เอาผู้เล่นออกจากสนามโดยไม่มีตัวแทน (ใบแดง) */
    public TeamSetup withoutPlayer(Player sentOff) {
        if (!starters.contains(sentOff)) throw new IllegalArgumentException("player is not on the pitch");
        if (sentOff.getPosition() == Position.GOALKEEPER) throw new IllegalArgumentException("goalkeeper cannot be removed this way");
        List<Player> newStarters = new ArrayList<>(starters);
        newStarters.remove(sentOff);
        Map<Slot, Player> newLineup = new LinkedHashMap<>(lineup);
        newLineup.remove(slotOf(sentOff)); // ช่องนั้นว่างไป
        return new TeamSetup(tactic, formation, stance, newStarters, bench, substitutionsUsed, newLineup);
    }

    /** สร้างทีมใหม่จากตัวจริง/สำรองที่ปรับแล้ว (รองรับตัวจริงน้อยกว่า 11 หลังโดนใบแดง) */
    public TeamSetup withLineup(Formation newFormation, Stance newStance,
                                List<Player> newStarters, List<Player> newBench) {
        return new TeamSetup(tactic, newFormation, newStance, newStarters, newBench,
                substitutionsUsed, null);
    }

    /**
     * เหมือน withLineup แต่คงช่องที่จัดไว้ (ใช้เมื่อฟอร์เมชันเดิม เช่น เปลี่ยนตัวตอนพักครึ่ง)
     * lineup ต้องมีเฉพาะช่องของ newFormation และมีผู้เล่นตรงกับตัวจริงที่ส่งมา
     */
    public TeamSetup withLineupSlots(Formation newFormation, Stance newStance,
                                     Map<Slot, Player> newLineup, List<Player> newBench) {
        List<Player> newStarters = new ArrayList<>();
        for (Slot slot : newFormation.getLineupSlots()) {
            if (newLineup.containsKey(slot)) newStarters.add(newLineup.get(slot));
        }
        return new TeamSetup(tactic, newFormation, newStance, newStarters, newBench,
                substitutionsUsed, newLineup);
    }

    public Tactic getTactic() { return tactic; }
    public Formation getFormation() { return formation; }
    public Stance getStance() { return stance; }
    public List<Player> getStarters() { return starters; }
    public List<Player> getBench() { return bench; }
}