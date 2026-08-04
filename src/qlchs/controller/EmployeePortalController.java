package qlchs.controller;

import javafx.animation.FadeTransition;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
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
import javafx.scene.image.ImageView;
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
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import qlchs.dao.DBConnect;
import qlchs.model.Book;
import qlchs.service.StaffAttendanceService;
import qlchs.service.SupportRoutingService;
import qlchs.ui.BookCoverService;
import qlchs.ui.ThemeUtil;

import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * NhanVien Portal V2
 * - Tách quầy / web.
 * - Hỗ trợ khách có ticket + chat phản hồi.
 * - Giao dịch web có lọc ngày, loại, khách, phân trang.
 * - AI trợ lý nhân viên lưu lịch sử riêng.
 */
public class EmployeePortalController {

    @FXML private Node dashboardView, attendanceView,
            salesView, posOrdersView,
            supportView, tasksView, stockView;
    @FXML private StackPane appRoot, mainViewStack, avatarPane;
    @FXML private VBox sidebar, sidebarIdentity, sidebarBrandIdentity;
    @FXML private HBox topBar;

    @FXML private Label lblStaffName, lblStaffRole, lblStatus;
    @FXML private Label lblOpenSupport, lblOpenTasks, lblLowStock;
    @FXML private Label lblCartTotal, lblSelectedTicket, lblTicketMeta, lblTicketStatus, lblSelectedTicketDetail, lblAiStatus;
    @FXML private Label lblPageKicker, lblPageTitle, lblPageSubtitle, lblPortalClock, lblNotificationCount;
    @FXML private Label lblUrgentSupport, lblUrgentTasks, lblUrgentStock, lblCartItemCount, lblSalesResult;
    @FXML private Label lblRelatedTransactionTitle, lblRelatedTransactionMeta;
    @FXML private Label lblRelatedTransactionAmount, lblRelatedTransactionStatus, lblRelatedTransactionNotice;
    @FXML private Label lblPaymentReference, lblPaymentGuidance;
    @FXML private Label lblPosOrderTitle, lblPosOrderMeta,
            lblPosOrderStatus, lblPosOrderAmount,
            lblPosOrderPayment, lblPosOrderReference,
            lblPosOrderReservation;
    @FXML private Label lblAttendanceServerClock,
            lblAttendanceShiftName, lblAttendanceShiftTime,
            lblAttendanceState, lblAttendanceCheckIn,
            lblAttendanceCheckOut, lblAttendanceWorkTime,
            lblAttendancePolicy;

    @FXML private TextField txtBookSearch, txtSupportSearch,
            txtStockSearch, txtAiInput, txtPaymentReference,
            txtPosOrderSearch, txtPosReconciliationReference;
    @FXML private TextArea txtSupportReply, txtStoreOrderNote,
            txtPosReconciliationNote;
    @FXML private CheckBox chkPaymentReceived;
    @FXML private DatePicker dpPosFrom, dpPosTo;
    @FXML private ComboBox<CustomerOption> cbCustomer;
    @FXML private ComboBox<String> cbPaymentMethod;
    @FXML private ComboBox<String> cbPosPaymentFilter,
            cbPosStatusFilter, cbPosGroupMode;

    @FXML private VBox supportTicketList, customerChatList,
            aiChatList, cartList, taskList, stockList,
            posOrderList, attendanceHistoryList,
            attendanceRequestList;
    @FXML private VBox aiAssistantPanel, relatedTransactionPanel;
    @FXML private Button btnOpenAiPanel, btnSidebarToggle,
            btnThemeToggle, btnRefresh, btnLogout,
            btnAttendanceClockIn, btnAttendanceClockOut;
    @FXML private HBox attendanceWeekContainer;
    @FXML private FlowPane salesBookContainer;
    @FXML private ScrollPane scrollDashboard, scrollSales,
            scrollCart, scrollSupportTickets, scrollCustomerChat,
            scrollAiChat, scrollTasks, scrollStock, scrollPosOrders,
            scrollAttendance;

    @FXML private Button btnNavDashboard, btnNavAttendance,
            btnNavSales,
            btnNavPosOrders, btnNavSupport, btnNavTasks, btnNavStock;

    private final List<CartItem> cart = new ArrayList<>();
    private int selectedTicketId = -1;
    private int selectedTicketCustomerId = -1;
    private int selectedTicketRelatedTransactionId = -1;
    private int selectedPosOrderId = -1;
    private long selectedAttendanceId = -1;
    private String selectedTicketSummary = "";
    private Integer aiSessionId = null;
    private final SupportRoutingService supportRoutingService =
            new SupportRoutingService();
    private final StaffAttendanceService attendanceService =
            new StaffAttendanceService();
    private final Map<ScrollPane, Double> scrollTargets = new HashMap<>();
    private AnimationTimer smoothScrollTimer;
    private Timeline sidebarTimeline;
    private Timeline portalClockTimeline;
    private Timeline supportRealtimeTimeline;
    private Timeline attendanceRefreshTimeline;
    private int supportRealtimeTick;
    private java.time.Duration attendanceServerOffset =
            java.time.Duration.ZERO;
    private LocalDateTime activeAttendanceCheckInAt;
    private boolean sidebarCollapsed = false;
    private boolean darkTheme = true;

    private static final double SIDEBAR_EXPANDED_WIDTH = 232;
    private static final double SIDEBAR_COLLAPSED_WIDTH = 0;
    private static final Path PORTAL_PREFERENCE_FILE = Paths.get(
            System.getProperty("user.home"), ".creativebook", "employee-portal.properties");

    private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DateTimeFormatter attendanceTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm:ss");
    private final DateTimeFormatter attendanceDateTimeFormatter =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DateTimeFormatter attendanceInputFormatter =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DateTimeFormatter attendanceDayFormatter =
            DateTimeFormatter.ofPattern("dd/MM");

    @FXML
    public void initialize() {
        autoSetupDatabase();
        supportRoutingService.ensureSchema();
        attendanceService.ensureSchema();

        if (lblStaffName != null) {
            lblStaffName.setText(sessionEmployeeName());
        }
        if (lblStaffRole != null) {
            lblStaffRole.setText("NHÂN VIÊN • " + sessionEmployeeRole().toUpperCase());
        }

        loadThemePreference();
        renderAvatar();
        setupSidebarClip();
        applyNavigationLabels();
        applySidebarContentState();
        setupSalesOptions();
        setupEnterSearch();
        tuneScrolling();
        syncAttendanceServerClock();
        startPortalClock();
        startSupportRealtimeRefresh();
        startAttendanceRefresh();

        loadCustomers();
        loadStats();
        loadSalesBooks("");
        loadSupportTickets("");
        loadMyTasks();
        loadStock("");
        loadAiHistory();

        switchView(dashboardView, btnNavDashboard);
    }

    // =========================================================
    // SETUP DATABASE PHÒNG TRƯỜNG HỢP MÁY ANH CHƯA CHẠY SQL
    // =========================================================

    private void autoSetupDatabase() {
        try (Connection conn = DBConnect.getConnection(); Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS supportmessage ("
                    + "messageID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "requestID INT NOT NULL,"
                    + "customerID INT NULL,"
                    + "employeeID INT NULL,"
                    + "senderType ENUM('CUSTOMER','EMPLOYEE','MANAGER','ADMIN') NOT NULL,"
                    + "senderName VARCHAR(100),"
                    + "message TEXT NOT NULL,"
                    + "isRead TINYINT(1) DEFAULT 0,"
                    + "readAt DATETIME NULL,"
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
                    + "completedAt DATETIME NULL,"
                    + "relatedSupportRequestID INT NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS employee_transaction_access_log ("
                    + "accessID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "employeeID INT NOT NULL,"
                    + "supportRequestID INT NOT NULL,"
                    + "transactionID INT NOT NULL,"
                    + "accessReason VARCHAR(255),"
                    + "accessedAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "INDEX idx_access_employee (employeeID),"
                    + "INDEX idx_access_ticket (supportRequestID),"
                    + "INDEX idx_access_transaction (transactionID)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

            tryAlter(st, "ALTER TABLE supportrequest ADD COLUMN relatedTransactionID INT NULL");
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
            tryAlter(st, "ALTER TABLE orders ADD COLUMN createdByEmployeeID INT NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN paymentMethod VARCHAR(50) DEFAULT 'Tiền mặt'");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN paymentStatus VARCHAR(30) DEFAULT 'Đã thanh toán'");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN note VARCHAR(255) NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN paymentReference VARCHAR(100) NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN paymentConfirmedAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN paymentConfirmedByEmployeeID INT NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN reconciliationStatus VARCHAR(30) DEFAULT 'Không cần'");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN reconciliationAssignedEmployeeID INT NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN reservationExpiresAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE orders ADD COLUMN stockReservationStatus VARCHAR(30) DEFAULT 'ĐÃ CHỐT'");

            st.execute("CREATE TABLE IF NOT EXISTS pos_payment_audit ("
                    + "auditID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "orderID INT NOT NULL,"
                    + "employeeID INT NOT NULL,"
                    + "actionType VARCHAR(60) NOT NULL,"
                    + "oldPaymentStatus VARCHAR(30) NULL,"
                    + "newPaymentStatus VARCHAR(30) NULL,"
                    + "referenceCode VARCHAR(100) NULL,"
                    + "note TEXT NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "INDEX idx_pos_audit_order (orderID),"
                    + "INDEX idx_pos_audit_employee (employeeID)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 "
                    + "COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS inventory_balance ("
                    + "bookID INT NOT NULL,"
                    + "locationCode VARCHAR(20) NOT NULL,"
                    + "quantity INT NOT NULL DEFAULT 0,"
                    + "updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP "
                    + "ON UPDATE CURRENT_TIMESTAMP,"
                    + "PRIMARY KEY(bookID, locationCode),"
                    + "INDEX idx_inventory_location (locationCode)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 "
                    + "COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS inventory_request ("
                    + "requestID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "bookID INT NOT NULL,"
                    + "employeeID INT NOT NULL,"
                    + "requestQuantity INT NOT NULL,"
                    + "note VARCHAR(255) NULL,"
                    + "status VARCHAR(30) DEFAULT 'Chờ Manager duyệt',"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "decidedAt DATETIME NULL,"
                    + "managerID INT NULL,"
                    + "INDEX idx_inventory_request_employee (employeeID),"
                    + "INDEX idx_inventory_request_status (status)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 "
                    + "COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS inventory_transfer ("
                    + "transferID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "bookID INT NOT NULL,"
                    + "fromLocation VARCHAR(20) NOT NULL,"
                    + "toLocation VARCHAR(20) NOT NULL,"
                    + "quantity INT NOT NULL,"
                    + "status VARCHAR(30) DEFAULT 'Chờ duyệt',"
                    + "requestedByEmployeeID INT NULL,"
                    + "approvedByManagerID INT NULL,"
                    + "receivedByEmployeeID INT NULL,"
                    + "note VARCHAR(255) NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "approvedAt DATETIME NULL,"
                    + "receivedAt DATETIME NULL,"
                    + "INDEX idx_transfer_destination "
                    + "(toLocation, status)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 "
                    + "COLLATE=utf8mb4_unicode_ci");

            st.execute("CREATE TABLE IF NOT EXISTS inventory_audit ("
                    + "auditID INT AUTO_INCREMENT PRIMARY KEY,"
                    + "bookID INT NOT NULL,"
                    + "employeeID INT NULL,"
                    + "actionType VARCHAR(60) NOT NULL,"
                    + "fromLocation VARCHAR(20) NULL,"
                    + "toLocation VARCHAR(20) NULL,"
                    + "quantity INT NOT NULL DEFAULT 0,"
                    + "referenceType VARCHAR(40) NULL,"
                    + "referenceID INT NULL,"
                    + "note VARCHAR(255) NULL,"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "INDEX idx_inventory_audit_book (bookID)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 "
                    + "COLLATE=utf8mb4_unicode_ci");

            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN status VARCHAR(30) DEFAULT 'Thành công'");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN channel VARCHAR(30) DEFAULT 'WEB'");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN referenceCode VARCHAR(100) NULL");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN supportRequestID INT NULL");
            tryAlter(st, "ALTER TABLE transactionhistory ADD COLUMN handledByEmployeeID INT NULL");

            tryAlter(st, "ALTER TABLE book ADD COLUMN linkStatus VARCHAR(30) DEFAULT 'OK'");
            tryAlter(st, "ALTER TABLE book ADD COLUMN lastLinkCheckAt DATETIME NULL");
            tryAlter(st, "ALTER TABLE book ADD COLUMN staffNote VARCHAR(255) NULL");
            tryAlter(st, "ALTER TABLE staff_task ADD COLUMN relatedSupportRequestID INT NULL");

            st.executeUpdate(
                    "INSERT IGNORE INTO inventory_balance("
                            + "bookID, locationCode, quantity) "
                            + "SELECT bookID, 'STORE', "
                            + "GREATEST(COALESCE(quantity,0),0) FROM book");
            st.executeUpdate(
                    "INSERT IGNORE INTO inventory_balance("
                            + "bookID, locationCode, quantity) "
                            + "SELECT bookID, 'WEB', "
                            + "GREATEST(COALESCE(quantity,0),0) FROM book");
            st.executeUpdate(
                    "INSERT IGNORE INTO inventory_balance("
                            + "bookID, locationCode, quantity) "
                            + "SELECT bookID, 'STAFF', 0 FROM book");
            st.executeUpdate(
                    "INSERT IGNORE INTO inventory_balance("
                            + "bookID, locationCode, quantity) "
                            + "SELECT bookID, 'CENTRAL', 0 FROM book");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void tryAlter(Statement st, String sql) {
        try {
            st.execute(sql);
        } catch (Exception ignored) {
        }
    }

    // =========================================================
    // NAVIGATION
    // =========================================================

    @FXML public void showDashboard() {
        loadStats();
        switchView(dashboardView, btnNavDashboard);
    }

    @FXML public void showSales() {
        loadCustomers();
        loadSalesBooks(searchText(txtBookSearch));
        renderCart();
        switchView(salesView, btnNavSales);
    }

    @FXML public void showAttendance() {
        loadAttendanceView();
        switchView(attendanceView, btnNavAttendance);
    }

    @FXML public void showSupport() {
        loadSupportTickets(searchText(txtSupportSearch));
        switchView(supportView, btnNavSupport);
    }

    @FXML public void showPosOrders() {
        configurePosOrderFilters();
        loadPosOrders();
        switchView(posOrdersView, btnNavPosOrders);
    }

    @FXML public void showTasks() {
        loadMyTasks();
        switchView(tasksView, btnNavTasks);
    }

    @FXML public void showStock() {
        loadStock(searchText(txtStockSearch));
        switchView(stockView, btnNavStock);
    }

    private void switchView(Node target, Button activeBtn) {
        setViewVisible(dashboardView, false);
        setViewVisible(attendanceView, false);
        setViewVisible(salesView, false);
        setViewVisible(posOrdersView, false);
        setViewVisible(supportView, false);
        setViewVisible(tasksView, false);
        setViewVisible(stockView, false);

        if (target != null) {
            setViewVisible(target, true);
            FadeTransition fade = new FadeTransition(Duration.millis(190), target);
            fade.setFromValue(0);
            fade.setToValue(1);
            TranslateTransition slide = new TranslateTransition(Duration.millis(210), target);
            slide.setFromY(10);
            slide.setToY(0);
            new ParallelTransition(fade, slide).play();
        }

        updateNav(btnNavDashboard, activeBtn == btnNavDashboard);
        updateNav(btnNavAttendance, activeBtn == btnNavAttendance);
        updateNav(btnNavSales, activeBtn == btnNavSales);
        updateNav(btnNavPosOrders, activeBtn == btnNavPosOrders);
        updateNav(btnNavSupport, activeBtn == btnNavSupport);
        updateNav(btnNavTasks, activeBtn == btnNavTasks);
        updateNav(btnNavStock, activeBtn == btnNavStock);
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
        String kicker = "TRUNG TÂM VẬN HÀNH";
        String title = "Tổng quan ca làm";
        String subtitle = "Theo dõi tình hình cửa hàng và xử lý nhanh những việc cần ưu tiên.";

        if (activeBtn == btnNavAttendance) {
            kicker = "CHẤM CÔNG BẢO MẬT";
            title = "Ca làm của tôi";
            subtitle = "Giờ vào/ra lấy từ máy chủ; mọi chỉnh sửa phải được Manager phê duyệt.";
        } else if (activeBtn == btnNavSales) {
            kicker = "BÁN HÀNG TẠI QUẦY";
            title = "POS cửa hàng";
            subtitle = "Tìm sách, tạo giỏ hàng và phát hành hóa đơn STORE rõ ràng, an toàn.";
        } else if (activeBtn == btnNavPosOrders) {
            kicker = "KIỂM SOÁT THANH TOÁN";
            title = "Đơn POS & Đối soát";
            subtitle = "Xác minh tiền mặt, thẻ và chuyển khoản mà không hiển thị báo cáo doanh thu.";
        } else if (activeBtn == btnNavSupport) {
            kicker = "CHĂM SÓC KHÁCH HÀNG";
            title = "Trung tâm hỗ trợ";
            subtitle = "Tiếp nhận hội thoại, phản hồi khách và chuyển Manager khi cần phê duyệt.";
        } else if (activeBtn == btnNavTasks) {
            kicker = "CÔNG VIỆC TRONG CA";
            title = "Nhiệm vụ của tôi";
            subtitle = "Theo dõi tiến độ những đầu việc Manager đã giao.";
        } else if (activeBtn == btnNavStock) {
            kicker = "VẬN HÀNH KHO";
            title = "Kho sách & liên kết";
            subtitle = "Kiểm tra tồn kho, trạng thái link đọc và ghi chú xử lý.";
        }

        if (lblPageKicker != null) lblPageKicker.setText(kicker);
        if (lblPageTitle != null) lblPageTitle.setText(title);
        if (lblPageSubtitle != null) lblPageSubtitle.setText(subtitle);
    }

    @FXML public void toggleSidebar() {
        if (sidebar == null || (sidebarTimeline != null
                && sidebarTimeline.getStatus() == javafx.animation.Animation.Status.RUNNING)) return;

        sidebarCollapsed = !sidebarCollapsed;
        if (!sidebarCollapsed) {
            sidebar.setManaged(true);
            sidebar.setVisible(true);
            sidebar.setMinWidth(SIDEBAR_COLLAPSED_WIDTH);
            sidebar.setPrefWidth(SIDEBAR_COLLAPSED_WIDTH);
            sidebar.setMaxWidth(SIDEBAR_COLLAPSED_WIDTH);
            if (sidebarIdentity != null) {
                sidebarIdentity.setManaged(true);
                sidebarIdentity.setVisible(true);
            }
            if (sidebarBrandIdentity != null) {
                sidebarBrandIdentity.setManaged(true);
                sidebarBrandIdentity.setVisible(true);
            }
        }

        double targetWidth = sidebarCollapsed ? SIDEBAR_COLLAPSED_WIDTH : SIDEBAR_EXPANDED_WIDTH;
        sidebarTimeline = new Timeline(
                new KeyFrame(Duration.millis(270),
                        new KeyValue(sidebar.prefWidthProperty(), targetWidth, Interpolator.EASE_BOTH),
                        new KeyValue(sidebar.minWidthProperty(), targetWidth, Interpolator.EASE_BOTH),
                        new KeyValue(sidebar.maxWidthProperty(), targetWidth, Interpolator.EASE_BOTH))
        );
        sidebarTimeline.setOnFinished(e -> applySidebarContentState());
        applyNavigationLabels();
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
        if (btnRefresh != null) btnRefresh.setText(sidebarCollapsed ? "↻" : "↻  Làm mới dữ liệu");
        if (btnLogout != null) btnLogout.setText(sidebarCollapsed ? "↪" : "↪  Đăng xuất");
        if (btnSidebarToggle != null) btnSidebarToggle.setText(sidebarCollapsed ? "☰" : "☰");
    }

    private void applyNavigationLabels() {
        setNavText(btnNavDashboard, "⌂", "Tổng quan");
        setNavText(btnNavAttendance, "◷", "Chấm công");
        setNavText(btnNavSales, "▣", "POS tại quầy");
        setNavText(btnNavPosOrders, "▦", "Đơn POS & Đối soát");
        setNavText(btnNavSupport, "◌", "Hỗ trợ khách");
        setNavText(btnNavTasks, "✓", "Công việc");
        setNavText(btnNavStock, "▤", "Kho sách");
    }

    private void setNavText(Button button, String icon, String text) {
        if (button != null) button.setText(sidebarCollapsed ? icon : icon + "   " + text);
    }

    @FXML public void toggleTheme() {
        darkTheme = !darkTheme;
        applyTheme();
        saveThemePreference();
    }

    // =========================================================
    // DASHBOARD
    // =========================================================

    private void loadStats() {
        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM supportrequest "
                            + "WHERE COALESCE(targetRole,'EMPLOYEE')='EMPLOYEE' "
                            + "AND (assignedEmployeeID IS NULL OR assignedEmployeeID=?) "
                            + "AND COALESCE(status,'Mới') "
                            + "NOT IN ('Đã hoàn thành','Đã đóng','Closed')")) {
                ps.setInt(1, currentEmployeeId());
                try (ResultSet rs = ps.executeQuery()) {
                    String count = rs.next() ? String.valueOf(rs.getInt(1)) : "0";
                    lblOpenSupport.setText(count);
                    if (lblUrgentSupport != null) lblUrgentSupport.setText(count + " ticket đang chờ");
                    if (lblNotificationCount != null) lblNotificationCount.setText(count);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(DISTINCT b.bookID) FROM book b "
                            + "LEFT JOIN inventory_balance s "
                            + "ON s.bookID=b.bookID "
                            + "AND s.locationCode='STORE' "
                            + "LEFT JOIN inventory_balance w "
                            + "ON w.bookID=b.bookID "
                            + "AND w.locationCode='WEB' "
                            + "WHERE COALESCE(s.quantity,b.quantity)<10 "
                            + "OR COALESCE(w.quantity,b.quantity)<10 "
                            + "OR COALESCE(b.linkStatus,'OK')<>'OK'");
                 ResultSet rs = ps.executeQuery()) {
                String count = rs.next() ? String.valueOf(rs.getInt(1)) : "0";
                lblLowStock.setText(count);
                if (lblUrgentStock != null) lblUrgentStock.setText(count + " mục cần kiểm tra");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM staff_task "
                            + "WHERE (assignedToEmployeeID=? OR assignedToEmployeeID IS NULL) "
                            + "AND COALESCE(status,'Mới') NOT IN ('Hoàn thành','Đã hoàn thành','Closed')")) {
                ps.setInt(1, currentEmployeeId());
                try (ResultSet rs = ps.executeQuery()) {
                    String count = rs.next() ? String.valueOf(rs.getInt(1)) : "0";
                    if (lblOpenTasks != null) lblOpenTasks.setText(count);
                    if (lblUrgentTasks != null) lblUrgentTasks.setText(count + " nhiệm vụ trong ca");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            lblOpenSupport.setText("0");
            if (lblOpenTasks != null) lblOpenTasks.setText("0");
            lblLowStock.setText("0");
            if (lblUrgentSupport != null) lblUrgentSupport.setText("0 ticket đang chờ");
            if (lblUrgentTasks != null) lblUrgentTasks.setText("0 nhiệm vụ trong ca");
            if (lblUrgentStock != null) lblUrgentStock.setText("0 mục cần kiểm tra");
            if (lblNotificationCount != null) lblNotificationCount.setText("0");
        }
    }

    private HBox compactInfoCard(String title, String desc, String value, String iconText) {
        HBox card = new HBox(12);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14));
        card.getStyleClass().add("activity-card");

        Label icon = new Label(iconText);
        icon.setFont(Font.font(24));
        icon.setMinWidth(34);
        icon.getStyleClass().add("activity-icon");

        VBox txt = new VBox(4);
        Label t = new Label(title);
        t.getStyleClass().add("activity-title");
        Label d = new Label(desc);
        d.setWrapText(true);
        d.getStyleClass().add("activity-copy");
        txt.getChildren().addAll(t, d);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label val = new Label(value);
        val.getStyleClass().add("activity-value");

        card.getChildren().addAll(icon, txt, spacer, val);
        return card;
    }

    // =========================================================
    // CHẤM CÔNG NHÂN VIÊN
    // =========================================================

    private void syncAttendanceServerClock() {
        try {
            LocalDateTime serverNow =
                    attendanceService.loadVietnamServerNow();
            attendanceServerOffset = java.time.Duration.between(
                    LocalDateTime.now(), serverNow);
        } catch (Exception exception) {
            attendanceServerOffset = java.time.Duration.ZERO;
            exception.printStackTrace();
        }
    }

    private LocalDateTime attendanceNow() {
        return LocalDateTime.now().plus(attendanceServerOffset);
    }

    private void startAttendanceRefresh() {
        if (attendanceRefreshTimeline != null) {
            attendanceRefreshTimeline.stop();
        }
        attendanceRefreshTimeline = new Timeline(new KeyFrame(
                Duration.seconds(30),
                event -> {
                    syncAttendanceServerClock();
                    if (attendanceView != null
                            && attendanceView.isVisible()) {
                        loadAttendanceSnapshotOnly();
                    }
                }));
        attendanceRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        attendanceRefreshTimeline.play();
    }

    private void loadAttendanceView() {
        if (attendanceHistoryList == null
                || attendanceRequestList == null) {
            return;
        }
        try {
            syncAttendanceServerClock();
            StaffAttendanceService.AttendanceSnapshot snapshot =
                    attendanceService.loadSnapshot(currentEmployeeId());
            updateAttendanceServerOffset(snapshot.serverNow());
            renderAttendanceSnapshot(snapshot);
            renderAttendanceWeek(
                    attendanceService.loadWeek(currentEmployeeId()));
            renderAttendanceHistory(
                    attendanceService.loadHistory(
                            currentEmployeeId(), 30));
            renderAttendanceRequests(
                    attendanceService.loadCorrectionRequests(
                            currentEmployeeId()));
        } catch (Exception exception) {
            exception.printStackTrace();
            activeAttendanceCheckInAt = null;
            attendanceHistoryList.getChildren().setAll(
                    emptyLabel("Chưa tải được lịch sử chấm công."));
            attendanceRequestList.getChildren().setAll(
                    emptyLabel("Chưa tải được yêu cầu chỉnh công."));
            showAlert(
                    "Không tải được chấm công",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private void loadAttendanceSnapshotOnly() {
        try {
            StaffAttendanceService.AttendanceSnapshot snapshot =
                    attendanceService.loadSnapshot(currentEmployeeId());
            updateAttendanceServerOffset(snapshot.serverNow());
            renderAttendanceSnapshot(snapshot);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void updateAttendanceServerOffset(
            LocalDateTime serverNow) {
        if (serverNow == null) return;
        attendanceServerOffset = java.time.Duration.between(
                LocalDateTime.now(), serverNow);
    }

    private void renderAttendanceSnapshot(
            StaffAttendanceService.AttendanceSnapshot snapshot) {
        if (snapshot == null) return;
        StaffAttendanceService.ShiftInfo shift =
                snapshot.assignedShift();
        StaffAttendanceService.AttendanceEntry entry =
                snapshot.attendance();

        if (shift == null) {
            lblAttendanceShiftName.setText("Ca linh hoạt");
            lblAttendanceShiftTime.setText(
                    "Hôm nay chưa có lịch Manager phân");
        } else {
            lblAttendanceShiftName.setText(
                    safe(shift.shiftName(), "Ca làm"));
            lblAttendanceShiftTime.setText(
                    shift.plannedStart().format(
                            attendanceTimeFormatter)
                            + " – "
                            + shift.plannedEnd().format(
                            attendanceTimeFormatter)
                            + " • "
                            + shift.status());
        }

        StaffAttendanceService.Policy policy = snapshot.policy();
        if (policy != null && policy.requireAssignedShift()) {
            lblAttendancePolicy.setText(
                    "Chỉ được bắt đầu trong ca Manager đã phân • "
                            + "cho phép sớm "
                            + policy.allowedEarlyMinutes()
                            + " phút • trễ sau "
                            + policy.defaultGraceMinutes()
                            + " phút sẽ được ghi nhận.");
        } else {
            lblAttendancePolicy.setText(
                    "Ca linh hoạt đang được bật trong giai đoạn đầu. "
                            + "Khi Manager bật lịch bắt buộc, hệ thống "
                            + "sẽ tự khóa chấm công ngoài ca.");
        }

        if (entry == null) {
            activeAttendanceCheckInAt = null;
            lblAttendanceState.setText("CHƯA BẮT ĐẦU CA");
            setAttendanceStateStyle("attendance-state-idle");
            lblAttendanceCheckIn.setText("—");
            lblAttendanceCheckOut.setText("—");
            lblAttendanceWorkTime.setText("0 phút");
            btnAttendanceClockIn.setDisable(false);
            btnAttendanceClockOut.setDisable(true);
            return;
        }

        lblAttendanceCheckIn.setText(
                entry.checkInAt() == null
                        ? "—"
                        : entry.checkInAt().format(
                                attendanceTimeFormatter)
                        + " • "
                        + safe(entry.checkInStatus(), "Đã ghi nhận"));

        if (entry.isOpen()) {
            activeAttendanceCheckInAt = entry.checkInAt();
            lblAttendanceState.setText("ĐANG TRONG CA");
            setAttendanceStateStyle("attendance-state-active");
            lblAttendanceCheckOut.setText("Chưa kết thúc");
            updateLiveAttendanceWorkTime();
            btnAttendanceClockIn.setDisable(true);
            btnAttendanceClockOut.setDisable(false);
        } else {
            activeAttendanceCheckInAt = null;
            lblAttendanceState.setText("ĐÃ HOÀN THÀNH CA");
            setAttendanceStateStyle("attendance-state-completed");
            lblAttendanceCheckOut.setText(
                    entry.checkOutAt() == null
                            ? "—"
                            : entry.checkOutAt().format(
                                    attendanceTimeFormatter)
                            + " • "
                            + safe(
                                    entry.checkOutStatus(),
                                    "Đã kết thúc"));
            lblAttendanceWorkTime.setText(
                    formatAttendanceMinutes(
                            entry.workMinutes()));
            btnAttendanceClockIn.setDisable(true);
            btnAttendanceClockOut.setDisable(true);
        }
    }

    private void setAttendanceStateStyle(String stateClass) {
        if (lblAttendanceState == null) return;
        lblAttendanceState.getStyleClass().removeAll(
                "attendance-state-idle",
                "attendance-state-active",
                "attendance-state-completed");
        lblAttendanceState.getStyleClass().add(stateClass);
    }

    private void updateLiveAttendanceWorkTime() {
        if (activeAttendanceCheckInAt == null
                || lblAttendanceWorkTime == null) {
            return;
        }
        long minutes = Math.max(
                0,
                java.time.Duration.between(
                        activeAttendanceCheckInAt,
                        attendanceNow()).toMinutes());
        lblAttendanceWorkTime.setText(
                formatAttendanceMinutes((int) minutes)
                        + " • đang chạy");
    }

    @FXML public void handleAttendanceClockIn() {
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Bắt đầu ca làm");
        confirmation.setHeaderText(
                "Chấm công bằng giờ máy chủ Việt Nam?");
        confirmation.setContentText(
                "Thời gian máy cá nhân sẽ không được sử dụng. "
                        + "Sau khi xác nhận, anh không thể tự sửa "
                        + "mốc giờ này.");
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL)
                != ButtonType.OK) {
            return;
        }

        try {
            StaffAttendanceService.ActionResult result =
                    attendanceService.clockIn(
                            currentEmployeeId(),
                            sessionEmployeeName());
            if (!result.success()) {
                showAlert(
                        "Chưa thể bắt đầu ca",
                        result.message(),
                        Alert.AlertType.WARNING);
                loadAttendanceView();
                return;
            }
            loadAttendanceView();
            showReceipt(
                    "Đã bắt đầu ca",
                    result.message(),
                    result.attendance().checkInAt().format(
                            attendanceTimeFormatter),
                    "Giờ Việt Nam từ máy chủ");
            showToast("Đã bắt đầu ca an toàn");
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể bắt đầu ca",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleAttendanceClockOut() {
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Kết thúc ca làm");
        confirmation.setHeaderText(
                "Xác nhận kết thúc ca bằng giờ máy chủ?");
        confirmation.setContentText(
                "Hệ thống sẽ tự tính thời gian làm và ghi "
                        + "nhật ký. Nếu có sai lệch, anh chỉ có "
                        + "thể gửi yêu cầu cho Manager.");
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL)
                != ButtonType.OK) {
            return;
        }

        try {
            StaffAttendanceService.ActionResult result =
                    attendanceService.clockOut(
                            currentEmployeeId(),
                            sessionEmployeeName());
            if (!result.success()) {
                showAlert(
                        "Chưa thể kết thúc ca",
                        result.message(),
                        Alert.AlertType.WARNING);
                loadAttendanceView();
                return;
            }
            loadAttendanceView();
            showReceipt(
                    "Đã kết thúc ca",
                    result.message(),
                    formatAttendanceMinutes(
                            result.attendance().workMinutes()),
                    "Bản ghi chấm công cá nhân");
            showToast("Đã kết thúc ca an toàn");
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không thể kết thúc ca",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleRefreshAttendance() {
        loadAttendanceView();
        showToast("Đã đồng bộ chấm công từ máy chủ");
    }

    private void renderAttendanceWeek(
            List<StaffAttendanceService.ScheduleDay> days) {
        if (attendanceWeekContainer == null) return;
        attendanceWeekContainer.getChildren().clear();
        if (days == null || days.isEmpty()) {
            attendanceWeekContainer.getChildren().add(
                    emptyLabel("Chưa có lịch 7 ngày."));
            return;
        }

        LocalDate today = attendanceNow().toLocalDate();
        for (StaffAttendanceService.ScheduleDay day : days) {
            VBox card = new VBox(7);
            card.getStyleClass().add("attendance-day-card");
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            if (today.equals(day.date())) {
                card.getStyleClass().add("today");
            }
            if (day.attendance() != null) {
                card.getStyleClass().add("worked");
            }

            Label weekday = new Label(
                    weekdayLabel(day.date(), today));
            weekday.getStyleClass().add(
                    "attendance-day-name");
            Label date = new Label(
                    day.date().format(
                            attendanceDayFormatter));
            date.getStyleClass().add(
                    "attendance-day-date");

            String shiftText = day.shift() == null
                    ? "Chưa phân ca"
                    : safe(
                            day.shift().shiftName(),
                            "Ca làm");
            Label shift = new Label(shiftText);
            shift.setWrapText(true);
            shift.getStyleClass().add(
                    "attendance-day-shift");

            String statusText;
            if (day.attendance() == null) {
                statusText = day.shift() == null
                        ? "—" : "Chờ chấm";
            } else if (day.attendance().isOpen()) {
                statusText = "Đang làm";
            } else {
                statusText = formatAttendanceMinutes(
                        day.attendance().workMinutes());
            }
            Label status = new Label(statusText);
            status.getStyleClass().add(
                    "attendance-day-status");

            card.getChildren().addAll(
                    weekday, date, shift, status);
            attendanceWeekContainer.getChildren().add(card);
        }
    }

    private String weekdayLabel(
            LocalDate date,
            LocalDate today) {
        if (date.equals(today)) return "HÔM NAY";
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "THỨ 2";
            case TUESDAY -> "THỨ 3";
            case WEDNESDAY -> "THỨ 4";
            case THURSDAY -> "THỨ 5";
            case FRIDAY -> "THỨ 6";
            case SATURDAY -> "THỨ 7";
            case SUNDAY -> "CHỦ NHẬT";
        };
    }

    private void renderAttendanceHistory(
            List<StaffAttendanceService.AttendanceEntry> entries) {
        attendanceHistoryList.getChildren().clear();
        if (entries == null || entries.isEmpty()) {
            attendanceHistoryList.getChildren().add(
                    emptyLabel(
                            "Chưa có bản ghi. Hãy bắt đầu ca "
                                    + "đầu tiên của anh."));
            return;
        }

        for (StaffAttendanceService.AttendanceEntry entry
                : entries) {
            HBox card = new HBox(12);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add(
                    "attendance-history-card");
            if (!entry.integrityValid()) {
                card.getStyleClass().add(
                        "attendance-integrity-warning");
            }

            Label icon = new Label(
                    entry.integrityValid() ? "✓" : "!");
            icon.getStyleClass().add(
                    "attendance-history-icon");

            VBox details = new VBox(4);
            HBox.setHgrow(details, Priority.ALWAYS);
            Label title = new Label(
                    "Ngày "
                            + entry.attendanceDate().format(
                            DateTimeFormatter.ofPattern(
                                    "dd/MM/yyyy")));
            title.getStyleClass().add(
                    "attendance-history-title");

            String checkOut = entry.checkOutAt() == null
                    ? "Đang trong ca"
                    : entry.checkOutAt().format(
                            attendanceTimeFormatter);
            Label times = new Label(
                    "Vào "
                            + entry.checkInAt().format(
                            attendanceTimeFormatter)
                            + "  →  Ra " + checkOut);
            times.getStyleClass().add(
                    "attendance-history-meta");

            String statusText =
                    safe(entry.checkInStatus(), "Đã ghi nhận");
            if (entry.checkOutStatus() != null
                    && !entry.checkOutStatus().isBlank()) {
                statusText += " • " + entry.checkOutStatus();
            }
            Label status = new Label(statusText);
            status.getStyleClass().add(
                    "attendance-history-status");
            details.getChildren().addAll(title, times, status);

            VBox valueBox = new VBox(4);
            valueBox.setAlignment(Pos.CENTER_RIGHT);
            Label work = new Label(
                    entry.isOpen()
                            ? "ĐANG CHẠY"
                            : formatAttendanceMinutes(
                                    entry.workMinutes()));
            work.getStyleClass().add(
                    "attendance-history-work");
            Label integrity = new Label(
                    entry.integrityValid()
                            ? "BẢN GHI HỢP LỆ"
                            : "CẦN MANAGER KIỂM TRA");
            integrity.getStyleClass().add(
                    entry.integrityValid()
                            ? "attendance-integrity-valid"
                            : "attendance-integrity-invalid");
            valueBox.getChildren().addAll(work, integrity);

            Button request = new Button("Yêu cầu chỉnh");
            request.getStyleClass().add(
                    "attendance-correction-button");
            request.setDisable(entry.isOpen());
            request.setOnAction(event ->
                    showAttendanceCorrectionDialog(entry));

            card.getChildren().addAll(
                    icon, details, valueBox, request);
            attendanceHistoryList.getChildren().add(card);
        }
    }

    private void showAttendanceCorrectionDialog(
            StaffAttendanceService.AttendanceEntry entry) {
        selectedAttendanceId = entry.attendanceId();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Yêu cầu chỉnh công");
        dialog.setHeaderText(
                "Bản ghi ngày "
                        + entry.attendanceDate().format(
                        DateTimeFormatter.ofPattern(
                                "dd/MM/yyyy"))
                        + " • Manager sẽ kiểm tra nhật ký");
        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK, ButtonType.CANCEL);

        TextField requestedIn = new TextField(
                entry.checkInAt() == null
                        ? ""
                        : entry.checkInAt().format(
                        attendanceInputFormatter));
        requestedIn.setPromptText("dd/MM/yyyy HH:mm");
        TextField requestedOut = new TextField(
                entry.checkOutAt() == null
                        ? ""
                        : entry.checkOutAt().format(
                        attendanceInputFormatter));
        requestedOut.setPromptText("dd/MM/yyyy HH:mm");
        TextArea reason = new TextArea();
        reason.setPromptText(
                "Nêu rõ lý do và bằng chứng để Manager đối chiếu "
                        + "(tối thiểu 10 ký tự)...");
        reason.setWrapText(true);
        reason.setPrefRowCount(4);

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(8, 0, 0, 0));
        form.add(new Label("Giờ vào đề nghị"), 0, 0);
        form.add(requestedIn, 1, 0);
        form.add(new Label("Giờ ra đề nghị"), 0, 1);
        form.add(requestedOut, 1, 1);
        form.add(new Label("Lý do"), 0, 2);
        form.add(reason, 1, 2);
        GridPane.setHgrow(requestedIn, Priority.ALWAYS);
        GridPane.setHgrow(requestedOut, Priority.ALWAYS);
        GridPane.setHgrow(reason, Priority.ALWAYS);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().setPrefWidth(570);

        if (dialog.showAndWait().orElse(
                ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        try {
            LocalDateTime checkIn =
                    parseAttendanceInput(requestedIn.getText());
            LocalDateTime checkOut =
                    parseAttendanceInput(requestedOut.getText());
            StaffAttendanceService.ActionResult result =
                    attendanceService.requestCorrection(
                            currentEmployeeId(),
                            selectedAttendanceId,
                            checkIn,
                            checkOut,
                            reason.getText());
            if (!result.success()) {
                showAlert(
                        "Chưa gửi được yêu cầu",
                        result.message(),
                        Alert.AlertType.WARNING);
                return;
            }
            loadAttendanceView();
            showToast(result.message());
        } catch (DateTimeParseException exception) {
            showAlert(
                    "Sai định dạng thời gian",
                    "Hãy nhập theo mẫu dd/MM/yyyy HH:mm, "
                            + "ví dụ 24/07/2026 08:00.",
                    Alert.AlertType.WARNING);
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Không gửi được yêu cầu",
                    readableError(exception),
                    Alert.AlertType.ERROR);
        }
    }

    private LocalDateTime parseAttendanceInput(String value) {
        if (value == null || value.trim().isBlank()) {
            return null;
        }
        return LocalDateTime.parse(
                value.trim(), attendanceInputFormatter);
    }

    private void renderAttendanceRequests(
            List<StaffAttendanceService.CorrectionRequest> requests) {
        attendanceRequestList.getChildren().clear();
        if (requests == null || requests.isEmpty()) {
            attendanceRequestList.getChildren().add(
                    emptyLabel(
                            "Chưa có yêu cầu chỉnh công."));
            return;
        }

        for (StaffAttendanceService.CorrectionRequest request
                : requests) {
            VBox card = new VBox(7);
            card.getStyleClass().add(
                    "attendance-request-card");

            HBox header = new HBox(8);
            header.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(
                    "Yêu cầu #"
                            + request.requestId()
                            + " • Công #"
                            + request.attendanceId());
            title.getStyleClass().add(
                    "attendance-request-title");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label status = new Label(
                    safe(request.status(), "Chờ Manager duyệt"));
            status.getStyleClass().add(
                    "attendance-request-status");
            String normalized = safe(
                    request.status(), "").toLowerCase();
            if (normalized.contains("duyệt")
                    && !normalized.contains("chờ")) {
                status.getStyleClass().add("approved");
            } else if (normalized.contains("từ chối")
                    || normalized.contains("hủy")) {
                status.getStyleClass().add("rejected");
            }
            header.getChildren().addAll(
                    title, spacer, status);

            Label proposed = new Label(
                    "Đề nghị: "
                            + formatAttendanceDateTime(
                            request.requestedCheckIn())
                            + "  →  "
                            + formatAttendanceDateTime(
                            request.requestedCheckOut()));
            proposed.setWrapText(true);
            proposed.getStyleClass().add(
                    "attendance-request-meta");

            Label reason = new Label(
                    "Lý do: "
                            + safe(
                            request.reason(),
                            "Không có nội dung"));
            reason.setWrapText(true);
            reason.getStyleClass().add(
                    "attendance-request-copy");
            card.getChildren().addAll(
                    header, proposed, reason);

            if (request.managerNote() != null
                    && !request.managerNote().isBlank()) {
                Label managerNote = new Label(
                        "Manager: " + request.managerNote());
                managerNote.setWrapText(true);
                managerNote.getStyleClass().add(
                        "attendance-manager-note");
                card.getChildren().add(managerNote);
            }
            attendanceRequestList.getChildren().add(card);
        }
    }

    private String formatAttendanceDateTime(
            LocalDateTime value) {
        return value == null
                ? "Giữ nguyên"
                : value.format(attendanceDateTimeFormatter);
    }

    private String formatAttendanceMinutes(int minutes) {
        int safeMinutes = Math.max(0, minutes);
        int hours = safeMinutes / 60;
        int remaining = safeMinutes % 60;
        if (hours == 0) return remaining + " phút";
        if (remaining == 0) return hours + " giờ";
        return hours + " giờ " + remaining + " phút";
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

    // =========================================================
    // SALES / STORE ORDER
    // =========================================================

    private void loadCustomers() {
        if (cbCustomer == null) return;
        List<CustomerOption> customers = new ArrayList<>();
        customers.add(new CustomerOption(-1, "Khách lẻ", "", ""));
        String sql = "SELECT customerID, customerName, username, NPhone FROM customer ORDER BY customerName";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                customers.add(new CustomerOption(
                        rs.getInt("customerID"),
                        rs.getString("customerName"),
                        rs.getString("username"),
                        rs.getString("NPhone")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        cbCustomer.getItems().setAll(customers);
        if (!customers.isEmpty() && cbCustomer.getValue() == null) cbCustomer.setValue(customers.get(0));
    }

    @FXML public void handleSearchBook() {
        loadSalesBooks(searchText(txtBookSearch));
    }

    private void loadSalesBooks(String keyword) {
        if (salesBookContainer == null) return;
        salesBookContainer.getChildren().clear();
        String sql = "SELECT bookID, bookName, author, price, quantity FROM book WHERE 1=1 ";
        if (!keyword.isBlank()) {
            sql += "AND (LOWER(bookName) LIKE ? OR LOWER(author) LIKE ?) ";
        }
        sql += "ORDER BY bookID DESC LIMIT 60";

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!keyword.isBlank()) {
                String kw = "%" + keyword.toLowerCase() + "%";
                ps.setString(1, kw);
                ps.setString(2, kw);
            }
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                int count = 0;
                while (rs.next()) {
                    has = true;
                    count++;
                    salesBookContainer.getChildren().add(createSaleBookCard(mapBook(rs)));
                }
                if (!has) salesBookContainer.getChildren().add(emptyLabel("Không tìm thấy sách"));
                if (lblSalesResult != null) {
                    lblSalesResult.setText(has ? count + " đầu sách phù hợp" : "Không có kết quả phù hợp");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            salesBookContainer.getChildren().add(emptyLabel("Không tải được danh sách sách"));
            if (lblSalesResult != null) lblSalesResult.setText("Không tải được dữ liệu");
        }
    }

    private BookItem mapBook(ResultSet rs) throws SQLException {
        BookItem b = new BookItem();
        b.id = rs.getInt("bookID");
        b.name = rs.getString("bookName");
        b.author = rs.getString("author");
        b.price = rs.getBigDecimal("price") == null ? BigDecimal.ZERO : rs.getBigDecimal("price");
        b.quantity = rs.getInt("quantity");
        return b;
    }

    private VBox createSaleBookCard(BookItem book) {
        VBox card = new VBox(11);
        card.setPrefWidth(205);
        card.setMinWidth(205);
        card.setMaxWidth(205);
        card.setPadding(new Insets(12));
        card.getStyleClass().add("pos-book-card");
        card.setCursor(javafx.scene.Cursor.HAND);

        StackPane cover = new StackPane();
        cover.setPrefSize(181, 138);
        cover.setMinSize(181, 138);
        cover.setMaxSize(181, 138);
        cover.getStyleClass().add("pos-cover");

        Book displayBook = new Book();
        displayBook.setBookId(book.id);
        displayBook.setBookName(book.name);
        displayBook.setAuthor(book.author);
        ImageView coverImage = new ImageView(BookCoverService.getCover(displayBook));
        coverImage.setFitWidth(181);
        coverImage.setFitHeight(138);
        coverImage.setPreserveRatio(false);
        coverImage.setSmooth(true);
        Rectangle coverClip = new Rectangle(181, 138);
        coverClip.setArcWidth(26);
        coverClip.setArcHeight(26);
        coverImage.setClip(coverClip);

        VBox coverText = new VBox(4);
        coverText.setAlignment(Pos.BOTTOM_LEFT);
        coverText.setPadding(new Insets(12));
        StackPane.setAlignment(coverText, Pos.BOTTOM_LEFT);
        Label coverBrand = new Label("CREATIVE BOOK");
        coverBrand.getStyleClass().add("cover-brand");
        Label shortName = new Label(shortBookTitle(book.name));
        shortName.setWrapText(true);
        shortName.setMaxWidth(150);
        shortName.getStyleClass().add("cover-title");
        coverText.getChildren().addAll(coverBrand, shortName);
        cover.getChildren().addAll(coverImage, coverText);

        Label title = new Label(book.name);
        title.setWrapText(true);
        title.setMinHeight(42);
        title.setMaxHeight(42);
        title.getStyleClass().add("pos-book-title");

        Label author = new Label(book.author);
        author.setWrapText(true);
        author.getStyleClass().add("pos-book-author");

        Label price = new Label(formatMoney(book.price));
        price.getStyleClass().add("pos-book-price");

        Label stock = new Label(book.quantity <= 0 ? "Hết hàng" : "Còn " + book.quantity + " cuốn");
        stock.getStyleClass().add(book.quantity <= 0 ? "stock-chip-out" : "stock-chip");

        Button add = new Button(book.quantity <= 0 ? "Hết hàng" : "+  Thêm vào hóa đơn");
        add.getStyleClass().add("primary-button");
        add.setMaxWidth(Double.MAX_VALUE);
        add.setDisable(book.quantity <= 0);
        add.setOnAction(e -> addToCart(book));

        card.getChildren().addAll(cover, title, author, price, stock, add);
        ThemeUtil.hoverLift(card);
        return card;
    }

    private void addToCart(BookItem book) {
        for (CartItem item : cart) {
            if (item.book.id == book.id) {
                if (item.quantity + 1 > book.quantity) {
                    showAlert("Không đủ tồn kho", "Sách này chỉ còn " + book.quantity + " cuốn.", Alert.AlertType.WARNING);
                    return;
                }
                item.quantity++;
                renderCart();
                return;
            }
        }
        CartItem item = new CartItem();
        item.book = book;
        item.quantity = 1;
        cart.add(item);
        renderCart();
    }

    private void renderCart() {
        if (cartList == null) return;
        cartList.getChildren().clear();
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem item : cart) {
            BigDecimal line = item.book.price.multiply(BigDecimal.valueOf(item.quantity));
            total = total.add(line);

            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(12));
            row.getStyleClass().add("cart-row");

            VBox txt = new VBox(4);
            Label name = new Label(item.book.name);
            name.setWrapText(true);
            name.getStyleClass().add("cart-book-title");
            Label sub = new Label("SL: " + item.quantity + " • " + formatMoney(line));
            sub.getStyleClass().add("cart-book-meta");
            txt.getChildren().addAll(name, sub);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button minus = new Button("-");
            minus.getStyleClass().add("qty-button");
            minus.setOnAction(e -> {
                item.quantity--;
                if (item.quantity <= 0) cart.remove(item);
                renderCart();
            });

            Button plus = new Button("+");
            plus.getStyleClass().add("qty-button");
            plus.setOnAction(e -> {
                if (item.quantity + 1 > item.book.quantity) {
                    showAlert("Không đủ tồn kho", "Sách này chỉ còn " + item.book.quantity + " cuốn.", Alert.AlertType.WARNING);
                    return;
                }
                item.quantity++;
                renderCart();
            });

            row.getChildren().addAll(txt, spacer, minus, plus);
            cartList.getChildren().add(row);
        }

        if (cart.isEmpty()) cartList.getChildren().add(emptyLabel("Giỏ hàng đang trống"));
        lblCartTotal.setText(formatMoney(total));
        if (lblCartItemCount != null) {
            int quantity = cart.stream().mapToInt(item -> item.quantity).sum();
            lblCartItemCount.setText(quantity + " sản phẩm");
        }
    }

    @FXML public void handleClearCart() {
        cart.clear();
        renderCart();
    }

    @FXML public void handleCreateStoreOrder() {
        if (cart.isEmpty()) {
            showAlert("Chưa có sách", "Vui lòng thêm sách vào hóa đơn.", Alert.AlertType.WARNING);
            return;
        }

        int employeeId = currentEmployeeId();
        if (employeeId <= 0) {
            showAlert("Thiếu nhân viên", "Không xác định được employeeID. Anh kiểm tra tài khoản nhân viên đã liên kết bảng employee chưa.", Alert.AlertType.ERROR);
            return;
        }

        CustomerOption customer = cbCustomer == null ? null : cbCustomer.getValue();
        BigDecimal total = cartTotal();
        String paymentMethod = cbPaymentMethod == null || cbPaymentMethod.getValue() == null
                ? "Tiền mặt" : cbPaymentMethod.getValue();
        String paymentReference = txtPaymentReference == null
                || txtPaymentReference.getText() == null
                ? "" : txtPaymentReference.getText().trim();
        boolean paymentReceived = chkPaymentReceived != null
                && chkPaymentReceived.isSelected();
        if ("Tiền mặt".equals(paymentMethod) && !paymentReceived) {
            showAlert(
                    "Chưa xác nhận nhận tiền",
                    "Nhân viên phải trực tiếp xác nhận đã nhận đủ tiền mặt "
                            + "trước khi phát hành hóa đơn.",
                    Alert.AlertType.WARNING);
            return;
        }
        if ("Thẻ ngân hàng".equals(paymentMethod)
                && (!paymentReceived || paymentReference.isBlank())) {
            showAlert(
                    "Thiếu xác nhận máy POS",
                    "Thanh toán thẻ cần xác nhận đã thành công và nhập "
                            + "mã giao dịch/mã máy POS.",
                    Alert.AlertType.WARNING);
            return;
        }
        if ("Chuyển khoản".equals(paymentMethod)
                && paymentReceived
                && paymentReference.isBlank()) {
            showAlert(
                    "Thiếu mã chuyển khoản",
                    "Đã xác nhận nhận tiền thì cần nhập mã tham chiếu "
                            + "chuyển khoản để có thể đối soát.",
                    Alert.AlertType.WARNING);
            return;
        }
        boolean pendingBankTransfer =
                "Chuyển khoản".equals(paymentMethod)
                        && !paymentReceived;
        String paymentStatus = pendingBankTransfer
                ? "Chờ xác nhận" : "Đã thanh toán";
        String reconciliationStatus = pendingBankTransfer
                ? "Cần đối soát" : "Không cần";
        String stockReservationStatus = pendingBankTransfer
                ? "GIỮ CHỖ" : "ĐÃ CHỐT";
        String orderNote = txtStoreOrderNote == null || txtStoreOrderNote.getText() == null
                || txtStoreOrderNote.getText().isBlank()
                ? "Hóa đơn tạo tại quầy"
                : txtStoreOrderNote.getText().trim();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận hóa đơn STORE");
        confirm.setHeaderText("Kiểm tra trước khi phát hành hóa đơn");
        confirm.setContentText(
                "Khách hàng: " + (customer == null ? "Khách lẻ" : customer.name)
                        + "\nSố sản phẩm: " + cart.stream().mapToInt(item -> item.quantity).sum()
                        + "\nThanh toán: " + paymentMethod
                        + "\nTrạng thái: " + paymentStatus
                        + (pendingBankTransfer
                                ? "\nTồn kho được giữ tối đa 15 phút để xác minh."
                                : "")
                        + "\nTổng cộng: " + formatMoney(total));
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        String insertOrder = "INSERT INTO orders("
                + "customerID, employeeID, setTime, total, orderSource, "
                + "createdByEmployeeID, paymentMethod, paymentStatus, note, "
                + "paymentReference, paymentConfirmedAt, "
                + "paymentConfirmedByEmployeeID, reconciliationStatus, "
                + "reservationExpiresAt, stockReservationStatus) "
                + "VALUES(?, ?, NOW(), ?, 'STORE', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String insertDetail = "INSERT INTO orderdetails(orderID, bookID, quantity, price, total) VALUES(?, ?, ?, ?, ?)";
        String updateStock = "UPDATE book SET quantity = quantity - ? WHERE bookID = ? AND quantity >= ?";

        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            int orderId;

            try (PreparedStatement ps = conn.prepareStatement(insertOrder, Statement.RETURN_GENERATED_KEYS)) {
                if (customer == null || customer.id <= 0) ps.setNull(1, Types.INTEGER);
                else ps.setInt(1, customer.id);

                ps.setInt(2, employeeId);
                ps.setBigDecimal(3, total);
                ps.setInt(4, employeeId);
                ps.setString(5, paymentMethod);
                ps.setString(6, paymentStatus);
                ps.setString(7, orderNote);
                if (paymentReference.isBlank()) {
                    ps.setNull(8, Types.VARCHAR);
                } else {
                    ps.setString(8, paymentReference);
                }
                if (paymentReceived) {
                    ps.setTimestamp(9, Timestamp.valueOf(
                            LocalDateTime.now()));
                    ps.setInt(10, employeeId);
                } else {
                    ps.setNull(9, Types.TIMESTAMP);
                    ps.setNull(10, Types.INTEGER);
                }
                ps.setString(11, reconciliationStatus);
                if (pendingBankTransfer) {
                    ps.setTimestamp(12, Timestamp.valueOf(
                            LocalDateTime.now().plusMinutes(15)));
                } else {
                    ps.setNull(12, Types.TIMESTAMP);
                }
                ps.setString(13, stockReservationStatus);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Không lấy được OrderID");
                    orderId = keys.getInt(1);
                }
            }

            for (CartItem item : cart) {
                try (PreparedStatement upd = conn.prepareStatement(updateStock)) {
                    upd.setInt(1, item.quantity);
                    upd.setInt(2, item.book.id);
                    upd.setInt(3, item.quantity);
                    if (upd.executeUpdate() == 0) {
                        conn.rollback();
                        showAlert("Không đủ tồn kho", "Sách \"" + item.book.name + "\" không đủ số lượng.", Alert.AlertType.WARNING);
                        return;
                    }
                }
                syncStoreInventoryBalance(conn, item.book.id);

                try (PreparedStatement ps = conn.prepareStatement(insertDetail)) {
                    BigDecimal lineTotal = item.book.price.multiply(BigDecimal.valueOf(item.quantity));
                    ps.setInt(1, orderId);
                    ps.setInt(2, item.book.id);
                    ps.setInt(3, item.quantity);
                    ps.setBigDecimal(4, item.book.price);
                    ps.setBigDecimal(5, lineTotal);
                    ps.executeUpdate();
                }
            }

            insertPosPaymentAudit(
                    conn,
                    orderId,
                    "TẠO ĐƠN",
                    null,
                    paymentStatus,
                    paymentReference,
                    pendingBankTransfer
                            ? "Chuyển khoản chưa được xác nhận; giữ tồn 15 phút."
                            : "Nhân viên xác nhận thanh toán tại quầy.");
            conn.commit();
            cart.clear();
            renderCart();
            if (txtStoreOrderNote != null) txtStoreOrderNote.clear();
            if (cbPaymentMethod != null) cbPaymentMethod.setValue("Tiền mặt");
            if (txtPaymentReference != null) txtPaymentReference.clear();
            if (chkPaymentReceived != null) {
                chkPaymentReceived.setSelected(false);
            }
            loadStats();
            if (posOrdersView != null && posOrdersView.isVisible()) {
                loadPosOrders();
            }
            loadSalesBooks(searchText(txtBookSearch));
            showReceipt(
                    pendingBankTransfer
                            ? "Đã tạo đơn chờ xác nhận"
                            : "Tạo hóa đơn tại quầy thành công",
                    "Hóa đơn #" + orderId,
                    pendingBankTransfer
                            ? "CHỜ ĐỐI SOÁT" : formatMoney(total),
                    "STORE");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi tạo hóa đơn", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private BigDecimal cartTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart) {
            total = total.add(item.book.price.multiply(BigDecimal.valueOf(item.quantity)));
        }
        return total;
    }

    // =========================================================
    // POS ORDERS + PAYMENT RECONCILIATION
    // =========================================================

    @FXML public void handleFilterPosOrders() {
        if (dpPosFrom != null && dpPosTo != null
                && dpPosFrom.getValue() != null
                && dpPosTo.getValue() != null
                && dpPosFrom.getValue().isAfter(
                        dpPosTo.getValue())) {
            showAlert(
                    "Khoảng ngày chưa đúng",
                    "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.",
                    Alert.AlertType.WARNING);
            return;
        }
        loadPosOrders();
    }

    private void loadPosOrders() {
        if (posOrderList == null) return;
        posOrderList.getChildren().clear();
        selectedPosOrderId = -1;
        clearPosOrderDetail();

        String keyword = searchText(txtPosOrderSearch);
        String payment = cbPosPaymentFilter == null
                ? "Tất cả" : safe(
                        cbPosPaymentFilter.getValue(), "Tất cả");
        String status = cbPosStatusFilter == null
                ? "Tất cả" : safe(
                        cbPosStatusFilter.getValue(), "Tất cả");

        StringBuilder sql = new StringBuilder(
                "SELECT o.OrderID, o.setTime, o.paymentMethod, "
                        + "o.paymentStatus, o.reconciliationStatus, "
                        + "o.reconciliationAssignedEmployeeID, "
                        + "o.createdByEmployeeID, o.paymentReference, "
                        + "o.stockReservationStatus, "
                        + "o.reservationExpiresAt, c.customerName, "
                        + "e.employeeName creatorName "
                        + "FROM orders o "
                        + "LEFT JOIN customer c "
                        + "ON c.customerID=o.customerID "
                        + "LEFT JOIN employee e "
                        + "ON e.employeeID=COALESCE("
                        + "o.createdByEmployeeID,o.employeeID) "
                        + "WHERE COALESCE(o.orderSource,'STORE')='STORE' "
                        + "AND (COALESCE(o.createdByEmployeeID,"
                        + "o.employeeID)=? "
                        + "OR o.reconciliationAssignedEmployeeID=? "
                        + "OR (COALESCE(o.reconciliationStatus,'Không cần') "
                        + "IN ('Cần đối soát','Đang xử lý') "
                        + "AND o.reconciliationAssignedEmployeeID IS NULL)) ");
        List<Object> parameters = new ArrayList<>();
        parameters.add(currentEmployeeId());
        parameters.add(currentEmployeeId());

        if (dpPosFrom != null && dpPosFrom.getValue() != null) {
            sql.append("AND DATE(o.setTime)>=? ");
            parameters.add(Date.valueOf(dpPosFrom.getValue()));
        }
        if (dpPosTo != null && dpPosTo.getValue() != null) {
            sql.append("AND DATE(o.setTime)<=? ");
            parameters.add(Date.valueOf(dpPosTo.getValue()));
        }
        if (!"Tất cả".equals(payment)) {
            sql.append("AND o.paymentMethod=? ");
            parameters.add(payment);
        }
        if (!"Tất cả".equals(status)) {
            if ("Cần đối soát".equals(status)) {
                sql.append("AND COALESCE(o.reconciliationStatus,'Không cần') "
                        + "IN ('Cần đối soát','Đang xử lý') ");
            } else {
                sql.append("AND o.paymentStatus=? ");
                parameters.add(status);
            }
        }
        if (!keyword.isBlank()) {
            sql.append("AND (CAST(o.OrderID AS CHAR) LIKE ? "
                    + "OR LOWER(COALESCE(c.customerName,'')) LIKE ? "
                    + "OR LOWER(COALESCE(o.paymentReference,'')) LIKE ?) ");
            String like = "%" + keyword.toLowerCase() + "%";
            parameters.add(like);
            parameters.add(like);
            parameters.add(like);
        }
        sql.append("ORDER BY o.setTime DESC, o.OrderID DESC LIMIT 300");

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                ps.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                String lastGroup = null;
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    Timestamp time = rs.getTimestamp("setTime");
                    String group = posOrderGroupLabel(time);
                    if (!group.equals(lastGroup)) {
                        Label header = new Label(group);
                        header.getStyleClass().add(
                                "pos-order-group-header");
                        posOrderList.getChildren().add(header);
                        lastGroup = group;
                    }
                    posOrderList.getChildren().add(
                            createPosOrderCard(rs));
                }
                if (!has) {
                    posOrderList.getChildren().add(emptyLabel(
                            "Không có đơn POS phù hợp trong phạm vi "
                                    + "được phép xem."));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            posOrderList.getChildren().add(emptyLabel(
                    "Không tải được danh sách đơn POS."));
        }
    }

    private String posOrderGroupLabel(Timestamp timestamp) {
        if (timestamp == null) return "Không rõ thời gian";
        LocalDate date = timestamp.toLocalDateTime().toLocalDate();
        String mode = cbPosGroupMode == null
                ? "Theo ngày" : safe(
                        cbPosGroupMode.getValue(), "Theo ngày");
        return switch (mode) {
            case "Theo năm" -> "NĂM " + date.getYear();
            case "Theo tháng" ->
                    String.format("THÁNG %02d/%d",
                            date.getMonthValue(), date.getYear());
            default ->
                    String.format("%02d/%02d/%d",
                            date.getDayOfMonth(),
                            date.getMonthValue(),
                            date.getYear());
        };
    }

    private HBox createPosOrderCard(ResultSet rs)
            throws SQLException {
        int orderId = rs.getInt("OrderID");
        String method = safe(
                rs.getString("paymentMethod"), "Tiền mặt");
        String paymentStatus = safe(
                rs.getString("paymentStatus"), "Đã thanh toán");
        String reconciliation = safe(
                rs.getString("reconciliationStatus"), "Không cần");
        String customer = safe(
                rs.getString("customerName"), "Khách lẻ");
        String creator = safe(
                rs.getString("creatorName"), "Nhân viên");
        Timestamp time = rs.getTimestamp("setTime");

        HBox card = new HBox(13);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14));
        card.getStyleClass().add("pos-order-card");

        Label icon = new Label(paymentMethodIcon(method));
        icon.getStyleClass().add("pos-order-icon");

        VBox body = new VBox(5);
        Label title = new Label(
                "Hóa đơn #" + orderId + "  •  " + method);
        title.getStyleClass().add("activity-title");
        Label meta = new Label(
                customer + "  •  " + creator + "  •  "
                        + formatDate(time));
        meta.setWrapText(true);
        meta.getStyleClass().add("activity-copy");
        HBox badges = new HBox(7,
                badge(paymentStatus, statusColor(paymentStatus)),
                badge(reconciliation,
                        reconciliation.contains("Cần")
                                || reconciliation.contains("Đang")
                                ? "#F59E0B" : "#16A34A"));
        body.getChildren().addAll(title, meta, badges);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label masked = new Label("•••• VNĐ");
        masked.getStyleClass().add("pos-order-masked");
        Button open = ThemeUtil.ghostBtn("Xem nghiệp vụ");
        open.setOnAction(event -> selectPosOrder(orderId));
        card.getChildren().addAll(
                icon, body, spacer, masked, open);
        return card;
    }

    private String paymentMethodIcon(String method) {
        if ("Chuyển khoản".equals(method)) return "↔";
        if ("Thẻ ngân hàng".equals(method)) return "▰";
        return "₫";
    }

    private void selectPosOrder(int orderId) {
        selectedPosOrderId = orderId;
        String sql = "SELECT o.*, c.customerName, "
                + "e.employeeName creatorName "
                + "FROM orders o "
                + "LEFT JOIN customer c "
                + "ON c.customerID=o.customerID "
                + "LEFT JOIN employee e "
                + "ON e.employeeID=COALESCE("
                + "o.createdByEmployeeID,o.employeeID) "
                + "WHERE o.OrderID=? "
                + "AND COALESCE(o.orderSource,'STORE')='STORE' "
                + "AND (COALESCE(o.createdByEmployeeID,"
                + "o.employeeID)=? "
                + "OR o.reconciliationAssignedEmployeeID=? "
                + "OR (COALESCE(o.reconciliationStatus,'Không cần') "
                + "IN ('Cần đối soát','Đang xử lý') "
                + "AND o.reconciliationAssignedEmployeeID IS NULL))";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            ps.setInt(2, currentEmployeeId());
            ps.setInt(3, currentEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    clearPosOrderDetail();
                    showAlert(
                            "Không có quyền xem",
                            "Đơn này không thuộc phạm vi công việc "
                                    + "của tài khoản hiện tại.",
                            Alert.AlertType.WARNING);
                    return;
                }
                int creatorId = rs.getObject("createdByEmployeeID") == null
                        ? rs.getInt("employeeID")
                        : rs.getInt("createdByEmployeeID");
                Integer assignedId = (Integer) rs.getObject(
                        "reconciliationAssignedEmployeeID");
                boolean mayViewAmount =
                        creatorId == currentEmployeeId()
                                || (assignedId != null
                                && assignedId == currentEmployeeId());
                String method = safe(
                        rs.getString("paymentMethod"), "Tiền mặt");
                String paymentStatus = safe(
                        rs.getString("paymentStatus"), "Đã thanh toán");
                String reconciliation = safe(
                        rs.getString("reconciliationStatus"), "Không cần");
                String customer = safe(
                        rs.getString("customerName"), "Khách lẻ");

                lblPosOrderTitle.setText(
                        "Hóa đơn #" + orderId + " • " + customer);
                lblPosOrderMeta.setText(
                        safe(rs.getString("creatorName"), "Nhân viên")
                                + "  •  "
                                + formatDate(rs.getTimestamp("setTime")));
                lblPosOrderStatus.setText(reconciliation);
                lblPosOrderAmount.setText(
                        mayViewAmount
                                ? formatMoney(rs.getBigDecimal("total"))
                                : "•••• VNĐ");
                lblPosOrderPayment.setText(
                        "Phương thức: " + method
                                + "  •  " + paymentStatus);
                lblPosOrderReference.setText(
                        "Mã tham chiếu: "
                                + safe(
                                rs.getString("paymentReference"),
                                "Chưa có"));
                Timestamp expires =
                        rs.getTimestamp("reservationExpiresAt");
                lblPosOrderReservation.setText(
                        "Tồn kho: "
                                + safe(
                                rs.getString(
                                        "stockReservationStatus"),
                                "ĐÃ CHỐT")
                                + (expires == null
                                ? ""
                                : "  •  hết hạn "
                                + formatDate(expires)));
                if (txtPosReconciliationReference != null) {
                    txtPosReconciliationReference.setText(
                            safe(rs.getString(
                                    "paymentReference"), ""));
                }
                if (mayViewAmount) {
                    insertPosPaymentAudit(
                            conn,
                            orderId,
                            "XEM CHI TIẾT GIÁ TRỊ",
                            paymentStatus,
                            paymentStatus,
                            rs.getString("paymentReference"),
                            "Mở chi tiết nghiệp vụ đối soát.");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            clearPosOrderDetail();
            showAlert(
                    "Không tải được đơn",
                    e.getMessage(),
                    Alert.AlertType.ERROR);
        }
    }

    private void clearPosOrderDetail() {
        if (lblPosOrderTitle != null) {
            lblPosOrderTitle.setText("Chưa chọn hóa đơn");
        }
        if (lblPosOrderMeta != null) {
            lblPosOrderMeta.setText(
                    "Chọn một đơn ở danh sách bên trái.");
        }
        if (lblPosOrderStatus != null) lblPosOrderStatus.setText("—");
        if (lblPosOrderAmount != null) {
            lblPosOrderAmount.setText("•••• VNĐ");
        }
        if (lblPosOrderPayment != null) {
            lblPosOrderPayment.setText("Phương thức: —");
        }
        if (lblPosOrderReference != null) {
            lblPosOrderReference.setText("Mã tham chiếu: —");
        }
        if (lblPosOrderReservation != null) {
            lblPosOrderReservation.setText("Tồn kho: —");
        }
        if (txtPosReconciliationReference != null) {
            txtPosReconciliationReference.clear();
        }
        if (txtPosReconciliationNote != null) {
            txtPosReconciliationNote.clear();
        }
    }

    @FXML public void handleClaimPosReconciliation() {
        if (!requireSelectedPosOrder()) return;
        String sql = "UPDATE orders SET "
                + "reconciliationAssignedEmployeeID=?, "
                + "reconciliationStatus='Đang xử lý' "
                + "WHERE OrderID=? "
                + "AND COALESCE(orderSource,'STORE')='STORE' "
                + "AND COALESCE(reconciliationStatus,'Không cần') "
                + "IN ('Cần đối soát','Đang xử lý') "
                + "AND (reconciliationAssignedEmployeeID IS NULL "
                + "OR reconciliationAssignedEmployeeID=?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            try {
                ps.setInt(1, currentEmployeeId());
                ps.setInt(2, selectedPosOrderId);
                ps.setInt(3, currentEmployeeId());
                if (ps.executeUpdate() == 0) {
                    conn.rollback();
                    showAlert(
                            "Không thể nhận xử lý",
                            "Đơn đã được người khác nhận "
                                    + "hoặc không cần đối soát.",
                            Alert.AlertType.WARNING);
                    loadPosOrders();
                    return;
                }
                insertPosPaymentAudit(
                        conn, selectedPosOrderId,
                        "NHẬN ĐỐI SOÁT", null, null, null,
                        reconciliationNote(
                                "Nhân viên nhận xử lý."));
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            selectPosOrder(selectedPosOrderId);
            loadPosOrdersKeepingSelection(selectedPosOrderId);
            showToast("Đã nhận đối soát hóa đơn");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi nhận đối soát",
                    e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleConfirmPosPayment() {
        if (!requireSelectedPosOrder()) return;
        String reference = txtPosReconciliationReference == null
                || txtPosReconciliationReference.getText() == null
                ? ""
                : txtPosReconciliationReference.getText().trim();
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String select = "SELECT paymentMethod, paymentStatus, "
                        + "createdByEmployeeID, employeeID, "
                        + "reconciliationAssignedEmployeeID "
                        + "FROM orders WHERE OrderID=? FOR UPDATE";
                String method;
                String oldStatus;
                int creator;
                Integer assigned;
                try (PreparedStatement ps =
                             conn.prepareStatement(select)) {
                    ps.setInt(1, selectedPosOrderId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException(
                                    "Không tìm thấy hóa đơn.");
                        }
                        method = safe(
                                rs.getString("paymentMethod"),
                                "Tiền mặt");
                        oldStatus = safe(
                                rs.getString("paymentStatus"),
                                "Chờ xác nhận");
                        creator =
                                rs.getObject("createdByEmployeeID") == null
                                        ? rs.getInt("employeeID")
                                        : rs.getInt(
                                                "createdByEmployeeID");
                        assigned = (Integer) rs.getObject(
                                "reconciliationAssignedEmployeeID");
                    }
                }
                boolean authorized = creator == currentEmployeeId()
                        || (assigned != null
                        && assigned == currentEmployeeId());
                if (!authorized) {
                    throw new SQLException(
                            "Anh cần nhận xử lý đối soát trước.");
                }
                if (("Chuyển khoản".equals(method)
                        || "Thẻ ngân hàng".equals(method))
                        && reference.isBlank()) {
                    throw new SQLException(
                            "Cần nhập mã tham chiếu trước khi "
                                    + "xác nhận đã nhận tiền.");
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE orders SET paymentStatus='Đã thanh toán', "
                                + "paymentReference=?, "
                                + "paymentConfirmedAt=NOW(), "
                                + "paymentConfirmedByEmployeeID=?, "
                                + "reconciliationStatus='Đã xử lý', "
                                + "reconciliationAssignedEmployeeID=?, "
                                + "stockReservationStatus='ĐÃ CHỐT', "
                                + "reservationExpiresAt=NULL "
                                + "WHERE OrderID=?")) {
                    if (reference.isBlank()) {
                        ps.setNull(1, Types.VARCHAR);
                    } else {
                        ps.setString(1, reference);
                    }
                    ps.setInt(2, currentEmployeeId());
                    ps.setInt(3, currentEmployeeId());
                    ps.setInt(4, selectedPosOrderId);
                    ps.executeUpdate();
                }
                insertPosPaymentAudit(
                        conn, selectedPosOrderId,
                        "XÁC NHẬN NHẬN TIỀN",
                        oldStatus, "Đã thanh toán", reference,
                        reconciliationNote(
                                "Đã xác minh khoản thanh toán."));
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            int keep = selectedPosOrderId;
            loadPosOrdersKeepingSelection(keep);
            showToast("Đã xác nhận thanh toán hóa đơn #" + keep);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Chưa thể xác nhận",
                    e.getMessage(),
                    Alert.AlertType.WARNING);
        }
    }

    @FXML public void handleFlagPosReconciliation() {
        if (!requireSelectedPosOrder()) return;
        String note = reconciliationNote(
                "Chưa nhận được tiền / thông tin chưa khớp.");
        String sql = "UPDATE orders SET paymentStatus='Chờ xác nhận', "
                + "reconciliationStatus='Đang xử lý', "
                + "reconciliationAssignedEmployeeID=? "
                + "WHERE OrderID=? AND (COALESCE("
                + "createdByEmployeeID,employeeID)=? "
                + "OR reconciliationAssignedEmployeeID=? "
                + "OR reconciliationAssignedEmployeeID IS NULL)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            try {
                ps.setInt(1, currentEmployeeId());
                ps.setInt(2, selectedPosOrderId);
                ps.setInt(3, currentEmployeeId());
                ps.setInt(4, currentEmployeeId());
                if (ps.executeUpdate() == 0) {
                    throw new SQLException(
                            "Hóa đơn đã thuộc người xử lý khác.");
                }
                insertPosPaymentAudit(
                        conn, selectedPosOrderId,
                        "BÁO CHƯA NHẬN TIỀN",
                        null, "Chờ xác nhận",
                        txtPosReconciliationReference == null
                                || txtPosReconciliationReference
                                .getText() == null
                                ? ""
                                : txtPosReconciliationReference
                                .getText().trim(),
                        note);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            int keep = selectedPosOrderId;
            loadPosOrdersKeepingSelection(keep);
            showToast("Đã chuyển hóa đơn sang đối soát");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Không thể đánh dấu",
                    e.getMessage(),
                    Alert.AlertType.WARNING);
        }
    }

    @FXML public void handleCancelPendingPosOrder() {
        if (!requireSelectedPosOrder()) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Hủy đơn chờ thanh toán");
        confirm.setHeaderText("Hoàn lại toàn bộ tồn kho đã giữ?");
        confirm.setContentText(
                "Chỉ đơn chưa nhận tiền và đang GIỮ CHỖ mới được hủy. "
                        + "Thao tác sẽ được lưu nhật ký.");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL)
                != ButtonType.OK) return;

        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String select = "SELECT paymentStatus, "
                        + "stockReservationStatus, "
                        + "createdByEmployeeID, employeeID, "
                        + "reconciliationAssignedEmployeeID "
                        + "FROM orders WHERE OrderID=? FOR UPDATE";
                String oldStatus;
                String stockState;
                int creator;
                Integer assigned;
                try (PreparedStatement ps =
                             conn.prepareStatement(select)) {
                    ps.setInt(1, selectedPosOrderId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException(
                                "Không tìm thấy hóa đơn.");
                        oldStatus = safe(
                                rs.getString("paymentStatus"), "");
                        stockState = safe(
                                rs.getString(
                                        "stockReservationStatus"), "");
                        creator =
                                rs.getObject("createdByEmployeeID") == null
                                        ? rs.getInt("employeeID")
                                        : rs.getInt(
                                                "createdByEmployeeID");
                        assigned = (Integer) rs.getObject(
                                "reconciliationAssignedEmployeeID");
                    }
                }
                if (creator != currentEmployeeId()
                        && (assigned == null
                        || assigned != currentEmployeeId())) {
                    throw new SQLException(
                            "Anh không phải người tạo hoặc người "
                                    + "đang đối soát đơn này.");
                }
                if (!"Chờ xác nhận".equals(oldStatus)
                        || !"GIỮ CHỖ".equals(stockState)) {
                    throw new SQLException(
                            "Chỉ đơn chờ xác nhận và đang giữ chỗ "
                                    + "mới được hoàn tồn.");
                }

                String detailSql = "SELECT bookID, quantity "
                        + "FROM orderdetails WHERE orderID=?";
                try (PreparedStatement detail =
                             conn.prepareStatement(detailSql)) {
                    detail.setInt(1, selectedPosOrderId);
                    try (ResultSet rs = detail.executeQuery()) {
                        while (rs.next()) {
                            try (PreparedStatement restore =
                                         conn.prepareStatement(
                                                 "UPDATE book SET "
                                                         + "quantity=quantity+? "
                                                         + "WHERE bookID=?")) {
                                restore.setInt(
                                        1, rs.getInt("quantity"));
                                restore.setInt(
                                        2, rs.getInt("bookID"));
                                restore.executeUpdate();
                            }
                            syncStoreInventoryBalance(
                                    conn, rs.getInt("bookID"));
                        }
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE orders SET paymentStatus='Đã hủy', "
                                + "reconciliationStatus='Đã xử lý', "
                                + "stockReservationStatus='ĐÃ HOÀN', "
                                + "reservationExpiresAt=NULL "
                                + "WHERE OrderID=?")) {
                    ps.setInt(1, selectedPosOrderId);
                    ps.executeUpdate();
                }
                insertPosPaymentAudit(
                        conn, selectedPosOrderId,
                        "HỦY ĐƠN VÀ HOÀN TỒN",
                        oldStatus, "Đã hủy", null,
                        reconciliationNote(
                                "Đơn chờ thanh toán bị hủy; "
                                        + "đã hoàn tồn đúng một lần."));
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            int cancelled = selectedPosOrderId;
            loadPosOrders();
            loadSalesBooks(searchText(txtBookSearch));
            loadStock(searchText(txtStockSearch));
            showToast("Đã hủy đơn #" + cancelled + " và hoàn tồn");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Không thể hủy đơn",
                    e.getMessage(),
                    Alert.AlertType.WARNING);
        }
    }

    private boolean requireSelectedPosOrder() {
        if (selectedPosOrderId > 0) return true;
        showAlert(
                "Chưa chọn hóa đơn",
                "Anh chọn một hóa đơn ở danh sách trước.",
                Alert.AlertType.WARNING);
        return false;
    }

    private void loadPosOrdersKeepingSelection(int orderId) {
        loadPosOrders();
        if (orderId > 0) selectPosOrder(orderId);
    }

    private String reconciliationNote(String fallback) {
        if (txtPosReconciliationNote == null
                || txtPosReconciliationNote.getText() == null
                || txtPosReconciliationNote.getText().isBlank()) {
            return fallback;
        }
        return txtPosReconciliationNote.getText().trim();
    }

    private void insertPosPaymentAudit(
            Connection conn,
            int orderId,
            String action,
            String oldStatus,
            String newStatus,
            String reference,
            String note) throws SQLException {
        String sql = "INSERT INTO pos_payment_audit("
                + "orderID, employeeID, actionType, oldPaymentStatus, "
                + "newPaymentStatus, referenceCode, note) "
                + "VALUES(?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            ps.setInt(2, currentEmployeeId());
            ps.setString(3, action);
            ps.setString(4, oldStatus);
            ps.setString(5, newStatus);
            ps.setString(6, reference);
            ps.setString(7, note);
            ps.executeUpdate();
        }
    }

    // =========================================================
    // SUPPORT TICKETS + CUSTOMER CHAT
    // =========================================================

    @FXML public void handleSearchSupport() {
        loadSupportTickets(searchText(txtSupportSearch));
    }

    private void loadSupportTickets(String keyword) {
        if (supportTicketList == null) return;
        supportTicketList.getChildren().clear();

        String sql = "SELECT sr.*, c.customerName, c.username, c.NPhone FROM supportrequest sr "
                + "LEFT JOIN customer c ON sr.customerID = c.customerID "
                + "WHERE COALESCE(sr.targetRole,'EMPLOYEE')='EMPLOYEE' "
                + "AND (sr.assignedEmployeeID IS NULL OR sr.assignedEmployeeID=?) "
                + "AND COALESCE(sr.status,'Mới') "
                + "NOT IN ('Đã hoàn thành','Đã đóng','Closed') ";
        if (!keyword.isBlank()) {
            sql += "AND (LOWER(COALESCE(sr.issueType,'')) LIKE ? OR LOWER(COALESCE(sr.title,'')) LIKE ? "
                    + "OR LOWER(COALESCE(sr.details,'')) LIKE ? OR LOWER(COALESCE(c.customerName,'')) LIKE ? "
                    + "OR LOWER(COALESCE(c.username,'')) LIKE ? OR LOWER(COALESCE(c.NPhone,'')) LIKE ?) ";
        }
        sql += "ORDER BY CASE COALESCE(sr.priority,'Bình thường') "
                + "WHEN 'Khẩn cấp' THEN 0 WHEN 'Cao' THEN 1 "
                + "WHEN 'Bình thường' THEN 2 ELSE 3 END, "
                + "CASE COALESCE(sr.status,'Mới') "
                + "WHEN 'Mới' THEN 0 WHEN 'Đang xử lý' THEN 1 "
                + "WHEN 'Đã phản hồi' THEN 2 ELSE 3 END, "
                + "sr.createdAt DESC LIMIT 80";

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentEmployeeId());
            if (!keyword.isBlank()) {
                String kw = "%" + keyword.toLowerCase() + "%";
                for (int i = 2; i <= 7; i++) ps.setString(i, kw);
            }

            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    supportTicketList.getChildren().add(createTicketCard(rs));
                }
                if (!has) supportTicketList.getChildren().add(emptyLabel("Không có ticket đang mở"));
            }
        } catch (Exception e) {
            e.printStackTrace();
            supportTicketList.getChildren().add(emptyLabel("Không tải được ticket hỗ trợ"));
        }
    }

    private VBox createTicketCard(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int customerId = rs.getInt("customerID");
        String customer = safe(rs.getString("customerName"), "Khách hàng #" + customerId);
        String issue = safe(rs.getString("issueType"), "Yêu cầu hỗ trợ");
        String title = safe(rs.getString("title"), issue);
        String details = safe(rs.getString("details"), "");
        String status = safe(rs.getString("status"), "Mới");
        String priority = safe(rs.getString("priority"), "Bình thường");
        int relatedTransactionId = rs.getInt("relatedTransactionID");
        if (rs.wasNull()) relatedTransactionId = -1;
        Timestamp createdAt = rs.getTimestamp("createdAt");

        VBox card = new VBox(8);
        card.setPadding(new Insets(14));
        card.setStyle(id == selectedTicketId
                ? "-fx-background-color: #EEF2FF; -fx-background-radius: 18; -fx-border-color: #5B5CF0; -fx-border-radius: 18;"
                : ThemeUtil.card());
        card.setCursor(javafx.scene.Cursor.HAND);

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label icon = new Label(statusIcon(status));
        icon.setFont(Font.font(20));
        Label main = new Label("#" + id + " • " + issue);
        main.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 13.5));
        main.setTextFill(Color.web("#182033"));
        top.getChildren().addAll(icon, main);

        Label customerLabel = new Label(customer + " • " + formatDate(createdAt));
        customerLabel.setTextFill(Color.web("#64708D"));
        customerLabel.setFont(Font.font(12));

        Label titleLabel = new Label(title);
        titleLabel.setWrapText(true);
        titleLabel.setTextFill(Color.web("#182033"));
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 13));

        HBox badges = new HBox(8, badge(status, statusColor(status)), badge(priority, "#F59E0B"));
        if (relatedTransactionId > 0) {
            badges.getChildren().add(badge("Có giao dịch liên quan", "#5B5CF0"));
        }
        card.getChildren().addAll(top, customerLabel, titleLabel, badges);
        final int linkedTransactionId = relatedTransactionId;
        card.setOnMouseClicked(e -> selectTicket(
                id, customerId, linkedTransactionId,
                customer, issue, title, details, status));
        return card;
    }

    private void selectTicket(
            int id,
            int customerId,
            int relatedTransactionId,
            String customerName,
            String issue,
            String title,
            String details,
            String status) {
        selectedTicketId = id;
        selectedTicketCustomerId = customerId;
        selectedTicketRelatedTransactionId = relatedTransactionId;
        selectedTicketSummary = "Ticket #" + id + " • " + issue + " • " + customerName + "\n" + title + "\n" + details;

        lblSelectedTicket.setText("Ticket #" + id + " • " + customerName);
        lblTicketMeta.setText(issue + " • " + title);
        lblTicketStatus.setText(status);
        lblSelectedTicketDetail.setText(details == null || details.isBlank() ? "Không có mô tả chi tiết" : details);
        txtSupportReply.clear();

        ensureInitialSupportMessage(id, customerId, customerName, details, title);
        markCustomerMessagesRead(id);
        loadCustomerChat(id);
        loadRelatedTransactionForSelectedTicket();
        loadSupportTickets(searchText(txtSupportSearch));
    }

    private void loadRelatedTransactionForSelectedTicket() {
        hideRelatedTransactionPanel();
        if (selectedTicketId <= 0 || selectedTicketRelatedTransactionId <= 0
                || relatedTransactionPanel == null) return;

        relatedTransactionPanel.setVisible(true);
        relatedTransactionPanel.setManaged(true);

        if (!isTicketOwnedByCurrentEmployee()) {
            lblRelatedTransactionTitle.setText("Giao dịch được bảo vệ");
            lblRelatedTransactionMeta.setText("Ticket #" + selectedTicketId + " có dữ liệu giao dịch liên quan");
            lblRelatedTransactionAmount.setText("•••• Xu");
            lblRelatedTransactionStatus.setText("CHƯA CẤP QUYỀN");
            lblRelatedTransactionNotice.setText(
                    "Nhấn “Nhận xử lý” để hệ thống xác nhận anh là nhân viên phụ trách. "
                            + "Chỉ sau đó thông tin giao dịch mới được hiển thị.");
            return;
        }

        String sql = "SELECT th.id, th.transType, th.amount, th.transDate, "
                + "th.description, COALESCE(th.status,'Thành công') status "
                + "FROM supportrequest sr "
                + "INNER JOIN transactionhistory th ON th.id=sr.relatedTransactionID "
                + "WHERE sr.id=? AND sr.customerID=? AND th.customerID=sr.customerID "
                + "AND sr.relatedTransactionID=? AND sr.assignedEmployeeID=? "
                + "AND COALESCE(sr.targetRole,'EMPLOYEE')='EMPLOYEE' "
                + "AND COALESCE(sr.status,'Mới') NOT IN ('Đã hoàn thành','Đã đóng','Closed') "
                + "LIMIT 1";

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, selectedTicketId);
            ps.setInt(2, selectedTicketCustomerId);
            ps.setInt(3, selectedTicketRelatedTransactionId);
            ps.setInt(4, currentEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    showProtectedTransactionMessage(
                            "Không thể mở giao dịch vì dữ liệu không khớp với ticket hoặc quyền xử lý đã hết.");
                    return;
                }

                String type = safe(rs.getString("transType"), "Giao dịch");
                String description = safe(rs.getString("description"), "Không có mô tả");
                String status = safe(rs.getString("status"), "Thành công");
                double amount = rs.getDouble("amount");
                Timestamp transactionDate = rs.getTimestamp("transDate");

                lblRelatedTransactionTitle.setText(
                        transactionIcon(type) + "  Giao dịch #" + rs.getInt("id") + " • " + type);
                lblRelatedTransactionMeta.setText(
                        description + "  •  " + formatDate(transactionDate));
                lblRelatedTransactionAmount.setText(
                        (isIncome(type) ? "+" : "-") + formatXu(amount) + " Xu");
                lblRelatedTransactionStatus.setText(status);
                lblRelatedTransactionNotice.setText(
                        "Thông tin này chỉ được mở trong phạm vi ticket #" + selectedTicketId
                                + " và không cho phép xem các giao dịch khác của khách.");
                logTransactionAccess();
            }
        } catch (Exception e) {
            e.printStackTrace();
            showProtectedTransactionMessage("Không tải được giao dịch liên quan: " + e.getMessage());
        }
    }

    private boolean isTicketOwnedByCurrentEmployee() {
        if (selectedTicketId <= 0 || currentEmployeeId() <= 0) return false;
        String sql = "SELECT COUNT(*) FROM supportrequest "
                + "WHERE id=? AND assignedEmployeeID=? "
                + "AND COALESCE(targetRole,'EMPLOYEE')='EMPLOYEE' "
                + "AND COALESCE(status,'Mới') NOT IN ('Đã hoàn thành','Đã đóng','Closed')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, selectedTicketId);
            ps.setInt(2, currentEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void logTransactionAccess() {
        String sql = "INSERT INTO employee_transaction_access_log("
                + "employeeID, supportRequestID, transactionID, accessReason"
                + ") VALUES(?, ?, ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentEmployeeId());
            ps.setInt(2, selectedTicketId);
            ps.setInt(3, selectedTicketRelatedTransactionId);
            ps.setString(4, "Xem giao dịch liên quan để xử lý ticket");
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showProtectedTransactionMessage(String message) {
        if (lblRelatedTransactionTitle != null) lblRelatedTransactionTitle.setText("Giao dịch được bảo vệ");
        if (lblRelatedTransactionMeta != null) lblRelatedTransactionMeta.setText("Không hiển thị dữ liệu ngoài phạm vi ticket");
        if (lblRelatedTransactionAmount != null) lblRelatedTransactionAmount.setText("•••• Xu");
        if (lblRelatedTransactionStatus != null) lblRelatedTransactionStatus.setText("BẢO VỆ");
        if (lblRelatedTransactionNotice != null) lblRelatedTransactionNotice.setText(message);
    }

    private void hideRelatedTransactionPanel() {
        if (relatedTransactionPanel != null) {
            relatedTransactionPanel.setVisible(false);
            relatedTransactionPanel.setManaged(false);
        }
    }

    private void ensureInitialSupportMessage(int requestId, int customerId, String customerName, String details, String title) {
        String countSql = "SELECT COUNT(*) FROM supportmessage WHERE requestID=?";
        String insertSql = "INSERT INTO supportmessage(requestID, customerID, senderType, senderName, message) VALUES(?, ?, 'CUSTOMER', ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement count = conn.prepareStatement(countSql)) {
            count.setInt(1, requestId);
            try (ResultSet rs = count.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) return;
            }
            try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                ins.setInt(1, requestId);
                ins.setInt(2, customerId);
                ins.setString(3, customerName);
                ins.setString(4, (details == null || details.isBlank()) ? safe(title, "Khách cần hỗ trợ") : details);
                ins.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void markCustomerMessagesRead(int requestId) {
        String sql = "UPDATE supportmessage SET isRead=1, readAt=NOW() WHERE requestID=? AND senderType='CUSTOMER'";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadCustomerChat(int requestId) {
        if (customerChatList == null) return;
        customerChatList.getChildren().clear();

        String sql = "SELECT * FROM supportmessage WHERE requestID=? ORDER BY createdAt ASC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    boolean mine = !"CUSTOMER".equalsIgnoreCase(rs.getString("senderType"));
                    customerChatList.getChildren().add(chatBubble(
                            rs.getString("senderName"),
                            rs.getString("message"),
                            formatDate(rs.getTimestamp("createdAt")),
                            mine
                    ));
                }
                if (!has) customerChatList.getChildren().add(emptyLabel("Chưa có tin nhắn"));
            }
        } catch (Exception e) {
            e.printStackTrace();
            customerChatList.getChildren().add(emptyLabel("Không tải được chat"));
        }

        Platform.runLater(() -> {
            if (scrollCustomerChat != null) scrollCustomerChat.setVvalue(1.0);
        });
    }

    @FXML public void handleAcceptTicket() {
        if (selectedTicketId <= 0) {
            showAlert("Chưa chọn ticket", "Anh chọn một ticket trước đã.", Alert.AlertType.WARNING);
            return;
        }

        String sql = "UPDATE supportrequest "
                + "SET status='Đang xử lý', assignedEmployeeID=?, handledByName=? "
                + "WHERE id=? AND COALESCE(targetRole,'EMPLOYEE')='EMPLOYEE' "
                + "AND COALESCE(status,'Mới') NOT IN ('Đã hoàn thành','Đã đóng','Closed') "
                + "AND (assignedEmployeeID IS NULL OR assignedEmployeeID=?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int employeeId = currentEmployeeId();
            if (employeeId <= 0) {
                showAlert(
                        "Phiên đăng nhập không hợp lệ",
                        "Không xác định được tài khoản Nhân viên. Vui lòng đăng nhập lại.",
                        Alert.AlertType.ERROR);
                return;
            }
            ps.setInt(1, employeeId);
            ps.setString(2, sessionEmployeeName());
            ps.setInt(3, selectedTicketId);
            ps.setInt(4, employeeId);
            if (ps.executeUpdate() == 0) {
                showAlert(
                        "Ticket không còn khả dụng",
                        "Ticket này đã được nhân viên khác nhận hoặc đã kết thúc.",
                        Alert.AlertType.WARNING);
                loadSupportTickets(searchText(txtSupportSearch));
                hideRelatedTransactionPanel();
                return;
            }
            lblTicketStatus.setText("Đang xử lý");
            loadRelatedTransactionForSelectedTicket();
            loadSupportTickets(searchText(txtSupportSearch));
            showToast("Đã nhận xử lý ticket #" + selectedTicketId);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không nhận xử lý được: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleSendSupportReply() {
        if (selectedTicketId <= 0) {
            showAlert("Chưa chọn ticket", "Anh chọn ticket cần phản hồi trước.", Alert.AlertType.WARNING);
            return;
        }
        if (!isTicketOwnedByCurrentEmployee()) {
            showAlert(
                    "Chưa nhận xử lý",
                    "Anh cần nhấn “Nhận xử lý” trước khi phản hồi ticket này.",
                    Alert.AlertType.WARNING);
            return;
        }

        String msg = txtSupportReply.getText() == null ? "" : txtSupportReply.getText().trim();
        if (msg.isBlank()) {
            showAlert("Thiếu nội dung", "Nhập nội dung phản hồi cho khách.", Alert.AlertType.WARNING);
            return;
        }

        String insert = "INSERT INTO supportmessage(requestID, customerID, employeeID, senderType, senderName, message, isRead) VALUES(?, ?, ?, ?, ?, ?, 0)";
        String update = "UPDATE supportrequest SET status='Đã phản hồi', assignedEmployeeID=?, handledByName=?, lastReplyAt=NOW() WHERE id=?";
        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(insert)) {
                ps.setInt(1, selectedTicketId);
                ps.setInt(2, selectedTicketCustomerId);
                ps.setInt(3, currentEmployeeId());
                ps.setString(4, "EMPLOYEE");
                ps.setString(5, sessionEmployeeName());
                ps.setString(6, msg);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(update)) {
                ps.setInt(1, currentEmployeeId());
                ps.setString(2, sessionEmployeeName());
                ps.setInt(3, selectedTicketId);
                ps.executeUpdate();
            }
            txtSupportReply.clear();
            lblTicketStatus.setText("Đã phản hồi");
            loadCustomerChat(selectedTicketId);
            loadSupportTickets(searchText(txtSupportSearch));
            showToast("Đã gửi phản hồi cho khách");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi gửi phản hồi", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleCompleteTicket() {
        if (selectedTicketId <= 0) {
            showAlert("Chưa chọn ticket", "Anh chọn ticket cần hoàn thành trước.", Alert.AlertType.WARNING);
            return;
        }
        if (!isTicketOwnedByCurrentEmployee()) {
            showAlert(
                    "Không có quyền hoàn thành",
                    "Ticket này chưa được giao cho tài khoản nhân viên hiện tại.",
                    Alert.AlertType.WARNING);
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Hoàn thành ticket");
        confirm.setHeaderText(null);
        confirm.setContentText("Xác nhận hoàn thành ticket #" + selectedTicketId + "?\nTicket sẽ biến mất khỏi danh sách đang mở.");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        String sql = "UPDATE supportrequest SET status='Đã hoàn thành', resolvedAt=NOW(), closedAt=NOW(), assignedEmployeeID=?, handledByName=? WHERE id=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentEmployeeId());
            ps.setString(2, sessionEmployeeName());
            ps.setInt(3, selectedTicketId);
            ps.executeUpdate();

            selectedTicketId = -1;
            selectedTicketCustomerId = -1;
            selectedTicketRelatedTransactionId = -1;
            selectedTicketSummary = "";
            lblSelectedTicket.setText("Chưa chọn ticket");
            lblTicketMeta.setText("Chọn ticket ở danh sách bên trái để xem chi tiết.");
            lblTicketStatus.setText("—");
            lblSelectedTicketDetail.setText("");
            customerChatList.getChildren().clear();
            customerChatList.getChildren().add(emptyLabel("Ticket đã hoàn thành."));
            hideRelatedTransactionPanel();
            loadSupportTickets(searchText(txtSupportSearch));
            loadStats();
            showReceipt("Hoàn thành hỗ trợ", "Ticket đã được đóng", "DONE", "SUPPORT");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi hoàn thành", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleAiSuggestReply() {
        if (selectedTicketId <= 0) {
            txtSupportReply.setText("Dạ em đã tiếp nhận yêu cầu của anh/chị. Bên em sẽ kiểm tra và phản hồi lại sớm nhất ạ.");
            return;
        }
        String suggestion = generateSupportReply(selectedTicketSummary);
        txtSupportReply.setText(suggestion);
        showToast("AI đã gợi ý phản hồi khách");
    }


    // =========================================================
    // MY TASKS FROM MANAGER
    // =========================================================

    private void loadMyTasks() {
        if (taskList == null) return;
        taskList.getChildren().clear();

        String sql = "SELECT st.*, e.employeeName managerName FROM staff_task st "
                + "LEFT JOIN employee e ON st.assignedByManagerID=e.employeeID "
                + "WHERE st.assignedToEmployeeID=? AND COALESCE(st.status,'Mới') IN ('Mới','Đang làm') "
                + "ORDER BY CASE st.priority WHEN 'Khẩn cấp' THEN 0 WHEN 'Cao' THEN 1 WHEN 'Bình thường' THEN 2 ELSE 3 END, st.createdAt DESC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    taskList.getChildren().add(createTaskCard(rs));
                }
                if (!has) {
                    taskList.getChildren().add(emptyLabel("Chưa có công việc Manager giao."));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            taskList.getChildren().add(emptyLabel("Không tải được công việc của tôi."));
        }
    }

    private HBox createTaskCard(ResultSet rs) throws SQLException {
        int taskId = rs.getInt("taskID");
        int relatedSupportId = rs.getInt("relatedSupportRequestID");
        String title = rs.getString("title");
        String details = safe(rs.getString("details"), "");
        String priority = safe(rs.getString("priority"), "Bình thường");
        String status = safe(rs.getString("status"), "Mới");
        String managerName = safe(rs.getString("managerName"), "Manager");

        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(15));
        row.setStyle(ThemeUtil.card());

        Label icon = new Label(priority.contains("Khẩn") || priority.contains("Cao") ? "🔥" : "📌");
        icon.setFont(Font.font(28));
        icon.setMinWidth(42);

        VBox body = new VBox(6);
        Label main = new Label("#" + taskId + " • " + title);
        main.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 15));
        main.setTextFill(Color.web("#182033"));
        Label sub = new Label("Manager: " + managerName + " • " + status + " • " + formatDate(rs.getTimestamp("createdAt")));
        sub.setTextFill(Color.web("#64708D"));
        sub.setWrapText(true);
        Label detail = new Label(details);
        detail.setWrapText(true);
        detail.setTextFill(Color.web("#7D869E"));
        HBox badges = new HBox(8, badge(priority, priorityColor(priority)), badge(status, statusColor(status)));
        body.getChildren().addAll(main, sub, detail, badges);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button accept = ThemeUtil.ghostBtn("Nhận việc");
        accept.setDisable("Đang làm".equals(status));
        accept.setOnAction(e -> updateTaskStatus(taskId, "Đang làm", relatedSupportId));

        Button done = ThemeUtil.primaryBtn("Hoàn thành");
        done.setOnAction(e -> updateTaskStatus(taskId, "Hoàn thành", relatedSupportId));

        row.getChildren().addAll(icon, body, spacer, accept, done);
        return row;
    }

    private void updateTaskStatus(int taskId, String status, int relatedSupportId) {
        String sql = "UPDATE staff_task SET status=?, completedAt=" + ("Hoàn thành".equals(status) ? "NOW()" : "NULL") + " WHERE taskID=? AND assignedToEmployeeID=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, taskId);
            ps.setInt(3, currentEmployeeId());
            ps.executeUpdate();

            if (relatedSupportId > 0) {
                try (PreparedStatement msg = conn.prepareStatement("INSERT INTO supportmessage(requestID, employeeID, senderType, senderName, message) VALUES(?, ?, 'EMPLOYEE', ?, ?)")) {
                    msg.setInt(1, relatedSupportId);
                    msg.setInt(2, currentEmployeeId());
                    msg.setString(3, sessionEmployeeName());
                    msg.setString(4, "Nhân viên cập nhật task #" + taskId + ": " + status);
                    msg.executeUpdate();
                }
            }

            loadMyTasks();
            showToast("Đã cập nhật task #" + taskId + ": " + status);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi cập nhật task", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleEscalateTicketToManager() {
        if (selectedTicketId <= 0) {
            showAlert("Chưa chọn ticket", "Anh chọn ticket cần chuyển Manager trước.", Alert.AlertType.WARNING);
            return;
        }
        if (!isTicketOwnedByCurrentEmployee()) {
            showAlert(
                    "Chưa nhận xử lý",
                    "Anh cần nhận ticket trước khi chuyển Manager phê duyệt.",
                    Alert.AlertType.WARNING);
            return;
        }

        String reason = txtSupportReply == null ? "" : txtSupportReply.getText().trim();
        if (reason.isBlank()) {
            reason = "Staff chuyển Manager kiểm tra: " + selectedTicketSummary;
        }

        String insert = "INSERT INTO manager_approval(requestType, sourceTable, sourceID, customerID, employeeID, title, details, status) "
                + "VALUES('Kiểm tra ticket', 'supportrequest', ?, ?, ?, ?, ?, 'Chờ duyệt')";
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            int approvalId = -1;
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE supportrequest "
                                + "SET escalatedToManager=1, "
                                + "escalationReason=?, "
                                + "status='Đang xử lý', "
                                + "targetRole='MANAGER', routedAt=NOW(), "
                                + "assignedEmployeeID=NULL, "
                                + "handledByName='Chờ Manager' "
                                + "WHERE id=? AND "
                                + "COALESCE(targetRole,'EMPLOYEE')"
                                + "<>'MANAGER'")) {
                    ps.setString(1, reason);
                    ps.setInt(2, selectedTicketId);
                    if (ps.executeUpdate() == 0) {
                        conn.rollback();
                        showToast(
                                "Ticket này đã được chuyển Manager.");
                        loadSupportTickets(
                                searchText(txtSupportSearch));
                        return;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        insert, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, selectedTicketId);
                    ps.setInt(2, selectedTicketCustomerId);
                    ps.setInt(3, currentEmployeeId());
                    ps.setString(
                            4,
                            "Staff chuyển ticket #"
                                    + selectedTicketId
                                    + " lên Manager"
                    );
                    ps.setString(5, reason);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            approvalId = keys.getInt(1);
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO supportmessage("
                                + "requestID, customerID, employeeID, "
                                + "senderType, senderName, message"
                                + ") VALUES(?, ?, ?, 'EMPLOYEE', ?, ?)")) {
                    ps.setInt(1, selectedTicketId);
                    ps.setInt(2, selectedTicketCustomerId);
                    ps.setInt(3, currentEmployeeId());
                    ps.setString(4, sessionEmployeeName());
                    ps.setString(
                            5,
                            "Đã chuyển ticket lên Manager kiểm tra. "
                                    + "Mã duyệt: #" + approvalId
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

            txtSupportReply.clear();
            loadCustomerChat(selectedTicketId);
            loadSupportTickets(searchText(txtSupportSearch));
            hideRelatedTransactionPanel();
            showReceipt("Đã chuyển Manager", "Yêu cầu duyệt #" + approvalId + " đã được tạo", "MANAGER", "SUPPORT");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi chuyển Manager", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private String priorityColor(String priority) {
        if (priority == null) return "#5B5CF0";
        if (priority.contains("Khẩn") || priority.contains("Cao")) return "#EF4444";
        if (priority.contains("Bình")) return "#F59E0B";
        return "#5B5CF0";
    }

    private void setupSalesOptions() {
        if (cbPaymentMethod != null) {
            cbPaymentMethod.getItems().setAll("Tiền mặt", "Chuyển khoản", "Thẻ ngân hàng");
            if (cbPaymentMethod.getValue() == null) cbPaymentMethod.setValue("Tiền mặt");
            cbPaymentMethod.valueProperty().addListener(
                    (observable, oldValue, newValue) ->
                            updatePaymentGuidance(newValue));
            updatePaymentGuidance(cbPaymentMethod.getValue());
        }
        configurePosOrderFilters();
    }

    private void updatePaymentGuidance(String method) {
        String selected = method == null ? "Tiền mặt" : method;
        if (lblPaymentReference != null) {
            lblPaymentReference.setText(
                    "Tiền mặt".equals(selected)
                            ? "Xác nhận nhận tiền"
                            : "Mã tham chiếu thanh toán");
        }
        if (txtPaymentReference != null) {
            txtPaymentReference.setPromptText(
                    switch (selected) {
                        case "Thẻ ngân hàng" ->
                                "Bắt buộc: mã giao dịch / mã máy POS";
                        case "Chuyển khoản" ->
                                "Mã chuyển khoản khi đã thấy tiền vào";
                        default ->
                                "Không bắt buộc với tiền mặt";
                    });
        }
        if (chkPaymentReceived != null) {
            chkPaymentReceived.setText(
                    switch (selected) {
                        case "Thẻ ngân hàng" ->
                                "Máy POS báo giao dịch thành công";
                        case "Chuyển khoản" ->
                                "Tôi đã kiểm tra và thấy tiền vào hệ thống";
                        default ->
                                "Tôi đã trực tiếp nhận đủ tiền mặt";
                    });
            chkPaymentReceived.setSelected(false);
        }
        if (lblPaymentGuidance != null) {
            lblPaymentGuidance.setText(
                    switch (selected) {
                        case "Thẻ ngân hàng" ->
                                "Chỉ phát hành khi máy POS thành công và có mã tham chiếu.";
                        case "Chuyển khoản" ->
                                "Nếu chưa thấy tiền, bỏ chọn: đơn sẽ ở trạng thái chờ và giữ sách 15 phút.";
                        default ->
                                "Tiền mặt phải được xác nhận đã nhận trước khi phát hành hóa đơn.";
                    });
        }
    }

    private void configurePosOrderFilters() {
        if (cbPosPaymentFilter != null
                && cbPosPaymentFilter.getItems().isEmpty()) {
            cbPosPaymentFilter.getItems().setAll(
                    "Tất cả", "Tiền mặt",
                    "Chuyển khoản", "Thẻ ngân hàng");
            cbPosPaymentFilter.setValue("Tất cả");
        }
        if (cbPosStatusFilter != null
                && cbPosStatusFilter.getItems().isEmpty()) {
            cbPosStatusFilter.getItems().setAll(
                    "Tất cả", "Đã thanh toán",
                    "Chờ xác nhận", "Cần đối soát",
                    "Đã hủy");
            cbPosStatusFilter.setValue("Tất cả");
        }
        if (cbPosGroupMode != null
                && cbPosGroupMode.getItems().isEmpty()) {
            cbPosGroupMode.getItems().setAll(
                    "Theo ngày", "Theo tháng", "Theo năm");
            cbPosGroupMode.setValue("Theo ngày");
        }
    }

    // =========================================================
    // STOCK
    // =========================================================

    @FXML public void handleSearchStock() {
        loadStock(searchText(txtStockSearch));
    }

    private void loadStock(String keyword) {
        if (stockList == null) return;
        stockList.getChildren().clear();

        String sql = "SELECT b.bookID, b.bookName, b.author, "
                + "b.readLink, b.linkStatus, b.staffNote, "
                + "COALESCE(st.quantity,0) staffQuantity, "
                + "COALESCE(q.quantity,b.quantity) storeQuantity, "
                + "COALESCE(w.quantity,b.quantity) webQuantity, "
                + "COALESCE((SELECT SUM(t.quantity) "
                + "FROM inventory_transfer t "
                + "WHERE t.bookID=b.bookID "
                + "AND t.toLocation='STAFF' "
                + "AND t.status='ĐÃ CẤP' "
                + "AND (t.requestedByEmployeeID=? "
                + "OR t.requestedByEmployeeID IS NULL)),0) pendingReceive, "
                + "COALESCE((SELECT SUM(r.requestQuantity) "
                + "FROM inventory_request r "
                + "WHERE r.bookID=b.bookID AND r.employeeID=? "
                + "AND r.status='Chờ Manager duyệt'),0) pendingRequest "
                + "FROM book b "
                + "LEFT JOIN inventory_balance st "
                + "ON st.bookID=b.bookID AND st.locationCode='STAFF' "
                + "LEFT JOIN inventory_balance q "
                + "ON q.bookID=b.bookID AND q.locationCode='STORE' "
                + "LEFT JOIN inventory_balance w "
                + "ON w.bookID=b.bookID AND w.locationCode='WEB' "
                + "WHERE 1=1 ";
        if (!keyword.isBlank()) {
            sql += "AND (LOWER(b.bookName) LIKE ? "
                    + "OR LOWER(b.author) LIKE ? "
                    + "OR LOWER(COALESCE(b.linkStatus,'')) LIKE ?) ";
        }
        sql += "ORDER BY CASE WHEN COALESCE(q.quantity,b.quantity)<10 "
                + "OR COALESCE(w.quantity,b.quantity)<10 "
                + "THEN 0 ELSE 1 END, b.bookID DESC LIMIT 100";

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int parameter = 1;
            ps.setInt(parameter++, currentEmployeeId());
            ps.setInt(parameter++, currentEmployeeId());
            if (!keyword.isBlank()) {
                String kw = "%" + keyword.toLowerCase() + "%";
                ps.setString(parameter++, kw);
                ps.setString(parameter++, kw);
                ps.setString(parameter, kw);
            }
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    stockList.getChildren().add(createStockCard(rs));
                }
                if (!has) stockList.getChildren().add(emptyLabel("Không có sách phù hợp"));
            }
        } catch (Exception e) {
            e.printStackTrace();
            stockList.getChildren().add(emptyLabel("Không tải được kho sách"));
        }
    }

    private HBox createStockCard(ResultSet rs) throws SQLException {
        int bookId = rs.getInt("bookID");
        String name = rs.getString("bookName");
        String author = rs.getString("author");
        int staffQuantity = rs.getInt("staffQuantity");
        int storeQuantity = rs.getInt("storeQuantity");
        int webQuantity = rs.getInt("webQuantity");
        int pendingReceive = rs.getInt("pendingReceive");
        int pendingRequest = rs.getInt("pendingRequest");
        String linkStatus = safe(rs.getString("linkStatus"), "OK");
        String note = safe(rs.getString("staffNote"), "");

        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(15));
        row.setStyle(ThemeUtil.card());

        boolean lowStock = storeQuantity < 10 || webQuantity < 10;
        Label icon = new Label(lowStock
                ? "⚠" : ("OK".equalsIgnoreCase(linkStatus)
                ? "▤" : "↗"));
        icon.setFont(Font.font(26));
        icon.setMinWidth(38);

        VBox text = new VBox(7);
        Label title = new Label(name + " • " + author);
        title.getStyleClass().add("activity-title");
        Label sub = new Label(
                "Kho Nhân viên: " + staffQuantity
                        + "  •  Quầy STORE: " + storeQuantity
                        + "  •  WEB: " + webQuantity
                        + (note.isBlank()
                        ? "" : "  •  " + note));
        sub.setWrapText(true);
        sub.getStyleClass().add("activity-copy");
        HBox badges = new HBox(8,
                badge(lowStock ? "Cần bổ sung" : "Tồn ổn",
                        lowStock ? "#EF4444" : "#16A34A"),
                badge("Link " + linkStatus,
                        "OK".equalsIgnoreCase(linkStatus)
                                ? "#16A34A" : "#EF4444"));
        if (pendingRequest > 0) {
            badges.getChildren().add(
                    badge("Đang xin " + pendingRequest, "#F59E0B"));
        }
        if (pendingReceive > 0) {
            badges.getChildren().add(
                    badge("Chờ nhận " + pendingReceive, "#5B5CF0"));
        }
        text.getChildren().addAll(title, sub, badges);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox actions = new VBox(7);
        HBox allocationActions = new HBox(7);
        Button toStore = ThemeUtil.ghostBtn("→ Quầy");
        toStore.setDisable(staffQuantity <= 0);
        toStore.setOnAction(
                e -> allocateStaffInventory(bookId, "STORE"));
        Button toWeb = ThemeUtil.ghostBtn("→ Web");
        toWeb.setDisable(staffQuantity <= 0);
        toWeb.setOnAction(
                e -> allocateStaffInventory(bookId, "WEB"));
        Button request = ThemeUtil.ghostBtn("Xin cấp thêm");
        request.setOnAction(e -> requestInventory(bookId, name));
        allocationActions.getChildren().addAll(
                toStore, toWeb, request);

        HBox controlActions = new HBox(7);
        Button receive = ThemeUtil.primaryBtn(
                pendingReceive > 0
                        ? "Nhận lô " + pendingReceive
                        : "Chưa có lô");
        receive.setDisable(pendingReceive <= 0);
        receive.setOnAction(
                e -> receiveAllocatedInventory(bookId));
        Button badLink = ThemeUtil.ghostBtn("Báo link lỗi");
        badLink.setOnAction(e -> updateBookLinkStatus(
                bookId, "BROKEN",
                "Nhân viên báo link cần kiểm tra"));
        Button okLink = ThemeUtil.ghostBtn("Link OK");
        okLink.setOnAction(e -> updateBookLinkStatus(
                bookId, "OK", "Đã kiểm tra link"));
        controlActions.getChildren().addAll(
                receive, badLink, okLink);
        actions.getChildren().addAll(
                allocationActions, controlActions);

        row.getChildren().addAll(icon, text, spacer, actions);
        return row;
    }

    private void requestInventory(int bookId, String bookName) {
        TextInputDialog dialog = new TextInputDialog("10");
        dialog.setTitle("Yêu cầu Manager cấp hàng");
        dialog.setHeaderText(bookName);
        dialog.setContentText(
                "Số lượng cần chuyển từ kho tổng vào kho Nhân viên:");
        String value = dialog.showAndWait().orElse("").trim();
        if (value.isBlank()) return;
        try {
            int quantity = Integer.parseInt(value);
            if (quantity <= 0 || quantity > 1000) {
                throw new NumberFormatException();
            }
            String sql = "INSERT INTO inventory_request("
                    + "bookID, employeeID, requestQuantity, note, status) "
                    + "VALUES(?, ?, ?, ?, 'Chờ Manager duyệt')";
            try (Connection conn = DBConnect.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, bookId);
                ps.setInt(2, currentEmployeeId());
                ps.setInt(3, quantity);
                ps.setString(
                        4,
                        "Bổ sung tồn quầy/Web dưới ngưỡng vận hành");
                ps.executeUpdate();
                int requestId = 0;
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) requestId = keys.getInt(1);
                }
                insertInventoryAudit(
                        conn, bookId, "YÊU CẦU CẤP HÀNG",
                        "CENTRAL", "STAFF", quantity,
                        "REQUEST", requestId,
                        "Chờ Manager duyệt; không hiển thị tồn kho tổng.");
            }
            loadStock(searchText(txtStockSearch));
            showToast("Đã gửi yêu cầu cấp " + quantity + " cuốn");
        } catch (NumberFormatException e) {
            showAlert(
                    "Số lượng không hợp lệ",
                    "Nhập số nguyên từ 1 đến 1000.",
                    Alert.AlertType.WARNING);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Chưa gửi được yêu cầu",
                    e.getMessage(),
                    Alert.AlertType.ERROR);
        }
    }

    private void allocateStaffInventory(
            int bookId,
            String destination) {
        TextInputDialog dialog = new TextInputDialog("1");
        dialog.setTitle("Phân bổ kho Nhân viên");
        dialog.setHeaderText(
                "STORE".equals(destination)
                        ? "Đưa sách lên quầy"
                        : "Đưa sách lên WEB");
        dialog.setContentText("Số lượng phân bổ:");
        String value = dialog.showAndWait().orElse("").trim();
        if (value.isBlank()) return;
        try {
            int quantity = Integer.parseInt(value);
            if (quantity <= 0) throw new NumberFormatException();
            try (Connection conn = DBConnect.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    ensureInventoryBalanceRow(
                            conn, bookId, "STAFF");
                    ensureInventoryBalanceRow(
                            conn, bookId, destination);
                    int available = lockInventoryQuantity(
                            conn, bookId, "STAFF");
                    if (available < quantity) {
                        throw new SQLException(
                                "Kho Nhân viên chỉ còn "
                                        + available + " cuốn.");
                    }
                    try (PreparedStatement subtract =
                                 conn.prepareStatement(
                                         "UPDATE inventory_balance "
                                                 + "SET quantity=quantity-? "
                                                 + "WHERE bookID=? "
                                                 + "AND locationCode='STAFF' "
                                                 + "AND quantity>=?")) {
                        subtract.setInt(1, quantity);
                        subtract.setInt(2, bookId);
                        subtract.setInt(3, quantity);
                        if (subtract.executeUpdate() == 0) {
                            throw new SQLException(
                                    "Tồn kho vừa thay đổi, vui lòng thử lại.");
                        }
                    }
                    try (PreparedStatement add =
                                 conn.prepareStatement(
                                         "UPDATE inventory_balance "
                                                 + "SET quantity=quantity+? "
                                                 + "WHERE bookID=? "
                                                 + "AND locationCode=?")) {
                        add.setInt(1, quantity);
                        add.setInt(2, bookId);
                        add.setString(3, destination);
                        add.executeUpdate();
                    }
                    if ("STORE".equals(destination)) {
                        syncBookQuantityFromStoreBalance(conn, bookId);
                    }
                    insertInventoryAudit(
                            conn, bookId, "PHÂN BỔ HÀNG",
                            "STAFF", destination, quantity,
                            "MANUAL_ALLOCATION", null,
                            "Nhân viên phân bổ từ lượng đã được cấp.");
                    conn.commit();
                } catch (Exception e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
            loadStock(searchText(txtStockSearch));
            loadSalesBooks(searchText(txtBookSearch));
            loadStats();
            showToast("Đã phân bổ " + quantity + " cuốn lên "
                    + destination);
        } catch (NumberFormatException e) {
            showAlert(
                    "Số lượng không hợp lệ",
                    "Nhập số nguyên lớn hơn 0.",
                    Alert.AlertType.WARNING);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Không thể phân bổ",
                    e.getMessage(),
                    Alert.AlertType.WARNING);
        }
    }

    private void receiveAllocatedInventory(int bookId) {
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            int totalReceived = 0;
            try {
                String select = "SELECT transferID, quantity "
                        + "FROM inventory_transfer "
                        + "WHERE bookID=? AND toLocation='STAFF' "
                        + "AND status='ĐÃ CẤP' "
                        + "AND (requestedByEmployeeID=? "
                        + "OR requestedByEmployeeID IS NULL) "
                        + "FOR UPDATE";
                List<Integer> transferIds = new ArrayList<>();
                try (PreparedStatement ps =
                             conn.prepareStatement(select)) {
                    ps.setInt(1, bookId);
                    ps.setInt(2, currentEmployeeId());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            transferIds.add(
                                    rs.getInt("transferID"));
                            totalReceived += rs.getInt("quantity");
                        }
                    }
                }
                if (totalReceived <= 0) {
                    throw new SQLException(
                            "Không còn lô hàng nào chờ nhận.");
                }
                ensureInventoryBalanceRow(
                        conn, bookId, "STAFF");
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE inventory_balance "
                                + "SET quantity=quantity+? "
                                + "WHERE bookID=? "
                                + "AND locationCode='STAFF'")) {
                    ps.setInt(1, totalReceived);
                    ps.setInt(2, bookId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE inventory_transfer "
                                + "SET status='ĐÃ NHẬN', "
                                + "receivedByEmployeeID=?, "
                                + "receivedAt=NOW() "
                                + "WHERE transferID=? "
                                + "AND status='ĐÃ CẤP'")) {
                    for (Integer transferId : transferIds) {
                        ps.setInt(1, currentEmployeeId());
                        ps.setInt(2, transferId);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                insertInventoryAudit(
                        conn, bookId, "NHẬN HÀNG ĐƯỢC CẤP",
                        "CENTRAL", "STAFF", totalReceived,
                        "TRANSFER_BATCH", null,
                        "Xác nhận nhận các lô Manager đã cấp.");
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            loadStock(searchText(txtStockSearch));
            showToast(
                    "Đã nhận " + totalReceived
                            + " cuốn vào kho Nhân viên");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Không thể nhận hàng",
                    e.getMessage(),
                    Alert.AlertType.WARNING);
        }
    }

    private void ensureInventoryBalanceRow(
            Connection conn,
            int bookId,
            String location) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT IGNORE INTO inventory_balance("
                        + "bookID, locationCode, quantity) "
                        + "VALUES(?, ?, 0)")) {
            ps.setInt(1, bookId);
            ps.setString(2, location);
            ps.executeUpdate();
        }
    }

    private int lockInventoryQuantity(
            Connection conn,
            int bookId,
            String location) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT quantity FROM inventory_balance "
                        + "WHERE bookID=? AND locationCode=? "
                        + "FOR UPDATE")) {
            ps.setInt(1, bookId);
            ps.setString(2, location);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("quantity") : 0;
            }
        }
    }

    private void syncBookQuantityFromStoreBalance(
            Connection conn,
            int bookId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE book b JOIN inventory_balance i "
                        + "ON i.bookID=b.bookID "
                        + "AND i.locationCode='STORE' "
                        + "SET b.quantity=i.quantity "
                        + "WHERE b.bookID=?")) {
            ps.setInt(1, bookId);
            ps.executeUpdate();
        }
    }

    private void syncStoreInventoryBalance(
            Connection conn,
            int bookId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO inventory_balance("
                        + "bookID, locationCode, quantity) "
                        + "SELECT bookID, 'STORE', "
                        + "GREATEST(COALESCE(quantity,0),0) "
                        + "FROM book WHERE bookID=? "
                        + "ON DUPLICATE KEY UPDATE "
                        + "quantity=VALUES(quantity)")) {
            ps.setInt(1, bookId);
            ps.executeUpdate();
        }
    }

    private void insertInventoryAudit(
            Connection conn,
            int bookId,
            String action,
            String fromLocation,
            String toLocation,
            int quantity,
            String referenceType,
            Integer referenceId,
            String note) throws SQLException {
        String sql = "INSERT INTO inventory_audit("
                + "bookID, employeeID, actionType, fromLocation, "
                + "toLocation, quantity, referenceType, "
                + "referenceID, note) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookId);
            ps.setInt(2, currentEmployeeId());
            ps.setString(3, action);
            ps.setString(4, fromLocation);
            ps.setString(5, toLocation);
            ps.setInt(6, quantity);
            ps.setString(7, referenceType);
            if (referenceId == null || referenceId <= 0) {
                ps.setNull(8, Types.INTEGER);
            } else {
                ps.setInt(8, referenceId);
            }
            ps.setString(9, note);
            ps.executeUpdate();
        }
    }

    private void updateBookLinkStatus(int bookId, String status, String note) {
        String sql = "UPDATE book SET linkStatus=?, lastLinkCheckAt=NOW(), staffNote=? WHERE bookID=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, note);
            ps.setInt(3, bookId);
            ps.executeUpdate();
            loadStock(searchText(txtStockSearch));
            loadStats();
            showToast("Đã cập nhật trạng thái link sách");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi cập nhật", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    // =========================================================
    // AI ASSISTANT FOR EMPLOYEE
    // =========================================================

    @FXML public void handleSendAiMessage(ActionEvent event) {
        String msg = txtAiInput == null ? "" : txtAiInput.getText().trim();
        if (msg.isBlank()) return;

        int sessionId = ensureAiSession();
        saveAiMessage(sessionId, "EMPLOYEE", msg);
        txtAiInput.clear();

        String aiReply = generateAiReply(msg);
        saveAiMessage(sessionId, "AI", aiReply);
        loadAiHistory();
    }

    @FXML public void handleAiSummarizeTicket() {
        String context = selectedTicketSummary == null || selectedTicketSummary.isBlank()
                ? "Chưa có ticket được chọn. Hãy chọn ticket trước khi tóm tắt."
                : selectedTicketSummary;
        String prompt = "Tóm tắt ticket và đề xuất cách xử lý:\n" + context;
        int sessionId = ensureAiSession();
        saveAiMessage(sessionId, "EMPLOYEE", prompt);
        saveAiMessage(sessionId, "AI", generateAiReply(prompt));
        loadAiHistory();
    }

    private int ensureAiSession() {
        if (aiSessionId != null) return aiSessionId;
        String find = "SELECT sessionID FROM ai_chat_session WHERE employeeID=? AND title='AI Trợ lý nhân viên' ORDER BY updatedAt DESC LIMIT 1";
        String create = "INSERT INTO ai_chat_session(employeeID, title, contextType) VALUES(?, 'AI Trợ lý nhân viên', 'EMPLOYEE_PORTAL')";

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(find)) {
            ps.setInt(1, currentEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    aiSessionId = rs.getInt(1);
                    return aiSessionId;
                }
            }

            try (PreparedStatement ins = conn.prepareStatement(create, Statement.RETURN_GENERATED_KEYS)) {
                ins.setInt(1, currentEmployeeId());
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
        String sql = "INSERT INTO ai_chat_message(sessionID, sender, message) VALUES(?, ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sessionId);
            ps.setString(2, sender);
            ps.setString(3, message);
            ps.executeUpdate();

            try (PreparedStatement upd = conn.prepareStatement("UPDATE ai_chat_session SET updatedAt=NOW() WHERE sessionID=?")) {
                upd.setInt(1, sessionId);
                upd.executeUpdate();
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
            aiChatList.getChildren().add(emptyLabel("AI trợ lý đang sẵn sàng. Anh nhập câu hỏi ở ô bên dưới để bắt đầu."));
            return;
        }

        String sql = "SELECT * FROM ai_chat_message WHERE sessionID=? ORDER BY createdAt ASC LIMIT 100";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    boolean mine = "EMPLOYEE".equalsIgnoreCase(rs.getString("sender"));
                    aiChatList.getChildren().add(chatBubble(mine ? "Bạn" : "AI", rs.getString("message"), formatDate(rs.getTimestamp("createdAt")), mine));
                }
                if (!has) {
                    aiChatList.getChildren().add(emptyLabel("Chưa có tin nhắn AI trong cuộc chat này. Anh nhập câu hỏi ở ô bên dưới để bắt đầu."));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            aiChatList.getChildren().add(emptyLabel("Không tải được lịch sử AI"));
        }

        Platform.runLater(() -> {
            if (scrollAiChat != null) scrollAiChat.setVvalue(1.0);
        });
    }

    private String generateAiReply(String msg) {
        String lower = msg.toLowerCase();

        if (lower.contains("nạp") || lower.contains("xu") || lower.contains("tiền")) {
            return "Quy trình xử lý nạp xu chưa vào:\n"
                    + "1) Mở Giao dịch web, lọc loại 'Nạp Xu' và tìm theo tên/SĐT/username.\n"
                    + "2) Đối chiếu thời gian khách báo với transDate và referenceCode nếu có.\n"
                    + "3) Kiểm tra walletBalance trong bảng customer.\n"
                    + "4) Nếu chưa cộng ví, tạo ticket và chuyển Manager "
                    + "kiểm tra đối soát.\n"
                    + "5) Phản hồi khách: “Bên em đã tiếp nhận và đang đối soát giao dịch, anh/chị vui lòng chờ trong ít phút ạ.”";
        }

        if (lower.contains("link") || lower.contains("hỏng") || lower.contains("không mở")) {
            return "Quy trình xử lý link sách lỗi:\n"
                    + "1) Vào Kho sách, tìm tên sách.\n"
                    + "2) Đánh dấu linkStatus = BROKEN nếu link không mở được.\n"
                    + "3) Phản hồi khách rằng cửa hàng đã ghi nhận lỗi link.\n"
                    + "4) Khi sửa xong, cập nhật linkStatus = OK và báo lại khách trong ticket.";
        }

        if (lower.contains("phản hồi") || lower.contains("viết") || lower.contains("trả lời")) {
            return generateSupportReply(selectedTicketSummary);
        }

        if (lower.contains("tóm tắt") || lower.contains("ticket")) {
            if (selectedTicketSummary == null || selectedTicketSummary.isBlank()) {
                return "Hiện chưa có ticket được chọn. Anh chọn một ticket bên màn Hỗ trợ khách rồi bấm 'AI tóm tắt ticket' nhé.";
            }
            return "Tóm tắt ticket:\n" + selectedTicketSummary
                    + "\n\nĐề xuất xử lý:\n"
                    + "- Nhận xử lý ticket.\n"
                    + "- Kiểm tra giao dịch hoặc link sách liên quan.\n"
                    + "- Gửi phản hồi khách bằng ngôn ngữ lịch sự.\n"
                    + "- Khi khách đã được hỗ trợ xong, bấm Hoàn thành để ticket biến mất khỏi danh sách mở.";
        }

        if (lower.contains("quầy") || lower.contains("hóa đơn") || lower.contains("bán")) {
            return "Tạo hóa đơn tại quầy:\n"
                    + "1) Vào Tạo đơn tại quầy.\n"
                    + "2) Chọn khách hoặc Khách lẻ.\n"
                    + "3) Thêm sách vào giỏ.\n"
                    + "4) Bấm Tạo hóa đơn STORE.\n"
                    + "Hệ thống sẽ ghi orderSource='STORE', trừ tồn kho và tính doanh thu quầy hôm nay.";
        }

        return "Em có thể hỗ trợ anh theo 4 nhóm chính:\n"
                + "- Xử lý ticket khách hàng.\n"
                + "- Gợi ý phản hồi khách lịch sự.\n"
                + "- Kiểm tra giao dịch web/nạp xu/thuê/mua.\n"
                + "- Hướng dẫn tạo hóa đơn tại quầy và quản lý kho sách.";
    }

    private String generateSupportReply(String context) {
        String lower = context == null ? "" : context.toLowerCase();
        if (lower.contains("nạp") || lower.contains("xu") || lower.contains("tiền")) {
            return "Dạ em đã tiếp nhận vấn đề nạp xu của anh/chị. Bên em sẽ kiểm tra lại giao dịch, đối chiếu thời gian nạp và số dư ví. Nếu hệ thống chưa cộng xu, bên em sẽ chuyển bộ phận quản trị xử lý và phản hồi lại sớm nhất ạ.";
        }
        if (lower.contains("link") || lower.contains("hỏng") || lower.contains("không mở")) {
            return "Dạ em đã ghi nhận lỗi link sách của anh/chị. Bên em sẽ kiểm tra lại đường dẫn đọc sách và cập nhật sớm. Trong thời gian chờ, anh/chị vui lòng chưa thực hiện lại giao dịch để tránh phát sinh lỗi ạ.";
        }
        if (lower.contains("mua nhầm") || lower.contains("thuê nhầm")) {
            return "Dạ em đã tiếp nhận trường hợp mở khóa nhầm sách. Bên em sẽ kiểm tra lịch sử giao dịch và điều kiện hỗ trợ. Anh/chị vui lòng chờ bên em phản hồi lại sau khi đối chiếu thông tin ạ.";
        }
        return "Dạ em đã tiếp nhận yêu cầu hỗ trợ của anh/chị. Bên em sẽ kiểm tra thông tin liên quan và phản hồi lại sớm nhất. Cảm ơn anh/chị đã thông báo cho cửa hàng ạ.";
    }


    @FXML public void handleNewAiChat() {
        aiSessionId = null;
        String create = "INSERT INTO ai_chat_session(employeeID, title, contextType) VALUES(?, ?, 'EMPLOYEE_PORTAL')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(create, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, currentEmployeeId());
            ps.setString(2, "AI Chat " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    aiSessionId = keys.getInt(1);
                }
            }
            clearAiChatBox("Chat mới đã sẵn sàng. Anh nhập câu hỏi ở ô bên dưới.");
            showToast("Đã tạo chat AI mới");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi tạo chat AI", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleResetAiChat() {
        int sessionId = ensureAiSession();
        if (sessionId <= 0) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Reset chat AI");
        confirm.setHeaderText(null);
        confirm.setContentText("Xóa toàn bộ tin nhắn trong cuộc chat AI hiện tại?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement del = conn.prepareStatement("DELETE FROM ai_chat_message WHERE sessionID=?")) {
            del.setInt(1, sessionId);
            del.executeUpdate();
            clearAiChatBox("Đã reset chat. Nội dung cũ đã xóa khỏi database.");
            showToast("Đã reset chat AI");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi reset chat AI", e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML public void handleHideAiPanel() {
        if (aiAssistantPanel != null) {
            aiAssistantPanel.setVisible(false);
            aiAssistantPanel.setManaged(false);
        }
        if (btnOpenAiPanel != null) {
            btnOpenAiPanel.setVisible(true);
            btnOpenAiPanel.setManaged(true);
        }
    }

    @FXML public void handleShowAiPanel() {
        if (aiAssistantPanel != null) {
            aiAssistantPanel.setVisible(true);
            aiAssistantPanel.setManaged(true);
            ThemeUtil.popIn(aiAssistantPanel);
        }
        if (btnOpenAiPanel != null) {
            btnOpenAiPanel.setVisible(false);
            btnOpenAiPanel.setManaged(false);
        }
        loadAiHistory();
    }

    private void clearAiChatBox(String message) {
        if (aiChatList != null) {
            aiChatList.getChildren().clear();
            aiChatList.getChildren().add(emptyLabel(message));
        }
    }

    // =========================================================
    // LOGOUT / REFRESH
    // =========================================================

    @FXML public void handleRefreshAll() {
        loadStats();
        if (attendanceView != null && attendanceView.isVisible()) {
            loadAttendanceView();
        }
        loadSalesBooks(searchText(txtBookSearch));
        if (posOrdersView != null && posOrdersView.isVisible()) {
            loadPosOrders();
        }
        loadSupportTickets(searchText(txtSupportSearch));
        loadMyTasks();
        loadStock(searchText(txtStockSearch));
        loadAiHistory();
        showToast("Đã làm mới dữ liệu");
    }

    @FXML public void handleLogout(ActionEvent e) {
        try {
            if (smoothScrollTimer != null) smoothScrollTimer.stop();
            if (portalClockTimeline != null) portalClockTimeline.stop();
            if (supportRealtimeTimeline != null) {
                supportRealtimeTimeline.stop();
            }
            if (attendanceRefreshTimeline != null) {
                attendanceRefreshTimeline.stop();
            }
            if (sidebarTimeline != null) sidebarTimeline.stop();

            AdminController.loggedInEmployeeUser = "";
            AdminController.loggedInEmployeeId = -1;
            AdminController.loggedInEmployeeName = "";
            AdminController.loggedInEmployeeRole = "";

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/qlchs.fxml/login.fxml"));
            Parent root = loader.load();
            Stage stage = (Stage) ((Node) e.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi đăng xuất", ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    // =========================================================
    // UI HELPERS
    // =========================================================

    private void renderAvatar() {
        if (avatarPane == null) return;
        avatarPane.getChildren().clear();

        Circle bg = new Circle(28);
        bg.setFill(Color.web("#6157F5"));
        Circle ring = new Circle(32);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(Color.web("#8BE9FD"));
        ring.setStrokeWidth(2);
        ring.setEffect(new Glow(0.25));
        Label icon = new Label(staffInitials());
        icon.getStyleClass().add("staff-initials");

        avatarPane.getChildren().addAll(bg, ring, icon);
    }

    private String staffInitials() {
        String name = sessionEmployeeName().trim();
        if (name.isBlank()) return "NV";
        String[] parts = name.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    private void startPortalClock() {
        updatePortalClock();
        portalClockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> updatePortalClock()));
        portalClockTimeline.setCycleCount(Timeline.INDEFINITE);
        portalClockTimeline.play();
    }

    private void startSupportRealtimeRefresh() {
        if (supportRealtimeTimeline != null) {
            supportRealtimeTimeline.stop();
        }
        supportRealtimeTimeline = new Timeline(new KeyFrame(
                Duration.seconds(4),
                event -> {
                    loadStats();
                    if (supportView == null || !supportView.isVisible()) {
                        return;
                    }
                    supportRealtimeTick++;
                    if (selectedTicketId > 0) {
                        markCustomerMessagesRead(selectedTicketId);
                        loadCustomerChat(selectedTicketId);
                    }
                    if (supportRealtimeTick % 2 == 0) {
                        loadSupportTickets(
                                searchText(txtSupportSearch));
                    }
                }));
        supportRealtimeTimeline.setCycleCount(Timeline.INDEFINITE);
        supportRealtimeTimeline.play();
    }

    private void updatePortalClock() {
        LocalDateTime now = attendanceNow();
        if (lblPortalClock != null) {
            lblPortalClock.setText(now.format(
                    DateTimeFormatter.ofPattern("HH:mm:ss  •  dd/MM/yyyy")));
        }
        if (lblAttendanceServerClock != null) {
            lblAttendanceServerClock.setText(
                    now.format(attendanceTimeFormatter));
        }
        updateLiveAttendanceWorkTime();
    }

    private void loadThemePreference() {
        Properties properties = new Properties();
        if (Files.exists(PORTAL_PREFERENCE_FILE)) {
            try (InputStream input = Files.newInputStream(PORTAL_PREFERENCE_FILE)) {
                properties.load(input);
            } catch (Exception ignored) {
            }
        }
        darkTheme = !"light".equalsIgnoreCase(properties.getProperty("theme", "dark"));
        applyTheme();
    }

    private void saveThemePreference() {
        Properties properties = new Properties();
        properties.setProperty("theme", darkTheme ? "dark" : "light");
        try {
            Files.createDirectories(PORTAL_PREFERENCE_FILE.getParent());
            try (OutputStream output = Files.newOutputStream(PORTAL_PREFERENCE_FILE)) {
                properties.store(output, "Creative Book Employee Portal");
            }
        } catch (Exception ignored) {
        }
    }

    private void applyTheme() {
        if (appRoot == null) return;
        appRoot.getStyleClass().removeAll("dark-mode", "light-mode");
        appRoot.getStyleClass().add(darkTheme ? "dark-mode" : "light-mode");
        if (btnThemeToggle != null) {
            btnThemeToggle.setText(darkTheme ? "☀" : "☾");
            btnThemeToggle.setTooltip(new Tooltip(
                    darkTheme ? "Chuyển sang chế độ sáng" : "Chuyển sang chế độ tối"));
        }
    }

    private Label badge(String text, String color) {
        Label b = new Label(text);
        b.setStyle("-fx-background-color: " + color + "1A; -fx-text-fill: " + color + "; -fx-font-weight: bold; -fx-background-radius: 12; -fx-padding: 4 9; -fx-font-size: 11px;");
        return b;
    }

    private Label emptyLabel(String text) {
        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setPadding(new Insets(14));
        lbl.getStyleClass().add("empty-copy");
        return lbl;
    }

    private HBox chatBubble(String sender, String message, String time, boolean mine) {
        Label bubble = new Label(message);
        bubble.setWrapText(true);
        bubble.setMaxWidth(360);
        bubble.setStyle(mine
                ? "-fx-background-color: #5B5CF0; -fx-text-fill: white; -fx-background-radius: 18 18 4 18; -fx-padding: 10 14;"
                : "-fx-background-color: #F1F4FA; -fx-text-fill: #182033; -fx-background-radius: 18 18 18 4; -fx-padding: 10 14;");

        Label meta = new Label((sender == null ? "" : sender) + (time == null || time.isBlank() ? "" : " • " + time));
        meta.setTextFill(Color.web("#7D869E"));
        meta.setFont(Font.font(11));

        VBox box = new VBox(4, meta, bubble);
        HBox row = new HBox(box);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        row.setPadding(new Insets(5, 6, 5, 6));

        FadeTransition fade = new FadeTransition(Duration.millis(180), row);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();

        return row;
    }

    private void showReceipt(String title, String subtitle, String value, String source) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.initStyle(StageStyle.TRANSPARENT);
        if (mainViewStack != null && mainViewStack.getScene() != null) {
            stage.initOwner(mainViewStack.getScene().getWindow());
        }

        VBox root = new VBox(16);
        root.setPadding(new Insets(26));
        root.setPrefWidth(440);
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #ffffff, #f7f8ff); -fx-background-radius: 26; -fx-effect: dropshadow(three-pass-box, rgba(16,24,40,0.22), 30, 0, 0, 10);");

        HBox top = new HBox();
        top.setAlignment(Pos.CENTER_LEFT);
        Label t = new Label(title);
        t.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 22));
        t.setTextFill(Color.web("#182033"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label check = new Label("✔");
        check.setStyle("-fx-background-color: #DCFCE7; -fx-text-fill: #16A34A; -fx-font-size: 22px; -fx-font-weight: bold; -fx-background-radius: 50; -fx-padding: 7 12;");
        top.getChildren().addAll(t, spacer, check);

        Label sub = new Label(subtitle);
        sub.setWrapText(true);
        sub.setTextFill(Color.web("#64708D"));

        Label val = new Label(value);
        val.setStyle("-fx-background-color: linear-gradient(to right, #5B5CF0, #7C3AED); -fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: 900; -fx-background-radius: 18; -fx-padding: 10 16;");

        VBox details = new VBox(10);
        details.setPadding(new Insets(14));
        details.setStyle("-fx-background-color: white; -fx-background-radius: 18; -fx-border-color: #EEF1F6; -fx-border-radius: 18;");
        details.getChildren().addAll(
                infoRow("Nguồn", source),
                infoRow("Nhân viên", sessionEmployeeName()),
                infoRow("Thời gian", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")))
        );

        Button close = ThemeUtil.primaryBtn("Đóng");
        close.setMaxWidth(Double.MAX_VALUE);
        close.setOnAction(e -> stage.close());

        root.getChildren().addAll(top, sub, val, details, close);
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

    private void showToast(String message) {
        if (lblStatus != null) {
            lblStatus.setText("●  " + message);
            FadeTransition fade = new FadeTransition(Duration.millis(180), lblStatus);
            fade.setFromValue(0.25);
            fade.setToValue(1);
            fade.play();
            Timeline reset = new Timeline(new KeyFrame(Duration.seconds(3.2), e -> {
                if (lblStatus != null) lblStatus.setText("●  Sẵn sàng");
            }));
            reset.play();
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(content);
        a.showAndWait();
    }

    // =========================================================
    // FORMAT / SESSION / UTILS
    // =========================================================

    private void setupEnterSearch() {
        if (txtBookSearch != null) txtBookSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleSearchBook(); });
        if (txtSupportSearch != null) txtSupportSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleSearchSupport(); });
        if (txtStockSearch != null) txtStockSearch.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleSearchStock(); });
        if (txtAiInput != null) txtAiInput.setOnAction(this::handleSendAiMessage);
    }

    private void tuneScrolling() {
        Platform.runLater(() -> {
            speedUpScroll(scrollDashboard, 0.050);
            speedUpScroll(scrollSales, 0.055);
            speedUpScroll(scrollCart, 0.065);
            speedUpScroll(scrollSupportTickets, 0.060);
            speedUpScroll(scrollCustomerChat, 0.060);
            speedUpScroll(scrollAiChat, 0.060);
            speedUpScroll(scrollTasks, 0.060);
            speedUpScroll(scrollStock, 0.060);
            speedUpScroll(scrollPosOrders, 0.055);
            speedUpScroll(scrollAttendance, 0.050);
            hideBars(mainViewStack);
        });
    }

    private void speedUpScroll(ScrollPane pane, double step) {
        if (pane == null) return;
        scrollTargets.put(pane, pane.getVvalue());
        pane.addEventFilter(ScrollEvent.SCROLL, e -> {
            if (e.getDeltaY() == 0) return;
            double strength = Math.max(0.65, Math.min(1.7, Math.abs(e.getDeltaY()) / 40.0));
            double currentTarget = scrollTargets.getOrDefault(pane, pane.getVvalue());
            double next = currentTarget + (e.getDeltaY() < 0 ? step : -step) * strength;
            scrollTargets.put(pane, Math.max(0, Math.min(1, next)));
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
                    for (Map.Entry<ScrollPane, Double> entry : scrollTargets.entrySet()) {
                        ScrollPane pane = entry.getKey();
                        double current = pane.getVvalue();
                        double target = entry.getValue();
                        double distance = target - current;
                        if (Math.abs(distance) > 0.00035) {
                            pane.setVvalue(current + distance * 0.24);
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

    private String searchText(TextField tf) {
        return tf == null || tf.getText() == null ? "" : tf.getText().trim().toLowerCase();
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String formatDate(Timestamp ts) {
        return ts == null ? "" : dateTimeFormatter.format(ts.toLocalDateTime());
    }

    private String formatMoney(BigDecimal money) {
        if (money == null) money = BigDecimal.ZERO;
        return String.format("%,.0f VNĐ", money.setScale(0, RoundingMode.HALF_UP).doubleValue());
    }

    private String formatXu(double xu) {
        return String.format("%,.0f", xu);
    }

    private String shortBookTitle(String name) {
        if (name == null || name.isBlank()) return "Book";
        String[] words = name.trim().split("\\s+");
        if (words.length == 1) return words[0];
        if (words.length == 2) return words[0] + "\n" + words[1];
        return words[0] + "\n" + words[1] + " " + words[2];
    }

    private String statusIcon(String status) {
        if (status == null) return "🆕";
        if (status.contains("phản hồi")) return "📨";
        if (status.contains("xử lý")) return "🛠️";
        if (status.contains("hoàn")) return "✅";
        return "🆕";
    }

    private String statusColor(String status) {
        if (status == null) return "#5B5CF0";
        String normalized = status.toLowerCase();
        if (normalized.contains("thành công")
                || normalized.contains("hoàn")
                || normalized.contains("phản hồi")
                || normalized.contains("đã thanh toán")) {
            return "#16A34A";
        }
        if (normalized.contains("xử lý")
                || normalized.contains("chờ")
                || normalized.contains("đối soát")) {
            return "#F59E0B";
        }
        if (normalized.contains("lỗi")
                || normalized.contains("broken")
                || normalized.contains("hủy")) {
            return "#EF4444";
        }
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

    private boolean isIncome(String type) {
        if (type == null) return false;
        String t = type.toLowerCase();
        return t.contains("nạp") || t.contains("điểm danh") || t.contains("hoàn");
    }

    private String sessionEmployeeName() {
        return AdminController.loggedInEmployeeName == null || AdminController.loggedInEmployeeName.isBlank()
                ? "Nhân viên"
                : AdminController.loggedInEmployeeName;
    }

    private String sessionEmployeeRole() {
        return AdminController.loggedInEmployeeRole == null || AdminController.loggedInEmployeeRole.isBlank()
                ? "staff"
                : AdminController.loggedInEmployeeRole;
    }

    private boolean isAdminRole() {
        String role = sessionEmployeeRole().toLowerCase();
        return role.contains("admin") || role.contains("manager") || role.contains("quản");
    }

    private int currentEmployeeId() {
        return AdminController.loggedInEmployeeId > 0
                ? AdminController.loggedInEmployeeId
                : -1;
    }

    // =========================================================
    // INNER CLASSES
    // =========================================================

    public static class CustomerOption {
        int id;
        String name;
        String username;
        String phone;

        CustomerOption(int id, String name, String username, String phone) {
            this.id = id;
            this.name = name;
            this.username = username;
            this.phone = phone;
        }

        @Override
        public String toString() {
            if (id <= 0) return name;
            return name + (phone == null || phone.isBlank() ? "" : " • " + phone);
        }
    }

    private static class BookItem {
        int id;
        String name;
        String author;
        BigDecimal price;
        int quantity;
    }

    private static class CartItem {
        BookItem book;
        int quantity;
    }
}
