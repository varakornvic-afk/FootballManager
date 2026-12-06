package football.util;

import football.model.GoalKeeper;
import football.model.Player;
import football.model.Position;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardStatsTest {

    @Test
    void outfieldCardShowsShootingNotSaving() {
        Player p = new Player("X", Position.STRIKER, 6, 3, 4, 4, 5, 2);
        assertTrue(java.util.Arrays.equals(new String[]{"PAC", "PAS", "HD", "SHO", "DEF"}, CardStats.labels(p)));
        assertTrue(java.util.Arrays.equals(new int[]{6, 3, 4, 5, 2}, CardStats.values(p)));
    }

    @Test
    void goalkeeperCardShowsSavingInsteadOfShooting() {
        Player gk = new GoalKeeper("K", 2, 3, 4, 4, 1, 3, 7);
        assertTrue(java.util.Arrays.equals(new String[]{"PAC", "PAS", "HD", "DEF", "SAV"}, CardStats.labels(gk)));
        assertTrue(java.util.Arrays.equals(new int[]{2, 3, 4, 3, 7}, CardStats.values(gk)));
    }

    @Test
    void alwaysFiveStats() {
        Player p = new Player("Y", Position.FULLBACK, 4, 4, 4, 4, 4, 4);
        assertEquals(CardStats.COUNT, CardStats.labels(p).length);
        assertEquals(CardStats.COUNT, CardStats.values(p).length);
    }

    @Test
    void tipListsPreferredAndSecondaryPositions() {
        Player ronny = new Player("Ronny7", Position.FRONTWING, 7, 3, 4, 3, 6, 1,
                java.util.Map.of(Position.STRIKER, football.model.PositionFit.GOOD));
        Player belle = new Player("Belle", Position.FRONTWING, 9, 4, 2, 3, 5, 1,
                java.util.Map.of(Position.STRIKER, football.model.PositionFit.FAIR));
        Player plain = new Player("Macgai", Position.CENTER_BACK, 3, 3, 5, 3, 3, 7);
        assertEquals("Preferred: FW, ST", CardStats.positionTip(ronny));
        assertEquals("Preferred: FW\nSecondary: ST", CardStats.positionTip(belle));
        assertEquals("Preferred: CB", CardStats.positionTip(plain));
        assertFalse(CardStats.positionTip(ronny).contains("Ronny7"));
    }
}
