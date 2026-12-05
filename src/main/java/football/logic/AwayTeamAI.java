package football.logic;

import football.model.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** ตรรกะ AI ของทีมเยือน (ปรับทีมช่วงพักครึ่ง + เปลี่ยนตัวตอนโดนใบเหลือง) เลือกตัวสำรองตามความเหมาะกับช่อง และข้ามคนที่ตัวสำรองที่ดีที่สุดยังแดง (ยกเว้นหมดแรงมาก) */
public final class AwayTeamAI {

    /** stamina ต่ำมากขนาดนี้ AI ยอมเปลี่ยนตัวแม้ตัวสำรองที่ดีที่สุดจะยืนช่องนั้นผิดตำแหน่งมาก (สีแดง) */
    public static final int FORCE_SUB_STAMINA = 1;

    private AwayTeamAI() {}

    /**
     * @param homeTactic แผนของทีมเหย้า ใช้ดูว่าแผนของ AI ชนะทางหรือไม่
     * @param subsRemaining โควตาเปลี่ยนตัวที่เหลือของทีมเยือน (3 - subsUsed) ห้ามเปลี่ยนเกินนี้
     */
    public static TeamSetup adaptAtHalftime(TeamSetup currentAway, Tactic homeTactic,
                                            int homeGoals, int awayGoals, int subsRemaining) {
        // ท่าทีดูตามสกอร์: ตามอยู่บุกหมดตัว นำอยู่จอดรถบัส เสมอเล่นปกติ
        Stance newStance;
        if (awayGoals < homeGoals) {
            newStance = Stance.ALL_OUT_ATTACK;
        } else if (awayGoals > homeGoals) {
            newStance = Stance.PARK_THE_BUS;
        } else {
            newStance = Stance.NORMAL;
        }
        // ฟอร์เมชันดูตามแผน: ถ้าแผนชนะทางทีมเหย้าใช้ฟอร์เมชันที่ถนัดแผนตัวเอง ไม่งั้นกลับมา 4-4-2
        Formation newForm = formationFor(currentAway.getTactic(), homeTactic);

        // ใช้ withFormation/withStance แทน create() เพื่อให้ใช้ได้แม้สำรองเหลือ < 5 หรือตัวจริงเหลือ < 11 (หลังเปลี่ยนตัว/ใบแดง)
        TeamSetup result = currentAway.withFormation(newForm).withStance(newStance);

        // เรียงตัวจริงที่เหนื่อยสุดก่อน เพื่อให้โควตาไปตกที่คนที่เหนื่อยจริง ๆ
        List<Player> byTiredness = new ArrayList<>(result.getStarters());
        byTiredness.sort(Comparator.comparingInt(Player::getStamina));

        int subsMade = 0;
        for (Player starter : byTiredness) {
            if (subsMade >= subsRemaining) break;

            boolean isGK = starter instanceof GoalKeeper || starter.getPosition() == Position.GOALKEEPER;
            int fatigueThreshold = isGK ? 1 : 2;

            if (starter.getStamina() <= fatigueThreshold) {
                Player sub = bestFreshReplacement(result, starter, fatigueThreshold);
                if (sub == null) continue;
                // ตัวสำรองที่ดีที่สุดยังแดง: ข้ามคนนี้ไปดูคนถัดไป ยกเว้นคนออกหมดแรงมากจึงฝืนเปลี่ยน
                if (isPoorFit(result, starter, sub) && starter.getStamina() > FORCE_SUB_STAMINA) continue;
                result = result.withSubstitution(starter, sub);
                subsMade++;
            }
        }

        return result;
    }

    /** ฟอร์เมชันที่ AI เลือกตอนพักครึ่ง: ชนะทางแผนเหย้า = ฟอร์เมชันที่เหมาะกับแผนตัวเองที่สุด, ไม่ชนะทาง = 4-4-2 */
    static Formation formationFor(Tactic awayTactic, Tactic homeTactic) {
        Formation fallback = new Formation442();
        if (!awayTactic.beats(homeTactic)) return fallback;

        Formation best = fallback;
        for (Formation f : new Formation[]{new Formation433(), new Formation343(), new Formation532()}) {
            if (f.fitFor(awayTactic) > best.fitFor(awayTactic)) best = f;
        }
        return best;
    }

    /**
     * หาตัวสำรองคนแรกที่ตำแหน่งประเภทเดียวกัน (GK ↔ GK) ไว้แทนผู้เล่นที่โดนใบเหลือง
     * คืน null ถ้าไม่มีตัวสำรองที่เหมาะ หรือผู้เล่นคนนั้นไม่ได้อยู่ในสนามแล้ว
     */
    public static Player findCardReplacement(TeamSetup away, Player carded) {
        if (!away.getStarters().contains(carded)) {
            return null;
        }
        Player best = SubstitutionAdvisor.bestReplacement(carded, away.slotOf(carded), away.getBench(), Set.of());
        if (best == null) return null;
        // ตัวสำรองที่ดีที่สุดยังแดง: ไม่เปลี่ยน ยกเว้นคนที่โดนใบเหลืองหมดแรงมาก
        if (isPoorFit(away, carded, best) && carded.getStamina() > FORCE_SUB_STAMINA) return null;
        return best;
    }

    /** ตัวสำรองประเภทเดียวกันที่ stamina เกินเกณฑ์ และเหมาะกับช่องของคนออกที่สุด */
    private static Player bestFreshReplacement(TeamSetup team, Player out, int minStamina) {
        List<Player> fresh = new ArrayList<>();
        for (Player sub : team.getBench()) {
            if (sub.getStamina() > minStamina) fresh.add(sub);
        }
        return SubstitutionAdvisor.bestReplacement(out, team.slotOf(out), fresh, Set.of());
    }

    private static boolean isPoorFit(TeamSetup team, Player out, Player sub) {
        return sub.fitAt(team.slotOf(out).getPosition()) == PositionFit.POOR;
    }

    public static TeamSetup applySubstitution(TeamSetup away, Player out, Player in) {
        return away.withSubstitution(out, in);
    }
}