package qlchs.controller;

import javafx.animation.FadeTransition;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyValue;
import javafx.scene.chart.PieChart;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.Glow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import qlchs.dao.DBConnect;
import qlchs.service.ManagerOperationsService;
import qlchs.service.RankService;
import qlchs.service.StaffAttendanceService;
import qlchs.service.SupportRoutingService;
import qlchs.service.VoucherService;
import qlchs.ui.ThemeUtil;

import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Manager Portal V1
 * - Quản lý vận hành: báo cáo, nhân viên, duyệt xử lý, hỗ trợ khách, kho sách.
 * - Admin vẫn là quyền hệ thống, Manager là quản lý cửa hàng.
 */
public class ManagerPortalController {

    @FXML private Node overviewView, reportView, staffView,
            approvalView, supportView, stockView, voucherView;
    @FXML private StackPane appRoot, avatarPane, mainViewStack;
    @FXML private VBox sidebar, sidebarIdentity,
            sidebarBrandIdentity, aiManagerPanel,
            overviewActionList, overviewSupportList,
            overviewAttendanceList, reportList, staffList,
            staffAttendanceHistoryList, staffCorrectionList,
            approvalList, supportList, managerChatList,
            stockList, inventoryRequestList, supplierList,
            receiptList, voucherCampaignList,
            voucherRedemptionList, aiChatList;
    @FXML private HBox managerTrendContainer,
            staffScheduleWeekContainer;
    @FXML private PieChart revenuePieChart;
    @FXML private ScrollPane scrollOverview, scrollReport,
            scrollStaff, scrollApproval, scrollSupport,
            scrollManagerChat, scrollStock, scrollVoucher,
            scrollAi;
    @FXML private Button btnNavOverview, btnNavReport,
            btnNavStaff, btnNavApproval, btnNavSupport,
            btnNavStock, btnNavVoucher, btnOpenAiPanel,
            btnSidebarToggle,
            btnThemeToggle, btnRefresh, btnLogout,
            btnCancelShift;
    @FXML private Label lblManagerName, lblManagerRole,
            lblStatus, lblPageKicker, lblPageTitle,
            lblPageSubtitle, lblPortalClock;
    @FXML private Label lblStoreRevenue, lblWebRevenue,
            lblOpenTickets, lblPendingApproval,
            lblActiveStaff, lblStockWarning,
            lblLateToday, lblMissingToday,
            lblPendingCorrection, lblSelectedStaff,
            lblSelectedStaffMeta, lblApprovalPending,
            lblApprovalApprovedToday,
            lblApprovalRejectedToday,
            lblSelectedApproval, lblSelectedApprovalMeta,
            lblSelectedApprovalSource,
            lblSelectedApprovalDetails,
            lblSupportOpen, lblSupportUrgent,
            lblSupportOverdue,
            lblSelectedSupportEscalation,
            lblCentralUnits, lblInventoryPending,
            lblInventoryLow, lblSupplierActive;
    @FXML private Label lblReportStoreRevenue, lblReportWebRevenue, lblReportStoreOrders, lblReportWebTransactions;
    @FXML private Label lblReportTopupXu,
            lblReportVoucherSavings,
            lblReportUniqueCustomers,
            lblReportConversion;
    @FXML private Label lblSelectedSupport, lblSelectedSupportMeta, lblSelectedSupportStatus;
    @FXML private Label lblVoucherActive,
            lblVoucherAvailable,
            lblVoucherUsedMonth,
            lblVoucherSavingsMonth,
            lblVoucherRankLimit,
            lblVoucherFormState;

    @FXML private DatePicker dpReportFrom, dpReportTo,
            dpShiftDate, dpVoucherFrom, dpVoucherUntil;
    @FXML private TextField txtStaffSearch,
            txtApprovalSearch, txtSupportSearch,
            txtStockSearch, txtAiInput, txtTaskTitle,
            txtShiftName, txtShiftStart, txtShiftEnd,
            txtShiftGrace, txtPolicyEarly,
            txtPolicyGrace, txtReceiptCode,
            txtReceiptQuantity, txtReceiptUnitCost,
            txtSupplierName, txtSupplierPhone,
            txtSupplierEmail, txtVoucherSearch,
            txtVoucherCode, txtVoucherName,
            txtVoucherPercent, txtVoucherMaxXu,
            txtVoucherMinSpend, txtVoucherQuota,
            txtVoucherPerCustomer, txtVoucherStartTime,
            txtVoucherEndTime;
    @FXML private TextArea txtTaskDetails, txtManagerReply,
            txtManagerNote, txtShiftNote,
            txtAttendanceManagerNote,
            txtInventoryManagerNote,
            txtReceiptNote, txtSupplierAddress;
    @FXML private TextArea txtVoucherDescription;
    @FXML private ComboBox<EmployeeOption> cbTaskEmployee,
            cbSupportAssignStaff, cbScheduleEmployee;
    @FXML private ComboBox<String> cbTaskPriority,
            cbApprovalStatus, cbCorrectionStatus,
            cbSupportStatus, cbSupportPriority,
            cbStockFilter, cbInventoryRequestStatus,
            cbVoucherStatus, cbVoucherRank;
    @FXML private ComboBox<
            ManagerOperationsService.SupplierItem>
            cbReceiptSupplier;
    @FXML private ComboBox<
            ManagerOperationsService.BookOption>
            cbReceiptBook;
    @FXML private CheckBox chkRequireAssignedShift,
            chkVoucherAutoApply;

    private int selectedSupportId = -1;
    private int selectedSupportCustomerId = -1;
    private int selectedApprovalId = -1;
    private ManagerOperationsService.ApprovalItem
            selectedApproval;
    private int selectedSupplierId = -1;
    private int selectedVoucherCampaignId = -1;
    private VoucherService.Campaign selectedVoucherCampaign;
    private String selectedSupportSummary = "";
    private Integer aiSessionId = null;
    private Timeline autoRefreshTimeline;
    private Timeline portalClockTimeline;
    private Timeline sidebarTimeline;
    private AnimationTimer smoothScrollTimer;
    private final Map<ScrollPane, Double> scrollTargets =
            new HashMap<>();
    private String activeView = "overview";
    private int selectedManagedEmployeeId = -1;
    private String selectedManagedEmployeeName = "";
    private long selectedShiftId = -1;
    private boolean updatingScheduleSelection;
    private boolean sidebarCollapsed;
    private boolean darkTheme = true;
    private java.time.Duration serverTimeOffset =
            java.time.Duration.ZERO;
    private final SupportRoutingService supportRoutingService =
            new SupportRoutingService();
    private final StaffAttendanceService attendanceService =
            new StaffAttendanceService();
    private final ManagerOperationsService
            managerOperationsService =
            new ManagerOperationsService();
    private final VoucherService voucherService =
            new VoucherService();

    private final DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DateTimeFormatter timeFmt =
            DateTimeFormatter.ofPattern("HH:mm");
    private final DateTimeFormatter clockFmt =
            DateTimeFormatter.ofPattern(
                    "HH:mm:ss  •  dd/MM/yyyy");
    private static final double SIDEBAR_EXPANDED_WIDTH = 238;
    private static final double SIDEBAR_COLLAPSED_WIDTH = 0;
    private static final Path MANAGER_PREFERENCE_FILE =
            Paths.get(
                    System.getProperty("user.home"),
                    ".creativebook",
                    "manager-portal.properties");

    @FXML
    public void initialize() {
        autoSetupDatabase();
        supportRoutingService.ensureSchema();
        managerOperationsService.ensureSchema();
        attendanceService.ensureSchema();
        voucherService.ensureSchema();
        setupDefaults();
        loadThemePreference();
        renderAvatar();
        setupSidebarClip();
        applyNavigationLabels();
        applySidebarContentState();
        tuneScrolling();
        setupEnterActions();
        syncServerClock();
        startPortalClock();

        loadOverview();
        loadReports();
        loadStaff();
        loadApprovals();
        loadSupportTickets();
        loadStock();
        loadVouchers();
        loadAiHistory();
        startAutoRefresh();

        switchView(overviewView, btnNavOverview);
    }

    // =====================================================
    // DATABASE AUTO SETUP
    // =====================================================

    private void autoSetupDatabase() {
        try (Connection conn = DBConnect.getConnection(); Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS manager_approval ("
                    + "approvalID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "requestType VARCHAR(100) NOT NULL,"
                    + "sourceTable VARCHAR(100) NULL,"
                    + "sourceID INT NULL,"
                    + "customerID INT NULL,"
                    + "employeeID INT NULL,"
                    + "title VARCHAR(255),"
                    + "details TEXT,"
                    + "amount DECIMAL(18,2) DEFAULT 0.00,"
                    + "status VARCHAR(30) DEFAULT 'Chờ duyệt',"
                    + "managerID INT NULL,"
                    + "managerNote TEXT NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "decidedAt DATETIME NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS staff_task ("
                    + "taskID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "title VARCHAR(255) NOT NULL,"
                    + "details TEXT,"
                    + "assignedToEmployeeID INT NULL,"
                    + "assignedByManagerID INT NULL,"
                    + "priority VARCHAR(30) DEFAULT 'Bình thường',"
                    + "status VARCHAR(30) DEFAULT 'Mới',"
                    + "dueDate DATETIME NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "completedAt DATETIME NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS manager_action_log ("
                    + "logID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "managerID INT NULL,"
                    + "actionType VARCHAR(100),"
                    + "targetTable VARCHAR(100),"
                    + "targetID INT NULL,"
                    + "description TEXT,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS ai_chat_session ("
                    + "sessionID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "employeeID INT NULL,"
                    + "title VARCHAR(255),"
                    + "contextType VARCHAR(50) NULL,"
                    + "contextID INT NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS ai_chat_message ("
                    + "messageID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "sessionID INT NOT NULL,"
                    + "sender ENUM('EMPLOYEE','AI') NOT NULL,"
                    + "message TEXT NOT NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN priority VARCHAR(30) DEFAULT 'Bình thường'");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN channel VARCHAR(30) DEFAULT 'ELIBRARY'");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN assignedEmployeeID INT NULL");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN handledByName VARCHAR(100) NULL");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN lastReplyAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN resolvedAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN closedAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN escalatedToManager TINYINT(1) DEFAULT 0");
            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN escalationReason TEXT NULL");

            tryAlter(st, "ALTER TABLE orders ADD COLUMN orderSource VARCHAR(30) DEFAULT 'STORE'");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN status VARCHAR(30) DEFAULT 'Thành công'");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN channel VARCHAR(30) DEFAULT 'WEB'");
            tryAlter(st, "ALTER TABLE book ADD COLUMN linkStatus VARCHAR(30) DEFAULT 'OK'");
            tryAlter(st, "ALTER TABLE book ADD COLUMN lastLinkCheckAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE book ADD COLUMN staffNote VARCHAR(255) NULL");
            tryAlter(st, "ALTER TABLE staff_task ADD COLUMN relatedSupportRequestID INT NULL");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void tryAlter(Statement st, String sql) {
        try { st.execute(sql); } catch (Exception ignored) {}
    }

    // =====================================================
    // SETUP / NAV
    // =====================================================

    private void setupDefaults() {
        if (lblManagerName != null) lblManagerName.setText(sessionName());
        if (lblManagerRole != null) lblManagerRole.setText("MANAGER");

        if (dpReportFrom != null && dpReportFrom.getValue() == null) dpReportFrom.setValue(LocalDate.now().minusDays(7));
        if (dpReportTo != null && dpReportTo.getValue() == null) dpReportTo.setValue(LocalDate.now());

        if (cbTaskPriority != null) {
            cbTaskPriority.getItems().setAll("Thấp", "Bình thường", "Cao", "Khẩn cấp");
            cbTaskPriority.setValue("Bình thường");
        }

        if (cbApprovalStatus != null) {
            cbApprovalStatus.getItems().setAll("Chờ duyệt", "Đã duyệt", "Từ chối", "Tất cả");
            cbApprovalStatus.setValue("Chờ duyệt");
        }
        if (cbSupportStatus != null) {
            cbSupportStatus.getItems().setAll(
                    "Tất cả", "Mới", "Đang xử lý",
                    "Đã phản hồi");
            cbSupportStatus.setValue("Tất cả");
        }
        if (cbSupportPriority != null) {
            cbSupportPriority.getItems().setAll(
                    "Tất cả", "Khẩn cấp", "Cao",
                    "Bình thường");
            cbSupportPriority.setValue("Tất cả");
        }
        if (cbStockFilter != null) {
            cbStockFilter.getItems().setAll(
                    "Tất cả", "Cần bổ sung",
                    "Kho tổng trống", "Link lỗi");
            cbStockFilter.setValue("Tất cả");
        }
        if (cbInventoryRequestStatus != null) {
            cbInventoryRequestStatus.getItems().setAll(
                    "Chờ Manager duyệt",
                    "Đã duyệt", "Từ chối", "Tất cả");
            cbInventoryRequestStatus.setValue(
                    "Chờ Manager duyệt");
        }
        if (cbCorrectionStatus != null) {
            cbCorrectionStatus.getItems().setAll(
                    "Chờ Manager duyệt",
                    "Đã duyệt",
                    "Từ chối",
                    "Tất cả");
            cbCorrectionStatus.setValue(
                    "Chờ Manager duyệt");
        }
        if (dpShiftDate != null
                && dpShiftDate.getValue() == null) {
            dpShiftDate.setValue(LocalDate.now());
        }
        if (cbVoucherStatus != null) {
            cbVoucherStatus.getItems().setAll(
                    "Tất cả",
                    VoucherService.DRAFT,
                    VoucherService.ACTIVE,
                    VoucherService.PAUSED,
                    VoucherService.ENDED);
            cbVoucherStatus.setValue("Tất cả");
        }
        if (cbVoucherRank != null) {
            cbVoucherRank.getItems().setAll(
                    RankService.BRONZE,
                    RankService.SILVER,
                    RankService.GOLD,
                    RankService.PLATINUM,
                    RankService.DIAMOND);
            cbVoucherRank.setValue(RankService.BRONZE);
        }
        if (dpVoucherFrom != null
                && dpVoucherFrom.getValue() == null) {
            dpVoucherFrom.setValue(LocalDate.now());
        }
        if (dpVoucherUntil != null
                && dpVoucherUntil.getValue() == null) {
            dpVoucherUntil.setValue(
                    LocalDate.now().plusDays(30));
        }
        setIfBlank(txtVoucherStartTime, "00:00");
        setIfBlank(txtVoucherEndTime, "23:59");
        setIfBlank(txtVoucherPercent, "5");
        setIfBlank(txtVoucherMaxXu, "300");
        setIfBlank(txtVoucherMinSpend, "500");
        setIfBlank(txtVoucherQuota, "100");
        setIfBlank(txtVoucherPerCustomer, "1");
        if (chkVoucherAutoApply != null) {
            chkVoucherAutoApply.setSelected(true);
        }
        if (txtShiftName != null
                && txtShiftName.getText().isBlank()) {
            txtShiftName.setText("Ca làm");
        }
        if (txtShiftStart != null
                && txtShiftStart.getText().isBlank()) {
            txtShiftStart.setText("08:00");
        }
        if (txtShiftEnd != null
                && txtShiftEnd.getText().isBlank()) {
            txtShiftEnd.setText("17:00");
        }
        if (txtShiftGrace != null
                && txtShiftGrace.getText().isBlank()) {
            txtShiftGrace.setText("10");
        }

        loadEmployeeOptions();
        loadAttendancePolicy();
        loadInventoryOptions();
        updateVoucherRankLimit();
    }

    private void setupEnterActions() {
        if (txtStaffSearch != null) txtStaffSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) loadStaff(); });
        if (txtApprovalSearch != null) txtApprovalSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) loadApprovals(); });
        if (txtSupportSearch != null) txtSupportSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) loadSupportTickets(); });
        if (txtStockSearch != null) txtStockSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) loadStock(); });
        if (txtVoucherSearch != null) {
            txtVoucherSearch.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    loadVouchers();
                }
            });
        }
        if (txtAiInput != null) txtAiInput.setOnAction(this::handleSendAiMessage);
    }

    private void loadThemePreference() {
        Properties properties = new Properties();
        if (Files.exists(MANAGER_PREFERENCE_FILE)) {
            try (InputStream input = Files.newInputStream(
                    MANAGER_PREFERENCE_FILE)) {
                properties.load(input);
            } catch (Exception ignored) {
            }
        }
        darkTheme = !"light".equalsIgnoreCase(
                properties.getProperty("theme", "dark"));
        applyTheme();
    }

    private void saveThemePreference() {
        Properties properties = new Properties();
        properties.setProperty(
                "theme", darkTheme ? "dark" : "light");
        try {
            Files.createDirectories(
                    MANAGER_PREFERENCE_FILE.getParent());
            try (OutputStream output = Files.newOutputStream(
                    MANAGER_PREFERENCE_FILE)) {
                properties.store(
                        output,
                        "Creative Book Manager Portal");
            }
        } catch (Exception ignored) {
        }
    }

    private void applyTheme() {
        if (appRoot == null) return;
        appRoot.getStyleClass().removeAll(
                "dark-mode", "light-mode");
        appRoot.getStyleClass().add(
                darkTheme ? "dark-mode" : "light-mode");
        if (btnThemeToggle != null) {
            btnThemeToggle.setText(
                    darkTheme ? "☀" : "☾");
            btnThemeToggle.setTooltip(new Tooltip(
                    darkTheme
                            ? "Chuyển sang chế độ sáng"
                            : "Chuyển sang chế độ tối"));
        }
    }

    private void syncServerClock() {
        try {
            LocalDateTime server =
                    attendanceService
                            .loadVietnamServerNow();
            serverTimeOffset = java.time.Duration.between(
                    LocalDateTime.now(), server);
        } catch (Exception exception) {
            serverTimeOffset = java.time.Duration.ZERO;
            exception.printStackTrace();
        }
    }

    private LocalDateTime attendanceNow() {
        return LocalDateTime.now().plus(
                serverTimeOffset);
    }

    private void startPortalClock() {
        updatePortalClock();
        portalClockTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(1),
                        event -> updatePortalClock()));
        portalClockTimeline.setCycleCount(
                Timeline.INDEFINITE);
        portalClockTimeline.play();
    }

    private void updatePortalClock() {
        if (lblPortalClock != null) {
            lblPortalClock.setText(
                    attendanceNow().format(clockFmt));
        }
    }

    private void renderAvatar() {
        if (avatarPane == null) {
            return;
        }
        avatarPane.getChildren().clear();

        Circle halo = new Circle(
                45, Color.web("#6F61FF", 0.16));
        Circle base = new Circle(
                36, Color.web("#18233B"));
        Circle ring = new Circle(
                42, Color.TRANSPARENT);
        ring.setStroke(Color.web("#8B7CFF"));
        ring.setStrokeWidth(3);
        ring.getStrokeDashArray().setAll(7.0, 4.0);
        ring.setEffect(new Glow(0.28));

        Label initials = new Label(
                managerInitials(sessionName()));
        initials.getStyleClass().add(
                "manager-avatar-initials");
        avatarPane.getChildren().addAll(
                halo, base, ring, initials);
    }

    private String managerInitials(String name) {
        if (name == null || name.isBlank()) {
            return "M";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(
                    0, Math.min(2, parts[0].length()))
                    .toUpperCase();
        }
        return (parts[0].substring(0, 1)
                + parts[parts.length - 1].substring(0, 1))
                .toUpperCase();
    }

    private void switchView(Node target, Button activeBtn) {
        setViewVisible(overviewView, false);
        setViewVisible(reportView, false);
        setViewVisible(staffView, false);
        setViewVisible(approvalView, false);
        setViewVisible(supportView, false);
        setViewVisible(stockView, false);
        setViewVisible(voucherView, false);

        if (target != null) {
            setViewVisible(target, true);
            FadeTransition fade =
                    new FadeTransition(
                            Duration.millis(190), target);
            fade.setFromValue(0);
            fade.setToValue(1);
            TranslateTransition slide =
                    new TranslateTransition(
                            Duration.millis(210), target);
            slide.setFromY(10);
            slide.setToY(0);
            new ParallelTransition(fade, slide).play();
        }

        updateNav(btnNavOverview, activeBtn == btnNavOverview);
        updateNav(btnNavReport, activeBtn == btnNavReport);
        updateNav(btnNavStaff, activeBtn == btnNavStaff);
        updateNav(btnNavApproval, activeBtn == btnNavApproval);
        updateNav(btnNavSupport, activeBtn == btnNavSupport);
        updateNav(btnNavStock, activeBtn == btnNavStock);
        updateNav(btnNavVoucher, activeBtn == btnNavVoucher);
        updatePageHeader(activeBtn);
    }

    private void updateNav(Button btn, boolean active) {
        if (btn == null) return;
        btn.getStyleClass().remove("active");
        if (active) btn.getStyleClass().add("active");
    }

    private void setViewVisible(Node view, boolean visible) {
        if (view == null) return;
        view.setVisible(visible);
        view.setManaged(visible);
    }

    private void updatePageHeader(Button activeBtn) {
        String kicker = "TRUNG TÂM ĐIỀU HÀNH";
        String title = "Tổng quan cửa hàng";
        String subtitle =
                "Theo dõi vận hành, doanh thu và những việc "
                        + "Manager cần xử lý.";
        if (activeBtn == btnNavReport) {
            kicker = "PHÂN TÍCH KINH DOANH";
            title = "Báo cáo hoạt động";
            subtitle =
                    "Đối chiếu riêng doanh thu VNĐ tại quầy "
                            + "và giao dịch Xu trên E-Library.";
        } else if (activeBtn == btnNavStaff) {
            kicker = "NHÂN SỰ & CHẤM CÔNG";
            title = "Điều phối Nhân viên";
            subtitle =
                    "Phân ca linh hoạt, theo dõi giờ máy chủ "
                            + "và duyệt yêu cầu chỉnh công.";
        } else if (activeBtn == btnNavApproval) {
            kicker = "KIỂM SOÁT NGHIỆP VỤ";
            title = "Yêu cầu cần duyệt";
            subtitle =
                    "Duyệt hoặc từ chối có ghi chú và lưu "
                            + "nhật ký truy vết.";
        } else if (activeBtn == btnNavSupport) {
            kicker = "MANAGER CARE";
            title = "Ticket chuyển cấp";
            subtitle =
                    "Chỉ tiếp nhận ticket được Nhân viên "
                            + "chuyển lên Manager.";
        } else if (activeBtn == btnNavStock) {
            kicker = "VẬN HÀNH KHO";
            title = "Kho tổng & cung ứng";
            subtitle =
                    "Nhập hàng từ nhà cung cấp, duyệt cấp "
                            + "cho Nhân viên và theo dõi tồn "
                            + "đa vị trí.";
        } else if (activeBtn == btnNavVoucher) {
            kicker = "THÀNH VIÊN & GIỮ CHÂN";
            title = "Chiến dịch voucher";
            subtitle =
                    "Phát hành đúng hạng, đúng hạn mức và "
                            + "theo dõi mọi lượt giảm Xu.";
        }
        if (lblPageKicker != null) lblPageKicker.setText(kicker);
        if (lblPageTitle != null) lblPageTitle.setText(title);
        if (lblPageSubtitle != null) {
            lblPageSubtitle.setText(subtitle);
        }
    }

    @FXML public void showOverview() { activeView = "overview"; loadOverview(); switchView(overviewView, btnNavOverview); }
    @FXML public void showReport() { activeView = "report"; loadReports(); switchView(reportView, btnNavReport); }
    @FXML public void showStaff() { activeView = "staff"; loadStaff(); loadSelectedStaffAttendance(); switchView(staffView, btnNavStaff); }
    @FXML public void showApproval() { activeView = "approval"; loadApprovals(); switchView(approvalView, btnNavApproval); }
    @FXML public void showSupport() { activeView = "support"; loadSupportTickets(); switchView(supportView, btnNavSupport); }
    @FXML public void showStock() { activeView = "stock"; loadStock(); switchView(stockView, btnNavStock); }
    @FXML public void showVoucher() {
        activeView = "voucher";
        loadVouchers();
        switchView(voucherView, btnNavVoucher);
    }

    @FXML public void toggleSidebar() {
        if (sidebar == null
                || (sidebarTimeline != null
                && sidebarTimeline.getStatus()
                == javafx.animation.Animation.Status.RUNNING)) {
            return;
        }
        sidebarCollapsed = !sidebarCollapsed;
        if (!sidebarCollapsed) {
            sidebar.setManaged(true);
            sidebar.setVisible(true);
            sidebar.setMinWidth(SIDEBAR_COLLAPSED_WIDTH);
            sidebar.setPrefWidth(SIDEBAR_COLLAPSED_WIDTH);
            sidebar.setMaxWidth(SIDEBAR_COLLAPSED_WIDTH);
        }

        double target = sidebarCollapsed
                ? SIDEBAR_COLLAPSED_WIDTH
                : SIDEBAR_EXPANDED_WIDTH;
        sidebarTimeline = new Timeline(
                new KeyFrame(
                        Duration.millis(270),
                        new KeyValue(
                                sidebar.prefWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.minWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.maxWidthProperty(),
                                target,
                                Interpolator.EASE_BOTH)));
        sidebarTimeline.setOnFinished(
                event -> applySidebarContentState());
        sidebarTimeline.play();
    }

    private void setupSidebarClip() {
        if (sidebar == null) return;
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(sidebar.widthProperty());
        clip.heightProperty().bind(sidebar.heightProperty());
        sidebar.setClip(clip);
    }

    private void applySidebarContentState() {
        if (sidebar != null) {
            sidebar.setVisible(!sidebarCollapsed);
            sidebar.setManaged(!sidebarCollapsed);
        }
        if (sidebarIdentity != null) {
            sidebarIdentity.setVisible(!sidebarCollapsed);
            sidebarIdentity.setManaged(!sidebarCollapsed);
        }
        if (sidebarBrandIdentity != null) {
            sidebarBrandIdentity.setVisible(!sidebarCollapsed);
            sidebarBrandIdentity.setManaged(!sidebarCollapsed);
        }
    }

    private void applyNavigationLabels() {
        setNavText(btnNavOverview, "⌂", "Tổng quan");
        setNavText(btnNavReport, "▥", "Báo cáo");
        setNavText(btnNavStaff, "◷", "Nhân viên & ca");
        setNavText(btnNavApproval, "✓", "Duyệt xử lý");
        setNavText(btnNavSupport, "◌", "Manager Care");
        setNavText(btnNavStock, "▤", "Kho sách");
        setNavText(btnNavVoucher, "◇", "Voucher");
    }

    private void setNavText(
            Button button,
            String icon,
            String text) {
        if (button != null) {
            button.setText(
                    sidebarCollapsed
                            ? icon : icon + "   " + text);
        }
    }

    @FXML public void toggleTheme() {
        darkTheme = !darkTheme;
        applyTheme();
        saveThemePreference();
    }

    // =====================================================
    // OVERVIEW
    // =====================================================

    private void loadOverview() {
        loadOverviewStats();
        loadOverviewActions();
        loadOverviewSupport();
        loadOverviewAttendance();
        loadManagerTrend();
    }

    private void loadOverviewStats() {
        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(total),0) "
                            + "FROM orders "
                            + "WHERE DATE(setTime)=DATE("
                            + "UTC_TIMESTAMP()+INTERVAL 7 HOUR) "
                            + "AND COALESCE(orderSource,'STORE')="
                            + "'STORE'");
                 ResultSet rs = ps.executeQuery()) {
                lblStoreRevenue.setText(rs.next() ? formatMoney(rs.getBigDecimal(1)) : "0 VNĐ");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(ABS(amount)),0) "
                            + "FROM transactionhistory "
                            + "WHERE DATE(transDate)=DATE("
                            + "UTC_TIMESTAMP()+INTERVAL 7 HOUR) "
                            + "AND COALESCE(channel,'WEB')='WEB' "
                            + "AND transType IN "
                            + "('Nạp Xu','Thuê Sách','Mua Sách')");
                 ResultSet rs = ps.executeQuery()) {
                lblWebRevenue.setText(rs.next() ? formatXu(rs.getDouble(1)) + " Xu" : "0 Xu");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM supportrequest "
                            + "WHERE COALESCE(targetRole,'EMPLOYEE')='MANAGER' "
                            + "AND COALESCE(status,'Mới') "
                            + "NOT IN ('Đã hoàn thành','Đã đóng','Closed') "
                            + "AND NOT EXISTS(SELECT 1 FROM manager_approval ma "
                            + "WHERE ma.sourceTable='supportrequest' "
                            + "AND ma.sourceID=supportrequest.id "
                            + "AND ma.status='Chờ duyệt')");
                 ResultSet rs = ps.executeQuery()) {
                lblOpenTickets.setText(rs.next() ? String.valueOf(rs.getInt(1)) : "0");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM manager_approval WHERE status='Chờ duyệt'");
                 ResultSet rs = ps.executeQuery()) {
                lblPendingApproval.setText(rs.next() ? String.valueOf(rs.getInt(1)) : "0");
            }

            ManagerOperationsService.InventoryStats inventoryStats =
                    managerOperationsService.loadInventoryStats();
            lblStockWarning.setText(
                    String.valueOf(inventoryStats.lowStockItems()));
            loadRevenuePieChart(conn);
            StaffAttendanceService.ManagerAttendanceStats stats =
                    attendanceService.loadManagerStats();
            if (lblActiveStaff != null) {
                lblActiveStaff.setText(
                        String.valueOf(stats.workingNow()));
            }
            if (lblLateToday != null) {
                lblLateToday.setText(
                        String.valueOf(stats.lateToday()));
            }
            if (lblMissingToday != null) {
                lblMissingToday.setText(
                        String.valueOf(stats.missingToday()));
            }
            if (lblPendingCorrection != null) {
                lblPendingCorrection.setText(
                        String.valueOf(
                                stats.pendingCorrections()));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadRevenuePieChart(Connection conn) {
        if (revenuePieChart == null) return;
        try {
            int storeOrders = 0;
            int nap = 0;
            int thue = 0;
            int mua = 0;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM orders "
                            + "WHERE DATE(setTime)=DATE("
                            + "UTC_TIMESTAMP()+INTERVAL 7 HOUR) "
                            + "AND COALESCE(orderSource,'STORE')="
                            + "'STORE'");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) storeOrders = rs.getInt(1);
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT transType, COUNT(*) amount "
                            + "FROM transactionhistory "
                            + "WHERE DATE(transDate)=DATE("
                            + "UTC_TIMESTAMP()+INTERVAL 7 HOUR) "
                            + "AND COALESCE(channel,'WEB')='WEB' "
                            + "GROUP BY transType");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String type = safe(rs.getString("transType"), "");
                    int amount = rs.getInt("amount");
                    if (type.contains("Nạp")) nap += amount;
                    else if (type.contains("Thuê")) thue += amount;
                    else if (type.contains("Mua")) mua += amount;
                }
            }
            revenuePieChart.getData().clear();
            if (storeOrders <= 0 && nap <= 0
                    && thue <= 0 && mua <= 0) {
                revenuePieChart.getData().add(new PieChart.Data("Chưa có dữ liệu", 1));
            } else {
                if (storeOrders > 0) {
                    revenuePieChart.getData().add(
                            new PieChart.Data(
                                    "Đơn quầy", storeOrders));
                }
                if (nap > 0) revenuePieChart.getData().add(new PieChart.Data("Nạp Xu", nap));
                if (thue > 0) revenuePieChart.getData().add(new PieChart.Data("Thuê", thue));
                if (mua > 0) revenuePieChart.getData().add(new PieChart.Data("Mua", mua));
            }
            revenuePieChart.setLegendVisible(true);
            revenuePieChart.setLabelsVisible(true);
            ThemeUtil.popIn(revenuePieChart);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadOverviewActions() {
        if (overviewActionList == null) return;
        overviewActionList.getChildren().clear();

        String sql = "SELECT approvalID, requestType, title, amount, createdAt FROM manager_approval "
                + "WHERE status='Chờ duyệt' ORDER BY createdAt DESC LIMIT 5";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            boolean has = false;
            while (rs.next()) {
                has = true;
                overviewActionList.getChildren().add(simpleRow(
                        "📝",
                        "#" + rs.getInt("approvalID") + " • " + rs.getString("requestType"),
                        safe(rs.getString("title"), "Yêu cầu cần duyệt") + " • " + formatDate(rs.getTimestamp("createdAt")),
                        formatMoney(rs.getBigDecimal("amount"))
                ));
            }
            if (!has) overviewActionList.getChildren().add(emptyLabel("Không có yêu cầu duyệt mới"));
        } catch (Exception e) {
            e.printStackTrace();
            overviewActionList.getChildren().add(emptyLabel("Không tải được yêu cầu duyệt"));
        }
    }

    private void loadOverviewSupport() {
        if (overviewSupportList == null) return;
        overviewSupportList.getChildren().clear();

        String sql = "SELECT sr.id, sr.customerID, sr.issueType, sr.title, sr.details, sr.status, sr.priority, "
                + "sr.escalationReason, sr.slaDueAt, "
                + "c.customerName, c.customerRank, sr.createdAt "
                + "FROM supportrequest sr LEFT JOIN customer c ON sr.customerID=c.customerID "
                + "WHERE COALESCE(sr.targetRole,'EMPLOYEE')='MANAGER' "
                + "AND COALESCE(sr.status,'Mới') "
                + "NOT IN ('Đã hoàn thành','Đã đóng','Closed') "
                + "AND NOT EXISTS(SELECT 1 FROM manager_approval ma "
                + "WHERE ma.sourceTable='supportrequest' "
                + "AND ma.sourceID=sr.id AND ma.status='Chờ duyệt') "
                + "ORDER BY CASE COALESCE(sr.priority,'Bình thường') "
                + "WHEN 'Khẩn cấp' THEN 0 WHEN 'Cao' THEN 1 "
                + "WHEN 'Bình thường' THEN 2 ELSE 3 END, "
                + "COALESCE(sr.escalatedToManager,0) DESC, "
                + "sr.createdAt DESC LIMIT 5";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            boolean has = false;
            while (rs.next()) {
                has = true;
                overviewSupportList.getChildren().add(createOverviewTicketCard(rs));
            }
            if (!has) overviewSupportList.getChildren().add(emptyLabel("Không có ticket đang mở"));
        } catch (Exception e) {
            e.printStackTrace();
            overviewSupportList.getChildren().add(emptyLabel("Không tải được hỗ trợ"));
        }
    }

    private HBox createOverviewTicketCard(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int customerId = rs.getInt("customerID");
        String customer = safe(rs.getString("customerName"), "Khách hàng #" + customerId);
        String issue = safe(rs.getString("issueType"), "Hỗ trợ");
        String title = safe(rs.getString("title"), issue);
        String details = safe(rs.getString("details"), "");
        String status = safe(rs.getString("status"), "Mới");
        String priority = safe(
                rs.getString("priority"), "Bình thường");
        String rank = safe(
                rs.getString("customerRank"), "Đồng");
        String escalation = safe(
                rs.getString("escalationReason"),
                "Ticket cần Manager hỗ trợ.");
        Timestamp rawSla = rs.getTimestamp("slaDueAt");
        LocalDateTime slaDueAt = rawSla == null
                ? null : rawSla.toLocalDateTime();

        HBox row = baseRow();
        Label icon = new Label("💬");
        icon.setFont(Font.font(24));
        icon.setMinWidth(36);

        VBox body = new VBox(5);
        Label main = new Label("#" + id + " • " + title);
        main.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 14.5));
        main.getStyleClass().add("dynamic-title");
        Label sub = new Label(customer + " • " + status + " • " + formatDate(rs.getTimestamp("createdAt")));
        sub.getStyleClass().add("dynamic-copy");
        sub.setWrapText(true);
        body.getChildren().addAll(main, sub);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button open = ThemeUtil.primaryBtn("Mở");
        open.setOnAction(e -> {
            activeView = "support";
            switchView(supportView, btnNavSupport);
            loadSupportTickets();
            selectSupport(
                    id, customerId, customer, issue,
                    title, details, status, priority,
                    rank, escalation, slaDueAt);
        });

        row.getChildren().addAll(icon, body, spacer, open);
        return row;
    }

    private void loadOverviewAttendance() {
        if (overviewAttendanceList == null) return;
        overviewAttendanceList.getChildren().clear();
        try {
            List<StaffAttendanceService.StaffDailyStatus> staff =
                    attendanceService.loadStaffDailyStatuses("");
            LocalDateTime now =
                    attendanceService.loadVietnamServerNow();
            staff.sort((left, right) ->
                    Integer.compare(
                            attendancePriority(
                                    left, now),
                            attendancePriority(
                                    right, now)));
            int shown = 0;
            for (StaffAttendanceService.StaffDailyStatus item
                    : staff) {
                if (shown >= 5) break;
                overviewAttendanceList.getChildren().add(
                        createOverviewAttendanceCard(
                                item, now));
                shown++;
            }
            if (shown == 0) {
                overviewAttendanceList.getChildren().add(
                        emptyLabel(
                                "Chưa có tài khoản Nhân viên."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            overviewAttendanceList.getChildren().add(
                    emptyLabel(
                            "Không tải được trạng thái ca làm."));
        }
    }

    private int attendancePriority(
            StaffAttendanceService.StaffDailyStatus item,
            LocalDateTime now) {
        if (item.attendance() != null
                && item.attendance().isOpen()) {
            return 0;
        }
        if (item.attendance() != null
                && "Đi muộn".equalsIgnoreCase(
                item.attendance().checkInStatus())) {
            return 1;
        }
        if (item.assignedShift() != null
                && item.attendance() == null
                && now.isAfter(
                item.assignedShift().plannedStart()
                        .plusMinutes(
                                item.assignedShift()
                                    .graceMinutes()))) {
            return 2;
        }
        if (item.pendingCorrections() > 0) return 3;
        return 4;
    }

    private HBox createOverviewAttendanceCard(
            StaffAttendanceService.StaffDailyStatus item,
            LocalDateTime now) {
        HBox card = new HBox(11);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add(
                "manager-activity-card");

        Label icon = new Label(
                item.attendance() != null
                        && item.attendance().isOpen()
                        ? "●" : "◷");
        icon.getStyleClass().add(
                "manager-activity-icon");

        VBox body = new VBox(3);
        HBox.setHgrow(body, Priority.ALWAYS);
        Label name = new Label(
                safe(item.employeeName(), "Nhân viên"));
        name.getStyleClass().add("dynamic-title");
        String shiftText = item.assignedShift() == null
                ? "Chưa phân ca"
                : safe(
                        item.assignedShift().shiftName(),
                        "Ca làm")
                        + " • "
                        + item.assignedShift()
                        .plannedStart().format(timeFmt)
                        + "–"
                        + item.assignedShift()
                        .plannedEnd().format(timeFmt);
        Label meta = new Label(shiftText);
        meta.getStyleClass().add("dynamic-copy");
        body.getChildren().addAll(name, meta);

        String state = attendanceState(item, now);
        Label badge = new Label(state);
        badge.getStyleClass().addAll(
                "status-chip",
                attendanceStateClass(state));
        card.getChildren().addAll(icon, body, badge);
        return card;
    }

    private void loadManagerTrend() {
        if (managerTrendContainer == null) return;
        managerTrendContainer.getChildren().clear();
        LocalDate to = attendanceNow().toLocalDate();
        LocalDate from = to.minusDays(6);
        Map<LocalDate, BigDecimal> storeByDate =
                new HashMap<>();
        Map<LocalDate, Double> webByDate =
                new HashMap<>();
        try (Connection connection = DBConnect.getConnection()) {
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 SELECT DATE(setTime) day,
                                        COALESCE(SUM(total),0) total
                                 FROM orders
                                 WHERE DATE(setTime)
                                   BETWEEN ? AND ?
                                   AND COALESCE(
                                     orderSource,'STORE')='STORE'
                                 GROUP BY DATE(setTime)
                                 """)) {
                statement.setDate(1, Date.valueOf(from));
                statement.setDate(2, Date.valueOf(to));
                try (ResultSet resultSet =
                             statement.executeQuery()) {
                    while (resultSet.next()) {
                        storeByDate.put(
                                resultSet.getDate("day")
                                        .toLocalDate(),
                                resultSet.getBigDecimal("total"));
                    }
                }
            }
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 SELECT DATE(transDate) day,
                                        COALESCE(
                                          SUM(ABS(amount)),0
                                        ) total
                                 FROM transactionhistory
                                 WHERE DATE(transDate)
                                   BETWEEN ? AND ?
                                   AND COALESCE(
                                     channel,'WEB')='WEB'
                                   AND transType IN(
                                     'Nạp Xu','Thuê Sách',
                                     'Mua Sách'
                                   )
                                 GROUP BY DATE(transDate)
                                 """)) {
                statement.setDate(1, Date.valueOf(from));
                statement.setDate(2, Date.valueOf(to));
                try (ResultSet resultSet =
                             statement.executeQuery()) {
                    while (resultSet.next()) {
                        webByDate.put(
                                resultSet.getDate("day")
                                        .toLocalDate(),
                                resultSet.getDouble("total"));
                    }
                }
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }

        for (int index = 0; index < 7; index++) {
            LocalDate date = from.plusDays(index);
            VBox card = new VBox(5);
            card.getStyleClass().add(
                    "manager-trend-card");
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            if (date.equals(to)) {
                card.getStyleClass().add("today");
            }
            Label day = new Label(
                    shortWeekday(date));
            day.getStyleClass().add("trend-day");
            Label store = new Label(
                    formatCompactMoney(
                            storeByDate.getOrDefault(
                                    date,
                                    BigDecimal.ZERO)));
            store.getStyleClass().add("trend-store");
            Label web = new Label(
                    formatXu(
                            webByDate.getOrDefault(
                                    date, 0.0))
                            + " Xu");
            web.getStyleClass().add("trend-web");
            card.getChildren().addAll(day, store, web);
            managerTrendContainer.getChildren().add(card);
        }
    }

    private String shortWeekday(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "T2";
            case TUESDAY -> "T3";
            case WEDNESDAY -> "T4";
            case THURSDAY -> "T5";
            case FRIDAY -> "T6";
            case SATURDAY -> "T7";
            case SUNDAY -> "CN";
        } + " • "
                + date.format(
                DateTimeFormatter.ofPattern("dd/MM"));
    }

    private String formatCompactMoney(BigDecimal value) {
        double amount = value == null
                ? 0 : value.doubleValue();
        if (Math.abs(amount) >= 1_000_000) {
            return String.format(
                    "%.1f tr VNĐ", amount / 1_000_000);
        }
        if (Math.abs(amount) >= 1_000) {
            return String.format(
                    "%.0f nghìn", amount / 1_000);
        }
        return String.format("%.0f VNĐ", amount);
    }

    // =====================================================
    // VOUCHER THEO HẠNG
    // =====================================================

    @FXML
    public void handleSearchVoucher() {
        loadVouchers();
    }

    @FXML
    public void handleVoucherRankChanged() {
        updateVoucherRankLimit();
    }

    @FXML
    public void handleResetVoucherForm() {
        selectedVoucherCampaignId = -1;
        selectedVoucherCampaign = null;
        if (txtVoucherCode != null) txtVoucherCode.clear();
        if (txtVoucherName != null) txtVoucherName.clear();
        if (txtVoucherDescription != null) {
            txtVoucherDescription.clear();
        }
        if (cbVoucherRank != null) {
            cbVoucherRank.setValue(RankService.BRONZE);
        }
        if (txtVoucherPercent != null) {
            txtVoucherPercent.setText("5");
        }
        if (txtVoucherMaxXu != null) {
            txtVoucherMaxXu.setText("300");
        }
        if (txtVoucherMinSpend != null) {
            txtVoucherMinSpend.setText("500");
        }
        if (txtVoucherQuota != null) {
            txtVoucherQuota.setText("100");
        }
        if (txtVoucherPerCustomer != null) {
            txtVoucherPerCustomer.setText("1");
        }
        if (dpVoucherFrom != null) {
            dpVoucherFrom.setValue(LocalDate.now());
        }
        if (dpVoucherUntil != null) {
            dpVoucherUntil.setValue(
                    LocalDate.now().plusDays(30));
        }
        if (txtVoucherStartTime != null) {
            txtVoucherStartTime.setText("00:00");
        }
        if (txtVoucherEndTime != null) {
            txtVoucherEndTime.setText("23:59");
        }
        if (chkVoucherAutoApply != null) {
            chkVoucherAutoApply.setSelected(true);
        }
        if (lblVoucherFormState != null) {
            lblVoucherFormState.setText(
                    "Tạo voucher mới • lưu ở trạng thái Bản nháp");
        }
        updateVoucherRankLimit();
        renderVoucherCampaigns();
    }

    @FXML
    public void handleSaveVoucher() {
        try {
            LocalDate fromDate = dpVoucherFrom == null
                    ? null : dpVoucherFrom.getValue();
            LocalDate untilDate = dpVoucherUntil == null
                    ? null : dpVoucherUntil.getValue();
            if (fromDate == null || untilDate == null) {
                throw new IllegalArgumentException(
                        "Anh cần chọn đủ ngày bắt đầu và kết thúc.");
            }
            LocalTime fromTime = parseVoucherTime(
                    txtVoucherStartTime, "giờ bắt đầu");
            LocalTime untilTime = parseVoucherTime(
                    txtVoucherEndTime, "giờ kết thúc");

            VoucherService.ActionResult result =
                    voucherService.saveCampaign(
                            managerId(),
                            selectedVoucherCampaignId,
                            fieldText(txtVoucherCode),
                            fieldText(txtVoucherName),
                            txtVoucherDescription == null
                                    ? ""
                                    : txtVoucherDescription
                                    .getText(),
                            cbVoucherRank == null
                                    ? RankService.BRONZE
                                    : cbVoucherRank.getValue(),
                            parseVoucherMoney(
                                    txtVoucherPercent,
                                    "phần trăm giảm"),
                            parseVoucherMoney(
                                    txtVoucherMaxXu,
                                    "mức giảm tối đa"),
                            parseVoucherMoney(
                                    txtVoucherMinSpend,
                                    "giá trị tối thiểu"),
                            parseVoucherInt(
                                    txtVoucherQuota,
                                    "tổng lượt"),
                            parseVoucherInt(
                                    txtVoucherPerCustomer,
                                    "lượt mỗi khách"),
                            chkVoucherAutoApply != null
                                    && chkVoucherAutoApply
                                    .isSelected(),
                            LocalDateTime.of(
                                    fromDate, fromTime),
                            LocalDateTime.of(
                                    untilDate, untilTime));
            if (!result.success()) {
                showAlert(
                        "Chưa thể lưu voucher",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            showToast(result.message());
            selectedVoucherCampaignId = result.targetId();
            loadVouchers();
            selectVoucherById(result.targetId());
        } catch (IllegalArgumentException exception) {
            showAlert(
                    "Dữ liệu voucher chưa đúng",
                    exception.getMessage(),
                    Alert.AlertType.WARNING);
        } catch (Exception exception) {
            showAlert(
                    "Không thể lưu voucher",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadVouchers() {
        if (voucherCampaignList == null) return;
        try {
            VoucherService.VoucherStats stats =
                    voucherService.loadStats();
            setLabelText(
                    lblVoucherActive,
                    formatInteger(stats.activeCampaigns()));
            setLabelText(
                    lblVoucherAvailable,
                    formatInteger(stats.availableWallets()));
            setLabelText(
                    lblVoucherUsedMonth,
                    formatInteger(stats.redemptionsThisMonth()));
            setLabelText(
                    lblVoucherSavingsMonth,
                    formatXu(
                            stats.savingsThisMonth()
                                    .doubleValue())
                            + " Xu");
            renderVoucherCampaigns();
            renderVoucherRedemptions();
        } catch (Exception exception) {
            exception.printStackTrace();
            voucherCampaignList.getChildren().setAll(
                    emptyLabel(
                            "Chưa tải được chiến dịch voucher: "
                                    + readableError(exception)));
        }
    }

    private void renderVoucherCampaigns() {
        if (voucherCampaignList == null) return;
        voucherCampaignList.getChildren().clear();
        try {
            List<VoucherService.Campaign> campaigns =
                    voucherService.loadCampaigns(
                            searchText(txtVoucherSearch),
                            cbVoucherStatus == null
                                    ? "Tất cả"
                                    : cbVoucherStatus.getValue());
            if (campaigns.isEmpty()) {
                voucherCampaignList.getChildren().add(
                        emptyLabel(
                                "Chưa có voucher phù hợp bộ lọc."));
                return;
            }
            for (VoucherService.Campaign campaign
                    : campaigns) {
                voucherCampaignList.getChildren().add(
                        createVoucherCampaignCard(campaign));
            }
        } catch (Exception exception) {
            voucherCampaignList.getChildren().add(
                    emptyLabel(readableError(exception)));
        }
    }

    private VBox createVoucherCampaignCard(
            VoucherService.Campaign campaign) {
        VBox card = new VBox(10);
        card.getStyleClass().add(
                "voucher-campaign-card");
        if (campaign.campaignId()
                == selectedVoucherCampaignId) {
            card.getStyleClass().add("selected");
        }

        Label code = new Label(campaign.code());
        code.getStyleClass().add("voucher-code-badge");
        Label title = new Label(campaign.voucherName());
        title.setWrapText(true);
        title.getStyleClass().add("dynamic-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox heading = new HBox(
                8, code, title, spacer,
                badge(
                        campaign.status(),
                        voucherStatusColor(
                                campaign.status())));
        heading.setAlignment(Pos.CENTER_LEFT);

        int left = Math.max(
                0,
                campaign.totalQuota()
                        - campaign.usedCount());
        Label terms = new Label(
                campaign.minimumRank()
                        + " trở lên  •  giảm "
                        + plainNumber(
                        campaign.discountPercent())
                        + "%, tối đa "
                        + plainNumber(
                        campaign.maxDiscountXu())
                        + " Xu  •  đơn từ "
                        + plainNumber(
                        campaign.minimumSpendXu())
                        + " Xu");
        terms.setWrapText(true);
        terms.getStyleClass().add("voucher-card-detail");

        Label progress = new Label(
                "Đã dùng " + formatInteger(
                        campaign.usedCount())
                        + "/" + formatInteger(
                        campaign.totalQuota())
                        + "  •  còn " + formatInteger(left)
                        + "  •  đã cấp "
                        + formatInteger(
                        campaign.issuedCount())
                        + " tài khoản");
        progress.getStyleClass().add("dynamic-copy");

        Label time = new Label(
                formatDateTime(campaign.validFrom())
                        + "  →  "
                        + formatDateTime(
                        campaign.validUntil()));
        time.getStyleClass().add("dynamic-copy");

        Button edit = new Button("Chỉnh sửa");
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(
                event -> selectVoucherCampaign(campaign));

        Button publish = new Button(
                VoucherService.ACTIVE.equals(
                        campaign.status())
                        ? "Đồng bộ khách mới"
                        : "Phát hành");
        publish.getStyleClass().add("success-button");
        publish.setOnAction(
                event -> publishVoucher(campaign));

        Button pause = new Button(
                VoucherService.PAUSED.equals(
                        campaign.status())
                        ? "Kết thúc" : "Tạm dừng");
        pause.getStyleClass().add("warning-button");
        pause.setOnAction(
                event -> changeVoucherStatus(
                        campaign,
                        VoucherService.PAUSED.equals(
                                campaign.status())
                                ? VoucherService.ENDED
                                : VoucherService.PAUSED));
        if (VoucherService.ENDED.equals(
                campaign.status())) {
            publish.setDisable(true);
            pause.setDisable(true);
        }

        HBox actions = new HBox(
                8, edit, publish, pause);
        actions.setAlignment(Pos.CENTER_RIGHT);
        card.getChildren().addAll(
                heading, terms, progress, time, actions);
        card.setOnMouseClicked(
                event -> selectVoucherCampaign(campaign));
        return card;
    }

    private void selectVoucherCampaign(
            VoucherService.Campaign campaign) {
        if (campaign == null) return;
        selectedVoucherCampaignId = campaign.campaignId();
        selectedVoucherCampaign = campaign;
        setFieldText(txtVoucherCode, campaign.code());
        setFieldText(txtVoucherName, campaign.voucherName());
        if (txtVoucherDescription != null) {
            txtVoucherDescription.setText(
                    safe(campaign.description(), ""));
        }
        if (cbVoucherRank != null) {
            cbVoucherRank.setValue(campaign.minimumRank());
        }
        setFieldText(
                txtVoucherPercent,
                plainNumber(campaign.discountPercent()));
        setFieldText(
                txtVoucherMaxXu,
                plainNumber(campaign.maxDiscountXu()));
        setFieldText(
                txtVoucherMinSpend,
                plainNumber(campaign.minimumSpendXu()));
        setFieldText(
                txtVoucherQuota,
                String.valueOf(campaign.totalQuota()));
        setFieldText(
                txtVoucherPerCustomer,
                String.valueOf(campaign.perCustomerLimit()));
        if (dpVoucherFrom != null) {
            dpVoucherFrom.setValue(
                    campaign.validFrom().toLocalDate());
        }
        if (dpVoucherUntil != null) {
            dpVoucherUntil.setValue(
                    campaign.validUntil().toLocalDate());
        }
        setFieldText(
                txtVoucherStartTime,
                campaign.validFrom().toLocalTime()
                        .format(timeFmt));
        setFieldText(
                txtVoucherEndTime,
                campaign.validUntil().toLocalTime()
                        .format(timeFmt));
        if (chkVoucherAutoApply != null) {
            chkVoucherAutoApply.setSelected(
                    campaign.autoApply());
        }
        if (lblVoucherFormState != null) {
            lblVoucherFormState.setText(
                    "Đang sửa " + campaign.code()
                            + " • " + campaign.status());
        }
        updateVoucherRankLimit();
        renderVoucherCampaigns();
    }

    private void selectVoucherById(int campaignId) {
        for (VoucherService.Campaign campaign
                : voucherService.loadCampaigns("", "Tất cả")) {
            if (campaign.campaignId() == campaignId) {
                selectVoucherCampaign(campaign);
                return;
            }
        }
    }

    private void publishVoucher(
            VoucherService.Campaign campaign) {
        Alert confirmation = new Alert(
                Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Phát hành voucher");
        confirmation.setHeaderText(
                "Phát hành " + campaign.code() + "?");
        confirmation.setContentText(
                "Voucher sẽ được cấp cho mọi tài khoản "
                        + campaign.minimumRank()
                        + " trở lên. Tài khoản đã được cấp "
                        + "sẽ không nhận trùng.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            VoucherService.ActionResult result =
                    voucherService.publishCampaign(
                            managerId(),
                            campaign.campaignId());
            if (result.success()) {
                showToast(result.message());
                loadVouchers();
            } else {
                showAlert(
                        "Chưa thể phát hành",
                        result.message(),
                        Alert.AlertType.WARNING);
            }
        } catch (Exception exception) {
            showAlert(
                    "Không thể phát hành voucher",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void changeVoucherStatus(
            VoucherService.Campaign campaign,
            String status) {
        try {
            VoucherService.ActionResult result =
                    voucherService.setCampaignStatus(
                            managerId(),
                            campaign.campaignId(),
                            status);
            if (result.success()) {
                showToast(result.message());
                loadVouchers();
            } else {
                showAlert(
                        "Chưa thể đổi trạng thái",
                        result.message(),
                        Alert.AlertType.WARNING);
            }
        } catch (Exception exception) {
            showAlert(
                    "Không thể đổi trạng thái",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void renderVoucherRedemptions() {
        if (voucherRedemptionList == null) return;
        voucherRedemptionList.getChildren().clear();
        List<VoucherService.Redemption> rows =
                voucherService.loadRecentRedemptions(12);
        if (rows.isEmpty()) {
            voucherRedemptionList.getChildren().add(
                    emptyLabel(
                            "Chưa có lượt sử dụng voucher."));
            return;
        }
        for (VoucherService.Redemption item : rows) {
            VBox body = new VBox(4);
            Label title = new Label(
                    item.voucherCode() + "  •  "
                            + item.customerName());
            title.getStyleClass().add("dynamic-title");
            Label meta = new Label(
                    item.customerRank() + "  •  "
                            + item.transactionType()
                            + "  •  "
                            + formatDateTime(
                            item.redeemedAt()));
            meta.getStyleClass().add("dynamic-copy");
            body.getChildren().addAll(title, meta);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label saving = new Label(
                    "−" + formatXu(
                            item.discountAmount()
                                    .doubleValue())
                            + " Xu");
            saving.getStyleClass().add(
                    "voucher-saving-value");
            HBox row = baseRow();
            row.getStyleClass().add(
                    "voucher-redemption-card");
            row.getChildren().addAll(
                    new Label("◇"), body, spacer, saving);
            voucherRedemptionList.getChildren().add(row);
        }
    }

    private void updateVoucherRankLimit() {
        String rank = cbVoucherRank == null
                || cbVoucherRank.getValue() == null
                ? RankService.BRONZE
                : cbVoucherRank.getValue();
        int percent = RankService.voucherMaxPercent(rank);
        int maxXu = RankService.voucherMaxXu(rank);
        int monthly = RankService.voucherMonthlyUses(rank);
        if (lblVoucherRankLimit != null) {
            lblVoucherRankLimit.setText(
                    rank + " • tối đa " + percent
                            + "% / "
                            + formatInteger(maxXu)
                            + " Xu / " + monthly
                            + " lượt mỗi tháng");
        }
    }

    private LocalTime parseVoucherTime(
            TextField field,
            String label) {
        try {
            return LocalTime.parse(
                    fieldText(field), timeFmt);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Sai " + label
                            + ". Hãy nhập theo dạng HH:mm.");
        }
    }

    private BigDecimal parseVoucherMoney(
            TextField field,
            String label) {
        try {
            return new BigDecimal(
                    fieldText(field)
                            .replace(" ", "")
                            .replace(",", ""));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Sai " + label + ".");
        }
    }

    private int parseVoucherInt(
            TextField field,
            String label) {
        try {
            return Integer.parseInt(
                    fieldText(field)
                            .replace(".", "")
                            .replace(",", "")
                            .replace(" ", ""));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Sai " + label + ".");
        }
    }

    private String voucherStatusColor(String status) {
        if (VoucherService.ACTIVE.equals(status)) {
            return "#10B981";
        }
        if (VoucherService.PAUSED.equals(status)) {
            return "#F59E0B";
        }
        if (VoucherService.ENDED.equals(status)) {
            return "#F43F5E";
        }
        return "#8B7CFF";
    }

    private String plainNumber(BigDecimal value) {
        return value == null
                ? "0"
                : value.stripTrailingZeros().toPlainString();
    }

    // =====================================================
    // REPORT
    // =====================================================

    @FXML public void handleLoadReport() {
        loadReports();
    }

    private void loadReports() {
        if (dpReportFrom == null || dpReportTo == null) return;
        LocalDate from = dpReportFrom.getValue() == null
                ? LocalDate.now().minusDays(7)
                : dpReportFrom.getValue();
        LocalDate to = dpReportTo.getValue() == null
                ? LocalDate.now() : dpReportTo.getValue();

        if (reportList != null) {
            reportList.getChildren().clear();
        }
        if (from.isAfter(to)) {
            showAlert(
                    "Khoảng ngày chưa hợp lệ",
                    "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.",
                    Alert.AlertType.WARNING);
            return;
        }

        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps =
                         conn.prepareStatement("""
                                 SELECT COUNT(*) cnt,
                                        COALESCE(SUM(total),0) rev
                                 FROM orders
                                 WHERE DATE(setTime) BETWEEN ? AND ?
                                   AND COALESCE(
                                     orderSource,'STORE')='STORE'
                                 """)) {
                bindDates(ps, from, to);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        setLabelText(
                                lblReportStoreOrders,
                                String.valueOf(
                                        rs.getInt("cnt")));
                        setLabelText(
                                lblReportStoreRevenue,
                                formatMoney(
                                        rs.getBigDecimal("rev")));
                    }
                }
            }
            try (PreparedStatement ps =
                         conn.prepareStatement("""
                                 SELECT COUNT(*) cnt,
                                   COALESCE(SUM(ABS(amount)),0) rev
                                 FROM transactionhistory
                                 WHERE DATE(transDate)
                                   BETWEEN ? AND ?
                                   AND COALESCE(
                                     channel,'WEB')='WEB'
                                   AND transType IN(
                                     'Thuê Sách','Mua Sách')
                                 """)) {
                bindDates(ps, from, to);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        setLabelText(
                                lblReportWebTransactions,
                                String.valueOf(
                                        rs.getInt("cnt")));
                        setLabelText(
                                lblReportWebRevenue,
                                formatXu(
                                        rs.getDouble("rev"))
                                        + " Xu");
                    }
                }
            }

            setLabelText(
                    lblReportTopupXu,
                    formatXu(queryDouble(
                            conn,
                            """
                            SELECT COALESCE(
                              SUM(ABS(amount)),0)
                            FROM transactionhistory
                            WHERE DATE(transDate)
                              BETWEEN ? AND ?
                              AND transType='Nạp Xu'
                              AND COALESCE(
                                status,'Thành công')
                                ='Thành công'
                            """,
                            from, to)) + " Xu");
            setLabelText(
                    lblReportVoucherSavings,
                    formatXu(queryDouble(
                            conn,
                            """
                            SELECT COALESCE(
                              SUM(discountAmountXu),0)
                            FROM voucher_redemption
                            WHERE DATE(redeemedAt)
                              BETWEEN ? AND ?
                            """,
                            from, to)) + " Xu");
            setLabelText(
                    lblReportUniqueCustomers,
                    formatInteger(
                            queryUniqueCustomers(
                                    conn, from, to)));

            long views;
            try {
                views = queryLong(
                        conn,
                        """
                        SELECT COUNT(*)
                        FROM bookviewhistory
                        WHERE DATE(viewedAt) BETWEEN ? AND ?
                        """,
                        from, to);
            } catch (SQLException ignored) {
                views = 0;
            }
            long conversions =
                    parseLongLabel(
                            lblReportWebTransactions);
            double conversion = views <= 0
                    ? 0
                    : Math.min(
                    100, conversions * 100.0 / views);
            setLabelText(
                    lblReportConversion,
                    String.format("%.1f%%", conversion));

            loadReportBreakdown(conn, from, to);
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Lỗi báo cáo",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadReportBreakdown(
            Connection conn,
            LocalDate from,
            LocalDate to) throws SQLException {
        if (reportList == null) return;

        reportList.getChildren().add(
                sectionTitle("Bức tranh kinh doanh"));
        reportList.getChildren().add(reportRow(
                "🏪", "Tại quầy",
                labelText(lblReportStoreOrders) + " đơn",
                labelText(lblReportStoreRevenue)));
        reportList.getChildren().add(reportRow(
                "🌐", "Mua / thuê E-Library",
                labelText(lblReportWebTransactions)
                        + " giao dịch sách",
                labelText(lblReportWebRevenue)));
        reportList.getChildren().add(reportRow(
                "◇", "Voucher",
                "Khách đã tiết kiệm trong khoảng chọn",
                labelText(lblReportVoucherSavings)));

        reportList.getChildren().add(
                sectionTitle("Nhịp hoạt động theo ngày"));
        String dailySql = """
                SELECT activityDay,
                       SUM(storeRevenue) storeRevenue,
                       SUM(webSpend) webSpend,
                       SUM(topupXu) topupXu
                FROM (
                  SELECT DATE(setTime) activityDay,
                         COALESCE(SUM(total),0) storeRevenue,
                         0 webSpend, 0 topupXu
                  FROM orders
                  WHERE DATE(setTime) BETWEEN ? AND ?
                    AND COALESCE(orderSource,'STORE')='STORE'
                  GROUP BY DATE(setTime)
                  UNION ALL
                  SELECT DATE(transDate), 0,
                         COALESCE(SUM(CASE
                           WHEN transType IN(
                             'Thuê Sách','Mua Sách')
                           THEN ABS(amount) ELSE 0 END),0),
                         COALESCE(SUM(CASE
                           WHEN transType='Nạp Xu'
                           THEN ABS(amount) ELSE 0 END),0)
                  FROM transactionhistory
                  WHERE DATE(transDate) BETWEEN ? AND ?
                  GROUP BY DATE(transDate)
                ) daily
                GROUP BY activityDay
                ORDER BY activityDay DESC
                LIMIT 31
                """;
        try (PreparedStatement ps =
                     conn.prepareStatement(dailySql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            ps.setDate(3, Date.valueOf(from));
            ps.setDate(4, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    reportList.getChildren().add(
                            reportRow(
                                    "▦",
                                    rs.getDate("activityDay")
                                            .toLocalDate()
                                            .format(
                                            DateTimeFormatter
                                                    .ofPattern(
                                                            "dd/MM/yyyy")),
                                    "Web "
                                            + formatXu(
                                            rs.getDouble(
                                                    "webSpend"))
                                            + " Xu  •  Nạp "
                                            + formatXu(
                                            rs.getDouble(
                                                    "topupXu"))
                                            + " Xu",
                                    formatMoney(
                                            rs.getBigDecimal(
                                                    "storeRevenue"))));
                }
                if (!has) {
                    reportList.getChildren().add(
                            emptyLabel(
                                    "Chưa có hoạt động trong khoảng này."));
                }
            }
        }

        reportList.getChildren().add(
                sectionTitle("Chi tiết giao dịch E-Library"));
        String sql = """
                SELECT transType, COUNT(*) cnt,
                       COALESCE(SUM(ABS(amount)),0) total
                FROM transactionhistory
                WHERE DATE(transDate) BETWEEN ? AND ?
                  AND COALESCE(channel,'WEB')='WEB'
                GROUP BY transType
                ORDER BY cnt DESC
                """;
        try (PreparedStatement ps =
                     conn.prepareStatement(sql)) {
            bindDates(ps, from, to);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    reportList.getChildren().add(reportRow(
                            transactionIcon(
                                    rs.getString("transType")),
                            safe(
                                    rs.getString("transType"),
                                    "Giao dịch"),
                            rs.getInt("cnt") + " lượt",
                            formatXu(
                                    rs.getDouble("total"))
                                    + " Xu"));
                }
                if (!has) {
                    reportList.getChildren().add(
                            emptyLabel(
                                    "Chưa có giao dịch web trong khoảng này."));
                }
            }
        }

        reportList.getChildren().add(
                sectionTitle("Hiệu suất Nhân viên tại quầy"));
        String staffSql =
                "SELECT e.employeeName, "
                        + "COUNT(o.orderID) orders, "
                        + "COALESCE(SUM(o.total),0) revenue "
                        + "FROM employee e LEFT JOIN orders o "
                        + "ON e.employeeID=o.employeeID "
                        + "AND DATE(o.setTime) BETWEEN ? AND ? "
                        + "WHERE " + staffRoleFilterSql() + " "
                        + "GROUP BY e.employeeID, e.employeeName "
                        + "ORDER BY revenue DESC LIMIT 10";
        try (PreparedStatement ps =
                     conn.prepareStatement(staffSql)) {
            bindDates(ps, from, to);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    reportList.getChildren().add(reportRow(
                            "👨‍💼",
                            rs.getString("employeeName"),
                            rs.getInt("orders")
                                    + " đơn quầy",
                            formatMoney(
                                    rs.getBigDecimal(
                                            "revenue"))));
                }
                if (!has) {
                    reportList.getChildren().add(
                            emptyLabel(
                                    "Chưa có dữ liệu Nhân viên."));
                }
            }
        }

        reportList.getChildren().add(
                sectionTitle("Cảnh báo vận hành"));
        long pending = queryLongNoDate(
                conn,
                "SELECT COUNT(*) FROM manager_approval "
                        + "WHERE status='Chờ duyệt'");
        long escalated = queryLongNoDate(
                conn,
                "SELECT COUNT(*) FROM supportrequest "
                        + "WHERE escalatedToManager=1 "
                        + "AND COALESCE(status,'Mới') "
                        + "NOT IN ('Đã xử lý','Đóng')");
        long lowStock = queryLongNoDate(
                conn,
                "SELECT COUNT(*) FROM book "
                        + "WHERE COALESCE(quantity,0)<10");
        reportList.getChildren().add(
                reportRow(
                        "!", "Việc cần chú ý",
                        pending + " yêu cầu duyệt  •  "
                                + escalated
                                + " ticket Manager",
                        lowStock + " sách tồn thấp"));
    }

    @FXML
    public void handleExportReportCsv() {
        LocalDate from = dpReportFrom == null
                ? null : dpReportFrom.getValue();
        LocalDate to = dpReportTo == null
                ? null : dpReportTo.getValue();
        if (from == null || to == null || from.isAfter(to)) {
            showAlert(
                    "Chưa thể xuất báo cáo",
                    "Hãy chọn khoảng ngày hợp lệ trước.",
                    Alert.AlertType.WARNING);
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Lưu báo cáo Manager");
        chooser.setInitialFileName(
                "CreativeBook_Manager_"
                        + from + "_" + to + ".csv");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "CSV UTF-8", "*.csv"));
        java.io.File file = chooser.showSaveDialog(
                mainViewStack == null
                        || mainViewStack.getScene() == null
                        ? null
                        : mainViewStack.getScene().getWindow());
        if (file == null) return;
        String csv = "\uFEFFChỉ số,Giá trị\n"
                + csvLine(
                "Khoảng báo cáo", from + " đến " + to)
                + csvLine(
                "Doanh thu quầy",
                labelText(lblReportStoreRevenue))
                + csvLine(
                "Giá trị mua/thuê E-Library",
                labelText(lblReportWebRevenue))
                + csvLine(
                "Xu đã nạp",
                labelText(lblReportTopupXu))
                + csvLine(
                "Xu khách tiết kiệm nhờ voucher",
                labelText(lblReportVoucherSavings))
                + csvLine(
                "Đơn quầy",
                labelText(lblReportStoreOrders))
                + csvLine(
                "Giao dịch sách web",
                labelText(lblReportWebTransactions))
                + csvLine(
                "Khách phát sinh giao dịch",
                labelText(lblReportUniqueCustomers))
                + csvLine(
                "Tỷ lệ chuyển đổi",
                labelText(lblReportConversion));
        try {
            Files.writeString(
                    file.toPath(),
                    csv,
                    StandardCharsets.UTF_8);
            showToast(
                    "Đã xuất báo cáo: " + file.getName());
        } catch (Exception exception) {
            showAlert(
                    "Không thể lưu báo cáo",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    // =====================================================
    // STAFF + TASKS
    // =====================================================

    private void loadEmployeeOptions() {
        if (cbTaskEmployee != null) cbTaskEmployee.getItems().clear();
        if (cbSupportAssignStaff != null) cbSupportAssignStaff.getItems().clear();
        if (cbScheduleEmployee != null) {
            cbScheduleEmployee.getItems().clear();
        }

        String sql = "SELECT employeeID, employeeName, role FROM employee e "
                + "WHERE COALESCE(e.status,'Đang làm việc')='Đang làm việc' AND " + staffRoleFilterSql()
                + " ORDER BY employeeName";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                EmployeeOption option = new EmployeeOption(rs.getInt("employeeID"), rs.getString("employeeName"), rs.getString("role"));
                if (cbTaskEmployee != null) cbTaskEmployee.getItems().add(option);
                if (cbSupportAssignStaff != null) cbSupportAssignStaff.getItems().add(option);
                if (cbScheduleEmployee != null) {
                    cbScheduleEmployee.getItems().add(option);
                }
            }
            if (cbTaskEmployee != null && !cbTaskEmployee.getItems().isEmpty()) cbTaskEmployee.setValue(cbTaskEmployee.getItems().get(0));
            if (cbSupportAssignStaff != null && !cbSupportAssignStaff.getItems().isEmpty()) cbSupportAssignStaff.setValue(cbSupportAssignStaff.getItems().get(0));
            if (cbScheduleEmployee != null
                    && !cbScheduleEmployee.getItems().isEmpty()) {
                cbScheduleEmployee.setValue(
                        cbScheduleEmployee.getItems().get(0));
                EmployeeOption first =
                        cbScheduleEmployee.getValue();
                selectedManagedEmployeeId = first.id;
                selectedManagedEmployeeName = first.name;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML public void handleSearchStaff() {
        loadStaff();
    }

    private void loadStaff() {
        if (staffList == null) return;
        staffList.getChildren().clear();
        try {
            List<StaffAttendanceService.StaffDailyStatus> staff =
                    attendanceService.loadStaffDailyStatuses(
                            searchText(txtStaffSearch));
            LocalDateTime now =
                    attendanceService.loadVietnamServerNow();
            for (StaffAttendanceService.StaffDailyStatus item
                    : staff) {
                staffList.getChildren().add(
                        createStaffCard(item, now));
            }
            if (staff.isEmpty()) {
                staffList.getChildren().add(
                        emptyLabel(
                                "Không tìm thấy Nhân viên."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            staffList.getChildren().add(
                    emptyLabel(
                            "Không tải được Nhân viên."));
        }
    }

    private HBox createStaffCard(
            StaffAttendanceService.StaffDailyStatus item,
            LocalDateTime now) {
        HBox row = baseRow();
        row.getStyleClass().add("staff-attendance-row");
        if (item.employeeId()
                == selectedManagedEmployeeId) {
            row.getStyleClass().add("selected");
        }

        Label icon = new Label("NV");
        icon.getStyleClass().add("staff-avatar-small");

        VBox body = new VBox(5);
        HBox.setHgrow(body, Priority.ALWAYS);
        Label title = new Label(
                "#" + item.employeeId()
                        + " • "
                        + safe(
                        item.employeeName(),
                        "Nhân viên"));
        title.getStyleClass().add("dynamic-title");
        Label sub = new Label(
                safe(item.role(), "staff")
                        + " • "
                        + safe(
                        item.phone(), "Chưa có SĐT")
                        + " • "
                        + safe(
                        item.employmentStatus(),
                        "Đang làm việc"));
        sub.getStyleClass().add("dynamic-copy");
        String shiftText = item.assignedShift() == null
                ? "Chưa được phân ca hôm nay"
                : safe(
                        item.assignedShift().shiftName(),
                        "Ca làm")
                        + " • "
                        + item.assignedShift()
                        .plannedStart().format(timeFmt)
                        + "–"
                        + item.assignedShift()
                        .plannedEnd().format(timeFmt);
        Label shift = new Label(shiftText);
        shift.getStyleClass().add("staff-shift-copy");
        body.getChildren().addAll(title, sub, shift);

        String state = attendanceState(item, now);
        Label stateBadge = new Label(state);
        stateBadge.getStyleClass().addAll(
                "status-chip",
                attendanceStateClass(state));

        VBox correctionBox = new VBox(4);
        correctionBox.setAlignment(Pos.CENTER_RIGHT);
        Label correction = new Label(
                item.pendingCorrections()
                        + " yêu cầu chỉnh");
        correction.getStyleClass().add(
                "staff-correction-count");
        Button manage = new Button("Quản lý ca");
        manage.getStyleClass().add(
                "ghost-button");
        manage.setOnAction(event ->
                selectManagedEmployee(item));
        correctionBox.getChildren().addAll(
                correction, manage);

        row.getChildren().addAll(
                icon, body, stateBadge, correctionBox);
        row.setOnMouseClicked(event ->
                selectManagedEmployee(item));
        return row;
    }

    private void selectEmployeeInCombo(int employeeId) {
        if (cbTaskEmployee == null) return;
        for (EmployeeOption e : cbTaskEmployee.getItems()) {
            if (e.id == employeeId) {
                cbTaskEmployee.setValue(e);
                return;
            }
        }
    }

    private String attendanceState(
            StaffAttendanceService.StaffDailyStatus item,
            LocalDateTime now) {
        if (item.attendance() != null
                && item.attendance().isOpen()) {
            return "ĐANG TRONG CA";
        }
        if (item.attendance() != null) {
            if ("Đi muộn".equalsIgnoreCase(
                    item.attendance().checkInStatus())) {
                return "ĐI MUỘN";
            }
            return "ĐÃ HOÀN THÀNH";
        }
        if (item.assignedShift() == null) {
            return "CHƯA PHÂN CA";
        }
        if (now.isAfter(
                item.assignedShift().plannedStart()
                        .plusMinutes(
                                item.assignedShift()
                                    .graceMinutes()))) {
            return "CHƯA CHẤM CÔNG";
        }
        return "CHỜ VÀO CA";
    }

    private String attendanceStateClass(String state) {
        String normalized = state == null
                ? "" : state.toLowerCase();
        if (normalized.contains("đang")) {
            return "status-success";
        }
        if (normalized.contains("muộn")
                || normalized.contains("chưa chấm")) {
            return "status-danger";
        }
        if (normalized.contains("chờ")) {
            return "status-warning";
        }
        if (normalized.contains("hoàn thành")) {
            return "status-violet";
        }
        return "status-neutral";
    }

    private void selectManagedEmployee(
            StaffAttendanceService.StaffDailyStatus item) {
        selectedManagedEmployeeId = item.employeeId();
        selectedManagedEmployeeName = safe(
                item.employeeName(), "Nhân viên");
        selectEmployeeInCombo(item.employeeId());
        selectScheduleEmployeeInCombo(item.employeeId());
        loadSelectedStaffAttendance();
        loadStaff();
        showToast(
                "Đang quản lý ca của "
                        + selectedManagedEmployeeName);
    }

    private void selectScheduleEmployeeInCombo(
            int employeeId) {
        if (cbScheduleEmployee == null) return;
        for (EmployeeOption option
                : cbScheduleEmployee.getItems()) {
            if (option.id == employeeId) {
                updatingScheduleSelection = true;
                try {
                    cbScheduleEmployee.setValue(option);
                } finally {
                    updatingScheduleSelection = false;
                }
                return;
            }
        }
    }

    @FXML public void handleScheduleEmployeeChanged() {
        if (updatingScheduleSelection) {
            return;
        }
        EmployeeOption option = cbScheduleEmployee == null
                ? null : cbScheduleEmployee.getValue();
        if (option == null) return;
        selectedManagedEmployeeId = option.id;
        selectedManagedEmployeeName = option.name;
        selectEmployeeInCombo(option.id);
        resetShiftForm(false);
        loadSelectedStaffAttendance();
        loadStaff();
    }

    private void loadSelectedStaffAttendance() {
        if (selectedManagedEmployeeId <= 0
                && cbScheduleEmployee != null
                && cbScheduleEmployee.getValue() != null) {
            selectedManagedEmployeeId =
                    cbScheduleEmployee.getValue().id;
            selectedManagedEmployeeName =
                    cbScheduleEmployee.getValue().name;
        }
        if (selectedManagedEmployeeId <= 0) {
            if (lblSelectedStaff != null) {
                lblSelectedStaff.setText(
                        "Chưa chọn Nhân viên");
            }
            return;
        }

        if (lblSelectedStaff != null) {
            lblSelectedStaff.setText(
                    selectedManagedEmployeeName);
        }
        if (lblSelectedStaffMeta != null) {
            lblSelectedStaffMeta.setText(
                    "Mã Nhân viên #"
                            + selectedManagedEmployeeId
                            + " • lịch và công cá nhân");
        }
        try {
            renderStaffScheduleWeek(
                    attendanceService
                            .loadEmployeeWeekForManager(
                                    selectedManagedEmployeeId,
                                    attendanceNow()
                                            .toLocalDate()));
            renderStaffAttendanceHistory(
                    attendanceService.loadHistory(
                            selectedManagedEmployeeId, 20));
            loadStaffCorrections();
        } catch (Exception exception) {
            exception.printStackTrace();
            if (staffAttendanceHistoryList != null) {
                staffAttendanceHistoryList
                        .getChildren().setAll(
                        emptyLabel(
                                "Không tải được lịch sử công."));
            }
        }
    }

    private void renderStaffScheduleWeek(
            List<StaffAttendanceService.ScheduleDay> days) {
        if (staffScheduleWeekContainer == null) return;
        staffScheduleWeekContainer.getChildren().clear();
        if (days == null || days.isEmpty()) {
            staffScheduleWeekContainer.getChildren().add(
                    emptyLabel("Chưa có lịch."));
            return;
        }
        LocalDate today = attendanceNow().toLocalDate();
        for (StaffAttendanceService.ScheduleDay day : days) {
            VBox card = new VBox(6);
            card.getStyleClass().add(
                    "manager-shift-day");
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            if (day.date().equals(today)) {
                card.getStyleClass().add("today");
            }
            if (day.attendance() != null) {
                card.getStyleClass().add("attended");
            }

            Label date = new Label(
                    shortWeekday(day.date()));
            date.getStyleClass().add("shift-day-name");
            Label name = new Label(
                    day.shift() == null
                            ? "Chưa phân ca"
                            : safe(
                            day.shift().shiftName(),
                            "Ca làm"));
            name.setWrapText(true);
            name.getStyleClass().add("shift-day-title");
            Label time = new Label(
                    day.shift() == null
                            ? "—"
                            : day.shift().plannedStart()
                            .format(timeFmt)
                            + "–"
                            + day.shift().plannedEnd()
                            .format(timeFmt));
            time.getStyleClass().add("shift-day-time");
            String workText = day.attendance() == null
                    ? (day.shift() == null
                    ? "Trống" : "Chờ chấm")
                    : (day.attendance().isOpen()
                    ? "Đang làm"
                    : formatMinutes(
                            day.attendance()
                                    .workMinutes()));
            Label work = new Label(workText);
            work.getStyleClass().add("shift-day-state");
            card.getChildren().addAll(
                    date, name, time, work);

            if (day.shift() != null) {
                Button edit = new Button("Sửa ca");
                edit.getStyleClass().add(
                        "tiny-button");
                edit.setDisable(day.attendance() != null);
                edit.setOnAction(event ->
                        selectShiftForEdit(day.shift()));
                card.getChildren().add(edit);
            }
            staffScheduleWeekContainer.getChildren()
                    .add(card);
        }
    }

    private void selectShiftForEdit(
            StaffAttendanceService.ShiftInfo shift) {
        if (shift == null) return;
        selectedShiftId = shift.shiftId();
        if (dpShiftDate != null) {
            dpShiftDate.setValue(shift.shiftDate());
        }
        if (txtShiftName != null) {
            txtShiftName.setText(
                    safe(shift.shiftName(), "Ca làm"));
        }
        if (txtShiftStart != null) {
            txtShiftStart.setText(
                    shift.plannedStart().format(timeFmt));
        }
        if (txtShiftEnd != null) {
            txtShiftEnd.setText(
                    shift.plannedEnd().format(timeFmt));
        }
        if (txtShiftGrace != null) {
            txtShiftGrace.setText(
                    String.valueOf(shift.graceMinutes()));
        }
        if (btnCancelShift != null) {
            btnCancelShift.setDisable(false);
        }
        showToast(
                "Đang sửa ca #" + shift.shiftId());
    }

    private void renderStaffAttendanceHistory(
            List<StaffAttendanceService.AttendanceEntry> entries) {
        if (staffAttendanceHistoryList == null) return;
        staffAttendanceHistoryList.getChildren().clear();
        if (entries == null || entries.isEmpty()) {
            staffAttendanceHistoryList.getChildren().add(
                    emptyLabel(
                            "Nhân viên chưa có bản ghi công."));
            return;
        }
        for (StaffAttendanceService.AttendanceEntry entry
                : entries) {
            HBox card = new HBox(11);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add(
                    "attendance-history-row");
            Label icon = new Label(
                    entry.integrityValid() ? "✓" : "!");
            icon.getStyleClass().add(
                    entry.integrityValid()
                            ? "history-valid-icon"
                            : "history-warning-icon");

            VBox details = new VBox(3);
            HBox.setHgrow(details, Priority.ALWAYS);
            Label title = new Label(
                    entry.attendanceDate().format(
                            DateTimeFormatter.ofPattern(
                                    "dd/MM/yyyy")));
            title.getStyleClass().add("dynamic-title");
            String out = entry.checkOutAt() == null
                    ? "Đang trong ca"
                    : entry.checkOutAt().format(timeFmt);
            Label meta = new Label(
                    "Vào "
                            + entry.checkInAt().format(timeFmt)
                            + "  →  Ra " + out
                            + " • "
                            + safe(
                            entry.checkInStatus(),
                            "Đã ghi nhận"));
            meta.getStyleClass().add("dynamic-copy");
            details.getChildren().addAll(title, meta);

            Label work = new Label(
                    entry.isOpen()
                            ? "ĐANG CHẠY"
                            : formatMinutes(
                                    entry.workMinutes()));
            work.getStyleClass().add(
                    "history-work-value");
            card.getChildren().addAll(
                    icon, details, work);
            staffAttendanceHistoryList
                    .getChildren().add(card);
        }
    }

    @FXML public void handleSaveShift() {
        EmployeeOption employee = cbScheduleEmployee == null
                ? null : cbScheduleEmployee.getValue();
        if (employee == null) {
            showAlert(
                    "Thiếu Nhân viên",
                    "Hãy chọn Nhân viên cần phân ca.",
                    Alert.AlertType.WARNING);
            return;
        }
        try {
            LocalDate date = dpShiftDate.getValue();
            LocalTime start = LocalTime.parse(
                    txtShiftStart.getText().trim(),
                    timeFmt);
            LocalTime end = LocalTime.parse(
                    txtShiftEnd.getText().trim(),
                    timeFmt);
            LocalDateTime plannedStart =
                    LocalDateTime.of(date, start);
            LocalDateTime plannedEnd =
                    LocalDateTime.of(date, end);
            if (!plannedEnd.isAfter(plannedStart)) {
                plannedEnd = plannedEnd.plusDays(1);
            }
            int grace = parseBoundedInt(
                    txtShiftGrace == null
                            ? "10"
                            : txtShiftGrace.getText(),
                    0, 120, "Số phút cho phép trễ");
            StaffAttendanceService.ManagerActionResult result =
                    attendanceService.saveShift(
                            managerId(),
                            selectedShiftId,
                            employee.id,
                            txtShiftName == null
                                    ? "Ca làm"
                                    : txtShiftName.getText(),
                            plannedStart,
                            plannedEnd,
                            grace,
                            txtShiftNote == null
                                    ? ""
                                    : txtShiftNote.getText());
            if (!result.success()) {
                showAlert(
                        "Chưa lưu được ca",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            logAction(
                    selectedShiftId > 0
                            ? "CAP_NHAT_CA"
                            : "PHAN_CA",
                    "staff_shift_schedule",
                    (int) result.targetId(),
                    result.message());
            selectedManagedEmployeeId = employee.id;
            selectedManagedEmployeeName = employee.name;
            resetShiftForm(true);
            loadStaff();
            loadSelectedStaffAttendance();
            loadOverview();
            showReceipt(
                    "Đã lưu ca làm",
                    employee.name,
                    plannedStart.format(
                            DateTimeFormatter.ofPattern(
                                    "dd/MM HH:mm"))
                            + " → "
                            + plannedEnd.format(
                            DateTimeFormatter.ofPattern(
                                    "dd/MM HH:mm")),
                    "GIỜ MÁY CHỦ");
        } catch (DateTimeParseException exception) {
            showAlert(
                    "Sai định dạng giờ",
                    "Hãy nhập giờ theo mẫu HH:mm, "
                            + "ví dụ 08:00 hoặc 17:30.",
                    Alert.AlertType.WARNING);
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không lưu được ca",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleCancelShift() {
        if (selectedShiftId <= 0
                || selectedManagedEmployeeId <= 0) {
            showAlert(
                    "Chưa chọn ca",
                    "Chọn một ca chưa phát sinh chấm công "
                            + "trước khi hủy.",
                    Alert.AlertType.WARNING);
            return;
        }
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Hủy ca làm");
        confirmation.setHeaderText(
                "Xác nhận hủy ca #"
                        + selectedShiftId + "?");
        confirmation.setContentText(
                "Ca đã có chấm công sẽ không thể hủy.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            StaffAttendanceService.ManagerActionResult result =
                    attendanceService.cancelShift(
                            managerId(),
                            selectedManagedEmployeeId,
                            selectedShiftId,
                            txtShiftNote == null
                                    ? ""
                                    : txtShiftNote.getText());
            if (!result.success()) {
                showAlert(
                        "Không thể hủy ca",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            logAction(
                    "HUY_CA",
                    "staff_shift_schedule",
                    (int) selectedShiftId,
                    result.message());
            resetShiftForm(true);
            loadStaff();
            loadSelectedStaffAttendance();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể hủy ca",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleResetShiftForm() {
        resetShiftForm(true);
    }

    private void resetShiftForm(boolean keepEmployee) {
        selectedShiftId = -1;
        if (!keepEmployee && cbScheduleEmployee != null
                && cbScheduleEmployee.getValue() != null) {
            selectedManagedEmployeeId =
                    cbScheduleEmployee.getValue().id;
            selectedManagedEmployeeName =
                    cbScheduleEmployee.getValue().name;
        }
        if (dpShiftDate != null) {
            dpShiftDate.setValue(
                    attendanceNow().toLocalDate());
        }
        if (txtShiftName != null) {
            txtShiftName.setText("Ca làm");
        }
        if (txtShiftStart != null) {
            txtShiftStart.setText("08:00");
        }
        if (txtShiftEnd != null) {
            txtShiftEnd.setText("17:00");
        }
        if (txtShiftGrace != null) {
            txtShiftGrace.setText("10");
        }
        if (txtShiftNote != null) {
            txtShiftNote.clear();
        }
        if (btnCancelShift != null) {
            btnCancelShift.setDisable(true);
        }
    }

    private void loadAttendancePolicy() {
        try {
            StaffAttendanceService.Policy policy =
                    attendanceService.loadManagerPolicy();
            if (chkRequireAssignedShift != null) {
                chkRequireAssignedShift.setSelected(
                        policy.requireAssignedShift());
            }
            if (txtPolicyEarly != null) {
                txtPolicyEarly.setText(
                        String.valueOf(
                                policy.allowedEarlyMinutes()));
            }
            if (txtPolicyGrace != null) {
                txtPolicyGrace.setText(
                        String.valueOf(
                                policy.defaultGraceMinutes()));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    @FXML public void handleSaveAttendancePolicy() {
        try {
            int early = parseBoundedInt(
                    txtPolicyEarly == null
                            ? "30"
                            : txtPolicyEarly.getText(),
                    0, 180, "Số phút được vào sớm");
            int grace = parseBoundedInt(
                    txtPolicyGrace == null
                            ? "10"
                            : txtPolicyGrace.getText(),
                    0, 120, "Số phút cho phép trễ");
            boolean required =
                    chkRequireAssignedShift != null
                            && chkRequireAssignedShift
                            .isSelected();
            StaffAttendanceService.ManagerActionResult result =
                    attendanceService.updatePolicy(
                            managerId(), required,
                            early, grace);
            logAction(
                    "CAP_NHAT_CHINH_SACH_CHAM_CONG",
                    "attendance_policy",
                    1,
                    result.message());
            loadAttendancePolicy();
            loadStaff();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không lưu được chính sách",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleFilterCorrections() {
        loadStaffCorrections();
    }

    private void loadStaffCorrections() {
        if (staffCorrectionList == null) return;
        staffCorrectionList.getChildren().clear();
        String filter = cbCorrectionStatus == null
                || cbCorrectionStatus.getValue() == null
                || "Tất cả".equals(
                cbCorrectionStatus.getValue())
                ? ""
                : cbCorrectionStatus.getValue();
        try {
            List<StaffAttendanceService.ManagerCorrection>
                    corrections =
                    attendanceService.loadManagerCorrections(
                            filter, 60);
            for (StaffAttendanceService.ManagerCorrection item
                    : corrections) {
                staffCorrectionList.getChildren().add(
                        createCorrectionCard(item));
            }
            if (corrections.isEmpty()) {
                staffCorrectionList.getChildren().add(
                        emptyLabel(
                                "Không có yêu cầu chỉnh công "
                                        + "phù hợp."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            staffCorrectionList.getChildren().add(
                    emptyLabel(
                            "Không tải được yêu cầu chỉnh công."));
        }
    }

    private VBox createCorrectionCard(
            StaffAttendanceService.ManagerCorrection item) {
        VBox card = new VBox(8);
        card.getStyleClass().add(
                "manager-correction-card");
        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(
                "#" + item.requestId()
                        + " • "
                        + safe(
                        item.employeeName(),
                        "Nhân viên"));
        title.getStyleClass().add("dynamic-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label status = new Label(
                safe(
                        item.status(),
                        "Chờ Manager duyệt"));
        status.getStyleClass().addAll(
                "status-chip",
                "Chờ Manager duyệt".equalsIgnoreCase(
                        item.status())
                        ? "status-warning"
                        : ("Đã duyệt".equalsIgnoreCase(
                        item.status())
                        ? "status-success"
                        : "status-danger"));
        header.getChildren().addAll(
                title, spacer, status);

        Label oldValue = new Label(
                "Gốc: "
                        + formatAttendanceDateTime(
                        item.originalCheckIn())
                        + " → "
                        + formatAttendanceDateTime(
                        item.originalCheckOut()));
        oldValue.getStyleClass().add("dynamic-copy");
        Label newValue = new Label(
                "Đề nghị: "
                        + formatAttendanceDateTime(
                        item.requestedCheckIn())
                        + " → "
                        + formatAttendanceDateTime(
                        item.requestedCheckOut()));
        newValue.getStyleClass().add(
                "correction-proposed");
        Label reason = new Label(
                "Lý do: "
                        + safe(item.reason(), "—"));
        reason.setWrapText(true);
        reason.getStyleClass().add("dynamic-copy");
        card.getChildren().addAll(
                header, oldValue, newValue, reason);

        if ("Chờ Manager duyệt".equalsIgnoreCase(
                item.status())) {
            HBox actions = new HBox(8);
            Button approve = new Button("Duyệt");
            approve.getStyleClass().add("success-button");
            approve.setOnAction(event ->
                    decideAttendanceCorrection(
                            item, true));
            Button reject = new Button("Từ chối");
            reject.getStyleClass().add("danger-button");
            reject.setOnAction(event ->
                    decideAttendanceCorrection(
                            item, false));
            actions.getChildren().addAll(approve, reject);
            card.getChildren().add(actions);
        } else if (item.managerNote() != null
                && !item.managerNote().isBlank()) {
            Label note = new Label(
                    "Manager: " + item.managerNote());
            note.setWrapText(true);
            note.getStyleClass().add(
                    "manager-note-copy");
            card.getChildren().add(note);
        }
        return card;
    }

    private void decideAttendanceCorrection(
            StaffAttendanceService.ManagerCorrection item,
            boolean approve) {
        String note = txtAttendanceManagerNote == null
                ? ""
                : txtAttendanceManagerNote.getText().trim();
        if (note.length() < 5) {
            showAlert(
                    "Thiếu ghi chú",
                    "Manager phải nhập ghi chú tối thiểu "
                            + "5 ký tự trước khi xử lý.",
                    Alert.AlertType.WARNING);
            if (txtAttendanceManagerNote != null) {
                txtAttendanceManagerNote.requestFocus();
            }
            return;
        }
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle(
                approve
                        ? "Duyệt chỉnh công"
                        : "Từ chối chỉnh công");
        confirmation.setHeaderText(
                (approve ? "Duyệt" : "Từ chối")
                        + " yêu cầu #"
                        + item.requestId()
                        + " của "
                        + item.employeeName()
                        + "?");
        confirmation.setContentText(
                approve
                        ? "Bản ghi công sẽ được cập nhật và "
                        + "tạo lại mã toàn vẹn."
                        : "Bản ghi công gốc sẽ được giữ nguyên.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            StaffAttendanceService.ManagerActionResult result =
                    attendanceService.decideCorrection(
                            managerId(),
                            item.requestId(),
                            approve,
                            note);
            if (!result.success()) {
                showAlert(
                        "Chưa xử lý được",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            logAction(
                    approve
                            ? "DUYET_CHINH_CONG"
                            : "TU_CHOI_CHINH_CONG",
                    "attendance_adjustment_request",
                    (int) item.requestId(),
                    note);
            if (txtAttendanceManagerNote != null) {
                txtAttendanceManagerNote.clear();
            }
            loadStaff();
            loadSelectedStaffAttendance();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không xử lý được yêu cầu",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private String formatAttendanceDateTime(
            LocalDateTime value) {
        return value == null
                ? "Giữ nguyên"
                : value.format(dateFmt);
    }

    private String formatMinutes(int minutes) {
        int safeMinutes = Math.max(0, minutes);
        int hours = safeMinutes / 60;
        int remaining = safeMinutes % 60;
        if (hours == 0) return remaining + " phút";
        if (remaining == 0) return hours + " giờ";
        return hours + " giờ " + remaining + " phút";
    }

    private int parseBoundedInt(
            String raw,
            int min,
            int max,
            String fieldName) {
        try {
            int value = Integer.parseInt(
                    raw == null ? "" : raw.trim());
            if (value < min || value > max) {
                throw new IllegalArgumentException(
                        fieldName + " phải từ "
                                + min + " đến " + max + ".");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    fieldName + " phải là số nguyên.");
        }
    }

    @FXML public void handleCreateTask() {
        EmployeeOption employee = cbTaskEmployee == null ? null : cbTaskEmployee.getValue();
        String title = txtTaskTitle == null ? "" : txtTaskTitle.getText().trim();
        String details = txtTaskDetails == null ? "" : txtTaskDetails.getText().trim();
        String priority = cbTaskPriority == null || cbTaskPriority.getValue() == null ? "Bình thường" : cbTaskPriority.getValue();

        if (employee == null) {
            showAlert("Thiếu nhân viên", "Chọn nhân viên cần giao việc.", Alert.AlertType.WARNING);
            return;
        }
        if (title.isBlank()) {
            showAlert("Thiếu tiêu đề", "Nhập tiêu đề công việc.", Alert.AlertType.WARNING);
            return;
        }

        String sql = "INSERT INTO staff_task(title, details, assignedToEmployeeID, assignedByManagerID, priority, status) VALUES(?, ?, ?, ?, ?, 'Mới')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, details);
            ps.setInt(3, employee.id);
            ps.setInt(4, managerId());
            ps.setString(5, priority);
            ps.executeUpdate();

            int taskId = -1;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) taskId = keys.getInt(1);
            }
            logAction("GIAO_VIEC", "staff_task", taskId, "Giao việc cho " + employee.name + ": " + title);
            txtTaskTitle.clear();
            txtTaskDetails.clear();
            showReceipt("Đã giao việc", "Task #" + taskId + " đã được tạo", priority, "TASK");
            loadStaff();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi giao việc", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    // =====================================================
    // APPROVALS
    // =====================================================

    @FXML public void handleSearchApproval() {
        loadApprovals();
    }

    private void loadApprovals() {
        if (approvalList == null) return;
        approvalList.getChildren().clear();
        String status = cbApprovalStatus == null
                || cbApprovalStatus.getValue() == null
                ? "Chờ duyệt"
                : cbApprovalStatus.getValue();
        try {
            ManagerOperationsService.ApprovalStats stats =
                    managerOperationsService.loadApprovalStats();
            if (lblApprovalPending != null) {
                lblApprovalPending.setText(
                        String.valueOf(stats.pending()));
            }
            if (lblApprovalApprovedToday != null) {
                lblApprovalApprovedToday.setText(
                        String.valueOf(
                                stats.approvedToday()));
            }
            if (lblApprovalRejectedToday != null) {
                lblApprovalRejectedToday.setText(
                        String.valueOf(
                                stats.rejectedToday()));
            }

            List<ManagerOperationsService.ApprovalItem> items =
                    managerOperationsService.loadApprovals(
                            status,
                            searchText(txtApprovalSearch));
            for (ManagerOperationsService.ApprovalItem item
                    : items) {
                approvalList.getChildren().add(
                        createApprovalCard(item));
                if (selectedApprovalId
                        == item.approvalId()) {
                    selectedApproval = item;
                    renderSelectedApproval();
                }
            }
            if (items.isEmpty()) {
                approvalList.getChildren().add(
                        emptyLabel(
                                "Không có yêu cầu duyệt phù hợp."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            approvalList.getChildren().add(
                    emptyLabel(
                            "Không tải được trung tâm duyệt."));
        }
    }

    private HBox createApprovalCard(
            ManagerOperationsService.ApprovalItem item) {
        HBox row = baseRow();
        row.getStyleClass().add("approval-record-card");
        if (item.approvalId() == selectedApprovalId) {
            row.getStyleClass().add("selected");
        }

        Label icon = new Label(
                "supportrequest".equalsIgnoreCase(
                        item.sourceTable())
                        ? "MC" : "✓");
        icon.getStyleClass().add("approval-record-icon");

        VBox body = new VBox(5);
        HBox.setHgrow(body, Priority.ALWAYS);
        String owner = safe(
                item.customerName(),
                safe(item.employeeName(), "Nghiệp vụ nội bộ"));
        Label title = new Label(
                "#" + item.approvalId()
                        + " • "
                        + safe(
                        item.requestType(),
                        "Yêu cầu")
                        + " • " + owner);
        title.getStyleClass().add("dynamic-title");
        Label sub = new Label(
                safe(item.title(), "Yêu cầu xử lý")
                        + " • "
                        + formatDateTime(
                        item.createdAt()));
        sub.setWrapText(true);
        sub.getStyleClass().add("dynamic-copy");
        Label detail = new Label(
                safe(item.details(), "Chưa có mô tả."));
        detail.setWrapText(true);
        detail.setMaxHeight(44);
        detail.getStyleClass().add(
                "approval-card-detail");
        HBox badges = new HBox(
                7,
                badge(
                        safe(item.status(), "Chờ duyệt"),
                        statusColor(item.status())),
                badge(
                        approvalSourceLabel(item),
                        "#7C6CF5"));
        if (item.amount() != null
                && item.amount().signum() > 0) {
            badges.getChildren().add(
                    badge(
                            formatMoney(item.amount()),
                            "#10B981"));
        }
        body.getChildren().addAll(
                title, sub, detail, badges);

        Button open = new Button(
                item.approvalId() == selectedApprovalId
                        ? "Đang xem" : "Mở hồ sơ");
        open.getStyleClass().add(
                item.approvalId() == selectedApprovalId
                        ? "primary-button"
                        : "ghost-button");
        open.setOnAction(event ->
                selectApproval(item));
        row.getChildren().addAll(icon, body, open);
        row.setOnMouseClicked(event ->
                selectApproval(item));
        return row;
    }

    private String approvalSourceLabel(
            ManagerOperationsService.ApprovalItem item) {
        if ("supportrequest".equalsIgnoreCase(
                item.sourceTable())) {
            return "MANAGER CARE";
        }
        if (item.sourceTable() == null
                || item.sourceTable().isBlank()) {
            return "NỘI BỘ";
        }
        return item.sourceTable().toUpperCase();
    }

    private void selectApproval(
            ManagerOperationsService.ApprovalItem item) {
        selectedApproval = item;
        selectedApprovalId = item.approvalId();
        if (txtManagerNote != null) {
            txtManagerNote.clear();
        }
        renderSelectedApproval();
        loadApprovals();
        if (txtManagerNote != null
                && "Chờ duyệt".equalsIgnoreCase(
                item.status())) {
            txtManagerNote.requestFocus();
        }
    }

    private void renderSelectedApproval() {
        if (selectedApproval == null) {
            if (lblSelectedApproval != null) {
                lblSelectedApproval.setText(
                        "Chưa chọn hồ sơ");
            }
            if (lblSelectedApprovalMeta != null) {
                lblSelectedApprovalMeta.setText(
                        "Chọn một yêu cầu bên trái để kiểm tra.");
            }
            if (lblSelectedApprovalSource != null) {
                lblSelectedApprovalSource.setText("—");
            }
            if (lblSelectedApprovalDetails != null) {
                lblSelectedApprovalDetails.setText(
                        "Nội dung hồ sơ sẽ hiển thị tại đây.");
            }
            return;
        }
        if (lblSelectedApproval != null) {
            lblSelectedApproval.setText(
                    "Hồ sơ #"
                            + selectedApproval.approvalId());
        }
        if (lblSelectedApprovalMeta != null) {
            lblSelectedApprovalMeta.setText(
                    safe(selectedApproval.requestType(), "Yêu cầu")
                            + " • "
                            + safe(
                            selectedApproval.status(),
                            "Chờ duyệt"));
        }
        if (lblSelectedApprovalSource != null) {
            String source = approvalSourceLabel(
                    selectedApproval);
            String owner = safe(
                    selectedApproval.customerName(),
                    safe(
                    selectedApproval.employeeName(),
                    "Nội bộ"));
            lblSelectedApprovalSource.setText(
                    source + "  •  " + owner
                            + "  •  "
                            + formatDateTime(
                            selectedApproval.createdAt()));
        }
        if (lblSelectedApprovalDetails != null) {
            lblSelectedApprovalDetails.setText(
                    safe(
                    selectedApproval.title(),
                    "Yêu cầu xử lý")
                            + "\n\n"
                            + safe(
                            selectedApproval.details(),
                            "Chưa có mô tả chi tiết.")
                            + (selectedApproval.managerNote()
                            == null
                            || selectedApproval.managerNote()
                            .isBlank()
                            ? ""
                            : "\n\nGhi chú đã lưu: "
                            + selectedApproval.managerNote()));
        }
    }

    @FXML public void handleApproveSelectedApproval() {
        decideSelectedApproval(true);
    }

    @FXML public void handleRejectSelectedApproval() {
        decideSelectedApproval(false);
    }

    private void decideSelectedApproval(boolean approve) {
        if (selectedApproval == null
                || selectedApprovalId <= 0) {
            showAlert(
                    "Chưa chọn hồ sơ",
                    "Chọn yêu cầu cần xử lý trước.",
                    Alert.AlertType.WARNING);
            return;
        }
        if (!"Chờ duyệt".equalsIgnoreCase(
                selectedApproval.status())) {
            showToast(
                    "Hồ sơ này đã được xử lý.");
            return;
        }
        String note = txtManagerNote == null
                ? "" : txtManagerNote.getText().trim();
        if (note.length() < 5) {
            showAlert(
                    "Thiếu căn cứ",
                    "Manager cần nhập căn cứ duyệt hoặc "
                            + "lý do từ chối tối thiểu 5 ký tự.",
                    Alert.AlertType.WARNING);
            if (txtManagerNote != null) {
                txtManagerNote.requestFocus();
            }
            return;
        }
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle(
                approve
                        ? "Duyệt hồ sơ"
                        : "Từ chối hồ sơ");
        confirmation.setHeaderText(
                (approve ? "Duyệt" : "Từ chối")
                        + " yêu cầu #"
                        + selectedApprovalId + "?");
        confirmation.setContentText(
                approve
                        ? "Luồng nghiệp vụ nguồn sẽ được mở "
                        + "và ghi nhật ký Manager."
                        : "Yêu cầu sẽ được trả về đúng bộ phận "
                        + "kèm lý do.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService.decideApproval(
                            managerId(),
                            selectedApprovalId,
                            approve,
                            sessionName(),
                            note);
            if (!result.success()) {
                showAlert(
                        "Chưa xử lý được",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            int handledId = selectedApprovalId;
            selectedApproval = null;
            selectedApprovalId = -1;
            if (txtManagerNote != null) {
                txtManagerNote.clear();
            }
            renderSelectedApproval();
            loadApprovals();
            loadSupportTickets();
            loadOverview();
            showReceipt(
                    approve ? "Đã duyệt" : "Đã từ chối",
                    "Hồ sơ #" + handledId,
                    "ĐÃ GHI NHẬT KÝ",
                    "MANAGER");
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể xử lý hồ sơ",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    // =====================================================
    // SUPPORT MONITOR
    // =====================================================

    @FXML public void handleSearchSupport() {
        loadSupportTickets();
    }

    private void loadSupportTickets() {
        if (supportList == null) return;
        supportList.getChildren().clear();

        String keyword = searchText(txtSupportSearch);
        String statusFilter = cbSupportStatus == null
                || cbSupportStatus.getValue() == null
                ? "Tất cả" : cbSupportStatus.getValue();
        String priorityFilter = cbSupportPriority == null
                || cbSupportPriority.getValue() == null
                ? "Tất cả" : cbSupportPriority.getValue();
        loadSupportStats();

        String sql = """
                SELECT sr.*, c.customerName, c.username,
                       c.NPhone, c.customerRank,
                       e.employeeName assignedName
                FROM supportrequest sr
                LEFT JOIN customer c
                  ON sr.customerID=c.customerID
                LEFT JOIN employee e
                  ON sr.assignedEmployeeID=e.employeeID
                WHERE COALESCE(
                        sr.targetRole,'EMPLOYEE')='MANAGER'
                  AND COALESCE(sr.status,'Mới')
                    NOT IN (
                      'Đã hoàn thành','Đã đóng','Closed'
                    )
                  AND NOT EXISTS(
                    SELECT 1
                    FROM manager_approval ma
                    WHERE ma.sourceTable='supportrequest'
                      AND ma.sourceID=sr.id
                      AND ma.status='Chờ duyệt'
                  )
                  AND (?='Tất cả' OR sr.status=?)
                  AND (?='Tất cả' OR
                       COALESCE(
                         sr.priority,'Bình thường')=?)
                  AND (
                    ?=''
                    OR LOWER(COALESCE(
                         sr.issueType,'')) LIKE ?
                    OR LOWER(COALESCE(sr.title,'')) LIKE ?
                    OR LOWER(COALESCE(sr.details,'')) LIKE ?
                    OR LOWER(COALESCE(
                         c.customerName,'')) LIKE ?
                    OR LOWER(COALESCE(c.NPhone,'')) LIKE ?
                  )
                ORDER BY
                  CASE
                    WHEN sr.slaDueAt IS NOT NULL
                     AND sr.slaDueAt<
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR
                      THEN 0
                    ELSE 1
                  END,
                  CASE COALESCE(
                    sr.priority,'Bình thường')
                    WHEN 'Khẩn cấp' THEN 0
                    WHEN 'Cao' THEN 1
                    WHEN 'Bình thường' THEN 2
                    ELSE 3
                  END,
                  sr.createdAt ASC
                LIMIT 100
                """;

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String like = "%" + keyword + "%";
            ps.setString(1, statusFilter);
            ps.setString(2, statusFilter);
            ps.setString(3, priorityFilter);
            ps.setString(4, priorityFilter);
            ps.setString(5, keyword);
            ps.setString(6, like);
            ps.setString(7, like);
            ps.setString(8, like);
            ps.setString(9, like);
            ps.setString(10, like);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    supportList.getChildren().add(createSupportCard(rs));
                }
                if (!has) {
                    supportList.getChildren().add(
                            emptyLabel(
                                    "Không có ticket Manager Care "
                                            + "phù hợp."));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            supportList.getChildren().add(emptyLabel("Không tải được ticket"));
        }
    }

    private void loadSupportStats() {
        String sql = """
                SELECT
                  COUNT(*) openCount,
                  SUM(COALESCE(priority,'Bình thường')
                      IN ('Khẩn cấp','Cao')) urgentCount,
                  SUM(slaDueAt IS NOT NULL
                      AND slaDueAt<
                        UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                    overdueCount
                FROM supportrequest sr
                WHERE COALESCE(
                        targetRole,'EMPLOYEE')='MANAGER'
                  AND COALESCE(status,'Mới')
                    NOT IN (
                      'Đã hoàn thành','Đã đóng','Closed'
                    )
                  AND NOT EXISTS(
                    SELECT 1
                    FROM manager_approval ma
                    WHERE ma.sourceTable='supportrequest'
                      AND ma.sourceID=sr.id
                      AND ma.status='Chờ duyệt'
                  )
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (resultSet.next()) {
                if (lblSupportOpen != null) {
                    lblSupportOpen.setText(
                            String.valueOf(
                                    resultSet.getInt(
                                            "openCount")));
                }
                if (lblSupportUrgent != null) {
                    lblSupportUrgent.setText(
                            String.valueOf(
                                    resultSet.getInt(
                                            "urgentCount")));
                }
                if (lblSupportOverdue != null) {
                    lblSupportOverdue.setText(
                            String.valueOf(
                                    resultSet.getInt(
                                            "overdueCount")));
                }
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private HBox createSupportCard(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int customerId = rs.getInt("customerID");
        String status = safe(rs.getString("status"), "Mới");
        String customer = safe(rs.getString("customerName"), "Khách hàng #" + customerId);
        String issue = safe(rs.getString("issueType"), "Hỗ trợ");
        String title = safe(rs.getString("title"), issue);
        String details = safe(rs.getString("details"), "");
        String priority = safe(
                rs.getString("priority"), "Bình thường");
        String customerRank = safe(
                rs.getString("customerRank"), "Đồng");
        String escalation = safe(
                rs.getString("escalationReason"),
                "Khách cần Manager hỗ trợ.");
        LocalDateTime slaDueAt = rs.getTimestamp("slaDueAt")
                == null ? null
                : rs.getTimestamp("slaDueAt")
                .toLocalDateTime();

        HBox row = baseRow();
        row.getStyleClass().add("manager-care-ticket");
        if (id == selectedSupportId) {
            row.getStyleClass().add("selected");
        }
        Label icon = new Label(
                "Khẩn cấp".equalsIgnoreCase(priority)
                        ? "!" : "MC");
        icon.getStyleClass().add("manager-care-icon");

        VBox body = new VBox(6);
        HBox.setHgrow(body, Priority.ALWAYS);
        Label main = new Label(
                "#" + id + " • " + issue
                        + " • " + customer);
        main.getStyleClass().add("dynamic-title");
        Label sub = new Label(
                title + " • "
                        + safe(
                        rs.getString("assignedName"),
                        "Chưa có Manager nhận")
                        + " • "
                        + formatDate(
                        rs.getTimestamp("createdAt")));
        sub.setWrapText(true);
        sub.getStyleClass().add("dynamic-copy");
        HBox badges = new HBox(
                8,
                badge(status, statusColor(status)),
                badge(priority, priorityColor(priority)),
                badge(customerRank, rankColor(customerRank)),
                badge(
                        supportSlaText(slaDueAt),
                        supportSlaColor(slaDueAt))
        );
        body.getChildren().addAll(main, sub, badges);

        VBox actions = new VBox(7);
        Button open = new Button(
                id == selectedSupportId
                        ? "Đang xử lý" : "Mở hội thoại");
        open.getStyleClass().add("primary-button");
        open.setOnAction(e -> selectSupport(
                id, customerId, customer, issue,
                title, details, status, priority,
                customerRank, escalation, slaDueAt));

        Button high = new Button("Đặt ưu tiên cao");
        high.getStyleClass().add("ghost-button");
        high.setOnAction(e -> updateSupportPriority(id, "Cao"));

        actions.getChildren().addAll(open, high);
        row.getChildren().addAll(icon, body, actions);
        row.setOnMouseClicked(event -> selectSupport(
                id, customerId, customer, issue,
                title, details, status, priority,
                customerRank, escalation, slaDueAt));
        return row;
    }

    private void selectSupport(
            int id,
            int customerId,
            String customer,
            String issue,
            String title,
            String details,
            String status,
            String priority,
            String customerRank,
            String escalation,
            LocalDateTime slaDueAt) {
        selectedSupportId = id;
        selectedSupportCustomerId = customerId;
        selectedSupportSummary =
                "Ticket #" + id
                        + "\nKhách: " + customer
                        + "\nHạng: " + customerRank
                        + "\nVấn đề: " + issue
                        + "\nTiêu đề: " + title
                        + "\nChi tiết: " + details
                        + "\nLý do chuyển cấp: "
                        + escalation;

        lblSelectedSupport.setText("Ticket #" + id + " • " + customer);
        lblSelectedSupportMeta.setText(
                issue + " • " + priority
                        + " • " + customerRank
                        + " • "
                        + supportSlaText(slaDueAt));
        lblSelectedSupportStatus.setText(status);
        if (lblSelectedSupportEscalation != null) {
            lblSelectedSupportEscalation.setText(
                    "Lý do chuyển cấp: " + escalation);
        }
        if (txtManagerReply != null) txtManagerReply.clear();
        loadSupportChat(id);
        loadSupportTickets();
    }

    @FXML public void handleClaimSelectedSupport() {
        if (selectedSupportId <= 0) {
            showAlert(
                    "Chưa chọn ticket",
                    "Chọn ticket cần nhận xử lý trước.",
                    Alert.AlertType.WARNING);
            return;
        }
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService
                            .claimSupportTicket(
                                    managerId(),
                                    selectedSupportId,
                                    sessionName());
            if (!result.success()) {
                showAlert(
                        "Chưa nhận được ticket",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            lblSelectedSupportStatus.setText(
                    "Đang xử lý");
            loadSupportTickets();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể nhận ticket",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadSupportChat(int requestId) {
        if (managerChatList == null) return;
        managerChatList.getChildren().clear();

        String sql = "SELECT * FROM supportmessage WHERE requestID=? ORDER BY createdAt ASC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    boolean mine = !"CUSTOMER".equalsIgnoreCase(rs.getString("senderType"));
                    managerChatList.getChildren().add(chatBubble(
                            safe(rs.getString("senderName"), rs.getString("senderType")),
                            rs.getString("message"),
                            formatDate(rs.getTimestamp("createdAt")),
                            mine
                    ));
                }
                if (!has) managerChatList.getChildren().add(emptyLabel("Ticket chưa có tin nhắn"));
            }
        } catch (Exception e) {
            e.printStackTrace();
            managerChatList.getChildren().add(emptyLabel("Không tải được chat"));
        }

        Platform.runLater(() -> { if (scrollManagerChat != null) scrollManagerChat.setVvalue(1.0); });
    }

    @FXML public void handleManagerReply() {
        if (selectedSupportId <= 0) {
            showAlert("Chưa chọn ticket", "Chọn ticket cần phản hồi trước.", Alert.AlertType.WARNING);
            return;
        }
        String msg = txtManagerReply == null ? "" : txtManagerReply.getText().trim();
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService
                            .replySupportTicket(
                                    managerId(),
                                    selectedSupportId,
                                    selectedSupportCustomerId,
                                    sessionName(),
                                    msg);
            if (!result.success()) {
                showAlert(
                        "Chưa gửi được phản hồi",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            txtManagerReply.clear();
            lblSelectedSupportStatus.setText("Đã phản hồi");
            clearSelectedSupport();
            loadSupportTickets();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể phản hồi",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleAiDraftManagerReply() {
        if (selectedSupportId <= 0) {
            txtManagerReply.setText("Dạ em đã tiếp nhận yêu cầu của anh/chị. Bộ phận quản lý sẽ kiểm tra lại thông tin và phản hồi sớm nhất ạ.");
            return;
        }
        txtManagerReply.setText(generateManagerReply(selectedSupportSummary));
    }

    @FXML public void handleCloseSelectedSupport() {
        if (selectedSupportId <= 0) {
            showAlert(
                    "Chưa chọn ticket",
                    "Chọn ticket cần hoàn thành trước.",
                    Alert.AlertType.WARNING);
            return;
        }
        closeSupport(selectedSupportId);
    }

    private void updateSupportPriority(int id, String priority) {
        int slaHours = "Khẩn cấp".equalsIgnoreCase(priority)
                ? 2 : ("Cao".equalsIgnoreCase(priority)
                ? 6 : 24);
        String sql = "UPDATE supportrequest SET priority=?, "
                + "slaDueAt=CASE WHEN managerAcceptedAt IS NULL "
                + "THEN slaDueAt ELSE DATE_ADD("
                + "managerAcceptedAt, INTERVAL "
                + slaHours + " HOUR) END WHERE id=? "
                + "AND targetRole='MANAGER'";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, priority);
            ps.setInt(2, id);
            ps.executeUpdate();
            logAction("CAP_NHAT_UU_TIEN", "supportrequest", id, priority);
            loadSupportTickets();
            showToast("Đã cập nhật ưu tiên ticket #" + id);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void closeSupport(int id) {
        Alert c = new Alert(
                Alert.AlertType.CONFIRMATION);
        c.setTitle("Đóng ticket");
        c.setHeaderText(
                "Hoàn thành ticket #" + id + "?");
        c.setContentText(
                "Nếu ô phản hồi đang có nội dung, nội dung đó "
                        + "sẽ được gửi cho Khách hàng như giải pháp "
                        + "cuối cùng.");
        if (c.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        String resolution = txtManagerReply == null
                ? "" : txtManagerReply.getText().trim();
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService
                            .resolveSupportTicket(
                                    managerId(),
                                    id,
                                    selectedSupportCustomerId,
                                    sessionName(),
                                    resolution);
            if (!result.success()) {
                showAlert(
                        "Chưa hoàn thành được",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            clearSelectedSupport();
            loadSupportTickets();
            loadOverview();
            showReceipt(
                    "Ticket đã hoàn thành",
                    "Ticket #" + id
                            + " đã lưu giải pháp",
                    "MANAGER CARE",
                    "ĐÃ ĐÓNG");
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể hoàn thành ticket",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void clearSelectedSupport() {
        selectedSupportId = -1;
        selectedSupportCustomerId = -1;
        selectedSupportSummary = "";
        if (lblSelectedSupport != null) {
            lblSelectedSupport.setText(
                    "Chưa chọn ticket");
        }
        if (lblSelectedSupportMeta != null) {
            lblSelectedSupportMeta.setText(
                    "Chọn ticket để xem hội thoại.");
        }
        if (lblSelectedSupportStatus != null) {
            lblSelectedSupportStatus.setText("—");
        }
        if (lblSelectedSupportEscalation != null) {
            lblSelectedSupportEscalation.setText(
                    "Chỉ hiển thị nội dung trong phạm vi ticket.");
        }
        if (managerChatList != null) {
            managerChatList.getChildren().clear();
        }
        if (txtManagerReply != null) {
            txtManagerReply.clear();
        }
    }

    // =====================================================
    // STOCK
    // =====================================================

    @FXML public void handleSearchStock() {
        loadStock();
    }

    @FXML public void handleStockFilter() {
        loadStockItems();
    }

    @FXML public void handleFilterInventoryRequests() {
        loadInventoryRequests();
    }

    private void loadStock() {
        loadInventoryStats();
        loadStockItems();
        loadInventoryRequests();
        loadSupplierCards();
        loadRecentReceipts();
        loadInventoryOptions();
    }

    private void loadInventoryStats() {
        try {
            ManagerOperationsService.InventoryStats stats =
                    managerOperationsService
                            .loadInventoryStats();
            if (lblCentralUnits != null) {
                lblCentralUnits.setText(
                        formatInteger(stats.centralUnits()));
            }
            if (lblInventoryPending != null) {
                lblInventoryPending.setText(
                        String.valueOf(
                                stats.pendingRequests()));
            }
            if (lblInventoryLow != null) {
                lblInventoryLow.setText(
                        String.valueOf(
                                stats.lowStockItems()));
            }
            if (lblSupplierActive != null) {
                lblSupplierActive.setText(
                        String.valueOf(
                                stats.activeSuppliers()));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void loadStockItems() {
        if (stockList == null) return;
        stockList.getChildren().clear();
        String filter = cbStockFilter == null
                || cbStockFilter.getValue() == null
                ? "Tất cả" : cbStockFilter.getValue();
        try {
            List<ManagerOperationsService.StockItem> items =
                    managerOperationsService.loadStockItems(
                            searchText(txtStockSearch),
                            filter);
            for (ManagerOperationsService.StockItem item
                    : items) {
                stockList.getChildren().add(
                        createStockCard(item));
            }
            if (items.isEmpty()) {
                stockList.getChildren().add(
                        emptyLabel(
                                "Không có sách phù hợp bộ lọc."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            stockList.getChildren().add(
                    emptyLabel(
                            "Không tải được tồn kho đa vị trí."));
        }
    }

    private HBox createStockCard(
            ManagerOperationsService.StockItem item) {
        HBox row = baseRow();
        row.getStyleClass().add("warehouse-book-card");
        boolean low = item.storeQuantity() < 10
                || item.webQuantity() < 10;
        boolean linkOk = "OK".equalsIgnoreCase(
                safe(item.linkStatus(), "OK"));

        Label icon = new Label(
                !linkOk ? "↗" : (low ? "!" : "▤"));
        icon.getStyleClass().add(
                !linkOk
                        ? "warehouse-icon-danger"
                        : (low
                        ? "warehouse-icon-warning"
                        : "warehouse-icon"));

        VBox body = new VBox(6);
        HBox.setHgrow(body, Priority.ALWAYS);
        Label title = new Label(
                "#" + item.bookId()
                        + " • " + item.bookName());
        title.getStyleClass().add("dynamic-title");
        Label sub = new Label(
                safe(item.author(), "Chưa rõ tác giả")
                        + (item.staffNote() == null
                        || item.staffNote().isBlank()
                        ? ""
                        : " • " + item.staffNote()));
        sub.setWrapText(true);
        sub.getStyleClass().add("dynamic-copy");

        HBox locations = new HBox(
                7,
                inventoryLocationChip(
                        "KHO TỔNG",
                        item.centralQuantity(),
                        "#8B7CFF"),
                inventoryLocationChip(
                        "NHÂN VIÊN",
                        item.staffQuantity(),
                        "#38BDF8"),
                inventoryLocationChip(
                        "QUẦY",
                        item.storeQuantity(),
                        item.storeQuantity() < 10
                                ? "#FB7185" : "#34D399"),
                inventoryLocationChip(
                        "WEB",
                        item.webQuantity(),
                        item.webQuantity() < 10
                                ? "#FB7185" : "#34D399"));
        HBox state = new HBox(
                7,
                badge(
                        linkOk ? "LINK OK" : "LINK LỖI",
                        linkOk ? "#10B981" : "#F43F5E"));
        if (item.pendingRequestQuantity() > 0) {
            state.getChildren().add(
                    badge(
                            "ĐANG XIN "
                                    + item.pendingRequestQuantity(),
                            "#F59E0B"));
        }
        if (item.pendingReceiveQuantity() > 0) {
            state.getChildren().add(
                    badge(
                            "CHỜ NV NHẬN "
                                    + item.pendingReceiveQuantity(),
                            "#7C6CF5"));
        }
        body.getChildren().addAll(
                title, sub, locations, state);

        VBox actions = new VBox(7);
        Button importButton =
                new Button("Nhập kho tổng");
        importButton.getStyleClass().add(
                "primary-button");
        importButton.setOnAction(event -> {
            selectReceiptBook(item.bookId());
            if (txtReceiptQuantity != null) {
                txtReceiptQuantity.requestFocus();
            }
            if (scrollStock != null) {
                scrollTargets.put(scrollStock, 0.72);
                startSmoothScrollTimer();
            }
            showToast(
                    "Đã chọn " + item.bookName()
                            + " cho phiếu nhập.");
        });
        HBox linkActions = new HBox(6);
        Button broken = new Button("Link lỗi");
        broken.getStyleClass().add("danger-button");
        broken.setOnAction(event ->
                updateBookLink(
                        item.bookId(),
                        "BROKEN",
                        "Manager đánh dấu link cần kiểm tra"));
        Button ok = new Button("Link OK");
        ok.getStyleClass().add("ghost-button");
        ok.setOnAction(event ->
                updateBookLink(
                        item.bookId(),
                        "OK",
                        "Manager đã xác minh link"));
        linkActions.getChildren().addAll(broken, ok);
        actions.getChildren().addAll(
                importButton, linkActions);
        row.getChildren().addAll(
                icon, body, actions);
        return row;
    }

    private VBox inventoryLocationChip(
            String label,
            int quantity,
            String color) {
        VBox chip = new VBox(2);
        chip.getStyleClass().add(
                "inventory-location-chip");
        Label name = new Label(label);
        name.getStyleClass().add(
                "inventory-location-name");
        Label value = new Label(
                String.valueOf(quantity));
        value.setStyle(
                "-fx-text-fill: " + color
                        + "; -fx-font-weight: 900;");
        chip.getChildren().addAll(name, value);
        return chip;
    }

    private void updateBookLink(
            int bookId,
            String status,
            String note) {
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService.updateBookLink(
                            managerId(), bookId,
                            status, note);
            if (!result.success()) {
                showToast(result.message());
                return;
            }
            loadStockItems();
            loadOverview();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không cập nhật được link",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadInventoryRequests() {
        if (inventoryRequestList == null) return;
        inventoryRequestList.getChildren().clear();
        String filter = cbInventoryRequestStatus == null
                || cbInventoryRequestStatus.getValue() == null
                ? "Chờ Manager duyệt"
                : cbInventoryRequestStatus.getValue();
        try {
            List<ManagerOperationsService.InventoryRequestItem>
                    requests =
                    managerOperationsService
                            .loadInventoryRequests(filter);
            for (ManagerOperationsService.InventoryRequestItem
                    item : requests) {
                inventoryRequestList.getChildren().add(
                        createInventoryRequestCard(item));
            }
            if (requests.isEmpty()) {
                inventoryRequestList.getChildren().add(
                        emptyLabel(
                                "Không có yêu cầu cấp hàng."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            inventoryRequestList.getChildren().add(
                    emptyLabel(
                            "Không tải được yêu cầu cấp hàng."));
        }
    }

    private VBox createInventoryRequestCard(
            ManagerOperationsService.InventoryRequestItem item) {
        VBox card = new VBox(7);
        card.getStyleClass().add(
                "inventory-request-card");
        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(
                "#" + item.requestId()
                        + " • " + item.bookName());
        title.getStyleClass().add("dynamic-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label status = badge(
                safe(
                item.status(), "Chờ Manager duyệt"),
                statusColor(item.status()));
        header.getChildren().addAll(
                title, spacer, status);
        Label meta = new Label(
                item.employeeName()
                        + " xin " + item.requestQuantity()
                        + " cuốn • "
                        + formatDateTime(item.createdAt()));
        meta.getStyleClass().add("dynamic-copy");
        Label note = new Label(
                safe(item.note(), "Không có ghi chú."));
        note.setWrapText(true);
        note.getStyleClass().add(
                "inventory-request-note");
        card.getChildren().addAll(
                header, meta, note);

        if ("Chờ Manager duyệt".equalsIgnoreCase(
                item.status())) {
            HBox actions = new HBox(7);
            Button approve = new Button(
                    "Cấp " + item.requestQuantity());
            approve.getStyleClass().add(
                    "success-button");
            approve.setOnAction(event ->
                    decideInventoryRequest(item, true));
            Button reject = new Button("Từ chối");
            reject.getStyleClass().add(
                    "danger-button");
            reject.setOnAction(event ->
                    decideInventoryRequest(item, false));
            actions.getChildren().addAll(
                    approve, reject);
            card.getChildren().add(actions);
        } else if (item.managerNote() != null
                && !item.managerNote().isBlank()) {
            Label managerNote = new Label(
                    "Manager: " + item.managerNote());
            managerNote.setWrapText(true);
            managerNote.getStyleClass().add(
                    "manager-note-copy");
            card.getChildren().add(managerNote);
        }
        return card;
    }

    private void decideInventoryRequest(
            ManagerOperationsService.InventoryRequestItem item,
            boolean approve) {
        String note = txtInventoryManagerNote == null
                ? ""
                : txtInventoryManagerNote.getText().trim();
        if (note.length() < 5) {
            showAlert(
                    "Thiếu ghi chú",
                    "Nhập ghi chú tối thiểu 5 ký tự trước "
                            + "khi cấp hoặc từ chối hàng.",
                    Alert.AlertType.WARNING);
            if (txtInventoryManagerNote != null) {
                txtInventoryManagerNote.requestFocus();
            }
            return;
        }
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle(
                approve
                        ? "Cấp hàng từ kho tổng"
                        : "Từ chối cấp hàng");
        confirmation.setHeaderText(
                (approve ? "Cấp " : "Từ chối ")
                        + item.requestQuantity()
                        + " cuốn • " + item.bookName());
        confirmation.setContentText(
                approve
                        ? "Kho tổng sẽ bị trừ ngay và Nhân viên "
                        + "phải xác nhận nhận lô."
                        : "Yêu cầu sẽ được đóng kèm ghi chú.");
        if (confirmation.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService
                            .decideInventoryRequest(
                                    managerId(),
                                    item.requestId(),
                                    approve,
                                    note);
            if (!result.success()) {
                showAlert(
                        "Chưa xử lý được",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            if (txtInventoryManagerNote != null) {
                txtInventoryManagerNote.clear();
            }
            loadStock();
            loadOverview();
            showReceipt(
                    approve
                            ? "Đã tạo lô cấp hàng"
                            : "Đã từ chối yêu cầu",
                    "Yêu cầu #" + item.requestId(),
                    approve
                            ? "KHO TỔNG → NHÂN VIÊN"
                            : "KHÔNG XUẤT KHO",
                    "ĐÃ GHI LOG");
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể xử lý cấp hàng",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadInventoryOptions() {
        try {
            if (cbReceiptBook != null) {
                int selectedBook = cbReceiptBook.getValue()
                        == null ? -1
                        : cbReceiptBook.getValue().bookId();
                cbReceiptBook.getItems().setAll(
                        managerOperationsService
                                .loadBookOptions());
                selectReceiptBook(selectedBook);
                if (cbReceiptBook.getValue() == null
                        && !cbReceiptBook.getItems().isEmpty()) {
                    cbReceiptBook.setValue(
                            cbReceiptBook.getItems().get(0));
                }
            }
            if (cbReceiptSupplier != null) {
                int selectedSupplier =
                        cbReceiptSupplier.getValue() == null
                        ? -1
                        : cbReceiptSupplier.getValue()
                        .supplierId();
                List<ManagerOperationsService.SupplierItem>
                        active = managerOperationsService
                        .loadSuppliers().stream()
                        .filter(item ->
                                "Đang hợp tác"
                                .equalsIgnoreCase(
                                        item.status()))
                        .toList();
                cbReceiptSupplier.getItems().setAll(active);
                selectReceiptSupplier(selectedSupplier);
                if (cbReceiptSupplier.getValue() == null
                        && !active.isEmpty()) {
                    cbReceiptSupplier.setValue(active.get(0));
                }
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void selectReceiptBook(int bookId) {
        if (cbReceiptBook == null || bookId <= 0) return;
        for (ManagerOperationsService.BookOption item
                : cbReceiptBook.getItems()) {
            if (item.bookId() == bookId) {
                cbReceiptBook.setValue(item);
                return;
            }
        }
    }

    private void selectReceiptSupplier(int supplierId) {
        if (cbReceiptSupplier == null
                || supplierId <= 0) return;
        for (ManagerOperationsService.SupplierItem item
                : cbReceiptSupplier.getItems()) {
            if (item.supplierId() == supplierId) {
                cbReceiptSupplier.setValue(item);
                return;
            }
        }
    }

    @FXML public void handleReceiveStock() {
        ManagerOperationsService.SupplierItem supplier =
                cbReceiptSupplier == null
                        ? null : cbReceiptSupplier.getValue();
        ManagerOperationsService.BookOption book =
                cbReceiptBook == null
                        ? null : cbReceiptBook.getValue();
        if (supplier == null || book == null) {
            showAlert(
                    "Thiếu dữ liệu phiếu nhập",
                    "Chọn nhà cung cấp và sách trước.",
                    Alert.AlertType.WARNING);
            return;
        }
        try {
            int quantity = Integer.parseInt(
                    txtReceiptQuantity.getText().trim());
            BigDecimal unitCost = new BigDecimal(
                    txtReceiptUnitCost.getText()
                            .trim().replace(",", "."));
            ManagerOperationsService.ActionResult result =
                    managerOperationsService.receiveStock(
                            managerId(),
                            supplier.supplierId(),
                            book.bookId(),
                            quantity,
                            unitCost,
                            txtReceiptCode == null
                                    ? ""
                                    : txtReceiptCode.getText(),
                            txtReceiptNote == null
                                    ? ""
                                    : txtReceiptNote.getText());
            if (!result.success()) {
                showAlert(
                        "Chưa nhập được kho",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            resetReceiptForm();
            loadStock();
            loadOverview();
            showReceipt(
                    "Nhập kho thành công",
                    book.bookName(),
                    quantity + " CUỐN",
                    formatMoney(
                            unitCost.multiply(
                                    BigDecimal.valueOf(
                                            quantity))));
        } catch (NumberFormatException exception) {
            showAlert(
                    "Số liệu chưa hợp lệ",
                    "Số lượng phải là số nguyên; đơn giá nhập "
                            + "là số không âm.",
                    Alert.AlertType.WARNING);
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể nhập kho",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleResetReceiptForm() {
        resetReceiptForm();
    }

    private void resetReceiptForm() {
        if (txtReceiptCode != null) {
            txtReceiptCode.clear();
        }
        if (txtReceiptQuantity != null) {
            txtReceiptQuantity.setText("10");
        }
        if (txtReceiptUnitCost != null) {
            txtReceiptUnitCost.setText("0");
        }
        if (txtReceiptNote != null) {
            txtReceiptNote.clear();
        }
    }

    private void loadSupplierCards() {
        if (supplierList == null) return;
        supplierList.getChildren().clear();
        try {
            List<ManagerOperationsService.SupplierItem> suppliers =
                    managerOperationsService.loadSuppliers();
            for (ManagerOperationsService.SupplierItem item
                    : suppliers) {
                supplierList.getChildren().add(
                        createSupplierCard(item));
            }
            if (suppliers.isEmpty()) {
                supplierList.getChildren().add(
                        emptyLabel(
                                "Chưa có nhà cung cấp. "
                                        + "Tạo nhà cung cấp đầu tiên."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            supplierList.getChildren().add(
                    emptyLabel(
                            "Không tải được nhà cung cấp."));
        }
    }

    private HBox createSupplierCard(
            ManagerOperationsService.SupplierItem item) {
        HBox card = baseRow();
        card.getStyleClass().add("supplier-card");
        Label icon = new Label("NCC");
        icon.getStyleClass().add("supplier-icon");
        VBox body = new VBox(4);
        HBox.setHgrow(body, Priority.ALWAYS);
        Label name = new Label(item.supplierName());
        name.getStyleClass().add("dynamic-title");
        Label meta = new Label(
                safe(item.phone(), "Chưa có SĐT")
                        + " • "
                        + safe(item.email(), "Chưa có email")
                        + " • "
                        + item.receiptCount()
                        + " phiếu nhập");
        meta.setWrapText(true);
        meta.getStyleClass().add("dynamic-copy");
        body.getChildren().addAll(name, meta);
        Label status = badge(
                item.status(),
                "Đang hợp tác".equalsIgnoreCase(
                        item.status())
                        ? "#10B981" : "#94A3B8");
        Button edit = new Button("Sửa");
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(event ->
                selectSupplier(item));
        Button toggle = new Button(
                "Đang hợp tác".equalsIgnoreCase(
                        item.status())
                        ? "Ngừng" : "Mở lại");
        toggle.getStyleClass().add(
                "Đang hợp tác".equalsIgnoreCase(
                        item.status())
                        ? "danger-button"
                        : "success-button");
        toggle.setOnAction(event ->
                toggleSupplier(item));
        card.getChildren().addAll(
                icon, body, status, edit, toggle);
        return card;
    }

    private void selectSupplier(
            ManagerOperationsService.SupplierItem item) {
        selectedSupplierId = item.supplierId();
        if (txtSupplierName != null) {
            txtSupplierName.setText(item.supplierName());
        }
        if (txtSupplierPhone != null) {
            txtSupplierPhone.setText(
                    safe(item.phone(), ""));
        }
        if (txtSupplierEmail != null) {
            txtSupplierEmail.setText(
                    safe(item.email(), ""));
        }
        if (txtSupplierAddress != null) {
            txtSupplierAddress.setText(
                    safe(item.address(), ""));
        }
        showToast(
                "Đang sửa nhà cung cấp #"
                        + item.supplierId());
    }

    @FXML public void handleSaveSupplier() {
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService.saveSupplier(
                            managerId(),
                            selectedSupplierId,
                            txtSupplierName == null
                                    ? ""
                                    : txtSupplierName.getText(),
                            txtSupplierPhone == null
                                    ? ""
                                    : txtSupplierPhone.getText(),
                            txtSupplierEmail == null
                                    ? ""
                                    : txtSupplierEmail.getText(),
                            txtSupplierAddress == null
                                    ? ""
                                    : txtSupplierAddress.getText());
            if (!result.success()) {
                showAlert(
                        "Chưa lưu được",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            resetSupplierForm();
            loadSupplierCards();
            loadInventoryOptions();
            loadInventoryStats();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể lưu nhà cung cấp",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleResetSupplier() {
        resetSupplierForm();
    }

    private void resetSupplierForm() {
        selectedSupplierId = -1;
        if (txtSupplierName != null) {
            txtSupplierName.clear();
        }
        if (txtSupplierPhone != null) {
            txtSupplierPhone.clear();
        }
        if (txtSupplierEmail != null) {
            txtSupplierEmail.clear();
        }
        if (txtSupplierAddress != null) {
            txtSupplierAddress.clear();
        }
    }

    private void toggleSupplier(
            ManagerOperationsService.SupplierItem item) {
        String next = "Đang hợp tác".equalsIgnoreCase(
                item.status())
                ? "Ngừng hợp tác" : "Đang hợp tác";
        try {
            ManagerOperationsService.ActionResult result =
                    managerOperationsService
                            .toggleSupplierStatus(
                                    managerId(),
                                    item.supplierId(),
                                    next);
            loadSupplierCards();
            loadInventoryOptions();
            loadInventoryStats();
            showToast(result.message());
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể đổi trạng thái",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadRecentReceipts() {
        if (receiptList == null) return;
        receiptList.getChildren().clear();
        try {
            List<ManagerOperationsService.ReceiptItem> receipts =
                    managerOperationsService
                            .loadRecentReceipts(20);
            for (ManagerOperationsService.ReceiptItem item
                    : receipts) {
                HBox card = baseRow();
                card.getStyleClass().add("receipt-history-card");
                Label icon = new Label("PN");
                icon.getStyleClass().add(
                        "receipt-history-icon");
                VBox body = new VBox(4);
                HBox.setHgrow(body, Priority.ALWAYS);
                Label title = new Label(
                        item.receiptCode()
                                + " • " + item.bookName());
                title.getStyleClass().add("dynamic-title");
                Label meta = new Label(
                        item.supplierName()
                                + " • "
                                + item.managerName()
                                + " • "
                                + formatDateTime(
                                item.receivedAt()));
                meta.getStyleClass().add("dynamic-copy");
                body.getChildren().addAll(title, meta);
                Label value = new Label(
                        item.quantity() + " cuốn\n"
                                + formatMoney(
                                item.totalAmount()));
                value.getStyleClass().add(
                        "receipt-history-value");
                card.getChildren().addAll(
                        icon, body, value);
                receiptList.getChildren().add(card);
            }
            if (receipts.isEmpty()) {
                receiptList.getChildren().add(
                        emptyLabel(
                                "Chưa có phiếu nhập kho tổng."));
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            receiptList.getChildren().add(
                    emptyLabel(
                            "Không tải được lịch sử nhập kho."));
        }
    }

    // =====================================================
    // AI MANAGER
    // =====================================================

    @FXML public void handleSendAiMessage(ActionEvent event) {
        String msg = txtAiInput == null ? "" : txtAiInput.getText().trim();
        if (msg.isBlank()) return;

        int sessionId = ensureAiSession();
        saveAiMessage(sessionId, "EMPLOYEE", msg);
        txtAiInput.clear();

        String reply = generateAiReply(msg);
        saveAiMessage(sessionId, "AI", reply);
        loadAiHistory();
    }

    @FXML public void handleNewAiChat() {
        aiSessionId = null;
        String sql = "INSERT INTO ai_chat_session(employeeID, title, contextType) VALUES(?, ?, 'MANAGER_PORTAL')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, managerId());
            ps.setString(2, "Manager AI " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) aiSessionId = keys.getInt(1);
            }
            clearAiBox("Chat AI Manager mới đã sẵn sàng.");
            showToast("Đã tạo AI chat mới");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML public void handleResetAiChat() {
        int sessionId = ensureAiSession();
        if (sessionId <= 0) return;
        Alert c = new Alert(Alert.AlertType.CONFIRMATION);
        c.setTitle("Reset AI Manager");
        c.setHeaderText(null);
        c.setContentText("Xóa toàn bộ tin nhắn AI Manager hiện tại?");
        if (c.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM ai_chat_message WHERE sessionID=?")) {
            ps.setInt(1, sessionId);
            ps.executeUpdate();
            clearAiBox("Đã reset chat AI Manager.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML public void handleHideAiPanel() {
        if (aiManagerPanel != null) {
            aiManagerPanel.setVisible(false);
            aiManagerPanel.setManaged(false);
        }
        if (btnOpenAiPanel != null) {
            btnOpenAiPanel.setVisible(true);
            btnOpenAiPanel.setManaged(true);
        }
    }

    @FXML public void handleShowAiPanel() {
        if (aiManagerPanel != null) {
            aiManagerPanel.setVisible(true);
            aiManagerPanel.setManaged(true);
            ThemeUtil.popIn(aiManagerPanel);
        }
        if (btnOpenAiPanel != null) {
            btnOpenAiPanel.setVisible(false);
            btnOpenAiPanel.setManaged(false);
        }
        loadAiHistory();
    }

    @FXML public void handleAiSummarizeStore() {
        String prompt = "Tóm tắt tình hình cửa hàng hôm nay dựa trên dashboard.";
        int sessionId = ensureAiSession();
        saveAiMessage(sessionId, "EMPLOYEE", prompt);
        saveAiMessage(sessionId, "AI", "Tình hình nhanh:\n"
                + "- Doanh thu quầy: " + lblStoreRevenue.getText() + "\n"
                + "- Doanh thu web: " + lblWebRevenue.getText() + "\n"
                + "- Ticket đang mở: " + lblOpenTickets.getText() + "\n"
                + "- Yêu cầu chờ duyệt: " + lblPendingApproval.getText() + "\n"
                + "- Cảnh báo kho/link: " + lblStockWarning.getText() + "\n\n"
                + "Đề xuất: ưu tiên xử lý yêu cầu duyệt, ticket đang mở và kiểm tra sách/link có cảnh báo.");
        loadAiHistory();
    }

    private int ensureAiSession() {
        if (aiSessionId != null) return aiSessionId;

        String find = "SELECT sessionID FROM ai_chat_session WHERE employeeID=? AND contextType='MANAGER_PORTAL' ORDER BY updatedAt DESC LIMIT 1";
        String create = "INSERT INTO ai_chat_session(employeeID, title, contextType) VALUES(?, 'AI Manager', 'MANAGER_PORTAL')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(find)) {
            ps.setInt(1, managerId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    aiSessionId = rs.getInt(1);
                    return aiSessionId;
                }
            }
            try (PreparedStatement ins = conn.prepareStatement(create, Statement.RETURN_GENERATED_KEYS)) {
                ins.setInt(1, managerId());
                ins.executeUpdate();
                try (ResultSet keys = ins.getGeneratedKeys()) {
                    if (keys.next()) aiSessionId = keys.getInt(1);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (aiSessionId == null) aiSessionId = -1;
        return aiSessionId;
    }

    private void saveAiMessage(int sessionId, String sender, String message) {
        if (sessionId <= 0) return;
        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO ai_chat_message(sessionID, sender, message) VALUES(?, ?, ?)")) {
                ps.setInt(1, sessionId);
                ps.setString(2, sender);
                ps.setString(3, message);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("UPDATE ai_chat_session SET updatedAt=NOW() WHERE sessionID=?")) {
                ps.setInt(1, sessionId);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadAiHistory() {
        if (aiChatList == null) return;
        aiChatList.getChildren().clear();

        int sessionId = ensureAiSession();
        if (sessionId <= 0) {
            clearAiBox("AI Manager sẵn sàng. Hỏi về báo cáo, nhân viên, duyệt xử lý, kho hoặc ticket.");
            return;
        }

        String sql = "SELECT * FROM ai_chat_message WHERE sessionID=? ORDER BY createdAt ASC LIMIT 120";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    boolean mine = "EMPLOYEE".equalsIgnoreCase(rs.getString("sender"));
                    aiChatList.getChildren().add(chatBubble(mine ? "Manager" : "AI", rs.getString("message"), formatDate(rs.getTimestamp("createdAt")), mine));
                }
                if (!has) clearAiBox("Chưa có tin nhắn AI Manager. Anh nhập câu hỏi ở ô bên dưới.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            clearAiBox("Không tải được AI chat.");
        }

        Platform.runLater(() -> { if (scrollAi != null) scrollAi.setVvalue(1.0); });
    }

    private void clearAiBox(String msg) {
        if (aiChatList == null) return;
        aiChatList.getChildren().clear();
        aiChatList.getChildren().add(emptyLabel(msg));
    }

    private String generateAiReply(String msg) {
        String lower = msg.toLowerCase();

        if (lower.contains("doanh thu") || lower.contains("báo cáo") || lower.contains("bao cao")) {
            return "Gợi ý xem báo cáo:\n"
                    + "1) Chọn khoảng ngày ở tab Báo cáo.\n"
                    + "2) So sánh doanh thu quầy và web.\n"
                    + "3) Kiểm tra nhóm giao dịch web: Nạp Xu, Thuê Sách, Mua Sách.\n"
                    + "4) Nếu doanh thu web tăng nhưng ticket lỗi tăng, cần ưu tiên kiểm tra nạp xu/link sách.";
        }
        if (lower.contains("nhân viên") || lower.contains("staff")) {
            return "Để đánh giá nhân viên, anh xem 3 chỉ số:\n"
                    + "- Số đơn quầy tạo trong ngày.\n"
                    + "- Doanh thu quầy theo nhân viên.\n"
                    + "- Số ticket đang mở / đã xử lý.\n"
                    + "Nếu nhân viên có nhiều ticket chưa hoàn thành, nên giao task ưu tiên hoặc phân công lại.";
        }
        if (lower.contains("duyệt") || lower.contains("hoàn xu") || lower.contains("giao dịch lỗi")) {
            return "Quy trình duyệt xử lý:\n"
                    + "1) Mở tab Duyệt xử lý.\n"
                    + "2) Chọn yêu cầu, đọc chi tiết và nguồn dữ liệu.\n"
                    + "3) Ghi manager note.\n"
                    + "4) Bấm Duyệt hoặc Từ chối.\n"
                    + "5) Hệ thống ghi log vào manager_action_log để truy vết.";
        }
        if (lower.contains("kho") || lower.contains("link") || lower.contains("sách")) {
            return "Quản lý kho/link:\n"
                    + "- Sách quantity <= 5 nên đánh dấu Cần nhập.\n"
                    + "- LinkStatus BROKEN cần ưu tiên sửa vì ảnh hưởng E-Library.\n"
                    + "- Xem top thuê/mua từ dữ liệu web để quyết định nhập thêm sách phổ biến.";
        }
        if (lower.contains("ticket") || lower.contains("khách")) {
            return "Giám sát ticket:\n"
                    + "- Ticket 'Mới' cần phân công hoặc phản hồi nhanh.\n"
                    + "- Ticket ưu tiên cao nên xử lý trước.\n"
                    + "- Nếu ticket liên quan tiền/nạp xu, nên tạo yêu cầu duyệt hoặc ghi chú manager trước khi đóng.";
        }

        return "AI Manager có thể hỗ trợ anh: tóm tắt doanh thu, đánh giá nhân viên, gợi ý xử lý duyệt/hoàn xu, theo dõi ticket và cảnh báo kho/link sách.";
    }

    private String generateManagerReply(String context) {
        String lower = context == null ? "" : context.toLowerCase();
        if (lower.contains("nạp") || lower.contains("xu") || lower.contains("tiền")) {
            return "Dạ bộ phận quản lý đã tiếp nhận yêu cầu liên quan đến giao dịch nạp xu của anh/chị. Bên em sẽ đối chiếu lịch sử giao dịch và số dư ví. Nếu phát hiện giao dịch chưa được cộng đúng, bên em sẽ xử lý theo quy trình và phản hồi lại sớm nhất ạ.";
        }
        if (lower.contains("link") || lower.contains("hỏng") || lower.contains("sách")) {
            return "Dạ bộ phận quản lý đã ghi nhận lỗi liên quan đến sách/link đọc. Bên em sẽ kiểm tra lại đường dẫn và trạng thái sách, sau đó cập nhật cho anh/chị sớm nhất ạ.";
        }
        return "Dạ bộ phận quản lý đã tiếp nhận yêu cầu của anh/chị. Bên em sẽ kiểm tra thông tin liên quan và phản hồi lại sớm nhất. Cảm ơn anh/chị đã thông báo cho cửa hàng ạ.";
    }


    @FXML public void handleCreateTaskFromSelectedSupport() {
        if (selectedSupportId <= 0) {
            showAlert("Chưa chọn ticket", "Chọn ticket cần giao cho staff trước.", Alert.AlertType.WARNING);
            return;
        }
        EmployeeOption staff = cbSupportAssignStaff == null ? null : cbSupportAssignStaff.getValue();
        if (staff == null) {
            showAlert("Chưa chọn staff", "Chọn nhân viên staff để giao xử lý ticket.", Alert.AlertType.WARNING);
            return;
        }

        String title = "Xử lý ticket #" + selectedSupportId;
        String details = selectedSupportSummary == null || selectedSupportSummary.isBlank()
                ? "Manager giao xử lý ticket #" + selectedSupportId
                : selectedSupportSummary;

        String sql = "INSERT INTO staff_task(title, details, assignedToEmployeeID, assignedByManagerID, priority, status, relatedSupportRequestID) "
                + "VALUES(?, ?, ?, ?, 'Cao', 'Mới', ?)";
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            int taskId = -1;
            try {
                try (PreparedStatement lock =
                             conn.prepareStatement(
                                     "SELECT targetRole "
                                             + "FROM supportrequest "
                                             + "WHERE id=? FOR UPDATE")) {
                    lock.setInt(1, selectedSupportId);
                    try (ResultSet resultSet =
                                 lock.executeQuery()) {
                        if (!resultSet.next()
                                || !"MANAGER".equalsIgnoreCase(
                                resultSet.getString(
                                        "targetRole"))) {
                            conn.rollback();
                            showToast(
                                    "Ticket đã được giao hoặc không "
                                            + "còn ở Manager Care.");
                            loadSupportTickets();
                            return;
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, title);
                    ps.setString(2, details);
                    ps.setInt(3, staff.id);
                    ps.setInt(4, managerId());
                    ps.setInt(5, selectedSupportId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) taskId = keys.getInt(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE supportrequest "
                                + "SET assignedEmployeeID=?, "
                                + "handledByName=?, "
                                + "escalatedToManager=0, "
                                + "escalationReason=?, "
                                + "targetRole='EMPLOYEE', routedAt=NOW(), "
                                + "status='Đang xử lý' "
                                + "WHERE id=?")) {
                    ps.setInt(1, staff.id);
                    ps.setString(2, staff.name);
                    ps.setString(
                            3,
                            "Manager giao task #" + taskId
                                    + " cho " + staff.name
                    );
                    ps.setInt(4, selectedSupportId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO supportmessage("
                                + "requestID, customerID, employeeID, "
                                + "senderType, senderName, message"
                                + ") VALUES(?, ?, ?, 'MANAGER', ?, ?)")) {
                    ps.setInt(1, selectedSupportId);
                    ps.setInt(2, selectedSupportCustomerId);
                    ps.setInt(3, managerId());
                    ps.setString(
                            4, "Manager • " + sessionName());
                    ps.setString(
                            5,
                            "Manager đã giao ticket này cho "
                                    + staff.name + " xử lý tiếp."
                    );
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (Exception exception) {
                conn.rollback();
                throw exception;
            } finally {
                conn.setAutoCommit(true);
            }

            logAction("GIAO_TASK_TICKET", "supportrequest", selectedSupportId, "Giao ticket cho " + staff.name);
            loadSupportChat(selectedSupportId);
            loadSupportTickets();
            loadOverview();
            showReceipt("Đã giao task từ ticket", "Task #" + taskId + " → " + staff.name, "SUPPORT", "MANAGER");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi giao task", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private String staffRoleFilterSql() {
        return "LOWER(COALESCE(e.role,'')) NOT LIKE '%admin%' "
                + "AND LOWER(COALESCE(e.role,'')) NOT LIKE '%manager%' "
                + "AND LOWER(COALESCE(e.role,'')) NOT LIKE '%quản lý%' "
                + "AND LOWER(COALESCE(e.role,'')) NOT LIKE '%quan ly%' "
                + "AND LOWER(COALESCE(e.role,'')) NOT LIKE '%quản trị%' "
                + "AND LOWER(COALESCE(e.role,'')) NOT LIKE '%quan tri%'";
    }

    private void startAutoRefresh() {
        if (autoRefreshTimeline != null) autoRefreshTimeline.stop();
        autoRefreshTimeline = new Timeline(new KeyFrame(Duration.seconds(10), e -> refreshCurrentViewLight()));
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    private void refreshCurrentViewLight() {
        try {
            syncServerClock();
            loadOverviewStats();
            if ("overview".equals(activeView)) {
                loadOverviewActions();
                loadOverviewSupport();
                loadOverviewAttendance();
                loadManagerTrend();
            } else if ("support".equals(activeView)) {
                loadSupportTickets();
                if (selectedSupportId > 0 && (txtManagerReply == null || txtManagerReply.getText().isBlank())) {
                    loadSupportChat(selectedSupportId);
                }
            } else if ("staff".equals(activeView)) {
                loadStaff();
                loadSelectedStaffAttendance();
            } else if ("approval".equals(activeView)) {
                loadApprovals();
            } else if ("stock".equals(activeView)) {
                loadStock();
            } else if ("voucher".equals(activeView)) {
                loadVouchers();
            }
        } catch (Exception ignored) {
        }
    }

    // =====================================================
    // REFRESH / LOGOUT
    // =====================================================

    @FXML public void handleRefreshAll() {
        loadOverview();
        loadReports();
        loadStaff();
        loadSelectedStaffAttendance();
        loadAttendancePolicy();
        loadApprovals();
        loadSupportTickets();
        loadStock();
        loadVouchers();
        loadAiHistory();
        showToast("Đã làm mới dữ liệu");
    }

    @FXML public void handleLogout(ActionEvent e) {
        try {
            if (autoRefreshTimeline != null) autoRefreshTimeline.stop();
            if (portalClockTimeline != null) {
                portalClockTimeline.stop();
            }
            if (sidebarTimeline != null) {
                sidebarTimeline.stop();
            }
            if (smoothScrollTimer != null) {
                smoothScrollTimer.stop();
            }
            AdminController.loggedInEmployeeUser = "";
            AdminController.loggedInEmployeeId = -1;
            AdminController.loggedInEmployeeName = "";
            AdminController.loggedInEmployeeRole = "";

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/qlchs.fxml/login.fxml"));
            Parent root = loader.load();
            Stage stage = (Stage) ((Node) e.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root));
            stage.setTitle("Đăng nhập");
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi đăng xuất", ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    // =====================================================
    // UI HELPERS
    // =====================================================

    private HBox baseRow() {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(15));
        row.getStyleClass().add("dynamic-card");
        return row;
    }

    private HBox simpleRow(String iconText, String title, String subtitle, String value) {
        HBox row = baseRow();
        Label icon = new Label(iconText);
        icon.setFont(Font.font(25));
        icon.setMinWidth(38);

        VBox body = new VBox(5);
        Label t = new Label(title);
        t.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 14.5));
        t.getStyleClass().add("dynamic-title");
        Label s = new Label(subtitle);
        s.setWrapText(true);
        s.getStyleClass().add("dynamic-copy");
        body.getChildren().addAll(t, s);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label v = new Label(value);
        v.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 14));
        v.getStyleClass().add("dynamic-value");
        row.getChildren().addAll(icon, body, spacer, v);
        return row;
    }

    private Label sectionTitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add(
                "dynamic-section-title");
        return label;
    }

    private HBox reportRow(String iconText, String title, String subtitle, String value) {
        return simpleRow(iconText, title, subtitle, value);
    }

    private Label badge(String text, String color) {
        Label b = new Label(text);
        b.setStyle("-fx-background-color: " + color + "1A; -fx-text-fill: " + color + "; -fx-font-weight: bold; -fx-background-radius: 12; -fx-padding: 4 9; -fx-font-size: 11px;");
        return b;
    }

    private Label emptyLabel(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("dynamic-empty");
        l.setPadding(new Insets(12));
        return l;
    }

    private HBox chatBubble(String sender, String message, String time, boolean mine) {
        Label bubble = new Label(message);
        bubble.setWrapText(true);
        bubble.setMaxWidth(370);
        bubble.setStyle(mine
                ? "-fx-background-color: #5B5CF0; -fx-text-fill: white; -fx-background-radius: 18 18 4 18; -fx-padding: 10 14;"
                : "-fx-background-color: #F1F4FA; -fx-text-fill: #182033; -fx-background-radius: 18 18 18 4; -fx-padding: 10 14;");

        Label meta = new Label((sender == null ? "" : sender) + (time == null || time.isBlank() ? "" : " • " + time));
        meta.getStyleClass().add("dynamic-copy");
        meta.setFont(Font.font(11));

        VBox box = new VBox(4, meta, bubble);
        HBox row = new HBox(box);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        row.setPadding(new Insets(5, 6, 5, 6));
        return row;
    }

    private void showReceipt(String title, String subtitle, String value, String source) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.initStyle(StageStyle.TRANSPARENT);
        if (mainViewStack != null && mainViewStack.getScene() != null) stage.initOwner(mainViewStack.getScene().getWindow());

        VBox root = new VBox(16);
        root.setPadding(new Insets(26));
        root.setPrefWidth(440);
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #ffffff, #f7f8ff); -fx-background-radius: 26; -fx-effect: dropshadow(three-pass-box, rgba(16,24,40,0.22), 30, 0, 0, 10);");

        Label t = new Label(title);
        t.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 22));
        t.setTextFill(Color.web("#182033"));

        Label sub = new Label(subtitle);
        sub.setWrapText(true);
        sub.setTextFill(Color.web("#64708D"));

        Label val = new Label(value);
        val.setStyle("-fx-background-color: linear-gradient(to right, #5B5CF0, #7C3AED); -fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: 900; -fx-background-radius: 18; -fx-padding: 10 16;");

        Button close = ThemeUtil.primaryBtn("Đóng");
        close.setMaxWidth(Double.MAX_VALUE);
        close.setOnAction(e -> stage.close());

        root.getChildren().addAll(t, sub, val, infoRow("Nguồn", source), infoRow("Manager", sessionName()), close);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);
        root.setOpacity(0);
        root.setScaleX(0.96);
        root.setScaleY(0.96);
        stage.setOnShown(e -> {
            FadeTransition fade = new FadeTransition(Duration.millis(220), root);
            fade.setFromValue(0);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Duration.millis(220), root);
            scale.setToX(1);
            scale.setToY(1);
            new ParallelTransition(fade, scale).play();
        });
        stage.show();
    }

    private HBox infoRow(String left, String right) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 12, 10, 12));
        row.setStyle("-fx-background-color: #F7F8FC; -fx-background-radius: 14;");
        Label l = new Label(left);
        l.setTextFill(Color.web("#64708D"));
        Label r = new Label(right);
        r.setTextFill(Color.web("#182033"));
        r.setFont(Font.font("System", FontWeight.BOLD, 13));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().addAll(l, spacer, r);
        return row;
    }

    private void showToast(String text) {
        if (lblStatus != null) {
            lblStatus.setText(text);
            FadeTransition f = new FadeTransition(Duration.millis(180), lblStatus);
            f.setFromValue(0.3);
            f.setToValue(1);
            f.play();
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(content);
        a.showAndWait();
    }

    // =====================================================
    // UTILS
    // =====================================================

    private void tuneScrolling() {
        Platform.runLater(() -> {
            smoothScroll(scrollOverview, 0.050);
            smoothScroll(scrollReport, 0.052);
            smoothScroll(scrollStaff, 0.050);
            smoothScroll(scrollApproval, 0.052);
            smoothScroll(scrollSupport, 0.052);
            smoothScroll(scrollManagerChat, 0.058);
            smoothScroll(scrollStock, 0.052);
            smoothScroll(scrollVoucher, 0.052);
            smoothScroll(scrollAi, 0.058);
            hideBars(mainViewStack);
        });
    }

    private void smoothScroll(
            ScrollPane pane,
            double step) {
        if (pane == null) return;
        scrollTargets.put(pane, pane.getVvalue());
        pane.addEventFilter(ScrollEvent.SCROLL, e -> {
            if (e.getDeltaY() == 0) return;
            double strength = Math.max(
                    0.65,
                    Math.min(
                            1.65,
                            Math.abs(e.getDeltaY()) / 40.0));
            double target = scrollTargets.getOrDefault(
                    pane, pane.getVvalue());
            double next = target
                    + (e.getDeltaY() < 0 ? step : -step)
                    * strength;
            scrollTargets.put(
                    pane,
                    Math.max(0, Math.min(1, next)));
            startSmoothScrollTimer();
            e.consume();
        });
    }

    private void startSmoothScrollTimer() {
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
                                    current + distance * 0.24);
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

    private void hideBars(Node root) {
        if (root == null) return;
        root.lookupAll(".scroll-bar").forEach(n -> {
            n.setOpacity(0);
            n.setManaged(false);
            n.setVisible(false);
        });
    }

    private void logAction(String action, String table, int targetId, String desc) {
        String sql = "INSERT INTO manager_action_log(managerID, actionType, targetTable, targetID, description) VALUES(?, ?, ?, ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, managerId());
            ps.setString(2, action);
            ps.setString(3, table);
            if (targetId <= 0) ps.setNull(4, Types.INTEGER); else ps.setInt(4, targetId);
            ps.setString(5, desc);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String searchText(TextField field) {
        return field == null || field.getText() == null ? "" : field.getText().trim().toLowerCase();
    }

    private String fieldText(TextField field) {
        return field == null || field.getText() == null
                ? "" : field.getText().trim();
    }

    private void setFieldText(
            TextField field,
            String value) {
        if (field != null) {
            field.setText(value == null ? "" : value);
        }
    }

    private void setIfBlank(
            TextField field,
            String value) {
        if (field != null
                && (field.getText() == null
                || field.getText().isBlank())) {
            field.setText(value);
        }
    }

    private void setLabelText(
            Label label,
            String value) {
        if (label != null) {
            label.setText(value == null ? "" : value);
        }
    }

    private String labelText(Label label) {
        return label == null || label.getText() == null
                ? "" : label.getText();
    }

    private void bindDates(
            PreparedStatement statement,
            LocalDate from,
            LocalDate to) throws SQLException {
        statement.setDate(1, Date.valueOf(from));
        statement.setDate(2, Date.valueOf(to));
    }

    private double queryDouble(
            Connection connection,
            String sql,
            LocalDate from,
            LocalDate to) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            bindDates(statement, from, to);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? resultSet.getDouble(1) : 0;
            }
        }
    }

    private long queryLong(
            Connection connection,
            String sql,
            LocalDate from,
            LocalDate to) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            bindDates(statement, from, to);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? resultSet.getLong(1) : 0;
            }
        }
    }

    private long queryUniqueCustomers(
            Connection connection,
            LocalDate from,
            LocalDate to) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM (
                  SELECT customerID
                  FROM orders
                  WHERE DATE(setTime) BETWEEN ? AND ?
                    AND customerID IS NOT NULL
                  UNION
                  SELECT customerID
                  FROM transactionhistory
                  WHERE DATE(transDate) BETWEEN ? AND ?
                    AND customerID IS NOT NULL
                ) customer_activity
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(from));
            statement.setDate(2, Date.valueOf(to));
            statement.setDate(3, Date.valueOf(from));
            statement.setDate(4, Date.valueOf(to));
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? resultSet.getLong(1) : 0;
            }
        }
    }

    private long queryLongNoDate(
            Connection connection,
            String sql) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet =
                     statement.executeQuery()) {
            return resultSet.next()
                    ? resultSet.getLong(1) : 0;
        }
    }

    private long parseLongLabel(Label label) {
        String digits = labelText(label)
                .replaceAll("[^0-9]", "");
        if (digits.isBlank()) return 0;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private String csvLine(
            String key,
            String value) {
        return csvCell(key) + "," + csvCell(value) + "\n";
    }

    private String csvCell(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private String safe(String val, String fallback) {
        return val == null || val.isBlank() ? fallback : val;
    }

    private String readableError(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null
                && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank()
                ? "Có lỗi xảy ra khi kết nối dữ liệu."
                : message;
    }

    private String formatDate(Timestamp ts) {
        return ts == null ? "" : dateFmt.format(ts.toLocalDateTime());
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "—" : value.format(dateFmt);
    }

    private String formatInteger(long value) {
        return String.format("%,d", Math.max(0, value))
                .replace(',', '.');
    }

    private String formatMoney(BigDecimal v) {
        if (v == null) v = BigDecimal.ZERO;
        return String.format("%,.0f VNĐ", v.setScale(0, RoundingMode.HALF_UP).doubleValue());
    }

    private String formatXu(double v) {
        return String.format("%,.0f", v);
    }

    private String priorityColor(String priority) {
        if (priority == null) return "#94A3B8";
        if (priority.contains("Khẩn")) return "#F43F5E";
        if (priority.contains("Cao")) return "#F59E0B";
        return "#38BDF8";
    }

    private String rankColor(String rank) {
        if (rank == null) return "#CD7F32";
        return switch (rank) {
            case "Kim Cương" -> "#A78BFA";
            case "Bạch Kim" -> "#38BDF8";
            case "Vàng" -> "#FBBF24";
            case "Bạc" -> "#CBD5E1";
            default -> "#CD7F32";
        };
    }

    private String supportSlaText(LocalDateTime dueAt) {
        if (dueAt == null) return "CHƯA NHẬN";
        LocalDateTime now = attendanceNow();
        if (!dueAt.isAfter(now)) return "QUÁ SLA";
        java.time.Duration remaining =
                java.time.Duration.between(now, dueAt);
        long hours = remaining.toHours();
        long minutes = remaining.toMinutesPart();
        return hours > 0
                ? "CÒN " + hours + "H " + minutes + "P"
                : "CÒN " + Math.max(
                1, remaining.toMinutes()) + "P";
    }

    private String supportSlaColor(LocalDateTime dueAt) {
        if (dueAt == null) return "#94A3B8";
        LocalDateTime now = attendanceNow();
        if (!dueAt.isAfter(now)) return "#F43F5E";
        if (java.time.Duration.between(
                now, dueAt).toHours() < 2) {
            return "#F59E0B";
        }
        return "#10B981";
    }

    private String statusColor(String status) {
        if (status == null) return "#5B5CF0";
        String s = status.toLowerCase();
        if (s.contains("duyệt") || s.contains("hoàn") || s.contains("phản hồi") || s.contains("thành công")) return "#16A34A";
        if (s.contains("chờ") || s.contains("xử lý") || s.contains("mới")) return "#F59E0B";
        if (s.contains("từ chối") || s.contains("lỗi") || s.contains("broken")) return "#EF4444";
        return "#5B5CF0";
    }

    private String transactionIcon(String type) {
        if (type == null) return "💳";
        String t = type.toLowerCase();
        if (t.contains("nạp") || t.contains("điểm danh")) return "💰";
        if (t.contains("thuê")) return "📚";
        if (t.contains("mua")) return "🛒";
        return "💳";
    }

    private String sessionName() {
        return AdminController.loggedInEmployeeName == null || AdminController.loggedInEmployeeName.isBlank()
                ? "Manager"
                : AdminController.loggedInEmployeeName;
    }

    private int managerId() {
        if (AdminController.loggedInEmployeeId > 0) return AdminController.loggedInEmployeeId;
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT employeeID FROM employee WHERE LOWER(role) LIKE '%manager%' OR role LIKE '%quản%' ORDER BY employeeID LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    public static class EmployeeOption {
        int id;
        String name;
        String role;

        EmployeeOption(int id, String name, String role) {
            this.id = id;
            this.name = name;
            this.role = role;
        }

        @Override
        public String toString() {
            return name + " • " + role;
        }
    }
}
