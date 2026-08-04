package qlchs.controller;

import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import qlchs.dao.AdminDAO;
import qlchs.dao.DBConnect;
import qlchs.service.AdminSystemService;
import qlchs.service.BackupMaintenanceService;
import qlchs.service.SecurityAuditService;
import qlchs.session.AppSession;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Creative Book Admin Portal.
 *
 * Phạm vi cố định: sức khỏe hệ thống, tài khoản nội bộ, danh mục gốc,
 * security audit log, backup và bảo trì. Không có doanh thu, đơn hàng,
 * khách hàng hoặc kho.
 */
public final class AdminPortalController {

    @FXML private StackPane adminRoot, mainViewStack;
    @FXML private VBox sidebar, accountList, categoryList,
            auditList, overviewSecurityList,
            overviewHealthList, backupHistoryList,
            healthCheckList, maintenanceHistoryList;
    @FXML private Node overviewView, accountsView,
            catalogView, auditView, maintenanceView;
    @FXML private ScrollPane scrollOverview, scrollAccounts,
            scrollCatalog, scrollAudit, scrollMaintenance;

    @FXML private Button btnNavOverview, btnNavAccounts,
            btnNavCatalog, btnNavAudit, btnNavMaintenance,
            btnSidebarToggle, btnThemeToggle,
            btnSaveAccount, btnResetPassword,
            btnToggleAccount, btnClearLoginLock,
            btnSaveCategory;

    @FXML private Label lblAdminName, lblAdminRole,
            lblPageKicker, lblPageTitle, lblPageSubtitle,
            lblClock, lblStatus, lblDatabasePill,
            lblOverviewDatabase, lblOverviewTables,
            lblOverviewSize, lblOverviewActiveAccounts,
            lblOverviewLockedAccounts,
            lblOverviewFailedLogins,
            lblOverviewLastBackup,
            lblOverviewLastMaintenance,
            lblAccountFormState, lblAccountProtection,
            lblCategoryFormState, lblAuditCount,
            lblAuditDetailTitle, lblAuditDetailMeta,
            lblAuditDetailActor, lblAuditDetailTarget,
            lblAuditDetailDevice, lblBackupPolicyState;

    @FXML private TextField txtAccountSearch,
            txtEmployeeName, txtUsername,
            txtPhone, txtAddress,
            txtNewPassword, txtConfirmPassword,
            txtCategorySearch, txtCategoryName,
            txtCategorySort, txtAuditSearch,
            txtBackupDirectory, txtBackupRetention;
    @FXML private TextArea txtCategoryDescription,
            txtAuditDetailDescription,
            txtAuditDetailChanges;
    @FXML private ComboBox<String> cbAccountRoleFilter,
            cbAccountStatusFilter, cbAccountRole,
            cbCategoryStatusFilter, cbCategoryStatus,
            cbAuditModule, cbAuditSeverity,
            cbBackupFrequency;
    @FXML private DatePicker dpAuditFrom, dpAuditTo;
    @FXML private CheckBox chkBackupEnabled;

    private final AdminSystemService adminService =
            new AdminSystemService();
    private final SecurityAuditService auditService =
            new SecurityAuditService();
    private final BackupMaintenanceService backupService =
            new BackupMaintenanceService();

    private AdminSystemService.AccountItem selectedAccount;
    private AdminSystemService.CategoryItem selectedCategory;
    private SecurityAuditService.AuditEvent selectedAudit;
    private String activeView = "overview";
    private boolean sidebarCollapsed;
    private boolean darkTheme = true;
    private boolean authorized;
    private java.time.Duration serverOffset =
            java.time.Duration.ZERO;
    private Timeline clockTimeline;
    private Timeline refreshTimeline;
    private Timeline scheduleTimeline;
    private Timeline sidebarTimeline;
    private AnimationTimer smoothScrollTimer;
    private final Map<ScrollPane, Double> scrollTargets =
            new HashMap<>();

    private static final double SIDEBAR_WIDTH = 248;
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter CLOCK =
            DateTimeFormatter.ofPattern(
                    "HH:mm:ss  •  dd/MM/yyyy");
    private static final Path THEME_FILE = Paths.get(
            System.getProperty("user.home"),
            ".creativebook",
            "admin-portal.properties");

    @FXML
    public void initialize() {
        authorized = isAdminSession();
        if (!authorized) {
            Platform.runLater(() -> {
                showAlert(
                        "Truy cập bị từ chối",
                        "Chỉ tài khoản Admin được mở "
                                + "trung tâm quản trị hệ thống.",
                        Alert.AlertType.ERROR);
                logoutToLogin();
            });
            return;
        }

        try {
            adminService.ensureSchema();
            backupService.ensureSchema();
        } catch (Exception exception) {
            Platform.runLater(() -> showAlert(
                    "Không thể khởi tạo Admin Portal",
                    readable(exception),
                    Alert.AlertType.ERROR));
            return;
        }

        setupDefaults();
        loadTheme();
        applyTheme();
        setupEnterActions();
        tuneScrolling();
        syncServerClock();
        startClock();
        startRefresh();
        startScheduledBackupCheck();
        loadAll();
        switchView(overviewView, btnNavOverview);
    }

    private void setupDefaults() {
        setLabel(lblAdminName, adminName());
        setLabel(lblAdminRole, "SYSTEM ADMINISTRATOR");

        if (cbAccountRoleFilter != null) {
            cbAccountRoleFilter.getItems().setAll(
                    "Tất cả", "admin", "manager", "staff");
            cbAccountRoleFilter.setValue("Tất cả");
        }
        if (cbAccountStatusFilter != null) {
            cbAccountStatusFilter.getItems().setAll(
                    "Tất cả", "Đang hoạt động", "Đã khóa");
            cbAccountStatusFilter.setValue("Tất cả");
        }
        if (cbAccountRole != null) {
            cbAccountRole.getItems().setAll(
                    AdminSystemService.ROLE_STAFF,
                    AdminSystemService.ROLE_MANAGER);
            cbAccountRole.setValue(
                    AdminSystemService.ROLE_STAFF);
        }
        if (cbCategoryStatusFilter != null) {
            cbCategoryStatusFilter.getItems().setAll(
                    "Tất cả",
                    AdminSystemService.CATEGORY_ACTIVE,
                    AdminSystemService.CATEGORY_DISABLED);
            cbCategoryStatusFilter.setValue("Tất cả");
        }
        if (cbCategoryStatus != null) {
            cbCategoryStatus.getItems().setAll(
                    AdminSystemService.CATEGORY_ACTIVE,
                    AdminSystemService.CATEGORY_DISABLED);
            cbCategoryStatus.setValue(
                    AdminSystemService.CATEGORY_ACTIVE);
        }
        if (cbAuditSeverity != null) {
            cbAuditSeverity.getItems().setAll(
                    "Tất cả",
                    SecurityAuditService.INFO,
                    SecurityAuditService.WARNING,
                    SecurityAuditService.CRITICAL);
            cbAuditSeverity.setValue("Tất cả");
        }
        if (cbAuditModule != null) {
            cbAuditModule.getItems().setAll(
                    auditService.loadModules());
            cbAuditModule.setValue("Tất cả");
        }
        if (dpAuditFrom != null) {
            dpAuditFrom.setValue(
                    LocalDate.now().minusDays(30));
        }
        if (dpAuditTo != null) {
            dpAuditTo.setValue(LocalDate.now());
        }
        if (cbBackupFrequency != null) {
            cbBackupFrequency.getItems().setAll(
                    "DAILY", "WEEKLY");
        }
        resetAccountForm();
        resetCategoryForm();
        loadBackupSettings();
    }

    private void setupEnterActions() {
        if (txtAccountSearch != null) {
            txtAccountSearch.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    loadAccounts();
                }
            });
        }
        if (txtCategorySearch != null) {
            txtCategorySearch.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    loadCategories();
                }
            });
        }
        if (txtAuditSearch != null) {
            txtAuditSearch.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    loadAudit();
                }
            });
        }
    }

    private void loadAll() {
        loadOverview();
        loadAccounts();
        loadCategories();
        loadAudit();
        loadMaintenance();
    }

    // =====================================================
    // NAVIGATION
    // =====================================================

    @FXML
    public void showOverview() {
        activeView = "overview";
        loadOverview();
        switchView(overviewView, btnNavOverview);
    }

    @FXML
    public void showAccounts() {
        activeView = "accounts";
        loadAccounts();
        switchView(accountsView, btnNavAccounts);
    }

    @FXML
    public void showCatalog() {
        activeView = "catalog";
        loadCategories();
        switchView(catalogView, btnNavCatalog);
    }

    @FXML
    public void showAudit() {
        activeView = "audit";
        loadAudit();
        switchView(auditView, btnNavAudit);
    }

    @FXML
    public void showMaintenance() {
        activeView = "maintenance";
        loadMaintenance();
        switchView(maintenanceView, btnNavMaintenance);
    }

    private void switchView(Node target, Button activeButton) {
        setView(overviewView, false);
        setView(accountsView, false);
        setView(catalogView, false);
        setView(auditView, false);
        setView(maintenanceView, false);
        if (target != null) {
            setView(target, true);
            FadeTransition fade = new FadeTransition(
                    Duration.millis(180), target);
            fade.setFromValue(0);
            fade.setToValue(1);
            TranslateTransition slide =
                    new TranslateTransition(
                            Duration.millis(210), target);
            slide.setFromY(9);
            slide.setToY(0);
            new ParallelTransition(fade, slide).play();
        }
        setNavActive(btnNavOverview,
                activeButton == btnNavOverview);
        setNavActive(btnNavAccounts,
                activeButton == btnNavAccounts);
        setNavActive(btnNavCatalog,
                activeButton == btnNavCatalog);
        setNavActive(btnNavAudit,
                activeButton == btnNavAudit);
        setNavActive(btnNavMaintenance,
                activeButton == btnNavMaintenance);
        updatePageHeader(activeButton);
    }

    private void updatePageHeader(Button activeButton) {
        String kicker = "SYSTEM CONTROL CENTER";
        String title = "Tổng quan hệ thống";
        String subtitle =
                "Theo dõi sức khỏe nền tảng mà không "
                        + "truy cập dữ liệu kinh doanh.";
        if (activeButton == btnNavAccounts) {
            kicker = "IDENTITY & ACCESS";
            title = "Tài khoản nội bộ";
            subtitle =
                    "Cấp quyền Manager/Nhân viên, kiểm soát "
                            + "đăng nhập và bảo vệ tài khoản gốc.";
        } else if (activeButton == btnNavCatalog) {
            kicker = "MASTER DATA";
            title = "Danh mục gốc";
            subtitle =
                    "Quản lý cấu trúc thể loại dùng chung, "
                            + "không can thiệp sách hoặc kho.";
        } else if (activeButton == btnNavAudit) {
            kicker = "SECURITY OBSERVABILITY";
            title = "Security Audit Log";
            subtitle =
                    "Nhật ký chỉ đọc cho đăng nhập, phân quyền "
                            + "và thao tác hệ thống.";
        } else if (activeButton == btnNavMaintenance) {
            kicker = "RESILIENCE & RECOVERY";
            title = "Backup và bảo trì";
            subtitle =
                    "Sao lưu, phục hồi có bản an toàn và "
                            + "kiểm tra database không phá dữ liệu.";
        }
        setLabel(lblPageKicker, kicker);
        setLabel(lblPageTitle, title);
        setLabel(lblPageSubtitle, subtitle);
    }

    @FXML
    public void toggleSidebar() {
        if (sidebar == null
                || (sidebarTimeline != null
                && sidebarTimeline.getStatus()
                == javafx.animation.Animation.Status.RUNNING)) {
            return;
        }
        sidebarCollapsed = !sidebarCollapsed;
        if (!sidebarCollapsed) {
            sidebar.setVisible(true);
            sidebar.setManaged(true);
            sidebar.setMinWidth(0);
            sidebar.setPrefWidth(0);
            sidebar.setMaxWidth(0);
        }
        double target = sidebarCollapsed
                ? 0 : SIDEBAR_WIDTH;
        sidebarTimeline = new Timeline(
                new KeyFrame(
                        Duration.millis(270),
                        new KeyValue(
                                sidebar.minWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.prefWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.maxWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH)));
        sidebarTimeline.setOnFinished(event -> {
            if (sidebarCollapsed) {
                sidebar.setVisible(false);
                sidebar.setManaged(false);
            }
        });
        sidebarTimeline.play();
    }

    // =====================================================
    // OVERVIEW
    // =====================================================

    private void loadOverview() {
        AdminSystemService.SystemOverview overview =
                adminService.loadOverview();
        setLabel(
                lblOverviewDatabase,
                overview.databaseOnline()
                        ? "ONLINE" : "OFFLINE");
        setLabel(
                lblDatabasePill,
                overview.databaseOnline()
                        ? "●  DATABASE ONLINE"
                        : "●  DATABASE OFFLINE");
        if (lblDatabasePill != null) {
            lblDatabasePill.getStyleClass().removeAll(
                    "offline");
            if (!overview.databaseOnline()) {
                lblDatabasePill.getStyleClass().add(
                        "offline");
            }
        }
        setLabel(
                lblOverviewTables,
                formatInteger(overview.tableCount()));
        setLabel(
                lblOverviewSize,
                String.format(
                        Locale.US,
                        "%.2f MB",
                        overview.databaseSizeMb()));
        setLabel(
                lblOverviewActiveAccounts,
                formatInteger(overview.activeAccounts()));
        setLabel(
                lblOverviewLockedAccounts,
                formatInteger(overview.lockedAccounts()));
        setLabel(
                lblOverviewFailedLogins,
                formatInteger(overview.failedLogins24h()));
        setLabel(
                lblOverviewLastBackup,
                overview.lastBackupAt() == null
                        ? "Chưa có"
                        : formatDateTime(
                        overview.lastBackupAt()));
        setLabel(
                lblOverviewLastMaintenance,
                overview.lastMaintenanceAt() == null
                        ? "Chưa có"
                        : formatDateTime(
                        overview.lastMaintenanceAt()));

        renderOverviewSecurity();
        renderOverviewHealth();
    }

    private void renderOverviewSecurity() {
        if (overviewSecurityList == null) return;
        overviewSecurityList.getChildren().clear();
        List<SecurityAuditService.AuditEvent> events =
                auditService.loadEvents(
                        "", "Tất cả", "Tất cả",
                        LocalDate.now().minusDays(7),
                        LocalDate.now(), 6);
        if (events.isEmpty()) {
            overviewSecurityList.getChildren().add(
                    emptyLabel(
                            "Chưa có sự kiện bảo mật."));
            return;
        }
        for (SecurityAuditService.AuditEvent event
                : events) {
            overviewSecurityList.getChildren().add(
                    simpleRow(
                            severityIcon(event.severity()),
                            readableAction(event.actionType()),
                            safe(event.actorUsername(), "Hệ thống")
                                    + "  •  "
                                    + formatDateTime(
                                    event.createdAt()),
                            event.resultStatus()));
        }
    }

    private void renderOverviewHealth() {
        if (overviewHealthList == null) return;
        overviewHealthList.getChildren().clear();
        for (BackupMaintenanceService.HealthCheck check
                : backupService.loadHealthChecks()) {
            overviewHealthList.getChildren().add(
                    simpleRow(
                            healthIcon(check.status()),
                            check.title(),
                            check.detail(),
                            check.value()));
        }
    }

    // =====================================================
    // INTERNAL ACCOUNTS
    // =====================================================

    @FXML
    public void handleSearchAccounts() {
        loadAccounts();
    }

    private void loadAccounts() {
        if (accountList == null) return;
        accountList.getChildren().clear();
        List<AdminSystemService.AccountItem> accounts =
                adminService.loadAccounts(
                        fieldText(txtAccountSearch),
                        comboValue(
                                cbAccountRoleFilter,
                                "Tất cả"),
                        comboValue(
                                cbAccountStatusFilter,
                                "Tất cả"));
        if (accounts.isEmpty()) {
            accountList.getChildren().add(
                    emptyLabel(
                            "Không có tài khoản phù hợp."));
            return;
        }
        for (AdminSystemService.AccountItem account
                : accounts) {
            accountList.getChildren().add(
                    createAccountCard(account));
        }
    }

    private VBox createAccountCard(
            AdminSystemService.AccountItem account) {
        VBox card = new VBox(9);
        card.getStyleClass().add("admin-record-card");
        if (selectedAccount != null
                && selectedAccount.employeeId()
                == account.employeeId()) {
            card.getStyleClass().add("selected");
        }

        Label avatar = new Label(
                initials(account.employeeName()));
        avatar.getStyleClass().add(
                "admin-account-avatar");
        VBox identity = new VBox(3);
        Label name = new Label(account.employeeName());
        name.getStyleClass().add("dynamic-title");
        Label username = new Label(
                "@" + account.username()
                        + "  •  "
                        + roleLabel(account.role()));
        username.getStyleClass().add("dynamic-copy");
        identity.getChildren().addAll(name, username);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label state = badge(
                accountState(account),
                accountStateColor(account));
        HBox header = new HBox(
                10, avatar, identity, spacer, state);
        header.setAlignment(Pos.CENTER_LEFT);

        Label meta = new Label(
                safe(account.phone(), "Chưa có SĐT")
                        + "  •  Đăng nhập gần nhất: "
                        + (account.lastLoginAt() == null
                        ? "Chưa có"
                        : formatDateTime(
                        account.lastLoginAt())));
        meta.setWrapText(true);
        meta.getStyleClass().add("dynamic-copy");
        card.getChildren().addAll(header, meta);
        card.setOnMouseClicked(
                event -> selectAccount(account));
        return card;
    }

    private void selectAccount(
            AdminSystemService.AccountItem account) {
        selectedAccount = account;
        setText(txtEmployeeName, account.employeeName());
        setText(txtUsername, account.username());
        setText(txtPhone, account.phone());
        setText(txtAddress, account.address());
        if (cbAccountRole != null
                && !account.isProtectedAdmin()) {
            cbAccountRole.setValue(
                    account.role().toLowerCase(
                            Locale.ROOT).contains("manager")
                            ? AdminSystemService.ROLE_MANAGER
                            : AdminSystemService.ROLE_STAFF);
        }
        if (txtNewPassword != null) {
            txtNewPassword.clear();
        }
        if (txtConfirmPassword != null) {
            txtConfirmPassword.clear();
        }
        setLabel(
                lblAccountFormState,
                "Đang xem @" + account.username()
                        + "  •  ID " + account.employeeId());
        boolean protectedAdmin =
                account.isProtectedAdmin();
        setLabel(
                lblAccountProtection,
                protectedAdmin
                        ? "TÀI KHOẢN ADMIN GỐC • ĐƯỢC BẢO VỆ"
                        : "TÀI KHOẢN CÓ THỂ QUẢN TRỊ");
        if (lblAccountProtection != null) {
            lblAccountProtection.getStyleClass()
                    .removeAll("protected", "manageable");
            lblAccountProtection.getStyleClass().add(
                    protectedAdmin
                            ? "protected" : "manageable");
        }
        setAccountFieldsDisabled(protectedAdmin);
        if (btnSaveAccount != null) {
            btnSaveAccount.setText(
                    protectedAdmin
                            ? "Được bảo vệ"
                            : "Lưu thay đổi");
            btnSaveAccount.setDisable(protectedAdmin);
        }
        if (btnResetPassword != null) {
            btnResetPassword.setDisable(
                    protectedAdmin
                            && account.employeeId()
                            != currentAdminId());
        }
        if (btnToggleAccount != null) {
            btnToggleAccount.setDisable(protectedAdmin);
            btnToggleAccount.setText(
                    AdminSystemService.WORKING
                            .equals(account.status())
                            ? "Khóa tài khoản"
                            : "Mở lại tài khoản");
        }
        if (btnClearLoginLock != null) {
            btnClearLoginLock.setDisable(
                    !account.isTemporarilyLocked());
        }
        loadAccounts();
    }

    @FXML
    public void handleNewAccount() {
        resetAccountForm();
        loadAccounts();
    }

    private void resetAccountForm() {
        selectedAccount = null;
        setText(txtEmployeeName, "");
        setText(txtUsername, "");
        setText(txtPhone, "");
        setText(txtAddress, "");
        setText(txtNewPassword, "");
        setText(txtConfirmPassword, "");
        if (cbAccountRole != null) {
            cbAccountRole.setValue(
                    AdminSystemService.ROLE_STAFF);
        }
        setLabel(
                lblAccountFormState,
                "Tạo tài khoản Manager hoặc Nhân viên mới");
        setLabel(
                lblAccountProtection,
                "MẬT KHẨU MỚI ĐƯỢC BĂM PBKDF2");
        if (lblAccountProtection != null) {
            lblAccountProtection.getStyleClass()
                    .removeAll("protected", "manageable");
            lblAccountProtection.getStyleClass().add(
                    "manageable");
        }
        setAccountFieldsDisabled(false);
        if (txtUsername != null) {
            txtUsername.setDisable(false);
        }
        if (btnSaveAccount != null) {
            btnSaveAccount.setText("Tạo tài khoản");
            btnSaveAccount.setDisable(false);
        }
        if (btnResetPassword != null) {
            btnResetPassword.setDisable(true);
        }
        if (btnToggleAccount != null) {
            btnToggleAccount.setDisable(true);
            btnToggleAccount.setText("Khóa tài khoản");
        }
        if (btnClearLoginLock != null) {
            btnClearLoginLock.setDisable(true);
        }
    }

    @FXML
    public void handleSaveAccount() {
        if (selectedAccount == null) {
            if (!passwordsMatch()) return;
            AdminSystemService.ActionResult result =
                    adminService.createAccount(
                            currentAdminId(),
                            fieldText(txtEmployeeName),
                            fieldText(txtUsername),
                            fieldText(txtNewPassword),
                            comboValue(
                                    cbAccountRole,
                                    AdminSystemService
                                            .ROLE_STAFF),
                            fieldText(txtPhone),
                            fieldText(txtAddress));
            handleAccountResult(result);
            return;
        }
        AdminSystemService.ActionResult result =
                adminService.updateAccount(
                        currentAdminId(),
                        selectedAccount.employeeId(),
                        fieldText(txtEmployeeName),
                        comboValue(
                                cbAccountRole,
                                AdminSystemService.ROLE_STAFF),
                        fieldText(txtPhone),
                        fieldText(txtAddress));
        handleAccountResult(result);
    }

    @FXML
    public void handleResetPassword() {
        if (selectedAccount == null) return;
        if (!passwordsMatch()) return;
        if (!confirmCurrentAdminPassword(
                "Xác nhận đặt lại mật khẩu",
                "Mật khẩu mới sẽ được áp dụng cho lần đăng nhập "
                        + "tiếp theo của @"
                        + selectedAccount.username() + ".")) {
            return;
        }
        AdminSystemService.ActionResult result =
                adminService.resetPassword(
                        currentAdminId(),
                        selectedAccount.employeeId(),
                        fieldText(txtNewPassword));
        handleAccountResult(result);
    }

    @FXML
    public void handleToggleAccount() {
        if (selectedAccount == null
                || selectedAccount.isProtectedAdmin()) {
            return;
        }
        boolean activate =
                !AdminSystemService.WORKING
                        .equals(selectedAccount.status());
        String action = activate ? "mở lại" : "khóa";
        Alert confirm = new Alert(
                Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận " + action);
        confirm.setHeaderText(
                capitalize(action) + " tài khoản @"
                        + selectedAccount.username() + "?");
        confirm.setContentText(
                activate
                        ? "Tài khoản sẽ có thể đăng nhập trở lại."
                        : "Tài khoản sẽ bị chặn ở lần đăng nhập tiếp theo.");
        if (confirm.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        if (!confirmCurrentAdminPassword(
                "Xác thực Admin",
                "Nhập mật khẩu hiện tại để "
                        + action + " tài khoản.")) {
            return;
        }
        AdminSystemService.ActionResult result =
                adminService.setAccountWorkingStatus(
                        currentAdminId(),
                        selectedAccount.employeeId(),
                        activate);
        handleAccountResult(result);
    }

    @FXML
    public void handleClearLoginLock() {
        if (selectedAccount == null) return;
        AdminSystemService.ActionResult result =
                adminService.clearTemporaryLock(
                        currentAdminId(),
                        selectedAccount.employeeId());
        handleAccountResult(result);
    }

    private void handleAccountResult(
            AdminSystemService.ActionResult result) {
        if (!result.success()) {
            showAlert(
                    "Chưa thể hoàn tất",
                    result.message(),
                    Alert.AlertType.WARNING);
            return;
        }
        showToast(result.message());
        int target = result.targetId();
        resetAccountForm();
        loadAccounts();
        selectAccountById(target);
        loadOverview();
        loadAudit();
    }

    private void selectAccountById(int employeeId) {
        for (AdminSystemService.AccountItem account
                : adminService.loadAccounts(
                "", "Tất cả", "Tất cả")) {
            if (account.employeeId() == employeeId) {
                selectAccount(account);
                return;
            }
        }
    }

    private boolean passwordsMatch() {
        String password = fieldText(txtNewPassword);
        String confirmation =
                fieldText(txtConfirmPassword);
        if (password.isBlank()) {
            showAlert(
                    "Thiếu mật khẩu",
                    "Hãy nhập mật khẩu mới.",
                    Alert.AlertType.WARNING);
            return false;
        }
        if (!password.equals(confirmation)) {
            showAlert(
                    "Mật khẩu chưa khớp",
                    "Hai ô mật khẩu phải giống nhau.",
                    Alert.AlertType.WARNING);
            return false;
        }
        return true;
    }

    private void setAccountFieldsDisabled(
            boolean disabled) {
        if (txtEmployeeName != null) {
            txtEmployeeName.setDisable(disabled);
        }
        if (txtUsername != null) {
            txtUsername.setDisable(
                    disabled || selectedAccount != null);
        }
        if (txtPhone != null) txtPhone.setDisable(disabled);
        if (txtAddress != null) txtAddress.setDisable(disabled);
        if (cbAccountRole != null) {
            cbAccountRole.setDisable(disabled);
        }
    }

    // =====================================================
    // MASTER DATA
    // =====================================================

    @FXML
    public void handleSearchCategories() {
        loadCategories();
    }

    private void loadCategories() {
        if (categoryList == null) return;
        categoryList.getChildren().clear();
        List<AdminSystemService.CategoryItem> categories =
                adminService.loadCategories(
                        fieldText(txtCategorySearch),
                        comboValue(
                                cbCategoryStatusFilter,
                                "Tất cả"));
        if (categories.isEmpty()) {
            categoryList.getChildren().add(
                    emptyLabel(
                            "Không có danh mục phù hợp."));
            return;
        }
        for (AdminSystemService.CategoryItem category
                : categories) {
            categoryList.getChildren().add(
                    createCategoryCard(category));
        }
    }

    private HBox createCategoryCard(
            AdminSystemService.CategoryItem category) {
        HBox row = baseRow();
        if (selectedCategory != null
                && selectedCategory.categoryId()
                == category.categoryId()) {
            row.getStyleClass().add("selected");
        }
        Label icon = new Label(
                category.systemCategory() ? "◆" : "▤");
        icon.getStyleClass().add("record-icon");
        VBox body = new VBox(4);
        Label name = new Label(category.categoryName());
        name.getStyleClass().add("dynamic-title");
        Label meta = new Label(
                category.bookCount() + " sách  •  Thứ tự "
                        + category.sortOrder()
                        + (category.systemCategory()
                        ? "  •  Danh mục hệ thống" : ""));
        meta.getStyleClass().add("dynamic-copy");
        body.getChildren().addAll(name, meta);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label status = badge(
                category.status(),
                AdminSystemService.CATEGORY_ACTIVE
                        .equals(category.status())
                        ? "#4DE6B1" : "#F59E0B");
        row.getChildren().addAll(
                icon, body, spacer, status);
        row.setOnMouseClicked(
                event -> selectCategory(category));
        return row;
    }

    private void selectCategory(
            AdminSystemService.CategoryItem category) {
        selectedCategory = category;
        setText(txtCategoryName, category.categoryName());
        if (txtCategoryDescription != null) {
            txtCategoryDescription.setText(
                    safe(category.description(), ""));
        }
        setText(
                txtCategorySort,
                String.valueOf(category.sortOrder()));
        if (cbCategoryStatus != null) {
            cbCategoryStatus.setValue(category.status());
        }
        setLabel(
                lblCategoryFormState,
                category.systemCategory()
                        ? "Danh mục hệ thống • tên và trạng thái được khóa"
                        : "Đang sửa danh mục ID "
                        + category.categoryId());
        if (txtCategoryName != null) {
            txtCategoryName.setDisable(
                    category.systemCategory());
        }
        if (cbCategoryStatus != null) {
            cbCategoryStatus.setDisable(
                    category.systemCategory());
        }
        if (btnSaveCategory != null) {
            btnSaveCategory.setText("Lưu thay đổi");
        }
        loadCategories();
    }

    @FXML
    public void handleNewCategory() {
        resetCategoryForm();
        loadCategories();
    }

    private void resetCategoryForm() {
        selectedCategory = null;
        setText(txtCategoryName, "");
        if (txtCategoryDescription != null) {
            txtCategoryDescription.clear();
        }
        setText(txtCategorySort, "0");
        if (cbCategoryStatus != null) {
            cbCategoryStatus.setValue(
                    AdminSystemService.CATEGORY_ACTIVE);
            cbCategoryStatus.setDisable(false);
        }
        if (txtCategoryName != null) {
            txtCategoryName.setDisable(false);
        }
        setLabel(
                lblCategoryFormState,
                "Tạo thể loại dùng chung cho toàn hệ thống");
        if (btnSaveCategory != null) {
            btnSaveCategory.setText("Tạo danh mục");
        }
    }

    @FXML
    public void handleSaveCategory() {
        int sortOrder;
        try {
            sortOrder = Integer.parseInt(
                    fieldText(txtCategorySort));
        } catch (NumberFormatException exception) {
            showAlert(
                    "Thứ tự chưa đúng",
                    "Thứ tự phải là số nguyên.",
                    Alert.AlertType.WARNING);
            return;
        }
        AdminSystemService.ActionResult result =
                adminService.saveCategory(
                        currentAdminId(),
                        selectedCategory == null
                                ? -1
                                : selectedCategory.categoryId(),
                        fieldText(txtCategoryName),
                        txtCategoryDescription == null
                                ? ""
                                : txtCategoryDescription.getText(),
                        comboValue(
                                cbCategoryStatus,
                                AdminSystemService
                                        .CATEGORY_ACTIVE),
                        sortOrder);
        if (!result.success()) {
            showAlert(
                    "Chưa thể lưu danh mục",
                    result.message(),
                    Alert.AlertType.WARNING);
            return;
        }
        showToast(result.message());
        int id = result.targetId();
        resetCategoryForm();
        loadCategories();
        selectCategoryById(id);
        loadAudit();
    }

    private void selectCategoryById(int id) {
        for (AdminSystemService.CategoryItem category
                : adminService.loadCategories(
                "", "Tất cả")) {
            if (category.categoryId() == id) {
                selectCategory(category);
                return;
            }
        }
    }

    // =====================================================
    // SECURITY AUDIT
    // =====================================================

    @FXML
    public void handleFilterAudit() {
        loadAudit();
    }

    private void loadAudit() {
        if (auditList == null) return;
        auditList.getChildren().clear();
        LocalDate from = dpAuditFrom == null
                ? LocalDate.now().minusDays(30)
                : dpAuditFrom.getValue();
        LocalDate to = dpAuditTo == null
                ? LocalDate.now() : dpAuditTo.getValue();
        if (from == null || to == null || from.isAfter(to)) {
            showAlert(
                    "Khoảng ngày chưa đúng",
                    "Ngày bắt đầu phải trước ngày kết thúc.",
                    Alert.AlertType.WARNING);
            return;
        }
        List<SecurityAuditService.AuditEvent> events =
                auditService.loadEvents(
                        fieldText(txtAuditSearch),
                        comboValue(cbAuditModule, "Tất cả"),
                        comboValue(
                                cbAuditSeverity, "Tất cả"),
                        from, to, 300);
        setLabel(
                lblAuditCount,
                formatInteger(events.size())
                        + " sự kiện");
        if (events.isEmpty()) {
            auditList.getChildren().add(
                    emptyLabel(
                            "Không có sự kiện phù hợp."));
            clearAuditDetail();
            return;
        }
        for (SecurityAuditService.AuditEvent event
                : events) {
            auditList.getChildren().add(
                    createAuditCard(event));
        }
    }

    private VBox createAuditCard(
            SecurityAuditService.AuditEvent event) {
        VBox card = new VBox(8);
        card.getStyleClass().add("audit-record-card");
        if (selectedAudit != null
                && selectedAudit.logId() == event.logId()) {
            card.getStyleClass().add("selected");
        }
        Label title = new Label(
                readableAction(event.actionType()));
        title.getStyleClass().add("dynamic-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label severity = badge(
                event.severity(),
                severityColor(event.severity()));
        Label result = badge(
                event.resultStatus(),
                SecurityAuditService.SUCCESS.equals(
                        event.resultStatus())
                        ? "#4DE6B1" : "#FB7185");
        HBox heading = new HBox(
                7, title, spacer, severity, result);
        heading.setAlignment(Pos.CENTER_LEFT);
        Label meta = new Label(
                safe(event.actorUsername(), "Hệ thống")
                        + "  •  " + event.module()
                        + "  •  "
                        + formatDateTime(event.createdAt()));
        meta.getStyleClass().add("dynamic-copy");
        Label description =
                new Label(event.description());
        description.setWrapText(true);
        description.getStyleClass().add(
                "audit-record-description");
        card.getChildren().addAll(
                heading, meta, description);
        card.setOnMouseClicked(
                click -> selectAudit(event));
        return card;
    }

    private void selectAudit(
            SecurityAuditService.AuditEvent event) {
        selectedAudit = event;
        setLabel(
                lblAuditDetailTitle,
                readableAction(event.actionType()));
        setLabel(
                lblAuditDetailMeta,
                event.module() + "  •  "
                        + event.severity() + "  •  "
                        + event.resultStatus());
        setLabel(
                lblAuditDetailActor,
                safe(event.actorUsername(), "Hệ thống")
                        + "  •  "
                        + safe(event.actorRole(), "SYSTEM"));
        setLabel(
                lblAuditDetailTarget,
                safe(event.targetType(), "—")
                        + "  •  "
                        + safe(event.targetId(), "—"));
        setLabel(
                lblAuditDetailDevice,
                safe(event.deviceName(), "Không xác định"));
        if (txtAuditDetailDescription != null) {
            txtAuditDetailDescription.setText(
                    event.description());
        }
        if (txtAuditDetailChanges != null) {
            txtAuditDetailChanges.setText(
                    "TRƯỚC:\n"
                            + safe(event.oldValue(), "Không có")
                            + "\n\nSAU:\n"
                            + safe(event.newValue(), "Không có"));
        }
        loadAudit();
    }

    private void clearAuditDetail() {
        selectedAudit = null;
        setLabel(
                lblAuditDetailTitle,
                "Chọn một sự kiện để xem chi tiết");
        setLabel(lblAuditDetailMeta, "AUDIT LOG CHỈ ĐỌC");
        setLabel(lblAuditDetailActor, "—");
        setLabel(lblAuditDetailTarget, "—");
        setLabel(lblAuditDetailDevice, "—");
        if (txtAuditDetailDescription != null) {
            txtAuditDetailDescription.clear();
        }
        if (txtAuditDetailChanges != null) {
            txtAuditDetailChanges.clear();
        }
    }

    @FXML
    public void handleExportAuditCsv() {
        LocalDate from = dpAuditFrom == null
                ? LocalDate.now().minusDays(30)
                : dpAuditFrom.getValue();
        LocalDate to = dpAuditTo == null
                ? LocalDate.now() : dpAuditTo.getValue();
        List<SecurityAuditService.AuditEvent> events =
                auditService.loadEvents(
                        fieldText(txtAuditSearch),
                        comboValue(cbAuditModule, "Tất cả"),
                        comboValue(
                                cbAuditSeverity, "Tất cả"),
                        from, to, 500);
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Xuất Security Audit Log");
        chooser.setInitialFileName(
                "CreativeBook_Security_Audit_"
                        + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "CSV UTF-8", "*.csv"));
        File file = chooser.showSaveDialog(currentWindow());
        if (file == null) return;
        StringBuilder csv = new StringBuilder(
                "\uFEFFID,Thời gian,Tài khoản,Vai trò,"
                        + "Module,Hành động,Mức độ,Kết quả,"
                        + "Đối tượng,Mô tả,Thiết bị\n");
        for (SecurityAuditService.AuditEvent event
                : events) {
            csv.append(event.logId()).append(',')
                    .append(csvCell(formatDateTime(
                            event.createdAt()))).append(',')
                    .append(csvCell(event.actorUsername())).append(',')
                    .append(csvCell(event.actorRole())).append(',')
                    .append(csvCell(event.module())).append(',')
                    .append(csvCell(event.actionType())).append(',')
                    .append(csvCell(event.severity())).append(',')
                    .append(csvCell(event.resultStatus())).append(',')
                    .append(csvCell(
                            safe(event.targetType(), "")
                                    + " "
                                    + safe(event.targetId(), "")))
                    .append(',')
                    .append(csvCell(event.description())).append(',')
                    .append(csvCell(event.deviceName()))
                    .append('\n');
        }
        try {
            Files.writeString(
                    file.toPath(),
                    csv,
                    StandardCharsets.UTF_8);
            showToast("Đã xuất " + events.size()
                    + " sự kiện.");
        } catch (Exception exception) {
            showAlert(
                    "Không thể xuất Audit Log",
                    readable(exception),
                    Alert.AlertType.ERROR);
        }
    }

    // =====================================================
    // BACKUP & MAINTENANCE
    // =====================================================

    private void loadMaintenance() {
        loadBackupSettings();
        renderBackupHistory();
        renderHealthChecks();
        renderMaintenanceHistory();
    }

    private void loadBackupSettings() {
        BackupMaintenanceService.BackupSettings settings =
                backupService.loadSettings();
        if (chkBackupEnabled != null) {
            chkBackupEnabled.setSelected(
                    settings.enabled());
        }
        if (cbBackupFrequency != null) {
            cbBackupFrequency.setValue(
                    settings.frequency());
        }
        setText(
                txtBackupDirectory,
                settings.directory());
        setText(
                txtBackupRetention,
                String.valueOf(
                        settings.retentionCount()));
        setLabel(
                lblBackupPolicyState,
                settings.enabled()
                        ? "●  TỰ ĐỘNG "
                        + ("WEEKLY".equals(
                        settings.frequency())
                        ? "HÀNG TUẦN" : "HÀNG NGÀY")
                        : "○  BACKUP TỰ ĐỘNG ĐANG TẮT");
    }

    @FXML
    public void handleChooseBackupDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Chọn thư mục backup tự động");
        String current = fieldText(txtBackupDirectory);
        if (!current.isBlank()) {
            File folder = new File(current);
            if (folder.isDirectory()) {
                chooser.setInitialDirectory(folder);
            }
        }
        File selected = chooser.showDialog(currentWindow());
        if (selected != null) {
            setText(
                    txtBackupDirectory,
                    selected.getAbsolutePath());
        }
    }

    @FXML
    public void handleSaveBackupPolicy() {
        int retention;
        try {
            retention = Integer.parseInt(
                    fieldText(txtBackupRetention));
        } catch (NumberFormatException exception) {
            showAlert(
                    "Số bản lưu chưa đúng",
                    "Hãy nhập số nguyên từ 1 đến 100.",
                    Alert.AlertType.WARNING);
            return;
        }
        BackupMaintenanceService.OperationResult result =
                backupService.saveSettings(
                        currentAdminId(),
                        chkBackupEnabled != null
                                && chkBackupEnabled.isSelected(),
                        comboValue(
                                cbBackupFrequency, "DAILY"),
                        fieldText(txtBackupDirectory),
                        retention);
        if (!result.success()) {
            showAlert(
                    "Chưa thể lưu chính sách",
                    result.message(),
                    Alert.AlertType.WARNING);
            return;
        }
        showToast(result.message());
        loadBackupSettings();
        loadAudit();
    }

    @FXML
    public void handleCreateManualBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Lưu backup Creative Book");
        chooser.setInitialFileName(
                "CreativeBook_Manual_"
                        + LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(
                                "yyyyMMdd_HHmmss"))
                        + ".sql");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Creative Book SQL Backup", "*.sql"));
        File selected = chooser.showSaveDialog(
                currentWindow());
        if (selected == null) return;
        runBackground(
                "Đang tạo backup...",
                () -> backupService.createManualBackup(
                        currentAdminId(),
                        selected.toPath()),
                result -> {
                    if (result.success()) {
                        showAlert(
                                "Backup thành công",
                                result.message()
                                        + "\n\n"
                                        + result.outputPath(),
                                Alert.AlertType.INFORMATION);
                    } else {
                        showAlert(
                                "Backup thất bại",
                                result.message(),
                                Alert.AlertType.ERROR);
                    }
                    loadMaintenance();
                    loadOverview();
                    loadAudit();
                });
    }

    @FXML
    public void handleRestoreBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(
                "Chọn backup Creative Book để phục hồi");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Creative Book SQL Backup", "*.sql"));
        File selected = chooser.showOpenDialog(
                currentWindow());
        if (selected == null) return;

        TextInputConfirmation confirmation =
                askRestoreConfirmation(
                        selected.getName());
        if (!confirmation.confirmed()) return;
        if (!confirmCurrentAdminPassword(
                "Xác thực phục hồi",
                "Nhập mật khẩu Admin. Hệ thống sẽ tạo "
                        + "một bản backup an toàn trước khi phục hồi.")) {
            return;
        }
        runBackground(
                "Đang phục hồi database...",
                () -> backupService.restoreBackup(
                        currentAdminId(),
                        selected.toPath()),
                result -> {
                    showAlert(
                            result.success()
                                    ? "Phục hồi hoàn tất"
                                    : "Phục hồi thất bại",
                            result.message(),
                            result.success()
                                    ? Alert.AlertType.INFORMATION
                                    : Alert.AlertType.ERROR);
                    loadAll();
                });
    }

    @FXML
    public void handleRunMaintenance() {
        Alert confirmation = new Alert(
                Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Bảo trì an toàn");
        confirmation.setHeaderText(
                "Phân tích bảng và kiểm tra toàn vẹn?");
        confirmation.setContentText(
                "Tác vụ không xóa đơn hàng, giao dịch, "
                        + "khách hàng hoặc dữ liệu kho.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        runBackground(
                "Đang bảo trì database...",
                () -> backupService.runSafeMaintenance(
                        currentAdminId()),
                result -> {
                    showAlert(
                            result.success()
                                    ? "Bảo trì hoàn tất"
                                    : "Bảo trì thất bại",
                            result.message(),
                            result.success()
                                    ? Alert.AlertType.INFORMATION
                                    : Alert.AlertType.ERROR);
                    loadMaintenance();
                    loadOverview();
                    loadAudit();
                });
    }

    @FXML
    public void handleRefreshHealth() {
        renderHealthChecks();
        showToast("Đã kiểm tra lại sức khỏe hệ thống.");
    }

    private void renderBackupHistory() {
        if (backupHistoryList == null) return;
        backupHistoryList.getChildren().clear();
        List<BackupMaintenanceService.BackupRecord> rows =
                backupService.loadBackupHistory(12);
        if (rows.isEmpty()) {
            backupHistoryList.getChildren().add(
                    emptyLabel(
                            "Chưa có lịch sử backup."));
            return;
        }
        for (BackupMaintenanceService.BackupRecord item
                : rows) {
            String size = item.fileSizeBytes() <= 0
                    ? "—"
                    : formatFileSize(
                    item.fileSizeBytes());
            backupHistoryList.getChildren().add(
                    simpleRow(
                            item.status().equals(
                                    BackupMaintenanceService
                                            .BACKUP_SUCCESS)
                                    ? "✓" : "!",
                            item.fileName(),
                            item.backupType()
                                    + "  •  "
                                    + safe(
                                    item.creatorName(), "Hệ thống")
                                    + "  •  "
                                    + formatDateTime(
                                    item.createdAt()),
                            size + "  •  " + item.status()));
        }
    }

    private void renderHealthChecks() {
        if (healthCheckList == null) return;
        healthCheckList.getChildren().clear();
        for (BackupMaintenanceService.HealthCheck item
                : backupService.loadHealthChecks()) {
            healthCheckList.getChildren().add(
                    simpleRow(
                            healthIcon(item.status()),
                            item.title(),
                            item.detail(),
                            item.value()));
        }
    }

    private void renderMaintenanceHistory() {
        if (maintenanceHistoryList == null) return;
        maintenanceHistoryList.getChildren().clear();
        List<BackupMaintenanceService.MaintenanceRecord>
                rows = backupService
                .loadMaintenanceHistory(8);
        if (rows.isEmpty()) {
            maintenanceHistoryList.getChildren().add(
                    emptyLabel(
                            "Chưa có lần bảo trì nào."));
            return;
        }
        for (BackupMaintenanceService.MaintenanceRecord item
                : rows) {
            maintenanceHistoryList.getChildren().add(
                    simpleRow(
                            "⚙",
                            item.maintenanceType(),
                            safe(
                                    item.details(),
                                    "Không có mô tả"),
                            item.status()));
        }
    }

    // =====================================================
    // REFRESH, THEME, LOGOUT
    // =====================================================

    @FXML
    public void handleRefreshAll() {
        loadAll();
        showToast("Đã làm mới dữ liệu hệ thống.");
    }

    private void startRefresh() {
        refreshTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(30),
                        event -> refreshCurrentView()));
        refreshTimeline.setCycleCount(
                Timeline.INDEFINITE);
        refreshTimeline.play();
    }

    private void refreshCurrentView() {
        if (!authorized) return;
        syncServerClock();
        switch (activeView) {
            case "accounts" -> loadAccounts();
            case "catalog" -> loadCategories();
            case "audit" -> loadAudit();
            case "maintenance" -> loadMaintenance();
            default -> loadOverview();
        }
    }

    private void startScheduledBackupCheck() {
        scheduleTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(10),
                        event -> runScheduledBackupQuietly()),
                new KeyFrame(
                        Duration.hours(1),
                        event -> runScheduledBackupQuietly()));
        scheduleTimeline.setCycleCount(
                Timeline.INDEFINITE);
        scheduleTimeline.play();
    }

    private void runScheduledBackupQuietly() {
        Task<BackupMaintenanceService.OperationResult> task =
                new Task<>() {
                    @Override
                    protected BackupMaintenanceService
                            .OperationResult call() {
                        return backupService
                                .runScheduledBackupIfDue(
                                        currentAdminId());
                    }
                };
        task.setOnSucceeded(event -> {
            BackupMaintenanceService.OperationResult result =
                    task.getValue();
            if (result != null
                    && result.outputPath() != null) {
                showToast(
                        result.success()
                                ? "Backup tự động đã hoàn tất."
                                : "Backup tự động thất bại.");
                loadMaintenance();
                loadOverview();
            }
        });
        Thread thread = new Thread(
                task, "creativebook-auto-backup");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    public void toggleTheme() {
        darkTheme = !darkTheme;
        applyTheme();
        saveTheme();
    }

    private void loadTheme() {
        Properties properties = new Properties();
        if (Files.exists(THEME_FILE)) {
            try (var input =
                         Files.newInputStream(THEME_FILE)) {
                properties.load(input);
            } catch (Exception ignored) {
            }
        }
        darkTheme = !"light".equalsIgnoreCase(
                properties.getProperty("theme", "dark"));
    }

    private void saveTheme() {
        Properties properties = new Properties();
        properties.setProperty(
                "theme", darkTheme ? "dark" : "light");
        try {
            Files.createDirectories(
                    THEME_FILE.getParent());
            try (var output =
                         Files.newOutputStream(THEME_FILE)) {
                properties.store(
                        output,
                        "Creative Book Admin Portal");
            }
        } catch (Exception ignored) {
        }
    }

    private void applyTheme() {
        if (adminRoot == null) return;
        adminRoot.getStyleClass().removeAll(
                "dark-mode", "light-mode");
        adminRoot.getStyleClass().add(
                darkTheme ? "dark-mode" : "light-mode");
        if (btnThemeToggle != null) {
            btnThemeToggle.setText(
                    darkTheme ? "☀" : "☾");
            btnThemeToggle.setTooltip(new Tooltip(
                    darkTheme
                            ? "Chuyển sang giao diện sáng"
                            : "Chuyển sang giao diện tối"));
        }
    }

    @FXML
    public void handleLogout(ActionEvent event) {
        auditService.record(
                currentAdminId(),
                AdminController.loggedInEmployeeUser,
                AdminController.loggedInEmployeeRole,
                "LOGOUT",
                "AUTHENTICATION",
                "INTERNAL_ACCOUNT",
                AdminController.loggedInEmployeeUser,
                "Admin đăng xuất khỏi hệ thống.",
                null, null,
                SecurityAuditService.INFO,
                SecurityAuditService.SUCCESS);
        logoutToLogin();
    }

    private void logoutToLogin() {
        stopTimelines();
        AdminController.loggedInEmployeeUser = "";
        AdminController.loggedInEmployeeId = -1;
        AdminController.loggedInEmployeeName = "";
        AdminController.loggedInEmployeeRole = "";
        AdminController.loggedInCustomerUser = "";
        AppSession.reset();
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/qlchs.fxml/login.fxml"));
            Parent root = loader.load();
            Stage stage = currentWindow();
            if (stage == null) return;
            stage.setTitle("Creative Book - Đăng nhập");
            stage.setScene(new Scene(root, 1180, 700));
            stage.setMaximized(false);
            stage.setMinWidth(980);
            stage.setMinHeight(620);
            stage.setWidth(1180);
            stage.setHeight(700);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void stopTimelines() {
        if (clockTimeline != null) clockTimeline.stop();
        if (refreshTimeline != null) refreshTimeline.stop();
        if (scheduleTimeline != null) scheduleTimeline.stop();
        if (sidebarTimeline != null) sidebarTimeline.stop();
        if (smoothScrollTimer != null) {
            smoothScrollTimer.stop();
        }
    }

    // =====================================================
    // CLOCK & SCROLL
    // =====================================================

    private void syncServerClock() {
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT UTC_TIMESTAMP()
                                    +INTERVAL 7 HOUR
                             """);
             ResultSet resultSet =
                     statement.executeQuery()) {
            if (resultSet.next()) {
                serverOffset =
                        java.time.Duration.between(
                                LocalDateTime.now(),
                                resultSet.getTimestamp(1)
                                        .toLocalDateTime());
            }
        } catch (Exception exception) {
            serverOffset = java.time.Duration.ZERO;
        }
    }

    private void startClock() {
        updateClock();
        clockTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(1),
                        event -> updateClock()));
        clockTimeline.setCycleCount(
                Timeline.INDEFINITE);
        clockTimeline.play();
    }

    private void updateClock() {
        setLabel(
                lblClock,
                LocalDateTime.now()
                        .plus(serverOffset)
                        .format(CLOCK));
    }

    private void tuneScrolling() {
        Platform.runLater(() -> {
            smoothScroll(scrollOverview, 0.050);
            smoothScroll(scrollAccounts, 0.052);
            smoothScroll(scrollCatalog, 0.052);
            smoothScroll(scrollAudit, 0.050);
            smoothScroll(scrollMaintenance, 0.050);
            if (mainViewStack != null) {
                mainViewStack.lookupAll(".scroll-bar")
                        .forEach(node -> {
                            node.setOpacity(0);
                            node.setVisible(false);
                            node.setManaged(false);
                        });
            }
        });
    }

    private void smoothScroll(
            ScrollPane pane,
            double step) {
        if (pane == null) return;
        scrollTargets.put(pane, pane.getVvalue());
        pane.addEventFilter(
                ScrollEvent.SCROLL, event -> {
                    if (event.getDeltaY() == 0) return;
                    double strength = Math.max(
                            0.65,
                            Math.min(
                                    1.55,
                                    Math.abs(
                                            event.getDeltaY())
                                            / 40.0));
                    double target =
                            scrollTargets.getOrDefault(
                                    pane,
                                    pane.getVvalue());
                    double next = target
                            + (event.getDeltaY() < 0
                            ? step : -step)
                            * strength;
                    scrollTargets.put(
                            pane,
                            Math.max(
                                    0,
                                    Math.min(1, next)));
                    startSmoothTimer();
                    event.consume();
                });
    }

    private void startSmoothTimer() {
        if (smoothScrollTimer == null) {
            smoothScrollTimer = new AnimationTimer() {
                @Override
                public void handle(long now) {
                    boolean moving = false;
                    for (Map.Entry<ScrollPane, Double> entry
                            : scrollTargets.entrySet()) {
                        ScrollPane pane = entry.getKey();
                        double current = pane.getVvalue();
                        double target = entry.getValue();
                        double distance = target - current;
                        if (Math.abs(distance) > 0.00035) {
                            pane.setVvalue(
                                    current
                                            + distance * 0.24);
                            moving = true;
                        } else {
                            pane.setVvalue(target);
                        }
                    }
                    if (!moving) stop();
                }
            };
        }
        smoothScrollTimer.start();
    }

    // =====================================================
    // UI HELPERS
    // =====================================================

    private HBox baseRow() {
        HBox row = new HBox(13);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(14));
        row.getStyleClass().add("dynamic-card");
        return row;
    }

    private HBox simpleRow(
            String iconText,
            String titleText,
            String subtitleText,
            String valueText) {
        HBox row = baseRow();
        Label icon = new Label(iconText);
        icon.getStyleClass().add("record-icon");
        VBox body = new VBox(4);
        Label title = new Label(titleText);
        title.getStyleClass().add("dynamic-title");
        Label subtitle = new Label(subtitleText);
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("dynamic-copy");
        body.getChildren().addAll(title, subtitle);
        HBox.setHgrow(body, Priority.ALWAYS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label value = new Label(valueText);
        value.setWrapText(true);
        value.getStyleClass().add("dynamic-value");
        row.getChildren().addAll(
                icon, body, spacer, value);
        return row;
    }

    private Label badge(String text, String color) {
        Label label = new Label(text == null ? "—" : text);
        label.setStyle(
                "-fx-background-color: " + color
                        + "22; -fx-text-fill: " + color
                        + "; -fx-font-weight: 900;"
                        + " -fx-background-radius: 11;"
                        + " -fx-padding: 4 8;"
                        + " -fx-font-size: 10px;");
        return label;
    }

    private Label emptyLabel(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setPadding(new Insets(14));
        label.getStyleClass().add("dynamic-empty");
        return label;
    }

    private boolean confirmCurrentAdminPassword(
            String title,
            String message) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(message);
        ButtonType confirmType = new ButtonType(
                "Xác nhận",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                confirmType, ButtonType.CANCEL);
        PasswordField password = new PasswordField();
        password.setPromptText("Mật khẩu Admin hiện tại");
        password.setPrefWidth(340);
        VBox content = new VBox(
                8,
                new Label(
                        "Thao tác này cần xác thực lại."),
                password);
        dialog.getDialogPane().setContent(content);
        dialog.setResultConverter(button ->
                button == confirmType
                        ? password.getText() : null);
        Platform.runLater(password::requestFocus);
        String value =
                dialog.showAndWait().orElse(null);
        if (value == null) return false;
        boolean valid =
                AdminDAO.verifyPasswordForEmployee(
                        currentAdminId(), value);
        if (!valid) {
            showAlert(
                    "Xác thực thất bại",
                    "Mật khẩu Admin không chính xác.",
                    Alert.AlertType.ERROR);
        }
        return valid;
    }

    private TextInputConfirmation askRestoreConfirmation(
            String fileName) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Xác nhận phục hồi database");
        dialog.setHeaderText(
                "File: " + fileName);
        ButtonType restoreType = new ButtonType(
                "Tiếp tục",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                restoreType, ButtonType.CANCEL);
        TextField confirmation = new TextField();
        confirmation.setPromptText("Nhập PHỤC HỒI");
        Label warning = new Label(
                "Dữ liệu hiện tại sẽ được thay bằng bản backup. "
                        + "Hệ thống luôn tạo một bản an toàn trước.");
        warning.setWrapText(true);
        VBox content = new VBox(
                10, warning, confirmation);
        dialog.getDialogPane().setContent(content);
        dialog.setResultConverter(button ->
                button == restoreType
                        ? confirmation.getText() : null);
        String value =
                dialog.showAndWait().orElse(null);
        return new TextInputConfirmation(
                value != null
                        && "PHỤC HỒI"
                        .equalsIgnoreCase(value.trim()));
    }

    private void runBackground(
            String statusText,
            Supplier<BackupMaintenanceService.OperationResult>
                    supplier,
            Consumer<BackupMaintenanceService.OperationResult>
                    onFinished) {
        showToast(statusText);
        if (mainViewStack != null) {
            mainViewStack.setDisable(true);
        }
        Task<BackupMaintenanceService.OperationResult> task =
                new Task<>() {
                    @Override
                    protected BackupMaintenanceService
                            .OperationResult call() {
                        return supplier.get();
                    }
                };
        task.setOnSucceeded(event -> {
            if (mainViewStack != null) {
                mainViewStack.setDisable(false);
            }
            onFinished.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            if (mainViewStack != null) {
                mainViewStack.setDisable(false);
            }
            showAlert(
                    "Tác vụ nền thất bại",
                    readable(task.getException()),
                    Alert.AlertType.ERROR);
        });
        Thread thread = new Thread(
                task, "creativebook-admin-task");
        thread.setDaemon(true);
        thread.start();
    }

    private void showToast(String message) {
        setLabel(lblStatus, message);
        if (lblStatus != null) {
            FadeTransition fade = new FadeTransition(
                    Duration.millis(180), lblStatus);
            fade.setFromValue(0.35);
            fade.setToValue(1);
            fade.play();
        }
    }

    private void showAlert(
            String title,
            String content,
            Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private void setView(Node node, boolean visible) {
        if (node == null) return;
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private void setNavActive(
            Button button,
            boolean active) {
        if (button == null) return;
        button.getStyleClass().remove("active");
        if (active) {
            button.getStyleClass().add("active");
        }
    }

    private void setLabel(Label label, String value) {
        if (label != null) {
            label.setText(value == null ? "" : value);
        }
    }

    private void setText(TextField field, String value) {
        if (field != null) {
            field.setText(value == null ? "" : value);
        }
    }

    private String fieldText(TextField field) {
        return field == null || field.getText() == null
                ? "" : field.getText().trim();
    }

    private String comboValue(
            ComboBox<String> combo,
            String fallback) {
        return combo == null || combo.getValue() == null
                ? fallback : combo.getValue();
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank()
                ? fallback : value.trim();
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null
                ? "—" : value.format(DATE_TIME);
    }

    private String formatInteger(long value) {
        return String.format(
                "%,d", Math.max(0, value))
                .replace(',', '.');
    }

    private String formatFileSize(long bytes) {
        if (bytes >= 1024L * 1024L) {
            return String.format(
                    Locale.US,
                    "%.2f MB",
                    bytes / (1024.0 * 1024.0));
        }
        if (bytes >= 1024L) {
            return String.format(
                    Locale.US,
                    "%.1f KB",
                    bytes / 1024.0);
        }
        return bytes + " B";
    }

    private String csvCell(String value) {
        String safeValue = value == null ? "" : value;
        return "\"" + safeValue
                .replace("\"", "\"\"") + "\"";
    }

    private String accountState(
            AdminSystemService.AccountItem item) {
        if (item.isTemporarilyLocked()) return "KHÓA TẠM";
        if (!AdminSystemService.WORKING
                .equals(item.status())) {
            return "ĐÃ KHÓA";
        }
        return "HOẠT ĐỘNG";
    }

    private String accountStateColor(
            AdminSystemService.AccountItem item) {
        return "HOẠT ĐỘNG".equals(accountState(item))
                ? "#4DE6B1" : "#FB7185";
    }

    private String roleLabel(String role) {
        if (role == null) return "Không rõ";
        String normalized =
                role.toLowerCase(Locale.ROOT);
        if (normalized.contains("admin")
                || normalized.contains("quản trị")
                || normalized.contains("quan tri")) {
            return "Admin";
        }
        if (normalized.contains("manager")
                || normalized.contains("quản lý")
                || normalized.contains("quan ly")) {
            return "Manager";
        }
        return "Nhân viên";
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "AD";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(
                    0, Math.min(2, parts[0].length()))
                    .toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1)
                + parts[parts.length - 1]
                .substring(0, 1))
                .toUpperCase(Locale.ROOT);
    }

    private String severityIcon(String severity) {
        if (SecurityAuditService.CRITICAL
                .equals(severity)) return "!";
        if (SecurityAuditService.WARNING
                .equals(severity)) return "△";
        return "◇";
    }

    private String severityColor(String severity) {
        if (SecurityAuditService.CRITICAL
                .equals(severity)) return "#FB7185";
        if (SecurityAuditService.WARNING
                .equals(severity)) return "#FBBF24";
        return "#67E8F9";
    }

    private String healthIcon(String status) {
        if ("CRITICAL".equalsIgnoreCase(status)) return "!";
        if ("WARNING".equalsIgnoreCase(status)) return "△";
        return "✓";
    }

    private String readableAction(String action) {
        if (action == null) return "Sự kiện hệ thống";
        return switch (action) {
            case "LOGIN_SUCCESS" -> "Đăng nhập thành công";
            case "LOGIN_FAILED" -> "Đăng nhập thất bại";
            case "LOGOUT" -> "Đăng xuất";
            case "CREATE_INTERNAL_ACCOUNT" ->
                    "Tạo tài khoản nội bộ";
            case "UPDATE_INTERNAL_ACCOUNT" ->
                    "Cập nhật tài khoản nội bộ";
            case "RESET_PASSWORD" ->
                    "Đặt lại mật khẩu";
            case "LOCK_ACCOUNT" -> "Khóa tài khoản";
            case "UNLOCK_ACCOUNT" -> "Mở tài khoản";
            case "CLEAR_LOGIN_LOCK" ->
                    "Xóa khóa đăng nhập tạm";
            case "CREATE_MASTER_CATEGORY" ->
                    "Tạo danh mục gốc";
            case "UPDATE_MASTER_CATEGORY" ->
                    "Cập nhật danh mục gốc";
            case "CREATE_DATABASE_BACKUP" ->
                    "Tạo backup database";
            case "RESTORE_DATABASE" ->
                    "Phục hồi database";
            case "RUN_SAFE_MAINTENANCE" ->
                    "Bảo trì database";
            case "UPDATE_BACKUP_POLICY" ->
                    "Cập nhật chính sách backup";
            default -> action.replace('_', ' ');
        };
    }

    private String capitalize(String value) {
        if (value == null || value.isBlank()) return "";
        return Character.toUpperCase(value.charAt(0))
                + value.substring(1);
    }

    private String readable(Throwable throwable) {
        Throwable current = throwable;
        while (current != null
                && current.getCause() != null
                && current.getCause() != current) {
            current = current.getCause();
        }
        if (current == null
                || current.getMessage() == null
                || current.getMessage().isBlank()) {
            return "Không thể hoàn tất thao tác.";
        }
        return current.getMessage();
    }

    private boolean isAdminSession() {
        String role =
                AdminController.loggedInEmployeeRole == null
                        ? ""
                        : AdminController
                        .loggedInEmployeeRole
                        .toLowerCase(Locale.ROOT);
        return currentAdminId() > 0
                && (role.contains("admin")
                || role.contains("quản trị")
                || role.contains("quan tri"));
    }

    private int currentAdminId() {
        return AdminController.loggedInEmployeeId;
    }

    private String adminName() {
        String name =
                AdminController.loggedInEmployeeName;
        return name == null || name.isBlank()
                ? "Admin" : name;
    }

    private Stage currentWindow() {
        if (adminRoot == null
                || adminRoot.getScene() == null) {
            return null;
        }
        return (Stage) adminRoot.getScene().getWindow();
    }

    private record TextInputConfirmation(
            boolean confirmed) {
    }
}
