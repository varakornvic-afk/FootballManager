package football.logic;

import football.model.GoalKeeper;
import football.model.Player;
import football.model.Position;
import football.model.PositionFit;
import football.model.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * แนะนำคู่เปลี่ยนตัวให้ผู้เล่น: เลือกตัวจริงที่เหมาะจะออกมากที่สุด แล้วหาตัวสำรองประเภทเดียวกัน (GK แทน GK)
 * ที่เหมาะกับช่องนั้นที่สุด (เขียว ส้ม แดง) ถ้าเท่ากันเอาคนที่ stamina สูงกว่า
 */
public final class SubstitutionAdvisor {

    /** คะแนนที่หักให้ตัวจริงที่โดนใบเหลือง (ยิ่งต่ำยิ่งควรออก) */
    public static final int YELLOW_CARD_PENALTY = 2;

    private SubstitutionAdvisor() {}

    /**
     * @param lineup ช่อง -> ผู้เล่นที่ยืนอยู่ตอนนี้
     * @param unavailable ผู้เล่นที่ลงไม่ได้ (โดนไล่ออก หรือเคยถูกเปลี่ยนออกแล้ว)
     * @param yellowCards ชื่อผู้เล่นที่โดนใบเหลือง
     * @return {คนออก, คนเข้า} หรือ null ถ้าไม่มีคู่ที่เหมาะ (ทุกคู่ที่เปลี่ยนได้ตัวสำรองที่ดีที่สุดยังเป็นสีแดง)
     */
    public static Player[] recommend(Map<Slot, Player> lineup, List<Player> bench,
                                     Set<Player> unavailable, Set<String> yellowCards) {
        // เรียงตัวจริงจากควรออกมากสุดก่อน (คะแนนต่ำสุด)
        List<Map.Entry<Slot, Player>> byScore = new ArrayList<>(lineup.entrySet());
        byScore.sort(Comparator.comparingInt(e ->
                e.getValue().getStamina() - (yellowCards.contains(e.getValue().getName()) ? YELLOW_CARD_PENALTY : 0)));
        for (Map.Entry<Slot, Player> e : byScore) {
            Player out = e.getValue();
            Player in = bestReplacement(out, e.getKey(), bench, unavailable);
            if (in == null) continue; // ไม่มีตัวสำรองประเภทเดียวกันให้คนนี้ ลองคนถัดไป
            if (in.fitAt(e.getKey().getPosition()) == PositionFit.POOR) continue; // ตัวที่ดีที่สุดยังแดง: ข้าม ดูคนที่เหนื่อยรองลงมา
            return new Player[]{out, in};
        }
        return null;
    }

    /** ตัวสำรองประเภทเดียวกันที่เหมาะกับช่องที่สุด (เขียว ส้ม แดง แล้วค่อยดู stamina) หรือ null ถ้าไม่มี */
    static Player bestReplacement(Player out, Slot slot, List<Player> bench, Set<Player> unavailable) {
        Player best = null;
        for (Player sub : bench) {
            if (unavailable.contains(sub) || isKeeper(sub) != isKeeper(out)) continue;
            if (best == null || better(sub, best, slot.getPosition())) best = sub;
        }
        return best;
    }

    private static boolean better(Player a, Player b, Position slot) {
        int fitA = a.fitAt(slot).ordinal();
        int fitB = b.fitAt(slot).ordinal();
        if (fitA != fitB) return fitA < fitB;
        return a.getStamina() > b.getStamina();
    }

    private static boolean isKeeper(Player p) {
        return p.getPosition() == Position.GOALKEEPER || p instanceof GoalKeeper;
    }
}
