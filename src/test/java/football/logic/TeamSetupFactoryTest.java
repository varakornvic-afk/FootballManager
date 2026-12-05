package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** เช็กการสร้างทีมเยือนแบบสุ่ม: เริ่มที่ 4-4-2, ตัวจริงครบ 11 คนมี GK 1 คน, สำรอง 5 คน, ไม่มีคนซ้ำ */
class TeamSetupFactoryTest {

    @Test
    void awayTeamStartsIn442WithAValidSquad() {
        for (int run = 0; run < 100; run++) {
            TeamSetup away = TeamSetupFactory.createRandomAway();

            assertInstanceOf(Formation442.class, away.getFormation());
            assertEquals(11, away.getStarters().size());
            assertEquals(1, away.getStarters().stream().filter(p -> p.getPosition() == Position.GOALKEEPER).count());
            assertEquals(5, away.getBench().size());

            Set<Player> everyone = new HashSet<>(away.getStarters());
            everyone.addAll(away.getBench());
            assertEquals(16, everyone.size(), "no player twice");
        }
    }

    @Test
    void awayLineupIsRandomAcrossGames() {
        Set<String> lineups = new HashSet<>();
        for (int run = 0; run < 50; run++) {
            StringBuilder key = new StringBuilder();
            for (Player p : TeamSetupFactory.createRandomAway().getStarters()) key.append(p.getName()).append(',');
            lineups.add(key.toString());
        }
        assertTrue(lineups.size() > 10, "lineups should differ between games");
    }

    @Test
    void awayTacticAndStanceAreRandomAcrossGames() {
        Set<String> tactics = new HashSet<>();
        Set<Stance> stances = new HashSet<>();
        for (int run = 0; run < 200; run++) {
            TeamSetup away = TeamSetupFactory.createRandomAway();
            tactics.add(away.getTactic().getName());
            stances.add(away.getStance());
        }
        assertEquals(3, tactics.size());
        assertEquals(3, stances.size());
    }

    @Test
    void awayStartersFillEveryPositionSlotOf442() {
        for (int run = 0; run < 100; run++) {
            TeamSetup away = TeamSetupFactory.createRandomAway();
            // ลงตรงตำแหน่งทั้งหมด ค่าพลังจึงไม่ถูกลด
            for (Player p : away.getStarters()) {
                assertEquals(1.0, away.performanceFactor(p), 1e-9,
                        "random away lineup should have natural players in every slot");
            }
        }
    }
}
