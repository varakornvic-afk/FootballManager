package football.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelectionGuideTest {

    private static final List<String> TACTICS = List.of("Counter Attack", "Possession", "Wide Play");
    private static final Pattern NUMBER = Pattern.compile("\\d");

    @Test
    void everyTacticHasAShortGuide() {
        for (String tactic : TACTICS) {
            List<String> lines = SelectionGuide.forTactic(tactic);
            assertTrue(lines.size() >= 2 && lines.size() <= 4, tactic);
            assertTrue(SelectionGuide.title(tactic).startsWith(tactic), tactic);
        }
    }

    @Test
    void guidesDoNotQuoteNumbers() {
        for (String tactic : TACTICS) {
            for (String line : SelectionGuide.forTactic(tactic)) {
                // ตัวเลขชื่อฟอร์เมชัน เช่น 4-3-3 อนุญาตเฉพาะในบรรทัดที่พูดถึงฟอร์เมชัน
                String withoutFormations = line.replaceAll("\\d-\\d-\\d", "");
                assertFalse(NUMBER.matcher(withoutFormations).find(), line);
            }
        }
        for (String line : SelectionGuide.common()) {
            assertFalse(NUMBER.matcher(line).find(), line);
        }
    }

    @Test
    void eachTacticMentionsItsKeyPositionsAndStats() {
        List<String> counter = SelectionGuide.forTactic("Counter Attack");
        assertTrue(counter.stream().anyMatch(l -> l.startsWith("ST") && l.contains("MF") && l.contains("PAC")));
        assertTrue(counter.stream().anyMatch(l -> l.startsWith("FB") && l.contains("DEF")));

        List<String> possession = SelectionGuide.forTactic("Possession");
        assertTrue(possession.stream().anyMatch(l -> l.contains("GK") && l.contains("PAS"))
                && possession.stream().anyMatch(l -> l.contains("CB") && l.contains("FB") && l.contains("PAS")));
        assertTrue(possession.stream().anyMatch(l -> l.contains("ST") && l.contains("PAS") && l.contains("FW") && l.contains("SHO")));

        List<String> wide = SelectionGuide.forTactic("Wide Play");
        assertTrue(wide.stream().anyMatch(l -> l.contains("MW") && l.contains("FB") && l.contains("PAS")));
        assertTrue(wide.stream().anyMatch(l -> l.startsWith("FW") && l.contains("PAC")));
        assertTrue(wide.stream().anyMatch(l -> l.startsWith("ST") && l.contains("HD")));
    }

    @Test
    void commonAdviceAppliesToEveryTactic() {
        List<String> common = SelectionGuide.common();
        assertEquals(5, common.size());
        assertTrue(common.get(0).contains("ตำแหน่งหลัก"));
        assertTrue(common.get(1).contains("FB") && common.get(1).contains("CB") && common.get(1).contains("SHO"));
        assertTrue(common.get(2).contains("GK") && common.get(2).contains("SAV") && common.get(2).contains("Counter"));
        assertTrue(common.get(3).contains("CB") && common.get(3).contains("DEF") && common.get(3).contains("PAC") && common.get(3).contains("HD"));
        assertTrue(common.get(4).contains("เฉพาะตัว"));
    }

    @Test
    void titleCombinesTheTacticNameWithItsThaiSubtitle() {
        assertEquals("ยิงน้อยแต่โหด", SelectionGuide.subtitle("Counter Attack"));
        assertEquals("Counter Attack — ยิงน้อยแต่โหด", SelectionGuide.title("Counter Attack"));
        for (String tactic : TACTICS) {
            assertFalse(SelectionGuide.subtitle(tactic).isEmpty(), tactic);
        }
        assertEquals("", SelectionGuide.subtitle("???"));
    }

    @Test
    void unknownTacticHasNoSpecificAdvice() {
        assertTrue(SelectionGuide.forTactic("???").isEmpty());
        assertTrue(SelectionGuide.forTactic(null).isEmpty());
        assertEquals("-", SelectionGuide.title(null));
    }
}
