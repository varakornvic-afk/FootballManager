package football.logic;

import football.event.*;
import football.event.MatchEvent;
import football.model.*;

/**
 * ปรับความเหนื่อย (stamina) ของผู้เล่นตามเหตุการณ์ในแมตช์
 * หลัก ๆ ผู้เล่นสนามที่เป็นผู้ทำเหตุการณ์ลด 1 แต้มต่อเหตุการณ์ (ผู้รักษาประตูเหนื่อยจากการเซฟแทน)
 * นอกจากนี้ถ้ามีเหตุการณ์เกิดตรงนาทีที่หาร 20 ลงตัว จะลดผู้เล่นสนามทั้งสองทีมคนละ 1 แต้มด้วย
 * (เกิดไม่บ่อย เพราะเหตุการณ์ไม่ได้เกิดทุกนาที)
 * (การนับเซฟของ GK ทำใน MatchEngine ตอนสร้างเหตุการณ์ เพื่อไม่ให้นับซ้ำ)
 */
public final class StaminaManager {

    private StaminaManager() {}

    /** ปรับ stamina ตามเหตุการณ์หนึ่งครั้ง: ลดผู้ทำเหตุการณ์ และลดผู้เล่นสนามทุกคนถ้าเหตุการณ์ตกนาทีที่หาร 20 ลงตัว */
    public static void updatePlayersStamina(MatchEvent ev, TeamSetup homeTeamSetup, TeamSetup awayTeamSetup) {
        int minute = ev.getMinute();

        if (minute > 0 && minute % 20 == 0) {
            reduceOutfieldStamina(homeTeamSetup);
            reduceOutfieldStamina(awayTeamSetup);
        }

        Player activePlayer = ev.getPlayer();
        if (activePlayer != null && activePlayer.getStamina() > 0) {
            boolean isGK = activePlayer instanceof GoalKeeper || activePlayer.getPosition() == Position.GOALKEEPER;
            if (!isGK) {
                activePlayer.setStamina(activePlayer.getStamina() - 1);
            }
        }
    }

    private static void reduceOutfieldStamina(TeamSetup team) {
        if (team != null && team.getStarters() != null) {
            for (Player p : team.getStarters()) {
                boolean isGK = p.getPosition() == Position.GOALKEEPER || p instanceof GoalKeeper;
                if (!isGK && p.getStamina() > 0) {
                    p.setStamina(p.getStamina() - 1);
                }
            }
        }
    }
}