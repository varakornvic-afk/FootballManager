# FootballTactix

เกมจัดทีมฟุตบอล (2110215 Programming Methodology) เลือกนักเตะ ฟอร์เมชัน แผน และท่าที แล้วสู้กับคอมพิวเตอร์ 2 ครึ่ง ผลแพ้ชนะขึ้นกับการตัดสินใจ ไม่ใช่แค่ค่าพลังรวม

สร้างด้วย Java, JavaFX, Gradle และ JUnit 5

## วิธีรันเกม

ต้องมี Java (JDK) ติดตั้งในเครื่อง ไม่ต้องติดตั้ง JavaFX เพิ่ม เพราะรวมอยู่ใน jar แล้ว

```
java -jar release/FootballTactix.jar
```

หรือคัดลอก `release/FootballTactix.jar` ไปวางโฟลเดอร์ไหนก็ได้ แล้วรันคำสั่ง `java -jar FootballTactix.jar` ในโฟลเดอร์นั้น

## อะไรอยู่ตรงไหน

| สิ่งที่ต้องการ | ตำแหน่ง                                                              |
|---|--------------------------------------------------------------------|
| ซอร์สโค้ด | `src/main/java/football` (แยกแพ็กเกจ model, logic, event, ui, util) |
| JUnit | `src/test/java/football`                                           |
| ไฟล์ jar | `release/FootballTactix.jar`                                       |
| รายงาน | `docs/report`                                                      |
| UML class diagram | `docs/uml` (ภาพ PNG) และ `uml_*.puml` (ซอร์ส)                       |
| Javadoc | `docs/javadoc/index.html`                                          |

## รันเทสต์และ build เอง

```
./gradlew test
```
