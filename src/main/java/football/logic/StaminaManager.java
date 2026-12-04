package football.logic;

import football.event.*;
import football.event.MatchEvent;
import football.model.*;

/**
 * ปรับความเหนื่อย (stamina) ของผู้เล่นตามเหตุการณ์ในแมตช์
 * เช่น ผู้เล่นที่ทำเหตุการณ์ และผู้เล่นสนามทั้งสองทีมทุก 20 นาที
 * (การนับเซฟของ GK ทำใน MatchEngine ตอนสร้างเหตุการณ์ เพื่อไม่ให้นับซ้ำ)
 */
public final class StaminaManager {

    private StaminaManager() {}

    /** ปรับ stamina ตามเหตุการณ์หนึ่งครั้ง */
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