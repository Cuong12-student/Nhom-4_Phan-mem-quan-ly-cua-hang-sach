package qlchs.controller;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.Glow;
import javafx.scene.image.ImageView;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;
import qlchs.model.Customer;
import qlchs.service.AvatarFrameService;
import qlchs.service.MembershipService.MembershipSnapshot;
import qlchs.service.RankService;
import qlchs.service.VoucherService;
import qlchs.ui.RankAssetService;

/**
 * Profile Center của luồng Khách hàng.
 *
 * Controller này chỉ nhận ảnh chụp thành viên đã được MembershipService tính
 * sẵn, vì vậy giao diện không tự đặt ra một công thức Rank khác.
 */
public final class CustomerProfileController {

    @FXML private StackPane profileRoot, beastContainer,
            rankPreviewBeast;
    @FXML private HBox currentBenefits, rankPreviewBenefits;
    @FXML private VBox rankJourneyContainer;
    @FXML private Label lblName, lblUsername, lblMemberId, lblWallet,
            lblRankTitle, lblRankDescription, lblNextRank,
            lblOverallPercent, lblOverallDetail,
            lblExpProgressText, lblTopupProgressText,
            lblEquippedBeast, lblPreviewRank, lblPreviewState,
            lblPreviewRequirement, lblPreviewDescription,
            lblAppearanceFeedback;
    @FXML private Button btnEquipPreviewRank;
    @FXML private ProgressBar pbOverall, pbExp, pbTopup;
    @FXML private ScrollPane profileScroll;

    private final AvatarFrameService avatarFrameService =
            new AvatarFrameService();
    private final VoucherService voucherService =
            new VoucherService();
    private Customer customer;
    private MembershipSnapshot snapshot;
    private Runnable topUpAction;
    private Runnable rewardsAction;
    private Animation emblemSpin;
    private Animation emblemPulse;
    private String selectedRank = RankService.BRONZE;
    private String equippedBeastRank = RankService.BRONZE;
    private String highestUnlockedRank = RankService.BRONZE;

    @FXML
    private void initialize() {
        configureFastScroll();
        try {
            voucherService.ensureSchema();
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    public void setContext(
            Customer customer,
            MembershipSnapshot snapshot,
            Runnable topUpAction,
            Runnable rewardsAction
    ) {
        this.customer = customer;
        this.snapshot = snapshot;
        this.topUpAction = topUpAction;
        this.rewardsAction = rewardsAction;
        render();
    }

    private void render() {
        if (customer == null || snapshot == null) return;

        lblName.setText(safeText(
                customer.getName(), "Thành viên Creative Book"));
        lblUsername.setText("@" + safeText(
                customer.getUsername(), "khachhang"));
        lblMemberId.setText("ID #" + customer.getId());
        lblWallet.setText(formatXu(
                customer.getWalletBalance()) + " Xu");

        String currentRank = snapshot.currentRank();
        AvatarFrameService.BeastAppearance appearance =
                avatarFrameService.getBeastAppearance(
                        customer.getId(), currentRank);
        equippedBeastRank = appearance.equippedRank();
        highestUnlockedRank =
                appearance.highestUnlockedRank();
        selectedRank = currentRank;

        String beastName = RankAssetService.beastName(currentRank);
        lblRankTitle.setText(
                "Hạng quyền lợi  •  "
                        + currentRank + "  •  " + beastName);
        lblRankDescription.setText(
                RankService.discountDescription(currentRank));
        updateEquippedBeastLabel();

        if (snapshot.isMaximumRank()) {
            lblNextRank.setText("ĐÃ ĐẠT HẠNG CAO NHẤT");
            lblOverallDetail.setText(
                    "Hành trình Kim Cương đã hoàn tất");
        } else {
            lblNextRank.setText(
                    "MỤC TIÊU TIẾP THEO  •  " + snapshot.nextRank());
            lblOverallDetail.setText(
                    "Cần đủ đồng thời EXP và tổng Xu đã nạp");
        }

        lblOverallPercent.setText(
                snapshot.overallPercent() + "%");
        pbOverall.setProgress(snapshot.overallProgress());
        pbExp.setProgress(snapshot.expProgress());
        pbTopup.setProgress(snapshot.topupProgress());

        lblExpProgressText.setText(
                snapshot.isMaximumRank()
                        ? formatInteger(snapshot.rewardPoints())
                                + " EXP  •  Hoàn tất"
                        : formatInteger(snapshot.rewardPoints())
                                + " / "
                                + formatInteger(
                                        snapshot.nextRequiredPoints())
                                + " EXP"
        );
        lblTopupProgressText.setText(
                snapshot.isMaximumRank()
                        ? formatXu(snapshot.lifetimeTopupXu())
                                + " Xu  •  Hoàn tất"
                        : formatXu(snapshot.lifetimeTopupXu())
                                + " / "
                                + formatXu(
                                        snapshot.nextRequiredTopupXu())
                                + " Xu"
        );

        renderBeastEmblem(equippedBeastRank);
        renderCurrentBenefits(currentRank);
        renderRankJourney(currentRank);
        renderRankPreview();
    }

    /**
     * JavaFX mặc định cuộn khá chậm với nội dung dài. Quy đổi delta chuột
     * thành pixel và nhân 2.7 lần giúp chuột thường lẫn touchpad phản hồi
     * nhanh, nhưng vẫn giới hạn trong khoảng hợp lệ của ScrollPane.
     */
    private void configureFastScroll() {
        if (profileScroll == null) return;
        profileScroll.addEventFilter(
                ScrollEvent.SCROLL,
                event -> {
                    if (event.getDeltaY() == 0
                            || profileScroll.getContent() == null) {
                        return;
                    }
                    double contentHeight = profileScroll
                            .getContent().getBoundsInLocal().getHeight();
                    double viewportHeight = profileScroll
                            .getViewportBounds().getHeight();
                    double scrollableHeight =
                            contentHeight - viewportHeight;
                    if (scrollableHeight <= 0) return;

                    double pixelDelta =
                            -event.getDeltaY() * 2.7;
                    double nextValue = profileScroll.getVvalue()
                            + pixelDelta / scrollableHeight;
                    profileScroll.setVvalue(
                            Math.max(0, Math.min(1, nextValue)));
                    event.consume();
                }
        );
    }

    private void renderBeastEmblem(String rank) {
        if (beastContainer == null) return;
        if (emblemSpin != null) emblemSpin.stop();
        if (emblemPulse != null) emblemPulse.stop();
        beastContainer.getChildren().clear();

        RankPalette palette = paletteFor(rank);

        Circle glow = new Circle(98);
        glow.setFill(new RadialGradient(
                0, 0, 0.5, 0.5, 0.5, true,
                CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(palette.primary())
                        .deriveColor(0, 1, 1, 0.40)),
                new Stop(1, Color.web(palette.secondary())
                        .deriveColor(0, 1, 1, 0.015))
        ));
        glow.setEffect(new Glow(0.55));

        Circle inner = new Circle(90);
        inner.setFill(Color.color(0.025, 0.04, 0.09, 0.90));
        inner.setStroke(Color.web(palette.primary(), 0.34));
        inner.setStrokeWidth(1.2);

        Circle orbit = new Circle(101);
        orbit.setFill(Color.TRANSPARENT);
        orbit.setStroke(Color.web(palette.edge()));
        orbit.setStrokeWidth(2.4);
        orbit.getStrokeDashArray().addAll(
                22d, 10d, 5d, 10d);

        ImageView beast = new ImageView(
                RankAssetService.getImage(rank));
        beast.setFitWidth(218);
        beast.setFitHeight(218);
        beast.setPreserveRatio(true);
        beast.setSmooth(true);
        beast.setMouseTransparent(true);

        beastContainer.getChildren().addAll(
                glow, inner, orbit, beast);

        RotateTransition spin = new RotateTransition(
                Duration.seconds(22), orbit);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.play();
        emblemSpin = spin;

        ScaleTransition pulse = new ScaleTransition(
                Duration.seconds(3), glow);
        pulse.setFromX(0.95);
        pulse.setFromY(0.95);
        pulse.setToX(1.08);
        pulse.setToY(1.08);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.setInterpolator(Interpolator.EASE_BOTH);
        pulse.play();
        emblemPulse = pulse;
    }

    private void renderCurrentBenefits(String rank) {
        currentBenefits.getChildren().clear();
        int discount = (int) Math.round(
                RankService.discountForRank(rank) * 100);
        int rewardBonus = (int) Math.round(
                RankService.rewardBonusRate(rank) * 100);
        VoucherService.CustomerVoucherSummary voucherSummary =
                customer == null
                ? new VoucherService.CustomerVoucherSummary(
                        0, 0,
                        RankService.voucherMonthlyUses(rank),
                        null, null)
                : voucherService.loadCustomerSummary(
                        customer.getId(), rank);
        String voucherDetail =
                voucherSummary.availableCount() <= 0
                ? "Chưa có voucher đang phát hành"
                : voucherSummary.availableCount()
                + " voucher sẵn sàng"
                + " • tự động chọn mã tốt nhất";

        currentBenefits.getChildren().addAll(
                createBenefitCard(
                        "GIẢM GIÁ ĐANG ÁP DỤNG",
                        discount == 0 ? "Giá tiêu chuẩn"
                                : "Giảm " + discount + "%",
                        "Tự động trừ khi thuê hoặc mua sách",
                        "％"
                ),
                createBenefitCard(
                        "THƯỞNG PHÚC LỢI",
                        rewardBonus == 0 ? "Mức cơ bản"
                                : "+" + rewardBonus + "% Xu",
                        "Áp dụng cho điểm danh và nhiệm vụ",
                        "✦"
                ),
                createBenefitCard(
                        "HẠN MỨC VOUCHER",
                        RankService.voucherMaxPercent(rank)
                                + "% • tối đa "
                                + formatInteger(
                                        RankService.voucherMaxXu(rank))
                                + " Xu",
                        voucherDetail
                                + " • "
                                + voucherSummary.usedThisMonth()
                                + "/"
                                + voucherSummary.monthlyLimit()
                                + " lượt tháng này",
                        "◇"
                )
        );
    }

    private VBox createBenefitCard(
            String kicker,
            String value,
            String detail,
            String iconText
    ) {
        Label icon = new Label(iconText);
        icon.getStyleClass().add("profile-benefit-icon");
        Label key = new Label(kicker);
        key.getStyleClass().add("profile-benefit-kicker");
        Label valueLabel = new Label(value);
        valueLabel.getStyleClass().add("profile-benefit-value");
        Label detailLabel = new Label(detail);
        detailLabel.setWrapText(true);
        detailLabel.getStyleClass().add("profile-benefit-detail");

        VBox text = new VBox(4, key, valueLabel, detailLabel);
        HBox row = new HBox(12, icon, text);
        row.setAlignment(Pos.TOP_LEFT);

        VBox card = new VBox(row);
        card.getStyleClass().add("profile-benefit-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private void renderRankJourney(String currentRank) {
        rankJourneyContainer.getChildren().clear();
        String[] ranks = {
                RankService.BRONZE,
                RankService.SILVER,
                RankService.GOLD,
                RankService.PLATINUM,
                RankService.DIAMOND
        };
        int currentIndex = RankService.rankIndex(currentRank);
        int highestIndex =
                RankService.rankIndex(highestUnlockedRank);

        for (String rank : ranks) {
            int index = RankService.rankIndex(rank);
            boolean unlocked = index <= highestIndex;
            boolean equipped =
                    rank.equals(equippedBeastRank);
            String state;
            if (!unlocked) {
                state = "CHƯA ĐẠT";
            } else if (equipped) {
                state = "ĐANG DÙNG";
            } else if (index == currentIndex) {
                state = "HẠNG HIỆN TẠI";
            } else {
                state = "ĐÃ ĐẠT";
            }
            rankJourneyContainer.getChildren().add(
                    createRankTier(
                            rank,
                            state,
                            unlocked,
                            equipped,
                            rank.equals(selectedRank),
                            index == currentIndex
                    ));
        }
    }

    private HBox createRankTier(
            String rank,
            String state,
            boolean unlocked,
            boolean equipped,
            boolean selected,
            boolean current
    ) {
        ImageView beast = new ImageView(
                RankAssetService.getImage(rank));
        beast.setFitWidth(84);
        beast.setFitHeight(84);
        beast.setPreserveRatio(true);
        beast.setSmooth(true);

        StackPane beastShell = new StackPane(beast);
        beastShell.setMinSize(94, 94);
        beastShell.setPrefSize(94, 94);
        beastShell.setMaxSize(94, 94);
        beastShell.getStyleClass().add("rank-tier-beast");

        Label name = new Label(
                rank + "  •  " + RankAssetService.beastName(rank));
        name.getStyleClass().add("rank-tier-name");

        int requiredPoints =
                RankService.requiredPointsForRank(rank);
        double requiredTopup =
                RankService.requiredTopupForRank(rank);
        Label requirement = new Label(
                requiredPoints == 0
                        ? "Hạng khởi đầu"
                        : formatInteger(requiredPoints)
                                + " EXP  +  Tổng nạp "
                                + formatXu(requiredTopup) + " Xu"
        );
        requirement.getStyleClass().add(
                "rank-tier-requirement");

        HBox perks = new HBox(7);
        perks.setAlignment(Pos.CENTER_LEFT);
        perks.getChildren().addAll(
                perkChip(discountText(rank)),
                perkChip(rewardText(rank)),
                perkChip("Voucher "
                        + RankService.voucherMaxPercent(rank)
                        + "% • "
                        + formatInteger(
                                RankService.voucherMaxXu(rank))
                        + " Xu")
        );

        Label extra = new Label(extraPrivilege(rank));
        extra.setWrapText(true);
        extra.getStyleClass().add("rank-tier-extra");

        VBox content = new VBox(
                6, name, requirement, perks, extra);
        HBox.setHgrow(content, Priority.ALWAYS);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label badge = new Label(state);
        badge.getStyleClass().add("rank-tier-state");
        if (unlocked) badge.getStyleClass().add("unlocked");

        HBox card = new HBox(
                15, beastShell, content, spacer, badge);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("rank-tier-card");
        card.setCursor(Cursor.HAND);
        card.setOnMouseClicked(event -> {
            selectedRank = rank;
            clearAppearanceFeedback();
            renderRankPreview();
            renderRankJourney(snapshot.currentRank());
        });
        if (!unlocked) card.getStyleClass().add("locked");
        if (current) {
            card.getStyleClass().add("current");
        }
        if (selected) {
            card.getStyleClass().add("selected");
        }
        if (equipped) {
            card.getStyleClass().add("equipped");
        }
        return card;
    }

    private void renderRankPreview() {
        if (snapshot == null || selectedRank == null) return;

        int selectedIndex =
                RankService.rankIndex(selectedRank);
        int highestIndex =
                RankService.rankIndex(highestUnlockedRank);
        boolean unlocked = selectedIndex <= highestIndex;
        boolean equipped =
                selectedRank.equals(equippedBeastRank);
        boolean current =
                selectedRank.equals(snapshot.currentRank());

        renderRankPreviewBeast(selectedRank, unlocked);
        lblPreviewRank.setText(
                selectedRank + "  •  "
                        + RankAssetService.beastName(selectedRank));
        lblPreviewRequirement.setText(
                rankRequirementText(selectedRank));
        lblPreviewDescription.setText(
                RankService.discountDescription(selectedRank)
                        + "  " + extraPrivilege(selectedRank));

        lblPreviewState.getStyleClass().removeAll(
                "unlocked", "locked", "equipped");
        if (equipped) {
            lblPreviewState.setText("AVATAR ĐANG DÙNG");
            lblPreviewState.getStyleClass().add("equipped");
        } else if (unlocked && current) {
            lblPreviewState.setText(
                    "HẠNG HIỆN TẠI • ĐÃ MỞ");
            lblPreviewState.getStyleClass().add("unlocked");
        } else if (unlocked) {
            lblPreviewState.setText(
                    "ĐÃ ĐẠT • CÓ THỂ TÁI SỬ DỤNG");
            lblPreviewState.getStyleClass().add("unlocked");
        } else {
            lblPreviewState.setText(
                    "XEM TRƯỚC • CHƯA ĐẠT");
            lblPreviewState.getStyleClass().add("locked");
        }

        rankPreviewBenefits.getChildren().clear();
        rankPreviewBenefits.getChildren().addAll(
                perkChip(discountText(selectedRank)),
                perkChip(rewardText(selectedRank)),
                perkChip("Voucher "
                        + RankService.voucherMaxPercent(selectedRank)
                        + "% • "
                        + formatInteger(
                                RankService.voucherMaxXu(
                                        selectedRank))
                        + " Xu"),
                perkChip("Avatar "
                        + RankAssetService.beastName(selectedRank))
        );

        btnEquipPreviewRank.setDisable(
                !unlocked || equipped);
        if (equipped) {
            btnEquipPreviewRank.setText(
                    "✓ ĐANG DÙNG LÀM AVATAR");
        } else if (unlocked) {
            btnEquipPreviewRank.setText(
                    "DÙNG "
                            + RankAssetService.beastName(selectedRank)
                            + " LÀM AVATAR");
        } else {
            btnEquipPreviewRank.setText(
                    "CHƯA THỂ TRANG BỊ");
        }

        if (!unlocked) {
            lblAppearanceFeedback.setText(
                    missingRequirementText(selectedRank));
        } else if (equipped) {
            lblAppearanceFeedback.setText(
                    "Ngoại hình đang dùng. Quyền lợi vẫn theo hạng "
                            + snapshot.currentRank() + ".");
        } else {
            lblAppearanceFeedback.setText(
                    "Thần thú đã mở vĩnh viễn cho tài khoản này.");
        }
    }

    private void renderRankPreviewBeast(
            String rank, boolean unlocked
    ) {
        if (rankPreviewBeast == null) return;
        rankPreviewBeast.getChildren().clear();
        RankPalette palette = paletteFor(rank);

        Circle glow = new Circle(72);
        glow.setFill(new RadialGradient(
                0, 0, 0.5, 0.5, 0.5, true,
                CycleMethod.NO_CYCLE,
                new Stop(
                        0,
                        Color.web(palette.primary())
                                .deriveColor(
                                        0, 1, 1,
                                        unlocked ? 0.38 : 0.14)
                ),
                new Stop(1, Color.TRANSPARENT)
        ));
        Circle inner = new Circle(67);
        inner.setFill(Color.color(
                0.025, 0.04, 0.09,
                unlocked ? 0.90 : 0.72));
        inner.setStroke(Color.web(
                palette.primary(),
                unlocked ? 0.42 : 0.18));

        Circle orbit = new Circle(78);
        orbit.setFill(Color.TRANSPARENT);
        orbit.setStroke(Color.web(
                palette.edge(),
                unlocked ? 0.88 : 0.28));
        orbit.setStrokeWidth(2.0);
        orbit.getStrokeDashArray().addAll(
                16d, 9d, 4d, 9d);

        ImageView beast = new ImageView(
                RankAssetService.getImage(rank));
        beast.setFitWidth(168);
        beast.setFitHeight(168);
        beast.setPreserveRatio(true);
        beast.setSmooth(true);
        beast.setOpacity(unlocked ? 1.0 : 0.42);
        beast.setMouseTransparent(true);

        rankPreviewBeast.getChildren().addAll(
                glow, inner, orbit, beast);
    }

    @FXML
    private void handleEquipSelectedBeast() {
        if (customer == null || selectedRank == null) return;

        AvatarFrameService.BeastEquipResult result =
                avatarFrameService.equipBeast(
                        customer.getId(), selectedRank);
        if (!result.success()) {
            renderRankPreview();
            lblAppearanceFeedback.getStyleClass().removeAll(
                    "success", "error");
            lblAppearanceFeedback.getStyleClass().add("error");
            lblAppearanceFeedback.setText(result.message());
            return;
        }

        equippedBeastRank = result.equippedRank();
        renderBeastEmblem(equippedBeastRank);
        updateEquippedBeastLabel();
        renderRankJourney(snapshot.currentRank());
        renderRankPreview();
        lblAppearanceFeedback.getStyleClass().removeAll(
                "success", "error");
        lblAppearanceFeedback.getStyleClass().add("success");
        lblAppearanceFeedback.setText(result.message());
    }

    private void updateEquippedBeastLabel() {
        if (lblEquippedBeast == null || snapshot == null) return;
        boolean reused =
                !snapshot.currentRank().equals(equippedBeastRank);
        lblEquippedBeast.setText(
                (reused ? "Đang tái sử dụng"
                        : "Avatar đang dùng")
                        + "  •  " + equippedBeastRank
                        + "  •  "
                        + RankAssetService.beastName(
                                equippedBeastRank)
                        + "  •  Quyền lợi: "
                        + snapshot.currentRank()
        );
    }

    private String rankRequirementText(String rank) {
        int requiredPoints =
                RankService.requiredPointsForRank(rank);
        double requiredTopup =
                RankService.requiredTopupForRank(rank);
        if (requiredPoints == 0) {
            return "Mốc mở khóa  •  Hạng khởi đầu";
        }
        return "Mốc mở khóa  •  "
                + formatInteger(requiredPoints)
                + " EXP  +  Tổng nạp "
                + formatXu(requiredTopup) + " Xu";
    }

    private String missingRequirementText(String rank) {
        int missingExp = Math.max(
                0,
                RankService.requiredPointsForRank(rank)
                        - snapshot.rewardPoints()
        );
        double missingTopup = Math.max(
                0,
                RankService.requiredTopupForRank(rank)
                        - snapshot.lifetimeTopupXu()
        );
        if (missingExp == 0 && missingTopup == 0) {
            return "Hạng sẽ mở sau khi dữ liệu thành viên được làm mới.";
        }
        return "Còn thiếu "
                + formatInteger(missingExp)
                + " EXP và "
                + formatXu(missingTopup)
                + " Xu tổng nạp.";
    }

    private void clearAppearanceFeedback() {
        if (lblAppearanceFeedback == null) return;
        lblAppearanceFeedback.getStyleClass().removeAll(
                "success", "error");
    }

    private Label perkChip(String text) {
        Label chip = new Label(text);
        chip.getStyleClass().add("rank-perk-chip");
        return chip;
    }

    private String discountText(String rank) {
        int percent = (int) Math.round(
                RankService.discountForRank(rank) * 100);
        return percent == 0
                ? "Giá tiêu chuẩn" : "Giảm " + percent + "%";
    }

    private String rewardText(String rank) {
        int percent = (int) Math.round(
                RankService.rewardBonusRate(rank) * 100);
        return percent == 0
                ? "Thưởng cơ bản" : "+" + percent + "% Xu";
    }

    private String extraPrivilege(String rank) {
        return switch (rank) {
            case RankService.SILVER ->
                    "Mở Bạch Hổ vĩnh viễn, ưu đãi 3% và nhận thưởng Phúc lợi tốt hơn.";
            case RankService.GOLD ->
                    "Mở Phượng Hoàng vĩnh viễn, ưu đãi 5% và tăng thưởng điểm danh, nhiệm vụ.";
            case RankService.PLATINUM ->
                    "Mở Thanh Long vĩnh viễn, ưu đãi 8% và được ưu tiên trong kênh Nhân viên.";
            case RankService.DIAMOND ->
                    "Mở Kỳ Lân vĩnh viễn, ưu đãi 12%, thưởng cao nhất và ưu tiên Manager.";
            default ->
                    "Mở Kim Quy vĩnh viễn cùng điểm danh, nhiệm vụ và vòng quay cơ bản.";
        };
    }

    @FXML
    private void handleTopUp() {
        closeWindow();
        if (topUpAction != null) topUpAction.run();
    }

    @FXML
    private void handleOpenRewards() {
        closeWindow();
        if (rewardsAction != null) rewardsAction.run();
    }

    @FXML
    private void handleClose() {
        closeWindow();
    }

    public void dispose() {
        if (emblemSpin != null) emblemSpin.stop();
        if (emblemPulse != null) emblemPulse.stop();
    }

    private void closeWindow() {
        dispose();
        if (profileRoot == null
                || profileRoot.getScene() == null) return;
        if (profileRoot.getScene().getWindow()
                instanceof Stage stage) {
            stage.close();
        }
    }

    private String safeText(String text, String fallback) {
        return text == null || text.isBlank()
                ? fallback : text.trim();
    }

    private String formatInteger(int value) {
        return String.format("%,d", value).replace(',', '.');
    }

    private String formatXu(double value) {
        return String.format("%,.0f", Math.max(0, value))
                .replace(',', '.');
    }

    private RankPalette paletteFor(String rank) {
        return switch (RankService.rankIndex(rank)) {
            case 1 -> new RankPalette(
                    "#edf3ff", "#8799b8", "#cad7ec");
            case 2 -> new RankPalette(
                    "#ffd35c", "#e24d23", "#ffb936");
            case 3 -> new RankPalette(
                    "#9cecff", "#287ce5", "#72dcff");
            case 4 -> new RankPalette(
                    "#d4c5ff", "#6550ed", "#a18fff");
            default -> new RankPalette(
                    "#e8a75f", "#75401f", "#d18b49");
        };
    }

    private record RankPalette(
            String primary,
            String secondary,
            String edge
    ) {
    }
}
