package football.ui;

import football.logic.TeamSetupFactory;
import football.model.*;
import football.util.PlayerRepository;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * หน้าจัดทีมก่อนแข่ง: เลือกการ์ดผู้เล่น (คลิกการ์ดแล้วคลิกช่องบนสนาม/ช่องสำรอง/พื้นที่พูลเพื่อวาง)
 * พร้อมเลือกแผนการเล่นและฟอร์เมชัน เมื่อยืนยันแล้วส่งทีมเหย้าและทีมเยือนไปให้หน้าแมตช์
 */
public class SquadPanel extends ImageBackgroundPanel {
    private static final String BACKGROUND_PATH = "/image/squad_bg.png";
    private static final int OVERLAY_ALPHA = 0; // ภาพซีดอยู่แล้ว ไม่ต้องทับแผ่นดำ

    private static final double CARD_WIDTH = 96;
    private static final double CARD_HEIGHT = Math.round(CARD_WIDTH * PlayerCard.ASPECT);
    private static final double NATURAL_W = 1270; // ขนาดเนื้อหาก่อนย่อ/ขยายตามหน้าต่าง
    private static final double NATURAL_H = 560;
    private static final int POOL_COLUMNS = 7;
    private static final int POOL_SIZE = 20;
    private static final int BENCH_SIZE = 5;
    private static final String POOL_SPOT = "pool"; // ตำแหน่งปลายทาง "พูล" (ไม่ใช่ช่องสนามหรือช่องสำรอง)

    /** สไตล์ตัวนับด้านบน: พื้นขาวโปร่งแสง มุมมน ตัวหนา (สีเขียวเมื่อเลือกครบ) */
    private static final String COUNT_STYLE_BASE =
            "-fx-background-color: rgba(255,255,255,0.85); -fx-background-radius: 8;"
            + " -fx-padding: 6 18 6 18; -fx-font-size: 15px; -fx-font-weight: bold;";
    private static final String COUNT_STYLE_NORMAL = COUNT_STYLE_BASE + " -fx-text-fill: #222222;";
    private static final String COUNT_STYLE_COMPLETE = COUNT_STYLE_BASE + " -fx-text-fill: #1b7a2f;";

    private static final String PANEL_STYLE =
            "-fx-background-color: rgba(255,255,255,0.78); -fx-background-radius: 10; -fx-padding: 8;";
    static final String PITCH_STYLE =
            "-fx-background-color: linear-gradient(to bottom, #2e7d32, #1b5e20);"
            + " -fx-background-radius: 10; -fx-border-color: rgba(255,255,255,0.8);"
            + " -fx-border-radius: 10; -fx-border-width: 2; -fx-padding: 8;";
    static final String EMPTY_SLOT_STYLE =
            "-fx-background-color: rgba(255,255,255,0.12); -fx-border-color: rgba(255,255,255,0.7);"
            + " -fx-border-style: dashed; -fx-border-width: 1.5; -fx-background-radius: 6; -fx-border-radius: 6;";
    private static final String EMPTY_BENCH_STYLE =
            "-fx-background-color: rgba(0,0,0,0.05); -fx-border-color: #888888;"
            + " -fx-border-style: dashed; -fx-border-width: 1.5; -fx-background-radius: 6; -fx-border-radius: 6;";
    static final String CHIP_STYLE =
            "-fx-text-fill: white; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 0 6 0 6;"
            + " -fx-background-radius: 4; -fx-background-color: ";

    private ComboBox<String> tacticComboBox, formationComboBox;

    // สถานะการจัดทีม: ผู้เล่นอยู่ที่ใดที่หนึ่งเสมอ (พูล / ช่องบนสนาม / ช่องสำรอง)
    private final List<Player> pool = new ArrayList<>();
    private final Map<Slot, Player> pitch = new LinkedHashMap<>();
    private final Player[] bench = new Player[BENCH_SIZE];
    private Formation formation = new Formation442();
    private Player selected;

    private final FlowPane poolBox = new FlowPane(3, 3);
    private final VBox pitchBox = new VBox(4);
    private final HBox benchBox = new HBox(3);
    private Label statusCountLabel;

    private final BiConsumer<TeamSetup, TeamSetup> onSquadConfirmed;

    /** @param onSquadConfirmed ถูกเรียกเมื่อกด Confirm สำเร็จ ส่ง (ทีมเหย้า, ทีมเยือน) กลับไป */
    public SquadPanel(BiConsumer<TeamSetup, TeamSetup> onSquadConfirmed) {
        super(BACKGROUND_PATH, OVERLAY_ALPHA);
        this.onSquadConfirmed = onSquadConfirmed;

        BorderPane root = getContent();
        root.setPadding(new Insets(10));

        // ซ้าย: พูล + ตัวสำรอง   ขวา: สนาม
        poolBox.setPrefWrapLength(POOL_COLUMNS * (CARD_WIDTH + 3));
        poolBox.setMinHeight(3 * (CARD_HEIGHT + 4));
        poolBox.setOnMouseClicked(e -> placeSelectedAt(POOL_SPOT)); // คลิกพื้นที่ว่างของพูล = เอาการ์ดที่เลือกกลับพูล
        benchBox.setAlignment(Pos.CENTER_LEFT);

        VBox leftColumn = new VBox(8,
                titledBox("Available Pool (คลิกการ์ดเพื่อเลือก)", poolBox),
                titledBox("Bench (Need 5)", benchBox));
        leftColumn.setPrefWidth(POOL_COLUMNS * (CARD_WIDTH + 3) + 30);
        leftColumn.setMaxWidth(POOL_COLUMNS * (CARD_WIDTH + 3) + 30);

        pitchBox.setAlignment(Pos.CENTER);
        pitchBox.setStyle(PITCH_STYLE);
        Label pitchTitle = new Label("Lineup");
        pitchTitle.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        // ปุ่ม ⓘ คู่มือเลือกตัวตามแผน วางซ้อนมุมขวาล่างของสนามเขียว
        Button selectionGuideBtn = SelectionGuideDialog.infoButton(
                () -> getScene() == null ? null : getScene().getWindow(), () -> tacticComboBox.getValue());
        StackPane pitchStack = new StackPane(pitchBox, selectionGuideBtn);
        StackPane.setAlignment(selectionGuideBtn, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(selectionGuideBtn, new Insets(0, 10, 10, 0));
        VBox pitchWrap = new VBox(6, pitchTitle, pitchStack);
        pitchWrap.setAlignment(Pos.TOP_CENTER);
        pitchWrap.setStyle("-fx-padding: 4;");

        HBox center = new HBox(12, leftColumn, pitchWrap);
        center.setAlignment(Pos.TOP_CENTER);
        // เนื้อหาหลักมีขนาดตายตัว (NATURAL_W x NATURAL_H) แล้วย่อ/ขยายตามหน้าต่าง อยู่กึ่งกลางเสมอ
        center.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        center.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane scaler = new StackPane(center);
        scaler.setAlignment(Pos.CENTER);
        scaler.setMinSize(0, 0);
        Runnable rescale = () -> {
            double k = Math.min(scaler.getWidth() / NATURAL_W, scaler.getHeight() / NATURAL_H);
            k = Math.max(0.5, Math.min(k, 2.0));
            center.setScaleX(k);
            center.setScaleY(k);
        };
        scaler.widthProperty().addListener((obs, o, n) -> rescale.run());
        scaler.heightProperty().addListener((obs, o, n) -> rescale.run());
        root.setCenter(scaler);

        Button removeBtn = new Button("<< Return to Pool");
        Button autoSelectBtn = new Button("⚡ Auto Select");
        removeBtn.setOnAction(e -> placeSelectedAt(POOL_SPOT));
        autoSelectBtn.setOnAction(e -> handleAutoSelect());

        tacticComboBox = new ComboBox<>(FXCollections.observableArrayList("Counter Attack", "Possession", "Wide Play"));
        formationComboBox = new ComboBox<>(FXCollections.observableArrayList("4-4-2", "4-3-3", "3-4-3", "5-3-2"));
        tacticComboBox.getSelectionModel().selectFirst();
        formationComboBox.getSelectionModel().selectFirst();
        installHints(tacticComboBox, TacticHints::forTactic);
        installHints(formationComboBox, TacticHints::forFormation);
        formationComboBox.valueProperty().addListener((obs, oldV, newV) -> onFormationChanged());

        // แถวเดียว: ปุ่ม + แผน + ฟอร์เมชัน (ประหยัดที่แนวตั้งให้การ์ดใหญ่ขึ้น)
        Label tacticLabel = new Label("Tactic:");
        Label formationLabel = new Label("Formation:");
        String whiteBold = "-fx-text-fill: white; -fx-font-weight: bold; -fx-effect: dropshadow(gaussian, black, 4, 0.8, 0, 0);";
        tacticLabel.setStyle(whiteBold);
        formationLabel.setStyle(whiteBold);
        HBox transferBtnPanel = new HBox(8, removeBtn, autoSelectBtn, tacticLabel, tacticComboBox,
                formationLabel, formationComboBox,
                FormationGuideDialog.infoButton(() -> getScene() == null ? null : getScene().getWindow(),
                        formationComboBox::getValue, tacticComboBox::getValue),
                new SoundToggleButton());
        transferBtnPanel.setAlignment(Pos.CENTER);

        // ตัวนับจำนวนที่เลือกแล้ว วางไว้ด้านบน มีพื้นขาวโปร่งรองให้อ่านง่าย
        statusCountLabel = new Label("Starters: 0/11 | Bench: 0/5");
        statusCountLabel.setStyle(COUNT_STYLE_NORMAL);
        HBox countBox = new HBox(statusCountLabel);
        countBox.setAlignment(Pos.CENTER);
        countBox.setPadding(new Insets(0, 0, 8, 0));
        root.setTop(countBox);

        Button confirmButton = new Button("Confirm Squad & Start Match");
        confirmButton.setMaxWidth(Double.MAX_VALUE);
        confirmButton.setOnAction(e -> handleConfirmSquad());

        VBox outerSouth = new VBox(6, transferBtnPanel, confirmButton);
        outerSouth.setPadding(new Insets(8, 0, 0, 0));
        root.setBottom(outerSouth);

        refresh();
    }

    /** สุ่ม pool 20 คนใหม่ (เรียกตอนกด Start Game) */
    public void startNewDraftSession() {
        List<Player> all = PlayerRepository.loadPlayersFromCSV("players.csv");
        List<Player> gks = new ArrayList<>(), outfields = new ArrayList<>();
        for (Player p : all) {
            if (p.getPosition() == Position.GOALKEEPER) gks.add(p);
            else outfields.add(p);
        }
        Collections.shuffle(gks); Collections.shuffle(outfields);

        pool.clear(); pitch.clear(); Arrays.fill(bench, null); selected = null;
        if (!gks.isEmpty()) pool.add(gks.remove(0));
        outfields.addAll(gks); Collections.shuffle(outfields);

        while (pool.size() < POOL_SIZE && !outfields.isEmpty()) {
            pool.add(outfields.remove(0));
        }
        refresh();
    }

    // การวางการ์ด (คลิกการ์ด แล้วคลิกปลายทาง)

    /** ที่อยู่ปัจจุบันของผู้เล่น: Slot (สนาม), Integer (ช่องสำรอง) หรือ POOL_SPOT */
    private Object originOf(Player p) {
        for (Map.Entry<Slot, Player> e : pitch.entrySet()) {
            if (e.getValue().equals(p)) return e.getKey();
        }
        for (int i = 0; i < BENCH_SIZE; i++) {
            if (p.equals(bench[i])) return i;
        }
        return POOL_SPOT;
    }

    private Player occupantAt(Object spot) {
        if (spot instanceof Slot) return pitch.get(spot);
        if (spot instanceof Integer) return bench[(Integer) spot];
        return null;
    }

    private void removeFrom(Object spot, Player p) {
        if (spot instanceof Slot) pitch.remove(spot);
        else if (spot instanceof Integer) bench[(Integer) spot] = null;
        else pool.remove(p);
    }

    private void putAt(Object spot, Player p) {
        if (spot instanceof Slot) pitch.put((Slot) spot, p);
        else if (spot instanceof Integer) bench[(Integer) spot] = p;
        else pool.add(p);
    }

    /** ช่อง GK ใส่ได้เฉพาะ GK และ GK ลงได้เฉพาะช่อง GK (สำรอง/พูลลงได้ทุกคน) */
    private static boolean canStand(Player p, Object spot) {
        if (!(spot instanceof Slot)) return true;
        boolean gkSlot = ((Slot) spot).getPosition() == Position.GOALKEEPER;
        return gkSlot == (p.getPosition() == Position.GOALKEEPER);
    }

    /** วางการ์ดที่เลือกอยู่ลงปลายทาง ถ้ามีคนอยู่แล้วจะสลับที่กัน */
    private void placeSelectedAt(Object target) {
        if (selected == null) return;
        Object origin = originOf(selected);
        if (origin.equals(target)) {
            selected = null;
            refresh();
            return;
        }
        Player occupant = occupantAt(target);
        if (!canStand(selected, target) || (occupant != null && !canStand(occupant, origin))) {
            showInfo("ผู้รักษาประตูลงได้เฉพาะช่อง GK และช่อง GK ใส่ได้เฉพาะผู้รักษาประตู");
            return;
        }
        removeFrom(origin, selected);
        if (occupant != null) {
            removeFrom(target, occupant);
            putAt(origin, occupant);
        }
        putAt(target, selected);
        selected = null;
        refresh();
    }

    /** คลิกที่ช่อง (สนามหรือสำรอง): ยังไม่ได้เลือกการ์ด = เลือกคนในช่องนั้น ถ้าเลือกอยู่แล้ว = วางลงช่อง */
    private void onSpotClicked(Object spot) {
        Player occupant = occupantAt(spot);
        if (selected == null) {
            selected = occupant;
            refresh();
        } else if (occupant != null && occupant.equals(selected)) {
            selected = null;
            refresh();
        } else {
            placeSelectedAt(spot);
        }
    }

    private void onPoolCardClicked(Player p) {
        selected = p.equals(selected) ? null : p;
        refresh();
    }

    /** เปลี่ยนฟอร์เมชัน: จัดคนที่อยู่บนสนามลงช่องใหม่อัตโนมัติ (คนตรงตำแหน่งก่อน) */
    private void onFormationChanged() {
        Formation newFormation = TeamSetupFactory.formationByName(formationComboBox.getValue());
        Map<Slot, Player> reassigned = TeamSetup.autoAssign(newFormation, new ArrayList<>(pitch.values()));
        pitch.clear();
        pitch.putAll(reassigned);
        formation = newFormation;
        refresh();
    }

    /**
     * เลือกตัวจริงให้ใกล้ตำแหน่งของช่องในฟอร์เมชันปัจจุบันมากที่สุด (ไม่ดูค่าพลัง)
     * ตัวสำรอง 5 คนสุ่มจากที่เหลือเหมือนเดิม ที่เหลืออยู่ในพูล
     */
    private void handleAutoSelect() {
        List<Player> all = new ArrayList<>(pool);
        all.addAll(pitch.values());
        for (Player p : bench) if (p != null) all.add(p);

        Map<Slot, Player> lineup = TeamSetup.bestFitLineup(formation, all, new Random());
        if (!lineup.keySet().stream().anyMatch(sl -> sl.getPosition() == Position.GOALKEEPER)) return; // ไม่มี GK เลย

        List<Player> rest = new ArrayList<>(all);
        rest.removeAll(lineup.values());
        Collections.shuffle(rest);

        pool.clear(); pitch.clear(); Arrays.fill(bench, null); selected = null;
        pitch.putAll(lineup);
        for (int i = 0; i < BENCH_SIZE && !rest.isEmpty(); i++) bench[i] = rest.remove(0);
        pool.addAll(rest);
        refresh();
    }

    private void handleConfirmSquad() {
        int benchCount = 0;
        for (Player p : bench) if (p != null) benchCount++;
        if (pitch.size() != 11 || benchCount != BENCH_SIZE) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "เลือกตัวจริงให้ครบ 11 คน และตัวสำรอง 5 คน!");
            alert.setTitle("Error");
            alert.setHeaderText(null);
            if (getScene() != null) alert.initOwner(getScene().getWindow());
            alert.showAndWait();
            return;
        }
        List<Player> benchList = new ArrayList<>();
        for (Player p : bench) benchList.add(p);

        TeamSetup home = TeamSetupFactory.createHome(
                tacticComboBox.getValue(),
                formationComboBox.getValue(),
                new LinkedHashMap<>(pitch), benchList);
        TeamSetup away = TeamSetupFactory.createRandomAway();

        onSquadConfirmed.accept(home, away);
    }

    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("Squad");
        alert.setHeaderText(null);
        if (getScene() != null) alert.initOwner(getScene().getWindow());
        alert.showAndWait();
    }

    // การวาดหน้าจอ (สร้างใหม่ทั้งหมดทุกครั้งที่สถานะเปลี่ยน การ์ดมีไม่กี่ใบจึงเบามาก)

    private void refresh() {
        poolBox.getChildren().clear();
        for (Player p : pool) {
            PlayerCard card = new PlayerCard(p, CARD_WIDTH);
            card.setSelected(p.equals(selected));
            card.setOnMouseClicked(e -> {
                e.consume(); // ไม่ให้ไปเข้าตัวจัดการคลิกพื้นที่พูล
                onPoolCardClicked(p);
            });
            poolBox.getChildren().add(card);
        }

        benchBox.getChildren().clear();
        for (int i = 0; i < BENCH_SIZE; i++) {
            final int index = i;
            benchBox.getChildren().add(spotNode(bench[i], "SUB", 0, null, false, () -> onSpotClicked(index)));
        }

        pitchBox.getChildren().clear();
        for (List<Slot> row : pitchRows()) {
            HBox rowBox = new HBox(4);
            rowBox.setAlignment(Pos.CENTER);
            for (Slot slot : row) {
                Player p = pitch.get(slot);
                int level = p == null ? -1 : mismatchLevel(p, slot); // -1 = ช่องว่าง (ป้ายสีดำ)
                rowBox.getChildren().add(spotNode(p, slot.label(), level, mismatchTip(p, slot, level), true,
                        () -> onSpotClicked(slot)));
            }
            pitchBox.getChildren().add(rowBox);
        }

        int benchCount = 0;
        for (Player p : bench) if (p != null) benchCount++;
        statusCountLabel.setText(String.format("Starters: %d/11 | Bench: %d/5", pitch.size(), benchCount));
        statusCountLabel.setStyle(pitch.size() == 11 && benchCount == BENCH_SIZE
                ? COUNT_STYLE_COMPLETE : COUNT_STYLE_NORMAL);
    }

    /** แถวบนสนามจากหน้าไปหลัง: (FW, ST) (MW, MF) (FB, CB) (GK) เรียงซ้าย -> กลาง -> ขวา */
    private List<List<Slot>> pitchRows() {
        return PitchLayout.rows(formation);
    }

    /** 0 = เขียว (ตำแหน่งหลักหรือสำรองเต็มที่), 1 = ส้ม (เล่นได้แต่ไม่ถนัด), 2 = แดง (ไม่ตรงอย่างมาก) */
    static int mismatchLevel(Player p, Slot slot) {
        if (p == null) return 0;
        return p.fitAt(slot.getPosition()).ordinal();
    }

    /** สีป้ายตำแหน่ง: -1 ช่องว่าง (ดำ), 0 เขียว, 1 ส้ม, 2 แดง */
    static String chipColor(int level) {
        return level == 2 ? "#c62828" : level == 1 ? "#ef6c00" : level == 0 ? "#1faa4a" : "rgba(0,0,0,0.65)";
    }

    /** tooltip ของป้ายตำแหน่ง: Tooltip สืบทอดฟอนต์จากป้าย (เล็กกว่าบนการ์ด) จึงกำหนดขนาดเองให้เท่า tooltip บนการ์ด */
    static Tooltip positionTooltip(String text) {
        Tooltip t = new Tooltip(text);
        t.setWrapText(true);
        t.setMaxWidth(360);
        t.setStyle("-fx-font-size: 11px;");
        return t;
    }

    static String mismatchTip(Player p, Slot slot, int level) {
        if (p == null) return null; // ช่องว่างไม่ขึ้น tooltip
        // ใช้ภาษาอังกฤษ: ฟอนต์ไทยใน tooltip บนเครื่องที่ทดสอบแสดงตัวอักษรซ้อนกันอ่านไม่ออก
        if (level == 0) return "In position - no penalty";
        if (level == 1) {
            return String.format("Out of position - all stats reduced to %.0f%%", PositionFit.FAIR.factor() * 100);
        }
        return String.format("Badly out of position - all stats reduced to %.0f%%", PositionFit.POOR.factor() * 100);
    }

    /**
     * ช่องหนึ่งช่อง: การ์ด (หรือกรอบประถ้าว่าง) และป้ายชื่อช่องไว้ใต้การ์ด
     * ป้ายแดงถ้ายืนผิดตำแหน่ง (ไม่วางทับการ์ดเพื่อไม่บังชื่อผู้เล่น)
     */
    private VBox spotNode(Player player, String label, int level, String tip, boolean showChip, Runnable onClick) {
        StackPane face = new StackPane();
        face.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        face.setMinSize(CARD_WIDTH, CARD_HEIGHT);
        face.setMaxSize(CARD_WIDTH, CARD_HEIGHT);

        if (player == null) {
            // ช่องสำรอง (ไม่มีป้ายใต้การ์ด) อยู่บนพื้นขาว จึงใช้สีเข้ม ช่องบนสนามใช้สีขาว
            face.setStyle(showChip ? EMPTY_SLOT_STYLE : EMPTY_BENCH_STYLE);
            Label text = new Label(label);
            text.setStyle("-fx-text-fill: " + (showChip ? "white" : "#777777")
                    + "; -fx-font-size: 16px; -fx-font-weight: bold;");
            face.getChildren().add(text);
        } else {
            PlayerCard card = new PlayerCard(player, CARD_WIDTH);
            card.setSelected(player.equals(selected));
            face.getChildren().add(card);
        }

        Label chip = new Label(label);
        chip.setStyle(CHIP_STYLE + chipColor(level) + ";");
        chip.setMinHeight(14);
        chip.setMaxHeight(14);

        VBox spot = showChip ? new VBox(2, face, chip) : new VBox(face);
        spot.setAlignment(Pos.TOP_CENTER);
        if (tip != null) {
            Tooltip.install(chip, positionTooltip(tip)); // ชี้ที่ป้ายตำแหน่ง; ชี้ที่การ์ดยังเป็น tooltip ค่าพลังแบบเดิม
        }
        spot.setOnMouseClicked(e -> {
            e.consume();
            onClick.run();
        });
        return spot;
    }

    private TitledPane titledBox(String title, javafx.scene.Node content) {
        VBox wrapper = new VBox(content);
        wrapper.setStyle(PANEL_STYLE);
        TitledPane p = new TitledPane(title, wrapper);
        p.setCollapsible(false);
        p.setMaxWidth(Double.MAX_VALUE);
        return p;
    }

    /** tooltip บอกใบ้: ที่ตัว combo (ตามตัวเลือกที่เลือกอยู่) และที่แต่ละรายการใน dropdown */
    static void installHints(ComboBox<String> box, Function<String, String> hint) {
        Tooltip boxTip = new Tooltip();
        boxTip.setWrapText(true);
        boxTip.setMaxWidth(340);
        Runnable update = () -> {
            String t = box.getValue() == null ? null : hint.apply(box.getValue());
            boxTip.setText(t == null ? "" : t);
        };
        box.valueProperty().addListener((obs, oldV, newV) -> update.run());
        update.run();
        box.setTooltip(boxTip);

        box.setCellFactory(lv -> new ListCell<String>() {
            // tooltip เดียวต่อช่อง: ถ้าสร้างใหม่ทุกครั้งที่ updateItem ตัวที่กำลังโชว์จะถูกแทนที่แล้วหายทันที
            private final Tooltip tip = new Tooltip();
            {
                tip.setWrapText(true);
                tip.setMaxWidth(340);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(item);
                    String t = hint.apply(item);
                    if (t == null) {
                        setTooltip(null);
                    } else {
                        if (!t.equals(tip.getText())) {
                            tip.setText(t);
                        }
                        setTooltip(tip);
                    }
                }
            }
        });
        // ช่องที่แสดงค่าที่เลือกอยู่ ใช้ข้อความธรรมดา (tooltip ของช่องดูแลโดย boxTip)
        box.setButtonCell(new ListCell<String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item);
            }
        });
    }
}
