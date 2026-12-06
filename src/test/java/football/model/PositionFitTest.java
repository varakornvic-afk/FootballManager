package football.model;

import football.util.PlayerRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PositionFitTest {

    private static Player winger(Map<Position, PositionFit> alt) {
        return new Player("W", Position.MIDWING, 5, 5, 3, 4, 4, 3, alt);
    }

    @Test
    void naturalPositionIsGood() {
        assertEquals(PositionFit.GOOD, winger(Map.of()).fitAt(Position.MIDWING));
    }

    @Test
    void unlistedPositionIsPoor() {
        Player p = winger(Map.of(Position.FRONTWING, PositionFit.GOOD));
        assertEquals(PositionFit.POOR, p.fitAt(Position.MIDFIELD));
        assertEquals(PositionFit.POOR, p.fitAt(Position.CENTER_BACK));
    }

    @Test
    void greenAndOrangeAlternativesAreReported() {
        Player p = winger(Map.of(Position.FRONTWING, PositionFit.GOOD, Position.MIDFIELD, PositionFit.FAIR));
        assertEquals(PositionFit.GOOD, p.fitAt(Position.FRONTWING));
        assertEquals(PositionFit.FAIR, p.fitAt(Position.MIDFIELD));
    }

    @Test
    void factorsAre100_90_75() {
        assertEquals(1.0, PositionFit.GOOD.factor(), 1e-9);
        assertEquals(0.90, PositionFit.FAIR.factor(), 1e-9);
        assertEquals(0.75, PositionFit.POOR.factor(), 1e-9);
    }

    @Test
    void invalidAlternativesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> winger(Map.of(Position.MIDWING, PositionFit.GOOD)));
        assertThrows(IllegalArgumentException.class, () -> winger(Map.of(Position.GOALKEEPER, PositionFit.FAIR)));
    }

    @Test
    void alternativesAreUnmodifiable() {
        Player p = winger(Map.of(Position.FRONTWING, PositionFit.GOOD));
        assertThrows(UnsupportedOperationException.class,
                () -> p.getAlternatives().put(Position.MIDFIELD, PositionFit.GOOD));
    }

    @Test
    void performanceFactorFollowsTheSlot() {
        Player alt = winger(Map.of(Position.FRONTWING, PositionFit.GOOD, Position.MIDFIELD, PositionFit.FAIR));
        // เล่นได้ทั้ง 3 ระดับในทีมเดียว ตรวจผ่าน fitAt (TeamSetup ใช้ค่านี้โดยตรง)
        assertEquals(1.0, alt.fitAt(Position.FRONTWING).factor(), 1e-9);
        assertEquals(0.90, alt.fitAt(Position.MIDFIELD).factor(), 1e-9);
        assertEquals(0.75, alt.fitAt(Position.STRIKER).factor(), 1e-9);
    }

    @Test
    void parsesAlternativeColumn() {
        Map<Position, PositionFit> m = PlayerRepository.parseAlternatives("STRIKER:GREEN; MIDFIELD:orange");
        assertEquals(PositionFit.GOOD, m.get(Position.STRIKER));
        assertEquals(PositionFit.FAIR, m.get(Position.MIDFIELD));
        assertTrue(PlayerRepository.parseAlternatives("").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> PlayerRepository.parseAlternatives("STRIKER:RED"));
        assertThrows(IllegalArgumentException.class, () -> PlayerRepository.parseAlternatives("STRIKER"));
    }

    @Test
    void csvAlternativesMatchTheDesignTable() {
        List<Player> all = PlayerRepository.loadPlayersFromCSV("/players.csv").stream().filter(x -> x.getPosition() != Position.GOALKEEPER).toList();
        Map<String, Map.Entry<Position, PositionFit>> expected = Map.ofEntries(
                Map.entry("Messy", Map.entry(Position.STRIKER, PositionFit.GOOD)),
                Map.entry("Ronny7", Map.entry(Position.STRIKER, PositionFit.GOOD)),
                Map.entry("Belle", Map.entry(Position.STRIKER, PositionFit.FAIR)),
                Map.entry("Yaman", Map.entry(Position.FRONTWING, PositionFit.GOOD)),
                Map.entry("Giccs", Map.entry(Position.FRONTWING, PositionFit.FAIR)),
                Map.entry("Phico", Map.entry(Position.FRONTWING, PositionFit.GOOD)),
                Map.entry("Ramas", Map.entry(Position.FULLBACK, PositionFit.GOOD)),
                Map.entry("Vandawen", Map.entry(Position.FULLBACK, PositionFit.FAIR)),
                Map.entry("Moldene", Map.entry(Position.CENTER_BACK, PositionFit.GOOD)),
                Map.entry("Mfreppe", Map.entry(Position.FRONTWING, PositionFit.GOOD)),
                Map.entry("Traint", Map.entry(Position.MIDWING, PositionFit.GOOD)),
                Map.entry("Cancolo", Map.entry(Position.MIDWING, PositionFit.FAIR)),
                Map.entry("Carlost", Map.entry(Position.MIDWING, PositionFit.FAIR)),
                Map.entry("Gulet", Map.entry(Position.MIDFIELD, PositionFit.GOOD)),
                Map.entry("Adroma", Map.entry(Position.FULLBACK, PositionFit.FAIR)),
                Map.entry("Begham", Map.entry(Position.MIDFIELD, PositionFit.GOOD)),
                Map.entry("Daboy", Map.entry(Position.MIDWING, PositionFit.FAIR)),
                Map.entry("Basket", Map.entry(Position.CENTER_BACK, PositionFit.FAIR)));
        for (Player p : all) {
            Map.Entry<Position, PositionFit> e = expected.get(p.getName());
            if (e == null) {
                assertTrue(p.getAlternatives().isEmpty(), p.getName());
            } else {
                assertEquals(Map.of(e.getKey(), e.getValue()), p.getAlternatives(), p.getName());
            }
        }
        assertTrue(all.stream().map(Player::getName).toList().containsAll(expected.keySet()));
    }
}
