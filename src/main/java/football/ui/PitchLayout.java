package football.ui;

import football.model.Formation;
import football.model.Side;
import football.model.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** จัดช่องของฟอร์เมชันเป็นแถวบนสนามจากหน้าไปหลัง (FW/ST, MW/MF, FB/CB, GK) เรียงซ้าย -> กลาง -> ขวา */
final class PitchLayout {

    private PitchLayout() {}

    static List<List<Slot>> rows(Formation formation) {
        List<List<Slot>> rows = new ArrayList<>();
        for (int i = 0; i < 4; i++) rows.add(new ArrayList<>());
        for (Slot slot : formation.getLineupSlots()) {
            switch (slot.getPosition()) {
                case STRIKER: case FRONTWING: rows.get(0).add(slot); break;
                case MIDFIELD: case MIDWING: rows.get(1).add(slot); break;
                case CENTER_BACK: case FULLBACK: rows.get(2).add(slot); break;
                default: rows.get(3).add(slot); break;
            }
        }
        Comparator<Slot> leftToRight = Comparator
                .comparingInt((Slot s) -> s.getSide() == Side.LEFT ? 0 : s.getSide() == Side.CENTER ? 1 : 2)
                .thenComparingInt(Slot::getNumber);
        for (List<Slot> row : rows) row.sort(leftToRight);
        rows.removeIf(List::isEmpty);
        return rows;
    }
}
