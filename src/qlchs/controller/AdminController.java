package qlchs.controller;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import qlchs.dao.AdminDAO;
import qlchs.dao.DBConnect;
import qlchs.model.Admin;
import qlchs.session.AppSession;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class AdminController {

    private static final double LOGIN_WIDTH = 1180;
    private static final double LOGIN_HEIGHT = 700;
    private static final PseudoClass FOCUSED = PseudoClass.getPseudoClass("focused");

    // SESSION KHÁCH HÀNG
    public static String loggedInCustomerUser = "";

    // SESSION NHÂN VIÊN / STAFF PORTAL
    public static String loggedInEmployeeUser = "";
    public static int loggedInEmployeeId = -1;
    public static String loggedInEmployeeName = "";
    public static String loggedInEmployeeRole = "";

    @FXML private StackPane rootPane;
    @FXML private StackPane formViewport;
    @FXML private ImageView backgroundImage;
    @FXML private VBox heroContent;
    @FXML private VBox loginForm;
    @FXML private VBox registerForm;

    @FXML private Label lblHeroEyebrow;
    @FXML private Label lblHeroTitle;
    @FXML private Label lblHeroSubtitle;
    @FXML private Label lblMessage;
    @FXML private Label lblRegMessage;

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;

    @FXML private TextField txtRegName;
    @FXML private TextField txtRegUsername;
    @FXML private TextField txtRegPhone;
    @FXML private PasswordField txtRegPassword;
    @FXML private TextField txtRegPasswordVisible;
    @FXML private PasswordField txtRegConfirm;
    @FXML private TextField txtRegConfirmVisible;

    @FXML private HBox loginUserShell;
    @FXML private HBox loginPasswordShell;
    @FXML private HBox regNameShell;
    @FXML private HBox regPhoneShell;
    @FXML private HBox regUserShell;
    @FXML private HBox regPasswordShell;
    @FXML private HBox regConfirmShell;

    @FXML private Button btnLogin;
    @FXML private Button btnRegister;
    @FXML private Button btnGuestExplore;
    @FXML private Button btnToggleLoginPassword;
    @FXML private Button btnToggleRegisterPassword;

    @FXML private Circle orbOne;
    @FXML private Circle orbTwo;
    @FXML private Circle orbThree;

    private boolean registerMode;
    private boolean loginPasswordShown;
    private boolean registerPasswordShown;
    private boolean ambientAnimationStarted;
    private boolean modeAnimationRunning;

    @FXML
    public void initialize() {
        clearMessages();

        txtPasswordVisible.textProperty().bindBidirectional(txtPassword.textProperty());
        txtRegPasswordVisible.textProperty().bindBidirectional(txtRegPassword.textProperty());
        txtRegConfirmVisible.textProperty().bindBidirectional(txtRegConfirm.textProperty());

        configureFocusEffect(loginUserShell, txtUsername);
        configureFocusEffect(loginPasswordShell, txtPassword);
        configureFocusEffect(loginPasswordShell, txtPasswordVisible);
        configureFocusEffect(regNameShell, txtRegName);
        configureFocusEffect(regPhoneShell, txtRegPhone);
        configureFocusEffect(regUserShell, txtRegUsername);
        configureFocusEffect(regPasswordShell, txtRegPassword);
        configureFocusEffect(regPasswordShell, txtRegPasswordVisible);
        configureFocusEffect(regConfirmShell, txtRegConfirm);
        configureFocusEffect(regConfirmShell, txtRegConfirmVisible);

        installButtonMotion(btnLogin);
        installButtonMotion(btnRegister);
        installButtonMotion(btnGuestExplore);

        if (backgroundImage != null && rootPane != null) {
            backgroundImage.fitWidthProperty().bind(rootPane.widthProperty());
            backgroundImage.fitHeightProperty().bind(rootPane.heightProperty());
        }

        setupLoginStage();

        registerMode = AppSession.consumeRegistrationRequest();
        applyModeImmediately(registerMode);

        Platform.runLater(() -> {
            playEntranceAnimations();
            playAmbientAnimations();
        });
    }

    // =========================================================
    // LOGIN / REGISTER MODE ANIMATIONS
    // =========================================================

    @FXML
    public void slideToSignUp(ActionEvent event) {
        switchForm(true);
    }

    @FXML
    public void slideToSignIn(ActionEvent event) {
        switchForm(false);
    }

    private void applyModeImmediately(boolean toRegister) {
        loginForm.setVisible(!toRegister);
        loginForm.setManaged(!toRegister);
        registerForm.setVisible(toRegister);
        registerForm.setManaged(toRegister);
        loginForm.setOpacity(1);
        registerForm.setOpacity(1);
        loginForm.setTranslateX(0);
        registerForm.setTranslateX(0);
        updateHeroCopy(toRegister);
    }

    private void switchForm(boolean toRegister) {
        if (toRegister == registerMode || modeAnimationRunning) return;

        modeAnimationRunning = true;
        clearMessages();

        VBox from = registerMode ? registerForm : loginForm;
        VBox to = toRegister ? registerForm : loginForm;
        double direction = toRegister ? 1 : -1;

        to.setManaged(true);
        to.setVisible(true);
        to.setOpacity(0);
        to.setTranslateX(58 * direction);
        to.setScaleX(0.975);
        to.setScaleY(0.975);

        FadeTransition fadeOut = new FadeTransition(Duration.millis(190), from);
        fadeOut.setToValue(0);
        TranslateTransition slideOut = new TranslateTransition(Duration.millis(220), from);
        slideOut.setToX(-42 * direction);
        slideOut.setInterpolator(Interpolator.EASE_BOTH);

        ParallelTransition exit = new ParallelTransition(fadeOut, slideOut);
        exit.setOnFinished(e -> {
            from.setVisible(false);
            from.setManaged(false);
            from.setTranslateX(0);
            from.setOpacity(1);

            FadeTransition fadeIn = new FadeTransition(Duration.millis(290), to);
            fadeIn.setToValue(1);
            TranslateTransition slideIn = new TranslateTransition(Duration.millis(320), to);
            slideIn.setToX(0);
            slideIn.setInterpolator(Interpolator.EASE_OUT);
            ScaleTransition scaleIn = new ScaleTransition(Duration.millis(320), to);
            scaleIn.setToX(1);
            scaleIn.setToY(1);

            ParallelTransition enter = new ParallelTransition(fadeIn, slideIn, scaleIn);
            enter.setOnFinished(done -> {
                modeAnimationRunning = false;
                if (toRegister) txtRegName.requestFocus();
                else txtUsername.requestFocus();
            });
            enter.play();
        });

        animateHeroCopy(toRegister);
        registerMode = toRegister;
        exit.play();
    }

    private void animateHeroCopy(boolean toRegister) {
        ParallelTransition hide = new ParallelTransition(
                fadeTo(lblHeroEyebrow, 0, 130),
                fadeTo(lblHeroTitle, 0, 150),
                fadeTo(lblHeroSubtitle, 0, 170)
        );
        hide.setOnFinished(e -> {
            updateHeroCopy(toRegister);
            lblHeroEyebrow.setTranslateY(8);
            lblHeroTitle.setTranslateY(12);
            lblHeroSubtitle.setTranslateY(8);

            ParallelTransition show = new ParallelTransition(
                    fadeTo(lblHeroEyebrow, 1, 210),
                    fadeTo(lblHeroTitle, 1, 260),
                    fadeTo(lblHeroSubtitle, 1, 280),
                    moveToY(lblHeroEyebrow, 0, 230),
                    moveToY(lblHeroTitle, 0, 280),
                    moveToY(lblHeroSubtitle, 0, 300)
            );
            show.play();
        });
        hide.play();
    }

    private void updateHeroCopy(boolean toRegister) {
        if (toRegister) {
            lblHeroEyebrow.setText("GIA NHẬP CỘNG ĐỒNG ĐỌC SÁCH");
            lblHeroTitle.setText("Một tài khoản.\nCả kho tri thức.");
            lblHeroSubtitle.setText(
                    "Tạo tài khoản khách hàng để nhận Xu, tích điểm thành viên, "
                    + "thuê sách theo thời gian và lưu tác phẩm vào thư viện cá nhân."
            );
        } else {
            lblHeroEyebrow.setText("KHÔNG GIAN ĐỌC SÁCH THẾ HỆ MỚI");
            lblHeroTitle.setText("Chạm vào tri thức.\nMở ra thế giới.");
            lblHeroSubtitle.setText(
                    "Khám phá kho sách, thuê hoặc sở hữu tác phẩm yêu thích và "
                    + "kết nối với cửa hàng trong một trải nghiệm duy nhất."
            );
        }
    }

    // =========================================================
    // LOGIN
    // =========================================================

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = txtUsername.getText() == null ? "" : txtUsername.getText().trim();
        String password = txtPassword.getText() == null ? "" : txtPassword.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showInlineError("Vui lòng nhập đầy đủ tài khoản và mật khẩu.", false);
            return;
        }

        btnLogin.setDisable(true);
        btnLogin.setText("ĐANG XÁC THỰC...");

        Admin admin = AdminDAO.checklogin(username, password);

        if (admin != null) {
            btnLogin.setDisable(false);
            btnLogin.setText("ĐĂNG NHẬP   →");
            AppSession.reset();
            loggedInCustomerUser = "";
            loadEmployeeSession(admin.getAdminId(), username);

            if (shouldOpenManagerPortal()) {
                openManagerPortal();
            } else if (shouldOpenEmployeePortal()) {
                openEmployeePortal();
            } else {
                openAdminMain();
            }
            return;
        }

        if (checkCustomerLogin(username, password)) {
            btnLogin.setDisable(false);
            btnLogin.setText("ĐĂNG NHẬP   →");
            clearEmployeeSession();
            loggedInCustomerUser = username;
            AppSession.completeCustomerLogin();
            openCustomerPortal();
            return;
        }

        btnLogin.setDisable(false);
        btnLogin.setText("ĐĂNG NHẬP   →");
        showInlineError("Tài khoản hoặc mật khẩu không chính xác.", false);
    }

    private boolean checkCustomerLogin(String username, String password) {
        String sql = "SELECT customerID FROM customer WHERE username=? AND password=? LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            e.printStackTrace();
            showInlineError("Không thể kết nối cơ sở dữ liệu.", false);
        }
        return false;
    }

    // =========================================================
    // PUBLIC CUSTOMER REGISTRATION
    // =========================================================

    @FXML
    public void handleRegisterAction(ActionEvent event) {
        String fullName = valueOf(txtRegName);
        String phone = valueOf(txtRegPhone).replaceAll("\\s+", "");
        String username = valueOf(txtRegUsername);
        String password = txtRegPassword.getText() == null ? "" : txtRegPassword.getText();
        String confirmPassword = txtRegConfirm.getText() == null ? "" : txtRegConfirm.getText();

        if (fullName.isEmpty() || phone.isEmpty() || username.isEmpty()
                || password.isEmpty() || confirmPassword.isEmpty()) {
            showInlineError("Vui lòng nhập đầy đủ thông tin.", true);
            return;
        }
        if (fullName.length() < 2) {
            showInlineError("Họ và tên chưa hợp lệ.", true);
            return;
        }
        if (!phone.matches("\\d{9,11}")) {
            showInlineError("Số điện thoại phải gồm 9–11 chữ số.", true);
            return;
        }
        if (username.length() < 3) {
            showInlineError("Tên đăng nhập phải có ít nhất 3 ký tự.", true);
            return;
        }
        if (username.contains(" ")) {
            showInlineError("Tên đăng nhập không được chứa khoảng trắng.", true);
            return;
        }
        if (password.length() < 6) {
            showInlineError("Mật khẩu phải có ít nhất 6 ký tự.", true);
            return;
        }
        if (!password.equals(confirmPassword)) {
            showInlineError("Mật khẩu xác nhận không khớp.", true);
            return;
        }

        btnRegister.setDisable(true);
        btnRegister.setText("ĐANG TẠO TÀI KHOẢN...");

        String result = registerCustomer(fullName, phone, username, password);
        if (result != null) {
            btnRegister.setDisable(false);
            btnRegister.setText("TẠO TÀI KHOẢN   →");
            showInlineError(result, true);
            return;
        }

        lblRegMessage.setText("✓ Tạo tài khoản thành công. Đang mở E-Library...");
        lblRegMessage.setStyle("-fx-text-fill: #86efac; -fx-font-size: 10px; -fx-font-weight: bold;");
        pulseSuccess(btnRegister);

        loggedInCustomerUser = username;
        clearEmployeeSession();
        AppSession.completeCustomerLogin();

        PauseTransition pause = new PauseTransition(Duration.millis(650));
        pause.setOnFinished(e -> {
            btnRegister.setDisable(false);
            btnRegister.setText("TẠO TÀI KHOẢN   →");
            openCustomerPortal();
        });
        pause.play();
    }

    /**
     * Trả về null nếu thành công, ngược lại trả về thông báo lỗi.
     */
    private String registerCustomer(String fullName, String phone, String username, String password) {
        String checkSql = "SELECT username FROM admin WHERE username=? "
                + "UNION ALL SELECT username FROM customer WHERE username=? LIMIT 1";
        String insertSql = "INSERT INTO customer("
                + "customerName, gender, NPhone, Address, walletBalance, rewardPoints, "
                + "customerRank, username, password"
                + ") VALUES(?, 'Khác', ?, '', 0, 0, 'Đồng', ?, ?)";

        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setString(1, username);
                check.setString(2, username);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        return "Tên đăng nhập đã tồn tại. Anh/chị vui lòng chọn tên khác.";
                    }
                }
            }

            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setString(1, fullName);
                insert.setString(2, phone);
                insert.setString(3, username);
                insert.setString(4, password);
                insert.executeUpdate();
            }
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return "Không thể tạo tài khoản. Vui lòng kiểm tra kết nối MySQL.";
        }
    }

    // =========================================================
    // GUEST PREVIEW
    // =========================================================

    @FXML
    public void handleGuestPreview(ActionEvent event) {
        loggedInCustomerUser = "";
        clearEmployeeSession();
        AppSession.enterGuestMode();
        openCustomerPortal();
    }

    private void openCustomerPortal() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/qlchs.fxml/elibrary.fxml"));
            Parent root = loader.load();
            Stage stage = currentStage();
            stage.setTitle(AppSession.isGuestMode()
                    ? "Creative Book E-Library - Chế độ khách"
                    : "Creative Book E-Library");
            stage.setScene(new Scene(root));
            stage.setResizable(true);
            stage.setMaximized(true);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi hệ thống", "Không thể tải giao diện E-Library!", Alert.AlertType.ERROR);
        }
    }

    // =========================================================
    // EMPLOYEE ROLE ROUTING
    // =========================================================

    private void loadEmployeeSession(int adminId, String username) {
        loggedInEmployeeUser = username;
        loggedInEmployeeId = -1;
        loggedInEmployeeName = username;
        loggedInEmployeeRole = "admin";

        String sql = "SELECT employeeID, employeeName, role FROM employee WHERE adminID = ? LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, adminId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    loggedInEmployeeId = rs.getInt("employeeID");
                    loggedInEmployeeName = rs.getString("employeeName");
                    loggedInEmployeeRole = rs.getString("role");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean shouldOpenManagerPortal() {
        String role = normalizedRole();
        return loggedInEmployeeId > 0
                && (role.contains("manager") || role.contains("quản lý") || role.contains("quan ly"));
    }

    private boolean shouldOpenEmployeePortal() {
        String role = normalizedRole();
        if (role.contains("admin") || role.contains("quản trị") || role.contains("quan tri")) {
            return false;
        }
        if (role.contains("manager") || role.contains("quản lý") || role.contains("quan ly")) {
            return false;
        }
        return loggedInEmployeeId > 0;
    }

    private String normalizedRole() {
        return loggedInEmployeeRole == null ? "" : loggedInEmployeeRole.trim().toLowerCase();
    }

    private void openManagerPortal() {
        openPortal("/qlchs.fxml/managerPortal.fxml",
                "Manager Workbench - Creative Book", "Không thể tải giao diện Manager!");
    }

    private void openEmployeePortal() {
        openPortal("/qlchs.fxml/employeePortal.fxml",
                "Trung tâm nhân viên - Creative Book", "Không thể tải giao diện nhân viên!");
    }

    private void openAdminMain() {
        openPortal("/qlchs.fxml/adminPortal.fxml",
                "System Control Center - Creative Book",
                "Không thể tải Trung tâm quản trị hệ thống!");
    }

    private void openPortal(String resource, String title, String errorMessage) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(resource));
            Scene scene = new Scene(loader.load());
            Stage stage = currentStage();
            stage.setTitle(title);
            stage.setScene(scene);
            stage.setResizable(true);
            stage.setMaximized(true);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi hệ thống", errorMessage, Alert.AlertType.ERROR);
        }
    }

    // =========================================================
    // PASSWORD VISIBILITY
    // =========================================================

    @FXML
    public void toggleLoginPassword(ActionEvent event) {
        loginPasswordShown = !loginPasswordShown;
        setPasswordVisibility(txtPassword, txtPasswordVisible, loginPasswordShown);
        btnToggleLoginPassword.setText(loginPasswordShown ? "◌" : "◉");
    }

    @FXML
    public void toggleRegisterPassword(ActionEvent event) {
        registerPasswordShown = !registerPasswordShown;
        setPasswordVisibility(txtRegPassword, txtRegPasswordVisible, registerPasswordShown);
        setPasswordVisibility(txtRegConfirm, txtRegConfirmVisible, registerPasswordShown);
        btnToggleRegisterPassword.setText(registerPasswordShown ? "◌" : "◉");
    }

    private void setPasswordVisibility(PasswordField hidden, TextField shown, boolean show) {
        hidden.setVisible(!show);
        hidden.setManaged(!show);
        shown.setVisible(show);
        shown.setManaged(show);
        TextInputControl target = show ? shown : hidden;
        target.requestFocus();
        target.positionCaret(target.getText() == null ? 0 : target.getText().length());
    }

    // =========================================================
    // VISUAL EFFECTS
    // =========================================================

    private void playEntranceAnimations() {
        heroContent.setOpacity(0);
        heroContent.setTranslateX(-34);
        formViewport.setOpacity(0);
        formViewport.setTranslateX(36);
        formViewport.setScaleX(0.965);
        formViewport.setScaleY(0.965);

        FadeTransition heroFade = new FadeTransition(Duration.millis(620), heroContent);
        heroFade.setToValue(1);
        TranslateTransition heroMove = new TranslateTransition(Duration.millis(720), heroContent);
        heroMove.setToX(0);
        heroMove.setInterpolator(Interpolator.EASE_OUT);

        FadeTransition formFade = new FadeTransition(Duration.millis(650), formViewport);
        formFade.setDelay(Duration.millis(130));
        formFade.setToValue(1);
        TranslateTransition formMove = new TranslateTransition(Duration.millis(760), formViewport);
        formMove.setDelay(Duration.millis(130));
        formMove.setToX(0);
        formMove.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition formScale = new ScaleTransition(Duration.millis(760), formViewport);
        formScale.setDelay(Duration.millis(130));
        formScale.setToX(1);
        formScale.setToY(1);

        new ParallelTransition(heroFade, heroMove, formFade, formMove, formScale).play();
    }

    private void playAmbientAnimations() {
        if (ambientAnimationStarted) return;
        ambientAnimationStarted = true;

        if (backgroundImage != null) {
            ScaleTransition backgroundDrift = new ScaleTransition(Duration.seconds(18), backgroundImage);
            backgroundDrift.setToX(1.075);
            backgroundDrift.setToY(1.075);
            backgroundDrift.setAutoReverse(true);
            backgroundDrift.setCycleCount(Timeline.INDEFINITE);
            backgroundDrift.setInterpolator(Interpolator.EASE_BOTH);
            backgroundDrift.play();
        }

        floatNode(orbOne, 34, 48, 8.5);
        floatNode(orbTwo, -42, -28, 10.5);
        floatNode(orbThree, 30, -36, 7.5);

        if (btnGuestExplore != null) {
            ScaleTransition pulse = new ScaleTransition(Duration.seconds(1.9), btnGuestExplore);
            pulse.setToX(1.018);
            pulse.setToY(1.018);
            pulse.setAutoReverse(true);
            pulse.setCycleCount(Timeline.INDEFINITE);
            pulse.setInterpolator(Interpolator.EASE_BOTH);
            pulse.play();
        }
    }

    private void floatNode(Node node, double x, double y, double seconds) {
        if (node == null) return;
        TranslateTransition move = new TranslateTransition(Duration.seconds(seconds), node);
        move.setByX(x);
        move.setByY(y);
        move.setAutoReverse(true);
        move.setCycleCount(Timeline.INDEFINITE);
        move.setInterpolator(Interpolator.EASE_BOTH);
        move.play();
    }

    private void configureFocusEffect(HBox shell, TextInputControl input) {
        if (shell == null || input == null) return;
        input.focusedProperty().addListener((obs, oldValue, focused) -> {
            shell.pseudoClassStateChanged(FOCUSED, focused);
            ScaleTransition scale = new ScaleTransition(Duration.millis(150), shell);
            scale.setToX(focused ? 1.012 : 1.0);
            scale.setToY(focused ? 1.012 : 1.0);
            scale.play();
        });
    }

    private void installButtonMotion(Button button) {
        if (button == null) return;
        button.setOnMouseEntered(e -> animateButton(button, 1.025, -2));
        button.setOnMouseExited(e -> animateButton(button, 1.0, 0));
    }

    private void animateButton(Button button, double scaleValue, double translateY) {
        ScaleTransition scale = new ScaleTransition(Duration.millis(145), button);
        scale.setToX(scaleValue);
        scale.setToY(scaleValue);
        TranslateTransition move = new TranslateTransition(Duration.millis(145), button);
        move.setToY(translateY);
        new ParallelTransition(scale, move).play();
    }

    private void pulseSuccess(Node node) {
        ScaleTransition pulse = new ScaleTransition(Duration.millis(180), node);
        pulse.setToX(1.035);
        pulse.setToY(1.035);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(2);
        pulse.play();
    }

    private void showInlineError(String message, boolean register) {
        Label targetLabel = register ? lblRegMessage : lblMessage;
        VBox targetForm = register ? registerForm : loginForm;
        targetLabel.setStyle("-fx-text-fill: #fda4af; -fx-font-size: 10px; -fx-font-weight: bold;");
        targetLabel.setText("⚠ " + message);
        shake(targetForm);
    }

    private void shake(Node node) {
        Timeline shake = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(node.translateXProperty(), 0)),
                new KeyFrame(Duration.millis(55), new KeyValue(node.translateXProperty(), -9)),
                new KeyFrame(Duration.millis(110), new KeyValue(node.translateXProperty(), 8)),
                new KeyFrame(Duration.millis(165), new KeyValue(node.translateXProperty(), -6)),
                new KeyFrame(Duration.millis(220), new KeyValue(node.translateXProperty(), 4)),
                new KeyFrame(Duration.millis(275), new KeyValue(node.translateXProperty(), 0))
        );
        shake.play();
    }

    private FadeTransition fadeTo(Node node, double value, double millis) {
        FadeTransition transition = new FadeTransition(Duration.millis(millis), node);
        transition.setToValue(value);
        return transition;
    }

    private TranslateTransition moveToY(Node node, double value, double millis) {
        TranslateTransition transition = new TranslateTransition(Duration.millis(millis), node);
        transition.setToY(value);
        return transition;
    }

    // =========================================================
    // WINDOW / HELPERS
    // =========================================================

    private void setupLoginStage() {
        if (rootPane == null) return;
        rootPane.sceneProperty().addListener((obs, oldScene, newScene) -> attachWindowListener(newScene));
        if (rootPane.getScene() != null) attachWindowListener(rootPane.getScene());
        Platform.runLater(() -> {
            if (rootPane.getScene() != null) configureLoginStage(rootPane.getScene().getWindow());
        });
    }

    private void attachWindowListener(Scene scene) {
        if (scene == null) return;
        scene.windowProperty().addListener((obs, oldWindow, newWindow) -> configureLoginStage(newWindow));
        configureLoginStage(scene.getWindow());
    }

    private void configureLoginStage(Window window) {
        if (!(window instanceof Stage stage)) return;
        stage.setMaximized(false);
        stage.setResizable(true);
        stage.setMinWidth(980);
        stage.setMinHeight(620);
        stage.setWidth(LOGIN_WIDTH);
        stage.setHeight(LOGIN_HEIGHT);
        stage.setTitle("Creative Book - Đăng nhập");
        stage.centerOnScreen();
    }

    private Stage currentStage() {
        return (Stage) rootPane.getScene().getWindow();
    }

    private String valueOf(TextField field) {
        return field == null || field.getText() == null ? "" : field.getText().trim();
    }

    private void clearMessages() {
        if (lblMessage != null) {
            lblMessage.setText("");
            lblMessage.setStyle("");
        }
        if (lblRegMessage != null) {
            lblRegMessage.setText("");
            lblRegMessage.setStyle("");
        }
    }

    private void clearEmployeeSession() {
        loggedInEmployeeUser = "";
        loggedInEmployeeId = -1;
        loggedInEmployeeName = "";
        loggedInEmployeeRole = "";
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
