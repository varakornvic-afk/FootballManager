package football.model;

/**
 * ท่าทีเกมของทีม ได้แก่ NORMAL, PARK_THE_BUS (ถอยลงมาตั้งรับ) และ ALL_OUT_ATTACK (ดันขึ้นบุก)
 * ท่าทีไม่เปลี่ยนฟอร์เมชันหรือตำแหน่งผู้เล่น ผลของท่าทีอยู่ที่ตรรกะเกม (ส่วนแบ่งเหตุการณ์และโอกาสเสียประตู)
 */
public enum Stance {
    NORMAL,
    PARK_THE_BUS,
    ALL_OUT_ATTACK
}
