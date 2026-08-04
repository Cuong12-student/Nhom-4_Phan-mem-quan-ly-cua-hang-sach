package qlchs.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import qlchs.model.Customer;
import qlchs.service.RankService;
import qlchs.service.TopUpService;
import qlchs.service.TopUpService.TopUpResult;

import java.util.List;
import java.util.function.Consumer;

/**
 * Giao diện Nạp Xu V2. Controller chỉ thu thập lựa chọn; toàn bộ cộng ví,
 * lịch sử, EXP và Rank được TopUpService xử lý bằng transaction.
 */
public final class TopUpController {

    @FXML private StackPane topUpRoot;
    @FXML private FlowPane packageContainer;
    @FXML private ToggleButton btnVietQr, btnMomo,
            btnBankCard, btnScratchCard;
    @FXML private TextField txtCustomAmount, txtReference;
    @FXML private Label lblWallet, lblXuPreview, lblMoneyPreview,
            lblMethodTitle, lblMethodIcon, lblMethodDetail,
            lblReferenceHint, lblStatus, lblRankHint;
    @FXML private Button btnConfirm;

    private final TopUpService topUpService =
            new TopUpService();
    private final ToggleGroup paymentGroup =
            new ToggleGroup();
    private final List<TopUpPackage> packages = List.of(
            new TopUpPackage(100_000, "PHỔ BIẾN"),
            new TopUpPackage(300_000, ""),
            new TopUpPackage(500_000, "+500 EXP"),
            new TopUpPackage(1_000_000, "MỐC HẠNG BẠC"),
            new TopUpPackage(3_000_000, "MỐC HẠNG VÀNG"),
            new TopUpPackage(7_000_000, "BẠCH KIM"),
            new TopUpPackage(15_000_000, "KIM CƯƠNG")
    );

    private Customer customer;
    private Consumer<TopUpResult> successAction;
    private String selectedMethod = "VietQR";
    private VBox selectedPackageCard;
    private boolean updatingAmount;

    @FXML
    private void initialize() {
        configurePaymentMethods();
        renderPackages();
        configureAmountInput();
        selectPaymentMethod("VietQR", btnVietQr);
        selectPackage(packages.get(0), null);
    }

    public void setContext(
            Customer customer,
            Consumer<TopUpResult> successAction
    ) {
        this.customer = customer;
        this.successAction = successAction;
        if (lblWallet != null) {
            lblWallet.setText(
                    formatXu(customer == null
                            ? 0 : customer.getWalletBalance())
                            + " Xu");
        }
        updateRankHint();
    }

    private void configurePaymentMethods() {
        btnVietQr.setToggleGroup(paymentGroup);
        btnMomo.setToggleGroup(paymentGroup);
        btnBankCard.setToggleGroup(paymentGroup);
        btnScratchCard.setToggleGroup(paymentGroup);

        btnVietQr.setUserData("VietQR");
        btnMomo.setUserData("MoMo");
        btnBankCard.setUserData("Thẻ ngân hàng");
        btnScratchCard.setUserData("Thẻ cào");

        paymentGroup.selectedToggleProperty().addListener(
                (observable, oldValue, newValue) -> {
                    if (newValue == null) {
                        btnVietQr.setSelected(true);
                        return;
                    }
                    ToggleButton selected =
                            (ToggleButton) newValue;
                    selectPaymentMethod(
                            String.valueOf(selected.getUserData()),
                            selected
                    );
                }
        );
        btnVietQr.setSelected(true);
    }

    private void renderPackages() {
        packageContainer.getChildren().clear();
        for (TopUpPackage topUpPackage : packages) {
            int xu = toXu(topUpPackage.moneyVnd());

            Label xuValue = new Label(
                    formatXu(xu) + " Xu");
            xuValue.getStyleClass().add(
                    "topup-package-xu");
            Label moneyValue = new Label(
                    formatVnd(topUpPackage.moneyVnd()));
            moneyValue.getStyleClass().add(
                    "topup-package-money");

            VBox card = new VBox(5, xuValue, moneyValue);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add(
                    "topup-package-card");
            card.setUserData(topUpPackage);

            if (!topUpPackage.badge().isBlank()) {
                Label badge = new Label(
                        topUpPackage.badge());
                badge.getStyleClass().add(
                        "topup-package-badge");
                card.getChildren().add(badge);
            }

            card.setOnMouseClicked(event ->
                    selectPackage(topUpPackage, card));
            packageContainer.getChildren().add(card);
        }
    }

    private void configureAmountInput() {
        txtCustomAmount.textProperty().addListener(
                (observable, oldValue, newValue) -> {
                    if (updatingAmount) return;
                    String digits = newValue == null
                            ? "" : newValue.replaceAll("\\D", "");
                    if (!digits.equals(newValue)) {
                        updatingAmount = true;
                        txtCustomAmount.setText(digits);
                        txtCustomAmount.positionCaret(
                                digits.length());
                        updatingAmount = false;
                    }
                    clearSelectedPackage();
                    updatePreview();
                }
        );
    }

    private void selectPackage(
            TopUpPackage topUpPackage, VBox knownCard
    ) {
        clearSelectedPackage();
        VBox card = knownCard;
        if (card == null) {
            for (javafx.scene.Node node
                    : packageContainer.getChildren()) {
                if (node instanceof VBox candidate
                        && topUpPackage.equals(
                                candidate.getUserData())) {
                    card = candidate;
                    break;
                }
            }
        }
        selectedPackageCard = card;
        if (selectedPackageCard != null) {
            selectedPackageCard.getStyleClass()
                    .add("selected");
        }

        updatingAmount = true;
        txtCustomAmount.setText(
                String.valueOf(topUpPackage.moneyVnd()));
        updatingAmount = false;
        updatePreview();
    }

    private void clearSelectedPackage() {
        if (selectedPackageCard != null) {
            selectedPackageCard.getStyleClass()
                    .remove("selected");
        }
        selectedPackageCard = null;
    }

    private void selectPaymentMethod(
            String method, ToggleButton selectedButton
    ) {
        selectedMethod = method;
        for (ToggleButton button : List.of(
                btnVietQr, btnMomo,
                btnBankCard, btnScratchCard)) {
            button.getStyleClass().remove("selected");
        }
        if (selectedButton != null
                && !selectedButton.getStyleClass()
                .contains("selected")) {
            selectedButton.getStyleClass().add("selected");
        }

        switch (method) {
            case "MoMo" -> {
                lblMethodIcon.setText("M");
                lblMethodTitle.setText("Ví điện tử MoMo");
                lblMethodDetail.setText(
                        "Nhập mã giao dịch MoMo sau khi "
                                + "hoàn tất thanh toán.");
                lblReferenceHint.setText(
                        "Mã giao dịch MoMo • 6–64 ký tự");
                txtReference.setPromptText(
                        "Ví dụ: MOMO240726ABC123");
            }
            case "Thẻ ngân hàng" -> {
                lblMethodIcon.setText("▣");
                lblMethodTitle.setText(
                        "Thẻ tín dụng / ghi nợ");
                lblMethodDetail.setText(
                        "Nhập mã xác nhận thanh toán do "
                                + "ngân hàng cung cấp.");
                lblReferenceHint.setText(
                        "Mã xác nhận ngân hàng • 6–64 ký tự");
                txtReference.setPromptText(
                        "Ví dụ: BANK-AUTH-928415");
            }
            case "Thẻ cào" -> {
                lblMethodIcon.setText("▥");
                lblMethodTitle.setText(
                        "Thẻ cào điện thoại");
                lblMethodDetail.setText(
                        "Dùng số serial hoặc mã thẻ. "
                                + "Một mã chỉ nhận được một lần.");
                lblReferenceHint.setText(
                        "Serial / mã thẻ • 6–64 ký tự");
                txtReference.setPromptText(
                        "Ví dụ: CARD-8492015736");
            }
            default -> {
                lblMethodIcon.setText("QR");
                lblMethodTitle.setText(
                        "Chuyển khoản VietQR");
                lblMethodDetail.setText(
                        "Quét QR tại ứng dụng ngân hàng, "
                                + "sau đó nhập mã giao dịch.");
                lblReferenceHint.setText(
                        "Mã giao dịch VietQR • 6–64 ký tự");
                txtReference.setPromptText(
                        "Ví dụ: VQR240726839201");
            }
        }
        clearStatus();
    }

    private void updatePreview() {
        long amount = parseAmount();
        int xu = amount <= 0 ? 0 : toXu(amount);
        lblMoneyPreview.setText(formatVnd(amount));
        lblXuPreview.setText(formatXu(xu) + " Xu");
        clearStatus();
    }

    private void updateRankHint() {
        if (customer == null) {
            lblRankHint.setText(
                    "Đăng nhập để đồng bộ tiến độ Rank.");
            return;
        }
        String nextRank = RankService.nextRank(
                customer.getCustomerRank());
        lblRankHint.setText(nextRank == null
                ? "Bạn đã đạt hạng Kim Cương cao nhất."
                : "Xu nạp được cộng vào tiến độ hạng "
                        + nextRank + ".");
    }

    @FXML
    private void handleConfirm() {
        if (customer == null) {
            showStatus(
                    "Không tìm thấy tài khoản khách hàng.",
                    true);
            return;
        }
        long amount = parseAmount();
        String reference = txtReference.getText() == null
                ? "" : txtReference.getText().trim();

        btnConfirm.setDisable(true);
        btnConfirm.setText("ĐANG XỬ LÝ...");
        TopUpResult result = topUpService.processTopUp(
                customer.getId(),
                selectedMethod,
                amount,
                reference
        );
        btnConfirm.setDisable(false);
        btnConfirm.setText("Xác nhận Nạp Xu");

        if (!result.success()) {
            showStatus(result.message(), true);
            return;
        }

        showStatus(result.message(), false);
        closeWindow();
        if (successAction != null) {
            successAction.accept(result);
        }
    }

    @FXML
    private void handleClose() {
        closeWindow();
    }

    private void showStatus(String message, boolean error) {
        lblStatus.setText(message);
        lblStatus.setVisible(true);
        lblStatus.setManaged(true);
        lblStatus.getStyleClass().removeAll(
                "success", "error");
        lblStatus.getStyleClass().add(
                error ? "error" : "success");
    }

    private void clearStatus() {
        if (lblStatus == null) return;
        lblStatus.setVisible(false);
        lblStatus.setManaged(false);
        lblStatus.setText("");
    }

    private long parseAmount() {
        try {
            String digits = txtCustomAmount.getText() == null
                    ? "" : txtCustomAmount.getText()
                    .replaceAll("\\D", "");
            return digits.isBlank()
                    ? 0 : Long.parseLong(digits);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private int toXu(long moneyVnd) {
        return (int) Math.round(
                moneyVnd / (double) TopUpService.VND_PER_XU);
    }

    private void closeWindow() {
        if (topUpRoot == null
                || topUpRoot.getScene() == null) return;
        if (topUpRoot.getScene().getWindow()
                instanceof Stage stage) {
            stage.close();
        }
    }

    private String formatVnd(long value) {
        if (value <= 0) return "0 VNĐ";
        return String.format("%,d", value)
                .replace(',', '.') + " VNĐ";
    }

    private String formatXu(double value) {
        return String.format("%,.0f", Math.max(0, value))
                .replace(',', '.');
    }

    private record TopUpPackage(
            long moneyVnd,
            String badge
    ) {
    }
}
