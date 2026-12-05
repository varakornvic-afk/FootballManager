package football.model;

/**
 * แผนสวนกลับ ตั้งรับลึกแล้วเปิดเกมเร็ว ชนะแผน Possession
 */
public class CounterAttack implements Tactic {
    @Override
    public String getName() { return "Counter Attack"; }

    @Override
    public String getDescription() { return "ตั้งรับลึก รอสวนกลับ"; }

    @Override
    public boolean beats(Tactic other) { return other instanceof Possession; }
}