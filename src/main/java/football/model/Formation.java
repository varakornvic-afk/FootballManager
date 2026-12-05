package football.model;

import java.util.ArrayList;
import java.util.List;

/**
 * ฟอร์เมชันของทีม (เช่น 4-4-2) เก็บค่าโจมตี คุมเกม ป้องกัน และ exposure
 * (ยิ่งสูงยิ่งเสียหนักเมื่อแพ้ทางแผน) คลาสลูกกำหนดช่องตำแหน่ง (getSlots)
 * และความเหมาะกับแต่ละแผน (fitFor)
 */
public abstract class Formation {
    protected static final double SPECIALIST_FIT = 1.15;  // ตรงแผนที่ฟอร์เมชันนี้ถนัด
    protected static final double OFF_PLAN_FIT = 0.95;    // ไม่ตรงแผน
    protected static final double POOR_FIT = 0.90;        // ขัดกับแผนมาก (เช่น 5-3-2 ไม่มีปีกเลย แต่เล่น Wide Play)
    protected static final double VERSATILE_FIT = 1.00;   // ฟอร์เมชันสมดุล เท่ากันทุกแผน ไม่เพิ่มไม่ลด

    private final String name;
    private final int attack;
    private final int control;
    private final int defense;
    private final double exposure;  // ยิ่งสูง ยิ่งเสียหนักเมื่อเจอแทคติกที่ชนะเรา

    protected Formation(String name, int attack, int control, int defense, double exposure) {
        this.name = name;
        this.attack = attack;
        this.control = control;
        this.defense = defense;
        this.exposure = exposure;
    }

    /** ตัวคูณความเหมาะสมของฟอร์เมชันนี้กับแทคติกที่เลือก */
    public abstract double fitFor(Tactic tactic);

    public String getName() { return name; }
    public int getAttack() { return attack; }
    public int getControl() { return control; }
    public int getDefense() { return defense; }
    public double getExposure() { return exposure; }

    public abstract SlotLayout getSlots();

    /**
     * ช่องรายตัวของฟอร์เมชัน (ไม่รวมความหมายซ้ายขวาจาก SlotLayout เพราะ SlotLayout เก็บแค่จำนวน)
     * ตำแหน่งริมที่มี 2 ช่องแบ่งเป็นซ้าย/ขวา ตำแหน่งอื่นเป็นช่องกลางเรียงตามเลข
     * เรียงตาม Position (GK, CB, FB, MF, MW, ST, FW)
     */
    public List<Slot> getLineupSlots() {
        SlotLayout layout = getSlots();
        List<Slot> slots = new ArrayList<>();
        for (Position pos : Position.values()) {
            int n = layout.count(pos);
            if (pos.isWide() && n == 2) {
                slots.add(new Slot(pos, Side.LEFT, 0));
                slots.add(new Slot(pos, Side.RIGHT, 0));
            } else {
                for (int i = 0; i < n; i++) slots.add(new Slot(pos, Side.CENTER, i));
            }
        }
        return slots;
    }
}
