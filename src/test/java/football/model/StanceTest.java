package football.model;

import org.junit.jupiter.api.Test;
import static football.model.Position.*;
import static org.junit.jupiter.api.Assertions.*;

class StanceTest {

    private static final SlotLayout BASE = new SlotLayout(3, 2, 3, 0, 2, 0); // 5-3-2

    @Test
    void slotLayoutMustTotalTenAndBeNonNegative() {
        assertThrows(IllegalArgumentException.class, () -> new SlotLayout(3, 2, 3, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SlotLayout(-1, 3, 3, 0, 3, 2));
    }

    @Test
    void goalkeeperAlwaysHasOneSlot() {
        assertEquals(1, BASE.count(GOALKEEPER));
    }

    @Test
    void stanceHasThreeValuesAndNoLayoutChange() {
        assertEquals(3, Stance.values().length);
        // ท่าทีไม่เปลี่ยนช่องตำแหน่ง: การจัดคนลงช่องใช้ช่องของฟอร์เมชันโดยตรง
        assertEquals(BASE, new Formation532().getSlots());
    }
}
