package football.ui;

import football.logic.SubstitutionAdvisor;
import football.logic.TeamSetupFactory;
import football.model.*;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * หน้าต่างช่วงพักครึ่ง/เปลี่ยนตัวกลางเกม: สนามกับการ์ดแบบเดียวกับหน้าเลือกตัวตอนแรก
 * คลิกการ์ดตัวจริงบนสนามกับการ์ดตัวสำรอง (ลำดับไหนก็ได้) เพื่อสลับตัวทันที
 * ปรับฟอร์เมชันและ stance ได้ที่แถบบน แล้วคืนทีมที่แก้และจำนวนการเปลี่ยนตัวที่ใช้ไปแล้ว
 * กฎ: เปลี่ยนไม่เกิน 3 คน, GK สลับกับ GK เท่านั้น, คนที่ถูกเปลี่ยนออก/โดนไล่ออกลงอีกไม่ได้
 */
public class HalfTimeDialog extends Stage {
    private static final double CARD_WIDTH = 84;
    private static final double CARD_HEIGHT = Math.round(CARD_WIDTH * PlayerCard.ASPECT);
    private static final double NATURAL_W = 760;
    private static final double NATURAL_H = 540;
    private static final int MAX_SUBS = 3;
    private static final String HINT_STYLE_NORMAL = "-fx-text-fill: #333333;";
    private static final String HINT_STYLE_FULL = "-fx-text-fill: #d32f2f; -fx-font-weight: bold;";
    // พื้นหลัง: รูปสนามกีฬาเดียวกับหน้าเลือกตัว ทับด้วยแผ่นขาวโปร่งให้ภาพจาง (ปรับความจางที่ VEIL_ALPHA: 0 = ภาพเต็มสี, 1 = ขาวทึบ)
    private static final String BACKGROUND_PATH = "/image/squad_bg.png";
    private static final double VEIL_ALPHA = 0.55;
    // สีฟิลเตอร์ทับรูป: ฝั่งเรา = น้ำเงิน, ฝั่งคู่แข่ง = แดง (ปรับความเข้มที่เลข alpha)
    private static final String TINT_HOME = "rgba(30,100,255,0.28)";
    private static final String TINT_AWAY = "rgba(230,40,40,0.28)";
    private static final String PANEL_STYLE = "-fx-background-color: rgba(255,255,255,0.78); -fx-background-radius: 10;";
    private static final String EMPTY_SLOT_HINT =
            "A slot is empty (sent-off player). Click a starter, then the empty slot to move him there (free, not a sub).";

    private final TeamSetup currentSetup;
    private final Set<String> yellowCardPlayers;
    private final int currentSubsUsed;
    private int newSubsMadeInSession = 0;

    /** ถูกเปลี่ยนออกแล้ว + โดนไล่ออก: ลงสนามอีกไม่ได้ */
    private final Set<Player> subbedOutPlayers = new HashSet<>();

    private Formation formation;
    private Map<Slot, Player> workingLineup;
    private final List<Player> bench;
    private Player outSel;
    private Player inSel;

    private final VBox pitchBox = new VBox(4);
    private final FlowPane benchBox = new FlowPane(6, 6);
    private final Label hintLabel = new Label();
    private final Label quotaLabel = new Label();
    private final ToggleButton recommendBtn = new ToggleButton("💡 Recommend");
    private final ToggleButton opponentBtn = new ToggleButton("👁 Opponent");
    private final Region tint = new Region(); // ฟิลเตอร์สีทับรูปพื้นหลัง
    private final Label recLabel = new Label(); // คำแนะนำเปลี่ยนตัว (แสดงเมื่อเปิดสวิตช์ Recommend)
    private final ComboBox<String> formCombo;
    private final ComboBox<Stance> stanceCombo;
    private boolean ignoreFormationEvents = false;
    private final Set<Player> homeSentOff = new LinkedHashSet<>(); // โดนไล่ออกแล้ว แสดงท้ายม้านั่งพร้อม 🟥

    private TeamSetup updatedTeamSetup;
    private boolean confirmed = false;

    public HalfTimeDialog(Stage parent, TeamSetup currentSetup, TeamSetup awaySetup,
                          Set<String> yellowCardPlayers, Set<Player> redCardedPlayers, int currentSubsUsed) {
        this(parent, currentSetup, awaySetup, yellowCardPlayers, redCardedPlayers, currentSubsUsed, Set.of());
    }

    /** @param homeSentOff ผู้เล่นฝั่งเราที่โดนไล่ออก (ใช้แสดงในหน้านี้ว่าใครโดนใบแดง) */
    public HalfTimeDialog(Stage parent, TeamSetup currentSetup, TeamSetup awaySetup,
                          Set<String> yellowCardPlayers, Set<Player> redCardedPlayers, int currentSubsUsed,
                          Set<Player> homeSentOff) {
        initOwner(parent);
        initModality(Modality.WINDOW_MODAL);
        setTitle("Half-Time Tactics & Substitutions");
        if (homeSentOff != null) this.homeSentOff.addAll(homeSentOff);
        this.currentSetup = currentSetup;
        this.yellowCardPlayers = yellowCardPlayers == null ? new HashSet<>() : yellowCardPlayers;
        this.currentSubsUsed = currentSubsUsed;
        if (redCardedPlayers != null) subbedOutPlayers.addAll(redCardedPlayers);

        this.formation = currentSetup.getFormation();
        this.workingLineup = new LinkedHashMap<>(currentSetup.getLineup());
        this.bench = new ArrayList<>(currentSetup.getBench());

        // แถบบน: ข้อมูลคู่แข่ง + ฟอร์เมชัน + stance + โควตา
        Label scout = new Label(scoutText(awaySetup));
        scout.setStyle("-fx-font-size: 12px; -fx-text-fill: #444444;");

        Label tacticLabel = new Label("Tactic (fixed): " + currentSetup.getTactic().getClass().getSimpleName());
        tacticLabel.setStyle("-fx-font-weight: bold;");

        formCombo = new ComboBox<>(FXCollections.observableArrayList("4-4-2", "4-3-3", "3-4-3", "5-3-2"));
        formCombo.setValue(formation.getName());
        SquadPanel.installHints(formCombo, TacticHints::forFormation);
        formCombo.valueProperty().addListener((o, oldV, newV) -> onFormationChanged(oldV, newV));

        stanceCombo = new ComboBox<>(FXCollections.observableArrayList(Stance.values()));
        stanceCombo.setValue(currentSetup.getStance());
        installStanceHints(stanceCombo);

        quotaLabel.setStyle("-fx-font-weight: bold;");
        HBox controls = new HBox(10, tacticLabel, new Label("Formation:"), formCombo,
                FormationGuideDialog.infoButton(() -> this, formCombo::getValue,
                        () -> currentSetup.getTactic().getName()),
                new Label("Stance:"), stanceCombo, quotaLabel);
        controls.setAlignment(Pos.CENTER_LEFT);
        VBox top = new VBox(4, scout, controls);
        top.setPadding(new Insets(8, 12, 8, 12));
        top.setStyle(PANEL_STYLE);

        // กลาง: สนาม (ซ้าย) + ตัวสำรอง (ขวา) ขนาดตายตัวแล้วย่อ/ขยายตามหน้าต่าง
        pitchBox.setAlignment(Pos.CENTER);
        pitchBox.setStyle(SquadPanel.PITCH_STYLE);
        Label pitchTitle = new Label("Lineup");
        pitchTitle.setStyle("-fx-text-fill: #222222; -fx-font-weight: bold;");
        // ปุ่ม ⓘ คู่มือเลือกตัวตามแผนของทีม (แผนล็อกตลอดเกม) วางซ้อนมุมขวาล่างของสนามเขียว
        Button selectionGuideBtn = SelectionGuideDialog.infoButton(() -> this, () -> currentSetup.getTactic().getName());
        StackPane pitchStack = new StackPane(pitchBox, selectionGuideBtn);
        StackPane.setAlignment(selectionGuideBtn, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(selectionGuideBtn, new Insets(0, 10, 10, 0));
        VBox pitchWrap = new VBox(6, pitchTitle, pitchStack);
        pitchWrap.setAlignment(Pos.TOP_CENTER);

        double benchWidth = 2 * (CARD_WIDTH + 6);
        benchBox.setPrefWrapLength(benchWidth);
        benchBox.setMaxWidth(benchWidth);
        Label benchTitle = new Label("Bench");
        benchTitle.setStyle("-fx-text-fill: #222222; -fx-font-weight: bold;");
        hintLabel.setWrapText(true);
        hintLabel.setMaxWidth(benchWidth);
        hintLabel.setMinHeight(64);
        hintLabel.setStyle("-fx-text-fill: #333333;");
        recLabel.setWrapText(true);
        recLabel.setMaxWidth(benchWidth);
        recLabel.setStyle("-fx-text-fill: #8a5a00; -fx-font-weight: bold;");
        VBox benchWrap = new VBox(6, benchTitle, benchBox, recLabel, hintLabel);
        benchWrap.setAlignment(Pos.TOP_LEFT);
        benchWrap.setPadding(new Insets(10));
        benchWrap.setStyle(PANEL_STYLE);

        HBox center = new HBox(20, pitchWrap, benchWrap);
        center.setAlignment(Pos.TOP_CENTER);
        center.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        center.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        // มุมมองคู่แข่ง (อ่านอย่างเดียว): ใช้ทีมที่ AI ปรับแล้วตอนเปิดหน้าต่าง ไม่เปลี่ยนตามการเปลี่ยนตัวของเรา
        HBox opponentCenter = buildOpponentView(awaySetup);
        opponentCenter.setVisible(false);
        opponentCenter.setManaged(false);
        StackPane scaler = new StackPane(center, opponentCenter);
        scaler.setAlignment(Pos.CENTER);
        scaler.setMinSize(0, 0);
        Runnable rescale = () -> {
            double k = Math.min(scaler.getWidth() / NATURAL_W, scaler.getHeight() / NATURAL_H);
            k = Math.max(0.5, Math.min(k, 2.0));
            center.setScaleX(k);
            center.setScaleY(k);
            opponentCenter.setScaleX(k);
            opponentCenter.setScaleY(k);
        };
        scaler.widthProperty().addListener((obs, o, n) -> rescale.run());
        scaler.heightProperty().addListener((obs, o, n) -> rescale.run());

        // ล่าง: ปุ่ม
        recommendBtn.setOnAction(e -> refresh()); // สวิตช์เปิด/ปิดคำแนะนำ เปิดอยู่จะอัปเดตทุกครั้งที่ทีมเปลี่ยน
        Button startBtn = new Button("Start Second Half ⚽");
        startBtn.setDefaultButton(true);
        startBtn.setOnAction(e -> {
            updatedTeamSetup = currentSetup.withLineupSlots(formation, stanceCombo.getValue(), workingLineup, bench);
            confirmed = true;
            close();
        });
        opponentBtn.setOnAction(e -> {
            boolean on = opponentBtn.isSelected();
            center.setVisible(!on);
            center.setManaged(!on);
            opponentCenter.setVisible(on);
            opponentCenter.setManaged(on);
            tint.setStyle("-fx-background-color: " + (on ? TINT_AWAY : TINT_HOME) + ";");
            recommendBtn.setDisable(on); // ระหว่างดูคู่แข่ง ปิดส่วนที่แก้ทีมเราไว้
            formCombo.setDisable(on);
            stanceCombo.setDisable(on);
        });
        HBox buttons = new HBox(10, recommendBtn, opponentBtn);
        buttons.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(buttons, javafx.scene.layout.Priority.ALWAYS);
        HBox bottom = new HBox(10, buttons, startBtn);
        bottom.setAlignment(Pos.CENTER);
        bottom.setPadding(new Insets(8, 12, 8, 12));
        bottom.setStyle(PANEL_STYLE);

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setTop(top);
        root.setCenter(scaler);
        root.setBottom(bottom);
        BorderPane.setMargin(top, new Insets(0, 0, 8, 0));
        BorderPane.setMargin(bottom, new Insets(8, 0, 0, 0));
        if (workingLineup.size() < TeamSetup.LINEUP_SIZE) hintLabel.setText(EMPTY_SLOT_HINT);

        // ซ้อนชั้น: รูปสนามกีฬา -> แผ่นขาวโปร่ง (ทำให้ภาพจาง) -> เนื้อหา
        ImageBackgroundPanel background = new ImageBackgroundPanel(BACKGROUND_PATH, 0);
        Region veil = new Region();
        veil.setMouseTransparent(true);
        veil.setStyle("-fx-background-color: rgba(255,255,255," + VEIL_ALPHA + ");");
        tint.setMouseTransparent(true);
        tint.setStyle("-fx-background-color: " + TINT_HOME + ";");
        StackPane layers = new StackPane(background, veil, tint, root);
        layers.setStyle("-fx-background-color: #f4f4f4;"); // ใช้เมื่อหารูปไม่เจอ
        setScene(new Scene(layers, 820, 640));
        setMinWidth(560);
        setMinHeight(460);
        refresh();
    }

    // กฎ + การสลับตัว

    private int usedTotal() {
        return currentSubsUsed + newSubsMadeInSession;
    }

    private static boolean isGk(Player p) {
        return p.getPosition() == Position.GOALKEEPER;
    }

    private static boolean compatible(Player starter, Player sub) {
        return starter == null || sub == null || isGk(starter) == isGk(sub);
    }

    /** ป้ายแจ้งเมื่อพยายามเปลี่ยนตัวหลังโควตาเต็ม */
    private void showQuotaFullAlert() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION,
                "เปลี่ยนตัวครบ " + MAX_SUBS + " คนแล้ว ไม่สามารถเปลี่ยนเพิ่มได้");
        alert.setTitle("No substitutions left");
        alert.setHeaderText(null);
        alert.initOwner(this);
        alert.showAndWait();
    }

    private boolean quotaFull() {
        if (usedTotal() >= MAX_SUBS) {
            hintLabel.setText("No substitutions left (" + usedTotal() + "/" + MAX_SUBS + " used).");
            hintLabel.setStyle(HINT_STYLE_FULL);
            showQuotaFullAlert();
            return true;
        }
        return false;
    }

    private void onPitchClicked(Player p) {
        if (p == null) return;
        if (outSel != null && inSel == null && !p.equals(outSel)) {
            swapPositions(outSel, p); // ตัวจริงสองคนติดกัน = สลับช่องกัน (ไม่นับเป็นการเปลี่ยนตัว)
            return;
        }
        outSel = p.equals(outSel) ? null : p;
        if (!compatible(outSel, inSel)) {
            inSel = null; // GK เปลี่ยนกับ GK เท่านั้น
            hintLabel.setText("A goalkeeper can only be swapped with a goalkeeper.");
        } else {
            hintLabel.setText("");
        }
        if (outSel != null && inSel != null) trySwap();
        else refresh();
    }

    /** สลับช่องของตัวจริงสองคน (ฟรี ไม่เสียโควตา) GK สลับได้เฉพาะกับ GK */
    private void swapPositions(Player a, Player b) {
        if (isGk(a) != isGk(b)) {
            hintLabel.setText("A goalkeeper can only swap positions with a goalkeeper.");
            return;
        }
        Slot slotA = null;
        Slot slotB = null;
        for (Map.Entry<Slot, Player> e : workingLineup.entrySet()) {
            if (e.getValue().equals(a)) slotA = e.getKey();
            if (e.getValue().equals(b)) slotB = e.getKey();
        }
        if (slotA == null || slotB == null) return;
        workingLineup.put(slotA, b);
        workingLineup.put(slotB, a);
        hintLabel.setText(a.getName() + " and " + b.getName() + " swapped positions.");
        outSel = null;
        inSel = null;
        refresh();
    }

    /** ย้ายตัวจริงที่เลือกไว้ไปช่องว่าง (ไม่นับเป็นการเปลี่ยนตัว จำนวนผู้เล่นในสนามไม่เปลี่ยน) */
    private void onEmptySlotClicked(Slot slot) {
        if (outSel == null) {
            hintLabel.setText("Click a starter first, then the empty slot.");
            return;
        }
        if (isGk(outSel) != (slot.getPosition() == Position.GOALKEEPER)) {
            hintLabel.setText("A goalkeeper can only play in the goalkeeper slot.");
            return;
        }
        Slot from = null;
        for (Map.Entry<Slot, Player> e : workingLineup.entrySet()) {
            if (e.getValue().equals(outSel)) {
                from = e.getKey();
                break;
            }
        }
        if (from == null) return;
        workingLineup.remove(from);
        workingLineup.put(slot, outSel);
        hintLabel.setText(outSel.getName() + " moved to " + slot.label() + ".");
        outSel = null;
        inSel = null;
        refresh();
    }

    private void onBenchClicked(Player p) {
        if (quotaFull()) return;
        if (subbedOutPlayers.contains(p)) {
            hintLabel.setText(p.getName() + " cannot come on (already substituted or sent off).");
            return;
        }
        if (!compatible(outSel, p)) {
            hintLabel.setText("A goalkeeper can only be swapped with a goalkeeper.");
            return;
        }
        inSel = p.equals(inSel) ? null : p;
        hintLabel.setText("");
        if (outSel != null && inSel != null) trySwap();
        else refresh();
    }

    private void trySwap() {
        Player pOut = outSel;
        Player pIn = inSel;
        if (pOut == null || pIn == null) return;
        if (quotaFull()) {
            refresh();
            return;
        }
        if (subbedOutPlayers.contains(pIn) || !compatible(pOut, pIn)) return;

        int idxIn = bench.indexOf(pIn);
        if (idxIn < 0) return;
        for (Map.Entry<Slot, Player> e : workingLineup.entrySet()) {
            if (e.getValue().equals(pOut)) {
                e.setValue(pIn); // คนเข้าลงช่องเดิมของคนออก
                break;
            }
        }
        bench.set(idxIn, pOut);
        subbedOutPlayers.add(pOut);
        newSubsMadeInSession++;
        outSel = null;
        inSel = null;
        hintLabel.setText(pOut.getName() + " OUT, " + pIn.getName() + " IN. Substitutions left: "
                + (MAX_SUBS - usedTotal()) + "/" + MAX_SUBS);
        refresh();
    }

    private void onFormationChanged(String oldName, String newName) {
        if (ignoreFormationEvents || newName == null) return;
        try {
            Formation f = TeamSetupFactory.formationByName(newName);
            workingLineup = new LinkedHashMap<>(TeamSetup.autoAssign(f, new ArrayList<>(workingLineup.values())));
            formation = f;
            outSel = null;
            inSel = null;
            hintLabel.setText("Formation changed: players were re-arranged automatically.");
            refresh();
        } catch (IllegalArgumentException ex) {
            ignoreFormationEvents = true;
            formCombo.setValue(oldName);
            ignoreFormationEvents = false;
            hintLabel.setText("Cannot use that formation with the current players.");
        }
    }

    // วาดหน้าจอ

    private void refresh() {
        // คำแนะนำสด: เปิดสวิตช์แล้วคำนวณใหม่จากทีมปัจจุบันทุกครั้งที่วาดหน้าจอ (ไม่ใช่การเลือก ผู้เล่นคลิกเปลี่ยนเอง)
        Player recOut = null;
        Player recIn = null;
        if (!recommendBtn.isSelected()) {
            recLabel.setText("");
        } else if (usedTotal() >= MAX_SUBS) {
            recLabel.setText("No substitutions left.");
        } else {
            Player[] pair = SubstitutionAdvisor.recommend(workingLineup, bench, subbedOutPlayers, yellowCardPlayers);
            if (pair == null) {
                recLabel.setText("There is no suitable sub.");
            } else {
                recOut = pair[0];
                recIn = pair[1];
                recLabel.setText("Recommended: " + recOut.getName() + " OUT, " + recIn.getName() + " IN.");
            }
        }

        pitchBox.getChildren().clear();
        for (List<Slot> row : PitchLayout.rows(formation)) {
            HBox rowBox = new HBox(4);
            rowBox.setAlignment(Pos.CENTER);
            for (Slot slot : row) {
                Player p = workingLineup.get(slot);
                if (p == null) {
                    rowBox.getChildren().add(spotNode(null, slot.label(), -1, null, false, false, () -> onEmptySlotClicked(slot)));
                } else {
                    int level = SquadPanel.mismatchLevel(p, slot);
                    String chip = slot.label() + " ⚡" + p.getStamina() + "/" + p.getMaxStamina()
                            + (yellowCardPlayers.contains(p.getName()) ? " 🟨" : "");
                    rowBox.getChildren().add(spotNode(p, chip, level, SquadPanel.mismatchTip(p, slot, level),
                            p.equals(outSel) || p.equals(recOut), false, () -> onPitchClicked(p)));
                }
            }
            pitchBox.getChildren().add(rowBox);
        }

        benchBox.getChildren().clear();
        for (Player p : bench) {
            boolean unavailable = subbedOutPlayers.contains(p);
            boolean blocked = unavailable || !compatible(outSel, p);
            String chip = unavailable ? "Unavailable"
                    : "⚡" + p.getStamina() + "/" + p.getMaxStamina() + (yellowCardPlayers.contains(p.getName()) ? " 🟨" : "");
            benchBox.getChildren().add(spotNode(p, chip, -1, null, p.equals(inSel) || p.equals(recIn), blocked, () -> onBenchClicked(p)));
        }

        for (Player p : homeSentOff) {
            benchBox.getChildren().add(spotNode(p, "🟥", -1, null, false, true, null));
        }

        boolean full = usedTotal() >= MAX_SUBS;
        quotaLabel.setText("Subs used: " + usedTotal() + "/" + MAX_SUBS);
        quotaLabel.setStyle(full ? "-fx-font-weight: bold; -fx-text-fill: #d32f2f;" : "-fx-font-weight: bold;");
        hintLabel.setStyle(full ? HINT_STYLE_FULL : HINT_STYLE_NORMAL); // โควตาเต็ม = ข้อความ hint สีแดงตัวหนา
    }

    /** การ์ด (หรือกรอบประถ้าว่าง) กับป้ายใต้การ์ด: ป้ายบนสนามสีตามความเหมาะกับช่อง (level -1 = ดำ) */
    private VBox spotNode(Player player, String chipText, int level, String tip,
                          boolean selected, boolean dimmed, Runnable onClick) {
        StackPane face = new StackPane();
        face.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        face.setMinSize(CARD_WIDTH, CARD_HEIGHT);
        face.setMaxSize(CARD_WIDTH, CARD_HEIGHT);
        if (player == null) {
            face.setStyle(SquadPanel.EMPTY_SLOT_STYLE);
            Label text = new Label(chipText);
            text.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
            face.getChildren().add(text);
        } else {
            PlayerCard card = new PlayerCard(player, CARD_WIDTH);
            card.setSelected(selected);
            card.setOpacity(dimmed ? 0.35 : 1.0);
            face.getChildren().add(card);
        }

        VBox spot = new VBox(2);
        spot.setAlignment(Pos.TOP_CENTER);
        spot.getChildren().add(face);
        if (player != null) {
            Label chip = new Label(chipText);
            chip.setStyle(SquadPanel.CHIP_STYLE + SquadPanel.chipColor(level) + ";");
            chip.setMinHeight(14);
            chip.setMaxHeight(14);
            spot.getChildren().add(chip);
            if (tip != null) {
                Tooltip.install(chip, SquadPanel.positionTooltip(tip));
            }
        } else {
            spot.getChildren().add(new Label(" "));
        }
        if (onClick != null) {
            spot.setOnMouseClicked(e -> {
                e.consume();
                onClick.run();
            });
        }
        return spot;
    }

    /** สนาม + ตัวสำรองของคู่แข่งแบบอ่านอย่างเดียว (กดไม่ได้) ใช้ค่า stamina ตอนเปิดหน้าต่าง */
    private HBox buildOpponentView(TeamSetup away) {
        VBox oppPitch = new VBox(4);
        oppPitch.setAlignment(Pos.CENTER);
        oppPitch.setStyle(SquadPanel.PITCH_STYLE);
        double benchWidth = 2 * (CARD_WIDTH + 6);
        FlowPane oppBench = new FlowPane(6, 6);
        oppBench.setPrefWrapLength(benchWidth);
        oppBench.setMaxWidth(benchWidth);

        if (away != null && away.getFormation() != null) {
            for (List<Slot> row : PitchLayout.rows(away.getFormation())) {
                HBox rowBox = new HBox(4);
                rowBox.setAlignment(Pos.CENTER);
                for (Slot slot : row) {
                    Player p = away.getLineup().get(slot);
                    if (p == null) {
                        rowBox.getChildren().add(spotNode(null, slot.label(), -1, null, false, false, null));
                    } else {
                        int level = SquadPanel.mismatchLevel(p, slot);
                        String chip = slot.label() + " ⚡" + p.getStamina() + "/" + p.getMaxStamina();
                        rowBox.getChildren().add(spotNode(p, chip, level, SquadPanel.mismatchTip(p, slot, level), false, false, null));
                    }
                }
                oppPitch.getChildren().add(rowBox);
            }
            for (Player p : away.getBench()) {
                oppBench.getChildren().add(spotNode(p, "⚡" + p.getStamina() + "/" + p.getMaxStamina(), -1, null, false, false, null));
            }
        }

        Label pitchTitle = new Label("Opponent Lineup");
        pitchTitle.setStyle("-fx-text-fill: #222222; -fx-font-weight: bold;");
        VBox pitchWrap = new VBox(6, pitchTitle, oppPitch);
        pitchWrap.setAlignment(Pos.TOP_CENTER);

        Label benchTitle = new Label("Opponent Bench");
        benchTitle.setStyle("-fx-text-fill: #222222; -fx-font-weight: bold;");
        Label note = new Label("Read-only. Shown as set for the 2nd half (after their changes); it does not change while you make subs.");
        note.setWrapText(true);
        note.setMaxWidth(benchWidth);
        note.setStyle("-fx-text-fill: #333333; -fx-font-size: 11px;");
        VBox benchWrap = new VBox(6, benchTitle, oppBench, note);
        benchWrap.setAlignment(Pos.TOP_LEFT);
        benchWrap.setPadding(new Insets(10));
        benchWrap.setStyle(PANEL_STYLE);

        HBox view = new HBox(20, pitchWrap, benchWrap);
        view.setAlignment(Pos.TOP_CENTER);
        view.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        view.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return view;
    }

    private static String scoutText(TeamSetup away) {
        if (away == null) return "Opponent: unknown";
        String tactic = away.getTactic() != null ? away.getTactic().getClass().getSimpleName() : "Unknown";
        String form = away.getFormation() != null ? away.getFormation().getName() : "Unknown";
        return "Opponent: " + tactic + " | " + form + " | " + away.getStance();
    }

    private static void installStanceHints(ComboBox<Stance> box) {
        Tooltip tip = new Tooltip();
        tip.setWrapText(true);
        tip.setMaxWidth(340);
        box.setTooltip(tip);
        box.valueProperty().addListener((o, a, b) -> tip.setText(TacticHints.forStance(b)));
        tip.setText(TacticHints.forStance(box.getValue()));
        box.setCellFactory(lv -> new ListCell<>() {
            // tooltip เดียวต่อช่อง: ถ้าสร้างใหม่ทุกครั้งที่ updateItem ตัวที่กำลังโชว์จะถูกแทนที่แล้วหายทันที
            private final Tooltip cellTip = new Tooltip();
            {
                cellTip.setWrapText(true);
                cellTip.setMaxWidth(340);
            }

            @Override protected void updateItem(Stance item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.toString());
                if (empty || item == null) { setTooltip(null); return; }
                String text = TacticHints.forStance(item);
                if (!text.equals(cellTip.getText())) {
                    cellTip.setText(text);
                }
                setTooltip(cellTip);
            }
        });
        box.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Stance item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.toString());
            }
        });
    }

    public TeamSetup getUpdatedTeamSetup() { return updatedTeamSetup; }
    public boolean isConfirmed() { return confirmed; }
    public int getUpdatedSubsUsed() { return currentSubsUsed + newSubsMadeInSession; }
}
