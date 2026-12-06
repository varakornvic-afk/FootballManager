package football.model;

/**
 * แผนครองบอล ต่อบอลขึ้นหน้าทั้งทีม ชนะแผน Wide Play
 */
public class Possession implements Tactic {
    @Override
    public String getName() { return "Possession"; }

    @Override
    public String getDescription() { return "ต่อบอล ขึ้นหมด ลงหมด"; }

    @Override
    public boolean beats(Tactic other) { return other instanceof WidePlay; }
}
