package football.ui;

import football.event.*;

import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** จัดการ Pop-up เหตุการณ์ในเกม (แสดง / ปิดอัตโนมัติ) */
public class PopupManager {
    private final Stage parent;
    private final Supplier<UiTimer> liveTimerSupplier;
    private final List<EventPopupDialog> openPopups = new ArrayList<>();
    private final List<UiTimer> autoCloseTimers = new ArrayList<>();

    public PopupManager(Stage parent, Supplier<UiTimer> liveTimerSupplier) {
        this.parent = parent;
        this.liveTimerSupplier = liveTimerSupplier;
    }

    /** แสดง popup เฉย ๆ (ไม่หยุด/ไม่เริ่ม timer ให้) */
    public void showPopup(GameEvent event, boolean isHome) {
        EventPopupDialog dialog = EventPopupDialog.showPopup(parent, event, isHome);
        openPopups.add(dialog);
        dialog.setOnHidden(e -> openPopups.remove(dialog));
    }

    public void showEventPopupAndWait(GameEvent event, boolean isHome, boolean autoResume) {
        UiTimer liveTimer = liveTimerSupplier.get();
        if (liveTimer != null) liveTimer.stop();

        UiTimer autoCloseTimer = new UiTimer(2000, () -> {
            closeCurrentPopup();
            UiTimer t = liveTimerSupplier.get();
            if (autoResume && t != null) {
                t.start();
            }
        });
        autoCloseTimer.setRepeats(false);
        autoCloseTimers.removeIf(t -> !t.isRunning());
        autoCloseTimers.add(autoCloseTimer);
        autoCloseTimer.start();

        showPopup(event, isHome);
    }

    public void closeCurrentPopup() {
        for (EventPopupDialog dialog : new ArrayList<>(openPopups)) {
            dialog.close();
        }
        openPopups.clear();
    }

    /** พัก timer ปิดป๊อปอัปอัตโนมัติที่กำลังนับอยู่ คืนรายการที่พักไว้ (ให้ผู้เรียก start() ต่อเองเมื่อเล่นต่อ) */
    public List<UiTimer> pauseAutoClose() {
        List<UiTimer> paused = new ArrayList<>();
        for (UiTimer t : autoCloseTimers) {
            if (t.isRunning()) {
                t.stop();
                paused.add(t);
            }
        }
        return paused;
    }

    /** ยกเลิกการปิดอัตโนมัติที่รออยู่ แล้วปิดป๊อปอัปที่เปิดค้างทั้งหมด (ใช้ตอนออกจากแมตช์) */
    public void cancelAll() {
        for (UiTimer t : new ArrayList<>(autoCloseTimers)) t.stop();
        autoCloseTimers.clear();
        closeCurrentPopup();
    }
}
