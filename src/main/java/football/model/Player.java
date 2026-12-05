package football.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * ผู้เล่นสนามหนึ่งคน มีตำแหน่งและสถิติ 6 ค่า (pace, passing, heading, stamina, shoot, defense)
 * แต่ละค่า 1-10 รวมกัน 24 คะแนน เฉพาะ stamina ที่เปลี่ยนได้ระหว่างแมตช์
 * ผู้รักษาประตูใช้คลาส GoalKeeper
 */
public class Player {
    public static final int TOTAL = 24;
    public static final int MIN_STAT = 1;
    public static final int MAX_STAT = 10;

    private final String name;
    private final Position position;
    private final int pace;
    private final int passing;
    private final int heading;
    protected int stamina;
    protected final int maxStamina;
    private final int shoot;
    private final int defense;
    private final int saving;
    private final Map<Position, PositionFit> alternatives; // ตำแหน่งอื่นที่เล่นได้ (นอกเหนือจากตำแหน่งหลัก)

    /** ผู้เล่นสนาม: 6 ค่ารวม 24 (ห้ามใช้ตำแหน่ง GK ให้ใช้ GoalKeeper) */
    public Player(String name, Position position, int pace, int passing,
                  int heading, int stamina, int shoot, int defense) {
        this(name, requireOutfield(position), pace, passing, heading,
                stamina, shoot, defense, 0);
    }

    /** ผู้เล่นสนามที่เล่นตำแหน่งอื่นได้อีก (เช่น FRONTWING ที่เล่น STRIKER ได้เต็มที่ = GOOD) */
    public Player(String name, Position position, int pace, int passing,
                  int heading, int stamina, int shoot, int defense,
                  Map<Position, PositionFit> alternatives) {
        this(name, requireOutfield(position), pace, passing, heading,
                stamina, shoot, defense, 0, alternatives);
    }

    /** extraPoints = แต้มที่คลาสลูกใช้กับสถิติพิเศษของตัวเอง (ผู้เล่นสนามเป็น 0) */
    protected Player(String name, Position position, int pace, int passing,
                     int heading, int stamina, int shoot, int defense, int extraPoints) {
        this(name, position, pace, passing, heading, stamina, shoot, defense, extraPoints, Map.of());
    }

    protected Player(String name, Position position, int pace, int passing,
                     int heading, int stamina, int shoot, int defense, int extraPoints,
                     Map<Position, PositionFit> alternatives) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (position == null) {
            throw new IllegalArgumentException("position must not be null");
        }
        checkRange("pace", pace);
        checkRange("passing", passing);
        checkRange("heading", heading);
        checkRange("stamina", stamina);
        checkRange("shoot", shoot);
        checkRange("defense", defense);
        int sum = pace + passing + heading + stamina + shoot + defense + extraPoints;
        if (sum != TOTAL) {
            throw new IllegalArgumentException("stats must sum to " + TOTAL + " but was " + sum);
        }
        this.name = name;
        this.position = position;
        this.pace = pace;
        this.passing = passing;
        this.heading = heading;
        this.stamina = stamina;
        this.maxStamina = stamina;
        this.shoot = shoot;
        this.defense = defense;
        this.saving = extraPoints;
        Map<Position, PositionFit> alt = new EnumMap<>(Position.class);
        for (Map.Entry<Position, PositionFit> e : alternatives.entrySet()) {
            if (e.getKey() == Position.GOALKEEPER || position == Position.GOALKEEPER || e.getKey() == position) {
                throw new IllegalArgumentException("invalid alternative position " + e.getKey() + " for " + name);
            }
            alt.put(e.getKey(), e.getValue());
        }
        this.alternatives = Collections.unmodifiableMap(alt);
    }

    private static Position requireOutfield(Position position) {
        if (position == Position.GOALKEEPER) {
            throw new IllegalArgumentException("use GoalKeeper for position GK");
        }
        return position;
    }

    protected static void checkRange(String label, int value) {
        if (value < MIN_STAT || value > MAX_STAT) {
            throw new IllegalArgumentException(
                    label + " must be " + MIN_STAT + "-" + MAX_STAT + " but was " + value);
        }
    }

    public String getName() { return name; }
    public Position getPosition() { return position; }
    /** ความเหมาะของผู้เล่นกับช่องตำแหน่งนั้น: ตำแหน่งหลัก = GOOD, ตำแหน่งสำรองตามที่กำหนด, ที่เหลือ = POOR */
    public PositionFit fitAt(Position slotPosition) {
        if (slotPosition == position) return PositionFit.GOOD;
        return alternatives.getOrDefault(slotPosition, PositionFit.POOR);
    }

    /** ตำแหน่งสำรองที่เล่นได้ (แก้ไขไม่ได้) */
    public Map<Position, PositionFit> getAlternatives() { return alternatives; }

    public int getPace() { return pace; }
    public int getPassing() { return passing; }
    public int getHeading() { return heading; }
    public int getStamina() { return stamina; }
    public int getMaxStamina() { return maxStamina; }
    public int getShoot() { return shoot; }
    public int getDefense() { return defense; }
    public int getSaving() { return saving; }


    @Override
    public String toString() {
        boolean isGK = position == Position.GOALKEEPER;

        if (isGK) {
            return String.format("[%s] %s (Stam:%d) - Pac:%d | Pas:%d | Head:%d | Def:%d | Sav:%d",
                    position, name, stamina, pace, passing, heading, defense, saving);
        } else {
            return String.format("[%s] %s (Stam:%d) - Pac:%d | Pas:%d | Head:%d | Sho:%d | Def:%d",
                    position, name, stamina, pace, passing, heading, shoot, defense);
        }
    }

    /** ลด Stamina ตามจำนวนที่ระบุ โดยไม่ให้ต่ำกว่า 0 */
    public void reduceStamina(int amount) {
        if (this instanceof GoalKeeper) {
            return;
        }
        this.stamina = Math.max(0, this.stamina - amount);
    }

    public void setStamina(int stamina) {
        this.stamina = Math.max(0, Math.min(maxStamina, stamina));
    }
}