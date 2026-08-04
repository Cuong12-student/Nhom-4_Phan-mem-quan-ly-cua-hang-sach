package qlchs.controller;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.CacheHint;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Glow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.paint.*;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import qlchs.dao.DBConnect;
import qlchs.model.Book;
import qlchs.model.Customer;
import qlchs.service.BookDataCleanupService;
import qlchs.service.BookSummaryService;
import qlchs.service.AvatarFrameService;
import qlchs.service.DailyWheelService;
import qlchs.service.MembershipService;
import qlchs.service.RankService;
import qlchs.service.RewardService;
import qlchs.service.SupportRoutingService;
import qlchs.service.TopUpService;
import qlchs.service.VoucherService;
import qlchs.session.AppSession;
import qlchs.ui.BookCoverService;
import qlchs.ui.RankAssetService;
import qlchs.ui.ThemeUtil;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class ELibraryController {

    // V5 FULL REDESIGN: UI được gom style qua qlchs.ui.ThemeUtil, giữ nguyên DB hiện tại.

    @FXML private FlowPane bookContainer, libraryContainer,
            avatarFrameContainer;
    @FXML private VBox historyContainer, storeView, libraryView, historyView, rewardsView,
            missionsContainer, chatMessages, sidebar, chatPanel;
    @FXML private HBox categoryContainer, bestSellerContainer, checkInWeekContainer,
            chatModeBox, guestBanner;
    @FXML private StackPane appRoot, mainViewStack, avatarContainer, heroCarouselContainer,
            rankOverviewContainer, dailyWheelContainer;
    @FXML private TextField txtChatInput, txtSearchBook;
    @FXML private Label lblWallet, lblSidebarName, lblSidebarRankProgress,
            lblBookResultCount, lblRewardsClock, lblMissionSummary,
            lblCheckInWeekStatus, lblWheelStatus, lblEquippedFrame,
            lblChatLogo, lblChatTitle, lblChatStatus;
    @FXML private Button btnMenuStore, btnMenuLibrary, btnMenuHistory,
            btnMenuRewards, btnFabChat, btnSidebarExit, btnShowAllBooks,
            btnDailySpin, btnThemeToggle;
    @FXML private ScrollPane scrollStore, scrollLibrary, scrollHistory,
            scrollRewards, scrollChat;

    private Customer currentCustomer;
    private boolean isSidebarExpanded = true;
    private boolean isChatVisible = false;
    private int currentCategoryId = 0;
    private String currentChatMode = "AI";
    private int activeSupportRequestId = -1;
    private final Map<String, List<ChatLine>> chatHistories = new HashMap<>();
    private List<Book> heroBooks = new ArrayList<>();
    private List<Book> topFlowBooks = new ArrayList<>();
    private int heroIndex = 0;
    private int topFlowIndex = 0;
    private boolean showingTopReads = true;
    private ImageView heroBackdropImage;
    private Label heroEyebrowLabel;
    private Label heroTitleLabel;
    private Label heroAuthorLabel;
    private Label heroRentValueLabel;
    private Label heroFormatValueLabel;
    private Button heroDetailButton;
    private HBox heroDots;
    private StackPane heroContentLayer;
    private HeroCoverSlot heroLeftSlot;
    private HeroCoverSlot heroCenterSlot;
    private HeroCoverSlot heroRightSlot;
    private StackPane topFlowStage;
    private Pane topFlowCanvas;
    private Label topFlowBookName;
    private Label topFlowBookMeta;
    private Button topReadTabButton;
    private Button topRentTabButton;
    private final List<HeroCoverSlot> topCoverSlots = new ArrayList<>();
    private final List<Label> topRankLabels = new ArrayList<>();
    private final List<Label> topMetricLabels = new ArrayList<>();
    private final List<VBox> topRankCards = new ArrayList<>();
    private final Map<Integer, Long> topMetricCounts = new HashMap<>();
    private Label topFlowRankBadge;
    private Button topFlowDetailButton;
    private boolean carouselViewportListenerInstalled = false;
    private final RewardService rewardService = new RewardService();
    private final MembershipService membershipService =
            new MembershipService();
    private final TopUpService topUpService =
            new TopUpService();
    private final VoucherService voucherService =
            new VoucherService();
    private final AvatarFrameService avatarFrameService =
            new AvatarFrameService();
    private final DailyWheelService dailyWheelService =
            new DailyWheelService(avatarFrameService);
    private final SupportRoutingService supportRoutingService =
            new SupportRoutingService();
    private final BookSummaryService bookSummaryService =
            new BookSummaryService();
    private final Map<ScrollPane, Double> scrollTargets =
            new HashMap<>();
    private final Properties themePreferences = new Properties();
    private MediaPlayer homeBannerPlayer;
    private MediaView homeBannerMediaView;
    private Button homeBannerSoundButton;
    private Label homeBannerLoadingLabel;
    private boolean homeBannerMuted;
    private boolean homeBannerScrollListenerInstalled;
    private Timeline homeBannerVolumeAnimation;
    private AnimationTimer smoothScrollTimer;
    private boolean smoothScrollTimerRunning;
    private long smoothScrollLastFrame;
    private boolean lightTheme;
    private java.time.Duration vietnamClockOffset = java.time.Duration.ZERO;
    private Timeline rewardsClockTimeline;
    private Animation sidebarRankPulse;
    private Animation sidebarRankSpin;
    private Animation rewardsRankPulse;
    private Animation rewardsRankSpin;
    private Animation wheelSpinAnimation;
    private Pane wheelDisc;
    private Timeline sidebarLayoutAnimation;
    private Timeline customerChatRefreshTimeline;
    private Timeline customerSupportStatusTimeline;
    private final Map<Integer, Button> historySupportButtons =
            new HashMap<>();
    private final Map<Integer, TransactionSupportState>
            historySupportStates = new HashMap<>();
    private final Map<Integer, String> historyTransactionTypes =
            new HashMap<>();
    private final Map<Integer, String> historyTransactionDescriptions =
            new HashMap<>();
    private java.time.LocalDate rewardsDisplayedDate;

    /**
     * Tổng padding trái + phải của .store-content trong elibrary.css.
     * Hai khu vực carousel được khóa theo viewport để không bị layout kéo
     * trôi dần sang phải khi các phần tử phía dưới hoàn tất tính kích thước.
     */
    private static final double STORE_CONTENT_HORIZONTAL_PADDING = 68.0;
    private static final double SIDEBAR_EXPANDED_WIDTH = 142.0;
    private static final String THEME_PREFERENCE_PREFIX =
            "creativebook.elibrary.theme.";
    private static final Path THEME_PREFERENCES_FILE =
            Paths.get(
                    System.getProperty("user.home"),
                    ".creativebook",
                    "elibrary-theme.properties");

    private static class ChatLine {
        final boolean fromUser;
        final String sender;
        final String text;

        ChatLine(boolean fromUser, String sender, String text) {
            this.fromUser = fromUser;
            this.sender = sender;
            this.text = text;
        }
    }

    private static class TransactionSupportState {
        final int requestId;
        final int transactionId;
        final String status;
        final int unreadReplies;

        TransactionSupportState(
                int requestId,
                int transactionId,
                String status,
                int unreadReplies) {
            this.requestId = requestId;
            this.transactionId = transactionId;
            this.status = status == null ? "Mới" : status;
            this.unreadReplies = unreadReplies;
        }

        boolean isResolved() {
            return "Đã hoàn thành".equalsIgnoreCase(status)
                    || "Đã đóng".equalsIgnoreCase(status)
                    || "Closed".equalsIgnoreCase(status);
        }
    }

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter REWARDS_CLOCK_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @FXML
    public void initialize() {
        configureSidebarLayout();
        autoSetupDatabase();
        try {
            rewardService.ensureSchema();
            topUpService.ensureSchema();
            avatarFrameService.ensureSchema();
            dailyWheelService.ensureSchema();
            supportRoutingService.ensureSchema();
            voucherService.ensureSchema();
        } catch (RuntimeException e) {
            e.printStackTrace();
        }
        BookDataCleanupService.cleanupExactDuplicates();
        resolveCurrentCustomer();
        loadThemePreference();
        refreshCustomerUI();
        configureGuestExperience();
        loadCategories();
        loadHeroExperience();
        loadBestSellerStrip();
        loadBooksAsCards(currentCategoryId, "");
        loadMyLibrary();
        loadHistory();
        initChatHistories();
        setupChatModeButtons();
        renderChatMessages();
        configureCustomerSupportStatusRefresh();

        if (txtSearchBook != null) {
            txtSearchBook.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    handleSearchBook();
                }
            });
        }

        switchView(storeView, btnMenuStore);
        Platform.runLater(() -> {
            hideInternalScrollBars();
            tuneScrolling();
            configureHomeScrollPerformance();
            lockCarouselSectionsToViewport();
            openPendingBookAfterLogin();
        });
    }

    private void loadThemePreference() {
        loadThemePreferencesFromDisk();
        String savedTheme = "dark";
        savedTheme = themePreferences.getProperty(
                themePreferenceKey(), "dark");
        applyTheme("light".equalsIgnoreCase(savedTheme), false);
    }

    @FXML
    public void toggleTheme() {
        applyTheme(!lightTheme, true);
    }

    private void applyTheme(boolean useLightTheme, boolean persist) {
        lightTheme = useLightTheme;
        if (appRoot != null) {
            appRoot.getStyleClass().removeAll(
                    "light-mode", "dark-mode");
            appRoot.getStyleClass().add(
                    lightTheme ? "light-mode" : "dark-mode");
            appRoot.applyCss();
        }
        if (btnThemeToggle != null) {
            btnThemeToggle.setText(
                    lightTheme ? "☾  Tối" : "☀  Sáng");
        }
        if (persist) {
            themePreferences.setProperty(
                    themePreferenceKey(),
                    lightTheme ? "light" : "dark");
            saveThemePreferencesToDisk();
        }
    }

    private void loadThemePreferencesFromDisk() {
        themePreferences.clear();
        if (!Files.isRegularFile(THEME_PREFERENCES_FILE)) {
            return;
        }
        try (InputStream input =
                     Files.newInputStream(THEME_PREFERENCES_FILE)) {
            themePreferences.load(input);
        } catch (Exception ignored) {
            // Không làm gián đoạn ứng dụng nếu file thiết lập bị lỗi.
        }
    }

    private void saveThemePreferencesToDisk() {
        try {
            Files.createDirectories(
                    THEME_PREFERENCES_FILE.getParent());
            try (OutputStream output = Files.newOutputStream(
                    THEME_PREFERENCES_FILE,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE)) {
                themePreferences.store(
                        output,
                        "Creative Book E-Library theme preferences");
            }
        } catch (Exception ignored) {
            // App vẫn hoạt động nếu máy không cho phép ghi file thiết lập.
        }
    }

    private String themePreferenceKey() {
        return THEME_PREFERENCE_PREFIX
                + (currentCustomer == null
                        ? "guest" : "customer." + currentCustomer.getId());
    }

    private void resolveCurrentCustomer() {
        if (AppSession.isGuestMode()) {
            currentCustomer = null;
            return;
        }
        String sessionUser = AdminController.loggedInCustomerUser;
        if (sessionUser == null || sessionUser.isBlank()) {
            return;
        }
        String sql = "SELECT * FROM customer WHERE username = ? LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, sessionUser);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    currentCustomer = mapCustomer(rs);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private Customer mapCustomer(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setId(rs.getInt("customerID"));
        c.setName(rs.getString("customerName"));
        c.setGender(rs.getString("gender"));
        c.setPhone(rs.getString("NPhone"));
        c.setAddress(rs.getString("Address"));
        c.setWalletBalance(rs.getDouble("walletBalance"));
        c.setRewardPoints(rs.getInt("rewardPoints"));
        c.setCustomerRank(rs.getString("customerRank"));
        c.setSubEndDate(rs.getTimestamp("subEndDate"));
        c.setUsername(rs.getString("username"));
        c.setPassword(rs.getString("password"));
        c.setCreatedAt(rs.getTimestamp("createdAt"));
        return c;
    }

    private void refreshCustomerUI() {
        if (currentCustomer == null) {
            if (lblWallet != null) {
                lblWallet.setText(AppSession.isGuestMode() ? "CHẾ ĐỘ KHÁCH" : "0 Xu");
                if (AppSession.isGuestMode()) {
                    lblWallet.setStyle("-fx-background-color: rgba(139,124,246,0.16); "
                            + "-fx-text-fill: #B8B1FF; -fx-font-weight: 900; "
                            + "-fx-background-radius: 18; -fx-padding: 11 18; -fx-font-size: 11px;");
                }
            }
            if (AppSession.isGuestMode()) renderGuestAvatar();
            return;
        }
        updateCustomerRankLogic();
        syncCustomerToDatabase();
        lblWallet.setText(formatXu(currentCustomer.getWalletBalance()) + " Xu");
        renderSidebarAvatar();
    }

    private void configureGuestExperience() {
        boolean guest = AppSession.isGuestMode();
        if (guestBanner != null) {
            guestBanner.setVisible(guest);
            guestBanner.setManaged(guest);
            if (guest) ThemeUtil.popIn(guestBanner);
        }
        if (btnSidebarExit != null) {
            btnSidebarExit.setText(guest ? "Đăng nhập" : "Đăng xuất");
            btnSidebarExit.setStyle(guest
                    ? "-fx-background-color: rgba(139,124,246,0.16); -fx-text-fill: #A89FFF; "
                    + "-fx-font-size: 11px; -fx-font-weight: 900; -fx-background-radius: 15; "
                    + "-fx-padding: 10 12; -fx-cursor: hand;"
                    : "-fx-background-color: rgba(244,63,94,0.10); -fx-text-fill: #FB7185; "
                    + "-fx-font-size: 11px; -fx-font-weight: 900; -fx-background-radius: 15; "
                    + "-fx-padding: 10 12; -fx-cursor: hand;");
        }
    }

    private void renderGuestAvatar() {
        if (avatarContainer == null) return;
        avatarContainer.getChildren().clear();

        Circle outer = new Circle(35);
        outer.setFill(Color.web("#EEF2FF"));
        outer.setStroke(Color.web("#8B7CF6"));
        outer.setStrokeWidth(2.5);
        outer.setEffect(new Glow(0.28));

        Label guestIcon = new Label("👋");
        guestIcon.setFont(Font.font(29));
        avatarContainer.getChildren().addAll(outer, guestIcon);
        avatarContainer.setOnMouseClicked(e -> handleGuestLogin());

        if (lblSidebarName != null) {
            lblSidebarName.setText("Khách\nĐang khám phá");
            lblSidebarName.setAlignment(Pos.CENTER);
            lblSidebarName.setTextAlignment(TextAlignment.CENTER);
        }
        if (lblSidebarRankProgress != null) {
            lblSidebarRankProgress.setText("Đăng nhập để mở Phúc lợi");
            lblSidebarRankProgress.setAlignment(Pos.CENTER);
            lblSidebarRankProgress.setTextAlignment(
                    TextAlignment.CENTER);
        }
    }

    private void openPendingBookAfterLogin() {
        if (AppSession.isGuestMode() || currentCustomer == null) return;
        Integer pendingBookId = AppSession.consumePendingBookId();
        if (pendingBookId == null || pendingBookId <= 0) return;

        String sql = "SELECT * FROM book WHERE bookID=? LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pendingBookId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    showBookDetailPopup(mapBook(rs));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void autoSetupDatabase() {
        try (Connection conn = DBConnect.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS transactionhistory ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "customerID INT NOT NULL,"
                    + "transType VARCHAR(50),"
                    + "amount DOUBLE,"
                    + "transDate DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "description VARCHAR(255))");

            stmt.execute("CREATE TABLE IF NOT EXISTS mylibrary ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "customerID INT NOT NULL,"
                    + "bookID INT NOT NULL,"
                    + "unlockDate DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "status VARCHAR(20) DEFAULT 'BOUGHT',"
                    + "expiryDate DATETIME)");

            stmt.execute("CREATE TABLE IF NOT EXISTS bookviewhistory ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "bookID INT NOT NULL,"
                    + "customerID INT NULL,"
                    + "viewedAt DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + "INDEX idx_bookview_book (bookID),"
                    + "INDEX idx_bookview_date (viewedAt))");

            stmt.execute("CREATE TABLE IF NOT EXISTS supportrequest ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "customerID INT NOT NULL,"
                    + "relatedTransactionID INT NULL,"
                    + "issueType VARCHAR(100),"
                    + "title VARCHAR(200),"
                    + "details TEXT,"
                    + "status VARCHAR(30) DEFAULT 'Mới',"
                    + "createdAt DATETIME DEFAULT CURRENT_TIMESTAMP)");

            stmt.execute("CREATE TABLE IF NOT EXISTS supportmessage ("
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

            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN priority VARCHAR(30) DEFAULT 'Bình thường'"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN channel VARCHAR(30) DEFAULT 'ELIBRARY'"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN assignedEmployeeID INT NULL"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN handledByName VARCHAR(100) NULL"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN lastReplyAt DATETIME NULL"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN resolvedAt DATETIME NULL"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN closedAt DATETIME NULL"); } catch (Exception ignored) {}
            try { stmt.execute("ALTER TABLE supportrequest ADD COLUMN closedAt DATETIME NULL"); } catch (Exception ignored) {}

            try {
                stmt.execute("ALTER TABLE book ADD COLUMN categoryID INT DEFAULT 1");
            } catch (Exception ignored) { }

            ResultSet rsCat = stmt.executeQuery("SELECT COUNT(*) FROM category");
            if (rsCat.next() && rsCat.getInt(1) == 0) {
                stmt.execute("INSERT INTO category(categoryName) VALUES "
                        + "('Tất cả'), ('Tiểu thuyết'), ('Kỹ năng sống'), ('Khoa học viễn tưởng'), ('Kinh doanh'), ('Sách nói')");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void switchView(VBox targetView, Button activeBtn) {
        if (storeView != null) storeView.setVisible(false);
        if (libraryView != null) libraryView.setVisible(false);
        if (historyView != null) historyView.setVisible(false);
        if (rewardsView != null) rewardsView.setVisible(false);
        if (targetView != null) targetView.setVisible(true);

        updateMenuButtonUI(btnMenuStore, activeBtn == btnMenuStore);
        updateMenuButtonUI(btnMenuLibrary, activeBtn == btnMenuLibrary);
        updateMenuButtonUI(btnMenuHistory, activeBtn == btnMenuHistory);
        updateMenuButtonUI(btnMenuRewards, activeBtn == btnMenuRewards);

        if (targetView != null) {
            FadeTransition ft = new FadeTransition(Duration.millis(240), targetView);
            ft.setFromValue(0);
            ft.setToValue(1);
            TranslateTransition tt = new TranslateTransition(Duration.millis(240), targetView);
            tt.setFromY(18);
            tt.setToY(0);
            new ParallelTransition(ft, tt).play();
        }
        updateHomeBannerPlaybackForVisibility();
    }

    @FXML public void showStoreView() { switchView(storeView, btnMenuStore); }
    @FXML public void showLibraryView() { loadMyLibrary(); switchView(libraryView, btnMenuLibrary); }
    @FXML public void showHistoryView() {
        loadHistory();
        switchView(historyView, btnMenuHistory);
        refreshHistorySupportStates();
    }
    @FXML public void showRewardsView() {
        if (!requireCustomer(null, "điểm danh và nhận thưởng thành viên")) return;
        loadRewardsView();
        switchView(rewardsView, btnMenuRewards);
        Platform.runLater(() -> {
            hideInternalScrollBars();
            if (scrollRewards != null) scrollRewards.setVvalue(0);
        });
    }

    private void loadCategories() {
        if (categoryContainer == null) return;
        categoryContainer.getChildren().clear();
        currentCategoryId = 0;

        Button allBooksButton = createCategoryButton("Tất cả", 0, true);
        categoryContainer.getChildren().add(allBooksButton);

        String sql = "SELECT categoryID, categoryName FROM category "
                + "WHERE LOWER(TRIM(categoryName)) NOT IN ('tất cả', 'tat ca') "
                + "ORDER BY categoryID";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int catId = rs.getInt("categoryID");
                String catName = rs.getString("categoryName");
                categoryContainer.getChildren().add(
                        createCategoryButton(catName, catId, false));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private Button createCategoryButton(String text, int categoryId, boolean active) {
        Button button = new Button(text);
        button.setMinHeight(40);
        button.setUserData(categoryId);
        button.getStyleClass().add("category-chip");
        styleCategoryChip(button, active);
        button.setOnAction(e -> selectCategory(categoryId, button));
        return button;
    }

    private void selectCategory(int categoryId, Button selectedButton) {
        currentCategoryId = categoryId;
        if (categoryId == 0 && txtSearchBook != null) {
            txtSearchBook.clear();
        }
        for (Node node : categoryContainer.getChildren()) {
            if (node instanceof Button button) {
                styleCategoryChip(button, button == selectedButton);
            }
        }
        loadBooksAsCards(currentCategoryId,
                categoryId == 0 || txtSearchBook == null
                        ? ""
                        : txtSearchBook.getText().trim());
    }

    private void selectAllCategoryChip() {
        if (categoryContainer == null) return;
        for (Node node : categoryContainer.getChildren()) {
            if (node instanceof Button button) {
                Object value = button.getUserData();
                boolean isAll = value instanceof Integer && ((Integer) value) == 0;
                styleCategoryChip(button, isAll);
            }
        }
    }

    private void styleCategoryChip(Button button, boolean active) {
        if (button == null) return;
        button.getStyleClass().remove("active");
        if (active) button.getStyleClass().add("active");
    }

    @FXML
    public void handleSearchBook() {
        String keyword = txtSearchBook == null ? "" : txtSearchBook.getText().trim();
        loadBooksAsCards(currentCategoryId, keyword);
    }

    @FXML
    public void showAllBooks() {
        currentCategoryId = 0;
        if (txtSearchBook != null) {
            txtSearchBook.clear();
        }
        selectAllCategoryChip();
        loadBooksAsCards(0, "");
        if (storeView != null && !storeView.isVisible()) {
            switchView(storeView, btnMenuStore);
        }
    }

    private void loadBooksAsCards(int categoryId, String keyword) {
        if (bookContainer == null) return;
        bookContainer.getChildren().clear();
        List<Book> books = queryBooks(categoryId, keyword);
        if (lblBookResultCount != null) {
            lblBookResultCount.setText("Đang hiển thị " + books.size() + " cuốn sách");
        }
        if (books.isEmpty()) {
            bookContainer.getChildren().add(createEmptyBookState(keyword));
            return;
        }
        for (Book book : books) {
            VBox card = createBookCard(book, false);
            bookContainer.getChildren().add(card);
        }
    }

    private VBox createEmptyBookState(String keyword) {
        VBox emptyState = new VBox(10);
        emptyState.setAlignment(Pos.CENTER);
        emptyState.setMinHeight(235);
        emptyState.setPrefWidth(1080);
        emptyState.setMaxWidth(Double.MAX_VALUE);
        emptyState.getStyleClass().add("book-empty-state");

        Label icon = new Label("⌕");
        icon.getStyleClass().add("book-empty-icon");

        Label title = new Label(
                keyword != null && !keyword.isBlank()
                        ? "Không tìm thấy cuốn sách phù hợp"
                        : "Thể loại này chưa có sách");
        title.getStyleClass().add("book-empty-title");

        Label detail = new Label(
                keyword != null && !keyword.isBlank()
                        ? "Hãy thử tên sách, tác giả khác hoặc quay về xem toàn bộ kho sách."
                        : "Bạn có thể quay về mục Tất cả để tiếp tục khám phá.");
        detail.setWrapText(true);
        detail.setMaxWidth(560);
        detail.setTextAlignment(TextAlignment.CENTER);
        detail.getStyleClass().add("book-empty-detail");

        Button reset = new Button("Xem tất cả sách  →");
        reset.getStyleClass().add("book-empty-action");
        reset.setOnAction(e -> showAllBooks());

        emptyState.getChildren().addAll(icon, title, detail, reset);
        return emptyState;
    }

    private List<Book> queryBooks(int categoryId, String keyword) {
        List<Book> books = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT b.* FROM book b WHERE b.bookID = ("
                + "SELECT b2.bookID FROM book b2 "
                + "WHERE LOWER(TRIM(b2.bookName)) = LOWER(TRIM(b.bookName)) "
                + "AND LOWER(TRIM(b2.author)) = LOWER(TRIM(b.author)) "
                + "ORDER BY CASE WHEN b2.readLink IS NOT NULL "
                + "AND TRIM(b2.readLink) <> '' "
                + "AND LOWER(b2.readLink) NOT LIKE '%đang cập nhật%' THEN 1 ELSE 0 END DESC, "
                + "b2.bookID DESC LIMIT 1) ");
        if (categoryId > 0) {
            sql.append("AND b.categoryID = ? ");
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append("AND (LOWER(b.bookName) LIKE ? OR LOWER(b.author) LIKE ?) ");
        }
        sql.append("ORDER BY b.bookID DESC");

        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (categoryId > 0) ps.setInt(idx++, categoryId);
            if (keyword != null && !keyword.isBlank()) {
                String kw = "%" + keyword.toLowerCase() + "%";
                ps.setString(idx++, kw);
                ps.setString(idx, kw);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    books.add(mapBook(rs));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return books;
    }

    private Book mapBook(ResultSet rs) throws SQLException {
        Book b = new Book();
        b.setBookId(rs.getInt("bookID"));
        b.setBookName(rs.getString("bookName"));
        b.setAuthor(rs.getString("author"));
        b.setPrice(rs.getDouble("price"));
        b.setQuantity(rs.getInt("quantity"));
        b.setRentPrice(rs.getDouble("rentPrice"));
        b.setReadLink(rs.getString("readLink"));
        return b;
    }

    private VBox createBookCard(Book book, boolean compact) {
        double coverW = compact ? 174 : 190;
        double coverH = coverW * 1.5;
        double cardW = compact ? 190 : 210;

        VBox card = new VBox(10);
        card.setAlignment(Pos.TOP_LEFT);
        card.setPrefWidth(cardW);
        card.setMinWidth(cardW);
        card.setMaxWidth(cardW);
        card.setPadding(new Insets(0, 4, 5, 4));
        card.getStyleClass().add("book-card");
        card.setCursor(javafx.scene.Cursor.HAND);

        StackPane cover = buildBookCover(book, coverW, coverH);
        Label title = new Label(book.getBookName());
        title.setWrapText(true);
        title.setPrefWidth(cardW);
        title.setMinHeight(compact ? 48 : 50);
        title.setMaxHeight(compact ? 48 : 50);
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD, compact ? 14.5 : 15.5));
        title.getStyleClass().add("book-card-title");
        title.setTextOverrun(OverrunStyle.WORD_ELLIPSIS);

        Label author = new Label(book.getAuthor());
        author.setWrapText(true);
        author.setPrefWidth(cardW);
        author.setMinHeight(22);
        author.setMaxHeight(22);
        author.setFont(Font.font(compact ? 11.8 : 12.2));
        author.getStyleClass().add("book-card-author");

        Label price = new Label("Thuê từ " + formatXu(getHourlyPrice(book)) + " Xu");
        price.getStyleClass().add("book-card-price");

        card.getChildren().addAll(cover, title, author, price);
        cover.setCache(true);
        cover.setCacheHint(CacheHint.SPEED);

        DropShadow shadow = new DropShadow(22, Color.color(0, 0, 0, 0.42));
        shadow.setOffsetY(8);
        cover.setEffect(shadow);
        card.setOnMouseEntered(e -> {
            shadow.setRadius(34);
            shadow.setColor(Color.color(0.36, 0.33, 0.94, 0.34));
            shadow.setOffsetY(8);
        });

        card.setOnMouseExited(e -> {
            shadow.setRadius(22);
            shadow.setColor(Color.color(0, 0, 0, 0.42));
            shadow.setOffsetY(8);
        });
        card.setOnMouseClicked(e -> showBookDetailPopup(book));

        card.setOpacity(1);
        card.setTranslateY(0);
        return card;
    }

    private StackPane buildBookCover(Book book, double width, double height) {
        Image image = BookCoverService.getCover(book);
        ImageView artwork = new ImageView(image);
        artwork.setFitWidth(width);
        artwork.setFitHeight(height);
        artwork.setPreserveRatio(false);
        artwork.setSmooth(true);

        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        artwork.setClip(clip);

        Rectangle shade = new Rectangle(width, height);
        shade.setArcWidth(30);
        shade.setArcHeight(30);
        shade.setFill(new LinearGradient(
                0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(0.02, 0.04, 0.09, 0.04)),
                new Stop(0.50, Color.color(0.02, 0.04, 0.09, 0.06)),
                new Stop(1, Color.color(0.01, 0.02, 0.05, 0.90))
        ));

        Rectangle border = new Rectangle(width - 1, height - 1);
        border.setArcWidth(30);
        border.setArcHeight(30);
        border.setFill(Color.TRANSPARENT);
        border.setStroke(Color.color(1, 1, 1, 0.16));
        border.setStrokeWidth(1);

        VBox textBox = new VBox(5);
        textBox.setAlignment(Pos.BOTTOM_LEFT);
        textBox.setPadding(new Insets(width < 180 ? 14 : 17));

        Label badge = new Label("CREATIVE BOOK");
        badge.setStyle("-fx-background-color: rgba(255,255,255,0.16); -fx-text-fill: rgba(255,255,255,0.88); "
                + "-fx-font-weight: 900; -fx-background-radius: 14; -fx-padding: 4 9; -fx-font-size: 8px;");

        Region spacer = new Region();
        Label title = new Label(book.getBookName());
        title.setWrapText(true);
        title.setMaxWidth(Math.max(100, width - 30));
        title.setMaxHeight(height * 0.27);
        title.setTextFill(Color.WHITE);
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD, width < 180 ? 18 : width > 230 ? 25 : 20));
        title.setTextOverrun(OverrunStyle.WORD_ELLIPSIS);

        Label author = new Label(book.getAuthor());
        author.setTextFill(Color.color(1, 1, 1, 0.76));
        author.setWrapText(true);
        author.setFont(Font.font(width < 180 ? 10.5 : 11.5));
        textBox.getChildren().addAll(badge, spacer, title, author);
        VBox.setVgrow(spacer, Priority.ALWAYS);

        StackPane cover = new StackPane(artwork, shade, textBox, border);
        cover.setPrefSize(width, height);
        cover.setMinSize(width, height);
        cover.setMaxSize(width, height);
        StackPane.setAlignment(textBox, Pos.BOTTOM_LEFT);
        return cover;
    }

    private String shortTitle(String title) {
        if (title == null || title.isBlank()) return "Book";
        String[] words = title.trim().split("\\s+");
        if (words.length == 1) return words[0];
        if (words.length == 2) return words[0] + "\n" + words[1];
        return words[0] + "\n" + words[1] + (words[2].length() > 0 ? " " + words[2] : "");
    }

    private Color[] getBookPalette(String seed) {
        int mod = Math.abs(seed.hashCode()) % 6;
        return switch (mod) {
            case 0 -> new Color[]{Color.web("#6a5cff"), Color.web("#8f7cff")};
            case 1 -> new Color[]{Color.web("#2f80ed"), Color.web("#56ccf2")};
            case 2 -> new Color[]{Color.web("#ff5f6d"), Color.web("#ffc371")};
            case 3 -> new Color[]{Color.web("#11998e"), Color.web("#38ef7d")};
            case 4 -> new Color[]{Color.web("#834d9b"), Color.web("#d04ed6")};
            default -> new Color[]{Color.web("#f7971e"), Color.web("#ffd200")};
        };
    }

    private void loadHeroExperience() {
        if (heroCarouselContainer == null) return;

        Map<String, Book> unique = new LinkedHashMap<>();
        for (Book book : queryBooks(0, "")) {
            String key = (book.getBookName() + "|" + book.getAuthor()).toLowerCase();
            unique.putIfAbsent(key, book);
        }
        heroBooks = new ArrayList<>(unique.values());
        heroIndex = 0;
        if (buildVideoHeroShell()) {
            heroCarouselContainer.setOnMouseEntered(null);
            heroCarouselContainer.setOnMouseExited(null);
            return;
        }
        if (heroBooks.isEmpty()) {
            heroCarouselContainer.getChildren().setAll(
                    new Label("Kho sách đang được cập nhật."));
            return;
        }

        buildHeroShell();
        updateHeroContent();
        resetHeroStaticLayout();
        heroCarouselContainer.setOnMouseEntered(null);
        heroCarouselContainer.setOnMouseExited(null);
    }

    /**
     * Giai đoạn 10: banner video là điểm nhấn chính của Trang chủ.
     * Video chạy lặp, có âm thanh và tự tạm dừng khi người dùng cuộn
     * xuống khỏi banner hoặc chuyển sang chức năng khác.
     */
    private boolean buildVideoHeroShell() {
        URL videoUrl = getClass().getResource(
                "/qlchs.fxml/assets/videos/creative-book-banner.mp4");
        if (videoUrl == null) {
            return false;
        }

        try {
            disposeHomeBannerMedia();
            heroCarouselContainer.getChildren().clear();
            heroCarouselContainer.getStyleClass().remove("media-hero");
            heroCarouselContainer.getStyleClass().add("media-hero");
            heroCarouselContainer.setMinHeight(460);
            heroCarouselContainer.setPrefHeight(500);
            heroContentLayer = null;

            Rectangle hostClip = new Rectangle();
            hostClip.widthProperty().bind(
                    heroCarouselContainer.widthProperty());
            hostClip.heightProperty().bind(
                    heroCarouselContainer.heightProperty());
            hostClip.setArcWidth(64);
            hostClip.setArcHeight(64);
            heroCarouselContainer.setClip(hostClip);

            Media media = new Media(videoUrl.toExternalForm());
            homeBannerPlayer = new MediaPlayer(media);
            homeBannerPlayer.setCycleCount(MediaPlayer.INDEFINITE);
            homeBannerPlayer.setVolume(0.58);
            homeBannerPlayer.setMute(true);
            homeBannerMuted = true;

            homeBannerMediaView =
                    new MediaView(homeBannerPlayer);
            homeBannerMediaView.setPreserveRatio(false);
            homeBannerMediaView.setSmooth(true);
            homeBannerMediaView.setMouseTransparent(true);
            homeBannerMediaView.getStyleClass().add(
                    "media-hero-video");
            homeBannerMediaView.fitWidthProperty().bind(
                    heroCarouselContainer.widthProperty());
            homeBannerMediaView.fitHeightProperty().bind(
                    heroCarouselContainer.heightProperty());

            Region vignette = new Region();
            vignette.setMouseTransparent(true);
            vignette.setMaxSize(
                    Double.MAX_VALUE, Double.MAX_VALUE);
            vignette.getStyleClass().add(
                    "media-hero-vignette");

            VBox copy = buildVideoHeroCopy();
            StackPane.setAlignment(copy, Pos.CENTER_LEFT);
            StackPane.setMargin(
                    copy, new Insets(36, 40, 36, 48));

            homeBannerSoundButton =
                    new Button("🔇  BẬT ÂM");
            homeBannerSoundButton.getStyleClass().add(
                    "media-audio-button");
            homeBannerSoundButton.setFocusTraversable(false);
            homeBannerSoundButton.setOnAction(event ->
                    toggleHomeBannerSound());
            updateHomeBannerSoundButton();
            StackPane.setAlignment(
                    homeBannerSoundButton, Pos.BOTTOM_RIGHT);
            StackPane.setMargin(
                    homeBannerSoundButton,
                    new Insets(0, 18, 18, 0));

            homeBannerLoadingLabel =
                    new Label("ĐANG MỞ THƯỚC PHIM...");
            homeBannerLoadingLabel.getStyleClass().add(
                    "media-loading-label");
            StackPane.setAlignment(
                    homeBannerLoadingLabel, Pos.CENTER);

            heroCarouselContainer.getChildren().addAll(
                    homeBannerMediaView,
                    vignette,
                    copy,
                    homeBannerSoundButton,
                    homeBannerLoadingLabel);
            playHomeBannerCopyEntrance(copy);

            Runnable updateViewport = () ->
                    updateHomeBannerViewport(
                            heroCarouselContainer.getWidth(),
                            heroCarouselContainer.getHeight());
            heroCarouselContainer.widthProperty().addListener(
                    (observable, oldValue, newValue) ->
                            updateViewport.run());
            heroCarouselContainer.heightProperty().addListener(
                    (observable, oldValue, newValue) ->
                            updateViewport.run());

            homeBannerPlayer.setOnReady(() -> {
                updateViewport.run();
                if (homeBannerLoadingLabel != null) {
                    FadeTransition ready =
                            new FadeTransition(
                                    Duration.millis(360),
                                    homeBannerLoadingLabel);
                    ready.setToValue(0);
                    ready.setOnFinished(event -> {
                        if (homeBannerLoadingLabel != null) {
                            homeBannerLoadingLabel
                                    .setVisible(false);
                        }
                    });
                    ready.play();
                }
                updateHomeBannerPlaybackForVisibility();
            });
            homeBannerPlayer.setOnError(() ->
                    Platform.runLater(
                            this::restoreBookHeroFallback));
            media.setOnError(() ->
                    Platform.runLater(
                            this::restoreBookHeroFallback));

            installHomeBannerScrollPause();
            Platform.runLater(
                    this::updateHomeBannerPlaybackForVisibility);
            return true;
        } catch (RuntimeException exception) {
            exception.printStackTrace();
            disposeHomeBannerMedia();
            return false;
        }
    }

    private VBox buildVideoHeroCopy() {
        Label brand = new Label(
                "CREATIVE BOOK  •  E-LIBRARY");
        brand.getStyleClass().add("media-hero-kicker");

        Label filmTag = new Label(
                "✦  THƯỚC PHIM MÙA HÈ 2026  •  "
                + "DÀNH TẶNG ĐỘC GIẢ");
        filmTag.getStyleClass().add("media-film-tag");

        Label title = new Label(
                "Một khoảng lặng dành cho bạn.");
        title.setWrapText(true);
        title.getStyleClass().add("media-hero-title");

        Label quote = new Label(
                "“Gói ghém lại những chông chênh của "
                + "nhịp sống hối hả, hãy để tâm hồn bạn "
                + "được tự do thả trôi trên chuyến tàu "
                + "xuyên rừng xanh, tìm đến một góc đọc "
                + "sách ngập tràn ánh nắng và sự "
                + "thảnh thơi.”");
        quote.setWrapText(true);
        quote.getStyleClass().add("media-hero-quote");

        Label storeIntro = new Label(
                "Creative Book — không gian để bạn tìm, "
                + "thuê và sở hữu những câu chuyện phù "
                + "hợp với nhịp sống của riêng mình.");
        storeIntro.setWrapText(true);
        storeIntro.getStyleClass().add(
                "media-store-intro");

        Button explore = new Button(
                "KHÁM PHÁ THƯ VIỆN   →");
        explore.getStyleClass().add(
                "media-primary-action");
        explore.setOnAction(event ->
                scrollToBookCollection());

        VBox copy = new VBox(
                11, brand, filmTag, title,
                quote, storeIntro, explore);
        copy.setAlignment(Pos.CENTER_LEFT);
        copy.setMinWidth(0);
        copy.setPrefWidth(620);
        copy.setMaxWidth(650);
        copy.getStyleClass().add("media-hero-copy");
        return copy;
    }

    private void playHomeBannerCopyEntrance(Node copy) {
        if (copy == null) return;
        copy.setOpacity(0);
        copy.setTranslateY(14);

        FadeTransition fade =
                new FadeTransition(
                        Duration.millis(720), copy);
        fade.setFromValue(0);
        fade.setToValue(1);

        TranslateTransition settle =
                new TranslateTransition(
                        Duration.millis(720), copy);
        settle.setFromY(14);
        settle.setToY(0);

        ParallelTransition entrance =
                new ParallelTransition(fade, settle);
        entrance.setDelay(Duration.millis(130));
        entrance.setInterpolator(Interpolator.EASE_BOTH);
        entrance.play();
    }

    private void updateHomeBannerViewport(
            double targetWidth, double targetHeight) {
        if (homeBannerMediaView == null
                || targetWidth <= 1 || targetHeight <= 1) {
            return;
        }

        Media media =
                homeBannerMediaView.getMediaPlayer().getMedia();
        double sourceWidth = media.getWidth() > 0
                ? media.getWidth() : 1280;
        double sourceHeight = media.getHeight() > 0
                ? media.getHeight() : 720;
        double sourceRatio = sourceWidth / sourceHeight;
        double targetRatio = targetWidth / targetHeight;

        if (targetRatio > sourceRatio) {
            double viewportHeight =
                    sourceWidth / targetRatio;
            double offsetY =
                    (sourceHeight - viewportHeight) / 2.0;
            homeBannerMediaView.setViewport(
                    new Rectangle2D(
                            0, Math.max(0, offsetY),
                            sourceWidth,
                            Math.min(sourceHeight,
                                    viewportHeight)));
        } else {
            double viewportWidth =
                    sourceHeight * targetRatio;
            double offsetX =
                    (sourceWidth - viewportWidth) / 2.0;
            homeBannerMediaView.setViewport(
                    new Rectangle2D(
                            Math.max(0, offsetX), 0,
                            Math.min(sourceWidth,
                                    viewportWidth),
                            sourceHeight));
        }
    }

    private void toggleHomeBannerSound() {
        if (homeBannerPlayer == null) return;
        if (homeBannerVolumeAnimation != null) {
            homeBannerVolumeAnimation.stop();
        }

        if (homeBannerMuted) {
            homeBannerMuted = false;
            homeBannerPlayer.setVolume(0);
            homeBannerPlayer.setMute(false);
            homeBannerVolumeAnimation = new Timeline(
                    new KeyFrame(
                            Duration.ZERO,
                            new KeyValue(
                                    homeBannerPlayer
                                            .volumeProperty(),
                                    0)),
                    new KeyFrame(
                            Duration.millis(430),
                            new KeyValue(
                                    homeBannerPlayer
                                            .volumeProperty(),
                                    0.58,
                                    Interpolator.EASE_BOTH))
            );
        } else {
            homeBannerMuted = true;
            double currentVolume =
                    homeBannerPlayer.getVolume();
            homeBannerVolumeAnimation = new Timeline(
                    new KeyFrame(
                            Duration.ZERO,
                            new KeyValue(
                                    homeBannerPlayer
                                            .volumeProperty(),
                                    currentVolume)),
                    new KeyFrame(
                            Duration.millis(230),
                            new KeyValue(
                                    homeBannerPlayer
                                            .volumeProperty(),
                                    0,
                                    Interpolator.EASE_BOTH))
            );
            homeBannerVolumeAnimation.setOnFinished(event -> {
                if (homeBannerPlayer != null
                        && homeBannerMuted) {
                    homeBannerPlayer.setMute(true);
                    homeBannerPlayer.setVolume(0.58);
                }
            });
        }
        updateHomeBannerSoundButton();
        homeBannerVolumeAnimation.play();
    }

    private void updateHomeBannerSoundButton() {
        if (homeBannerSoundButton == null) return;
        homeBannerSoundButton.setText(homeBannerMuted
                ? "🔇  BẬT ÂM"
                : "🔊  TẮT ÂM");
        homeBannerSoundButton.getStyleClass().remove(
                "muted");
        if (homeBannerMuted) {
            homeBannerSoundButton.getStyleClass().add(
                    "muted");
        }
    }

    private void scrollToBookCollection() {
        if (scrollStore == null) return;
        scrollTargets.put(scrollStore, 0.58);
        startSmoothScrollTimer();
    }

    private void installHomeBannerScrollPause() {
        if (scrollStore == null
                || homeBannerScrollListenerInstalled) {
            return;
        }
        homeBannerScrollListenerInstalled = true;
        scrollStore.vvalueProperty().addListener(
                (observable, oldValue, newValue) ->
                        updateHomeBannerPlaybackForVisibility());
    }

    private void updateHomeBannerPlaybackForVisibility() {
        if (homeBannerPlayer == null) return;
        boolean onHomePage = storeView != null
                && storeView.isVisible();
        boolean closeToBanner = scrollStore == null
                || scrollStore.getVvalue() < 0.06;
        boolean shouldPlay = onHomePage && closeToBanner;

        if (shouldPlay) {
            MediaPlayer.Status status =
                    homeBannerPlayer.getStatus();
            if (status == MediaPlayer.Status.READY
                    || status == MediaPlayer.Status.PAUSED
                    || status == MediaPlayer.Status.STOPPED) {
                homeBannerPlayer.play();
            }
        } else if (homeBannerPlayer.getStatus()
                == MediaPlayer.Status.PLAYING) {
            homeBannerPlayer.pause();
        }
    }

    private void restoreBookHeroFallback() {
        if (heroCarouselContainer == null) return;
        disposeHomeBannerMedia();
        if (heroBooks.isEmpty()) {
            heroCarouselContainer.getChildren().setAll(
                    new Label("Kho sách đang được cập nhật."));
            return;
        }
        buildHeroShell();
        updateHeroContent();
        resetHeroStaticLayout();
        configureHomeScrollPerformance();
    }

    private void disposeHomeBannerMedia() {
        if (homeBannerVolumeAnimation != null) {
            homeBannerVolumeAnimation.stop();
            homeBannerVolumeAnimation = null;
        }
        if (homeBannerMediaView != null) {
            homeBannerMediaView.fitWidthProperty().unbind();
            homeBannerMediaView.fitHeightProperty().unbind();
            homeBannerMediaView.setMediaPlayer(null);
        }
        if (homeBannerPlayer != null) {
            homeBannerPlayer.stop();
            homeBannerPlayer.dispose();
        }
        homeBannerPlayer = null;
        homeBannerMediaView = null;
        homeBannerSoundButton = null;
        homeBannerLoadingLabel = null;
    }

    private void buildHeroShell() {
        heroCarouselContainer.getChildren().clear();
        heroCarouselContainer.getStyleClass().remove(
                "media-hero");
        heroCarouselContainer.setMinHeight(410);
        heroCarouselContainer.setPrefHeight(410);

        heroBackdropImage = new ImageView();
        heroBackdropImage.setPreserveRatio(false);
        heroBackdropImage.setSmooth(true);
        heroBackdropImage.setOpacity(0.16);
        heroBackdropImage.fitWidthProperty().bind(heroCarouselContainer.widthProperty());
        heroBackdropImage.fitHeightProperty().bind(heroCarouselContainer.heightProperty());
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(heroCarouselContainer.widthProperty());
        clip.heightProperty().bind(heroCarouselContainer.heightProperty());
        clip.setArcWidth(64);
        clip.setArcHeight(64);
        heroBackdropImage.setClip(clip);

        ColorAdjust color = new ColorAdjust();
        color.setBrightness(-0.52);
        color.setSaturation(-0.28);
        heroBackdropImage.setEffect(color);

        Region shade = new Region();
        shade.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        shade.setStyle("-fx-background-color: linear-gradient(to right, "
                + "rgba(5,9,20,0.98) 0%, rgba(7,12,26,0.93) 47%, "
                + "rgba(8,12,24,0.72) 76%, rgba(6,10,20,0.92) 100%); "
                + "-fx-background-radius: 32;");

        heroContentLayer = new StackPane();
        heroContentLayer.setMinSize(0, 0);
        heroContentLayer.setPrefSize(0, 0);
        heroContentLayer.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        heroContentLayer.setPadding(new Insets(36, 42, 36, 42));

        VBox copy = new VBox(13);
        copy.setAlignment(Pos.CENTER_LEFT);
        copy.setMinWidth(500);
        copy.setPrefWidth(500);
        copy.setMaxWidth(500);

        heroEyebrowLabel = new Label();
        heroEyebrowLabel.setMinHeight(18);
        heroEyebrowLabel.setPrefHeight(18);
        heroEyebrowLabel.setStyle("-fx-text-fill: #A89FFF; -fx-font-size: 10.5px; "
                + "-fx-font-weight: 900;");

        heroTitleLabel = new Label();
        heroTitleLabel.setWrapText(true);
        heroTitleLabel.setMinWidth(500);
        heroTitleLabel.setPrefWidth(500);
        heroTitleLabel.setMaxWidth(500);
        heroTitleLabel.setMinHeight(94);
        heroTitleLabel.setPrefHeight(94);
        heroTitleLabel.setMaxHeight(94);
        heroTitleLabel.setStyle("-fx-text-fill: white; -fx-font-size: 39px; "
                + "-fx-font-weight: 900; -fx-line-spacing: -2px;");

        heroAuthorLabel = new Label();
        heroAuthorLabel.setMinHeight(20);
        heroAuthorLabel.setPrefHeight(20);
        heroAuthorLabel.setStyle("-fx-text-fill: rgba(225,231,246,0.76); "
                + "-fx-font-size: 13px; -fx-font-weight: bold;");

        Label desc = new Label("Một lựa chọn nổi bật dành cho bạn. Xem preview, chọn gói thuê linh hoạt "
                + "hoặc sở hữu vĩnh viễn trong thư viện Creative Book.");
        desc.setWrapText(true);
        desc.setMinWidth(470);
        desc.setPrefWidth(470);
        desc.setMaxWidth(470);
        desc.setMinHeight(48);
        desc.setPrefHeight(48);
        desc.setMaxHeight(48);
        desc.setStyle("-fx-text-fill: rgba(207,216,237,0.68); -fx-font-size: 12.5px; -fx-line-spacing: 4px;");

        heroRentValueLabel = heroValueLabel();
        heroFormatValueLabel = heroValueLabel();
        HBox stats = new HBox(9,
                heroStat("ĐỌC THỬ", heroValueLabel("Miễn phí")),
                heroStat("THUÊ TỪ", heroRentValueLabel),
                heroStat("ĐỊNH DẠNG", heroFormatValueLabel));

        HBox actions = new HBox(10);
        heroDetailButton = new Button("Xem chi tiết   →");
        heroDetailButton.setStyle("-fx-background-color: linear-gradient(to right, #7568F7, #4F46E5); "
                + "-fx-text-fill: white; -fx-font-size: 11.5px; -fx-font-weight: 900; "
                + "-fx-background-radius: 17; -fx-padding: 12 19; -fx-cursor: hand;");
        heroDetailButton.setOnAction(e -> {
            if (!heroBooks.isEmpty()) {
                showBookDetailPopup(heroBooks.get(heroIndex));
            }
        });

        Button previous = heroArrow("‹");
        Button next = heroArrow("›");
        previous.setOnAction(e -> changeHero(-1));
        next.setOnAction(e -> changeHero(1));
        heroDots = new HBox(6);
        heroDots.setAlignment(Pos.CENTER_LEFT);
        actions.getChildren().addAll(heroDetailButton, previous, next, heroDots);
        copy.getChildren().addAll(heroEyebrowLabel, heroTitleLabel,
                heroAuthorLabel, desc, stats, actions);

        Pane deck = new Pane();
        deck.setMinSize(570, 330);
        deck.setPrefSize(570, 330);
        deck.setMaxSize(570, 330);
        Rectangle deckClip = new Rectangle(570, 330);
        deck.setClip(deckClip);

        heroLeftSlot = createHeroCoverSlot(150, 225);
        heroCenterSlot = createHeroCoverSlot(194, 291);
        heroRightSlot = createHeroCoverSlot(150, 225);

        configureHeroSlot(heroLeftSlot, 0.64);
        configureHeroSlot(heroCenterSlot, 1.0);
        configureHeroSlot(heroRightSlot, 0.64);

        heroLeftSlot.root.setLayoutX(10);
        heroLeftSlot.root.setLayoutY(52);
        heroCenterSlot.root.setLayoutX(188);
        heroCenterSlot.root.setLayoutY(19);
        heroRightSlot.root.setLayoutX(410);
        heroRightSlot.root.setLayoutY(52);

        // Carousel chỉ đổi sách bằng hai nút < >, không tự chạy và không đổi
        // khi khách vô tình bấm vào bìa hai bên.
        heroLeftSlot.root.setCursor(javafx.scene.Cursor.DEFAULT);
        heroLeftSlot.root.setOnMouseClicked(null);
        heroCenterSlot.root.setOnMouseClicked(e -> {
            if (!heroBooks.isEmpty()) showBookDetailPopup(heroBooks.get(heroIndex));
        });
        heroRightSlot.root.setCursor(javafx.scene.Cursor.DEFAULT);
        heroRightSlot.root.setOnMouseClicked(null);
        installBookLiftHover(heroLeftSlot.root, 5, 1.022);
        installBookLiftHover(heroCenterSlot.root, 7, 1.028);
        installBookLiftHover(heroRightSlot.root, 5, 1.022);
        deck.getChildren().addAll(heroLeftSlot.root,
                heroCenterSlot.root, heroRightSlot.root);
        StackPane.setAlignment(copy, Pos.CENTER_LEFT);
        StackPane.setAlignment(deck, Pos.CENTER_RIGHT);
        heroContentLayer.getChildren().addAll(copy, deck);
        heroCarouselContainer.getChildren().addAll(
                heroBackdropImage, shade, heroContentLayer);
    }

    private void configureHeroSlot(HeroCoverSlot slot, double opacity) {
        slot.root.setOpacity(opacity);
        slot.root.setCursor(javafx.scene.Cursor.HAND);
        slot.root.setEffect(new DropShadow(
                opacity >= 1.0 ? 28 : 16,
                Color.color(0, 0, 0, opacity >= 1.0 ? 0.58 : 0.34)));
    }

    private HeroCoverSlot createHeroCoverSlot(double width, double height) {
        ImageView artwork = new ImageView();
        artwork.setFitWidth(width);
        artwork.setFitHeight(height);
        artwork.setPreserveRatio(false);
        artwork.setSmooth(true);
        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        artwork.setClip(clip);

        Rectangle shade = new Rectangle(width, height);
        shade.setArcWidth(28);
        shade.setArcHeight(28);
        shade.setFill(new LinearGradient(
                0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(0.01, 0.02, 0.05, 0.02)),
                new Stop(0.55, Color.color(0.01, 0.02, 0.05, 0.10)),
                new Stop(1, Color.color(0.01, 0.02, 0.05, 0.92))));

        Rectangle border = new Rectangle(width - 1, height - 1);
        border.setArcWidth(28);
        border.setArcHeight(28);
        border.setFill(Color.TRANSPARENT);
        border.setStroke(Color.color(1, 1, 1, 0.16));

        Label title = new Label();
        title.setWrapText(true);
        title.setMaxWidth(width - 26);
        title.setMaxHeight(height * 0.26);
        title.setTextFill(Color.WHITE);
        title.setTextOverrun(OverrunStyle.WORD_ELLIPSIS);
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD,
                width > 175 ? 20 : 15.5));

        Label author = new Label();
        author.setWrapText(true);
        author.setMaxWidth(width - 26);
        author.setTextFill(Color.color(1, 1, 1, 0.72));
        author.setFont(Font.font(width > 175 ? 11 : 9.5));

        Region spacer = new Region();
        VBox labels = new VBox(4, spacer, title, author);
        labels.setPadding(new Insets(13));
        VBox.setVgrow(spacer, Priority.ALWAYS);

        StackPane root = new StackPane(artwork, shade, labels, border);
        root.setPrefSize(width, height);
        root.setMinSize(width, height);
        root.setMaxSize(width, height);
        return new HeroCoverSlot(root, artwork, title, author);
    }

    private void updateHeroContent() {
        if (heroBooks.isEmpty() || heroBackdropImage == null) return;
        heroIndex = Math.floorMod(heroIndex, heroBooks.size());
        Book selected = heroBooks.get(heroIndex);
        int leftIndex = Math.floorMod(heroIndex - 1, heroBooks.size());
        int rightIndex = Math.floorMod(heroIndex + 1, heroBooks.size());

        heroBackdropImage.setImage(BookCoverService.getCover(selected));
        String customerName = currentCustomer == null
                ? "bạn" : firstName(currentCustomer.getName());
        heroEyebrowLabel.setText(AppSession.isGuestMode()
                ? "KHÁM PHÁ KHÔNG CẦN TÀI KHOẢN"
                : "CHÀO MỪNG TRỞ LẠI, " + customerName.toUpperCase());
        heroTitleLabel.setText(selected.getBookName());
        heroAuthorLabel.setText("Tác giả  •  " + selected.getAuthor());
        heroRentValueLabel.setText(formatXu(getHourlyPrice(selected)) + " Xu");
        heroFormatValueLabel.setText(
                selected.getBookName().toLowerCase().contains("audio")
                        ? "Audio" : "E-Book");

        updateHeroCoverSlot(heroLeftSlot, heroBooks.get(leftIndex));
        updateHeroCoverSlot(heroCenterSlot, selected);
        updateHeroCoverSlot(heroRightSlot, heroBooks.get(rightIndex));
        heroLeftSlot.root.setVisible(heroBooks.size() > 1);
        heroRightSlot.root.setVisible(heroBooks.size() > 1);
        updateHeroDots();
        resetHeroStaticLayout();
    }

    private void updateHeroCoverSlot(HeroCoverSlot slot, Book book) {
        if (slot == null || book == null) return;
        slot.artwork.setImage(BookCoverService.getCover(book));
        slot.title.setText(book.getBookName());
        slot.author.setText(book.getAuthor());
    }

    private void updateHeroDots() {
        if (heroDots == null) return;
        if (heroDots.getChildren().size() != heroBooks.size()) {
            heroDots.getChildren().clear();
            for (int i = 0; i < heroBooks.size(); i++) {
                Circle dot = new Circle(2.5);
                dot.setMouseTransparent(true);
                heroDots.getChildren().add(dot);
            }
        }
        for (int i = 0; i < heroDots.getChildren().size(); i++) {
            Circle dot = (Circle) heroDots.getChildren().get(i);
            dot.setRadius(i == heroIndex ? 3.5 : 2.5);
            dot.setFill(i == heroIndex
                    ? Color.web("#A89FFF")
                    : Color.color(1, 1, 1, 0.24));
        }
    }

    private void changeHero(int step) {
        if (heroBooks.size() < 2) return;
        changeHeroTo(Math.floorMod(heroIndex + step, heroBooks.size()));
    }

    private void changeHeroTo(int targetIndex) {
        if (heroBooks.isEmpty()) return;
        int normalized = Math.floorMod(targetIndex, heroBooks.size());
        if (normalized == heroIndex) return;
        heroIndex = normalized;
        updateHeroContent();
    }

    /**
     * Giữ nguyên vị trí của toàn bộ cụm hero. Không dùng TranslateTransition,
     * Timeline hoặc hiệu ứng tự trượt cho carousel này.
     */
    private void resetHeroStaticLayout() {
        resetNodeMotion(heroCarouselContainer);
        resetNodeMotion(heroContentLayer);
        if (heroLeftSlot != null) resetNodeMotion(heroLeftSlot.root);
        if (heroCenterSlot != null) resetNodeMotion(heroCenterSlot.root);
        if (heroRightSlot != null) resetNodeMotion(heroRightSlot.root);
    }

    private Button heroArrow(String text) {
        Button button = new Button(text);
        button.setStyle("-fx-background-color: rgba(255,255,255,0.085); "
                + "-fx-text-fill: white; -fx-font-size: 18px; -fx-font-weight: 900; "
                + "-fx-background-radius: 50; -fx-border-color: rgba(255,255,255,0.13); "
                + "-fx-border-radius: 50; -fx-min-width: 38; -fx-min-height: 38; "
                + "-fx-max-width: 38; -fx-max-height: 38; -fx-cursor: hand;");
        return button;
    }

    private VBox heroStat(String top, Label value) {
        Label key = new Label(top);
        key.setStyle("-fx-text-fill: rgba(195,204,226,0.48); -fx-font-size: 8.5px; -fx-font-weight: 900;");
        VBox box = new VBox(2, key, value);
        box.setPadding(new Insets(8, 12, 8, 12));
        box.setStyle("-fx-background-color: rgba(255,255,255,0.07); -fx-background-radius: 13; "
                + "-fx-border-color: rgba(255,255,255,0.08); -fx-border-radius: 13;");
        return box;
    }

    private Label heroValueLabel() {
        return heroValueLabel("");
    }

    private Label heroValueLabel(String text) {
        Label value = new Label(text);
        value.setStyle("-fx-text-fill: #F2F4FC; -fx-font-size: 11px; "
                + "-fx-font-weight: bold;");
        return value;
    }

    private static final class HeroCoverSlot {
        final StackPane root;
        final ImageView artwork;
        final Label title;
        final Label author;

        HeroCoverSlot(StackPane root, ImageView artwork,
                      Label title, Label author) {
            this.root = root;
            this.artwork = artwork;
            this.title = title;
            this.author = author;
        }
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "bạn";
        String[] parts = fullName.trim().split("\\s+");
        return parts[parts.length - 1];
    }

    private void loadBestSellerStrip() {
        if (bestSellerContainer == null) return;
        topMetricCounts.clear();
        topFlowBooks = showingTopReads
                ? queryTopBooksByViews()
                : queryTopBooksByTransaction("Thuê Sách");
        topFlowIndex = Math.min(topFlowIndex, Math.max(0, topFlowBooks.size() - 1));

        if (topFlowStage == null || bestSellerContainer.getChildren().isEmpty()) {
            buildBestSellerShell();
        }
        styleTopTab(topReadTabButton, showingTopReads);
        styleTopTab(topRentTabButton, !showingTopReads);
        renderTopFlow();
        resetTopFlowStaticLayout();
    }

    private void buildBestSellerShell() {
        bestSellerContainer.getChildren().clear();
        bestSellerContainer.setAlignment(Pos.CENTER);

        VBox section = new VBox(15);
        section.setAlignment(Pos.TOP_CENTER);
        section.setMaxWidth(Double.MAX_VALUE);
        section.getStyleClass().add("top-rank-section");
        HBox.setHgrow(section, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox heading = new VBox(4);
        Label kicker = new Label("BẢNG XẾP HẠNG CREATIVE BOOK");
        kicker.getStyleClass().add("top-rank-kicker");
        Label title = new Label("Những cuốn sách đang dẫn đầu");
        title.getStyleClass().add("top-rank-title");
        Label subtitle = new Label(
                "Xếp hạng từ hoạt động đọc và thuê thực tế của khách hàng.");
        subtitle.getStyleClass().add("top-rank-subtitle");
        heading.getChildren().addAll(kicker, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label liveBadge = new Label("●  CẬP NHẬT TRỰC TIẾP");
        liveBadge.getStyleClass().add("top-rank-live");
        topReadTabButton = topTab("Đọc nhiều", showingTopReads);
        topRentTabButton = topTab("Thuê nhiều", !showingTopReads);
        topReadTabButton.setOnAction(e -> {
            if (!showingTopReads) {
                showingTopReads = true;
                topFlowIndex = 0;
                loadBestSellerStrip();
            }
        });
        topRentTabButton.setOnAction(e -> {
            if (showingTopReads) {
                showingTopReads = false;
                topFlowIndex = 0;
                loadBestSellerStrip();
            }
        });
        HBox tabs = new HBox(8, topReadTabButton, topRentTabButton);
        tabs.setAlignment(Pos.CENTER_RIGHT);
        VBox headerActions = new VBox(8, liveBadge, tabs);
        headerActions.setAlignment(Pos.CENTER_RIGHT);
        header.getChildren().addAll(heading, spacer, headerActions);

        topFlowStage = new StackPane();
        topFlowStage.setMinSize(1050, 335);
        topFlowStage.setPrefSize(1050, 335);
        topFlowStage.setMaxSize(1050, 335);
        topFlowStage.getStyleClass().add("top-flow-stage");

        topFlowRankBadge = new Label();
        topFlowRankBadge.getStyleClass().add("top-selected-rank");
        topFlowBookName = new Label();
        topFlowBookName.getStyleClass().add("top-selected-name");
        topFlowBookMeta = new Label();
        topFlowBookMeta.getStyleClass().add("top-selected-meta");
        VBox selectedCopy = new VBox(4, topFlowBookName, topFlowBookMeta);
        selectedCopy.setAlignment(Pos.CENTER_LEFT);
        Region selectedSpacer = new Region();
        HBox.setHgrow(selectedSpacer, Priority.ALWAYS);
        topFlowDetailButton = new Button("Xem chi tiết  →");
        topFlowDetailButton.getStyleClass().add("top-selected-action");
        topFlowDetailButton.setOnAction(e -> {
            if (!topFlowBooks.isEmpty()) {
                showBookDetailPopup(topFlowBooks.get(topFlowIndex));
            }
        });
        HBox selectedInfo = new HBox(
                14, topFlowRankBadge, selectedCopy,
                selectedSpacer, topFlowDetailButton);
        selectedInfo.setAlignment(Pos.CENTER_LEFT);
        selectedInfo.getStyleClass().add("top-selected-bar");

        buildTopFlowSlots();
        section.getChildren().addAll(header, topFlowStage, selectedInfo);
        bestSellerContainer.getChildren().add(section);
    }

    private Button topTab(String text, boolean active) {
        Button button = new Button(text);
        button.getStyleClass().add("top-rank-tab");
        styleTopTab(button, active);
        return button;
    }

    private void styleTopTab(Button button, boolean active) {
        if (button == null) return;
        button.getStyleClass().remove("active");
        if (active) button.getStyleClass().add("active");
    }

    private void buildTopFlowSlots() {
        topFlowStage.getChildren().clear();
        topCoverSlots.clear();
        topRankLabels.clear();
        topMetricLabels.clear();
        topRankCards.clear();

        int[] offsets = {-2, -1, 0, 1, 2};
        double[] widths = {112, 146, 184, 146, 112};
        double[] opacities = {0.54, 0.80, 1.0, 0.80, 0.54};

        topFlowCanvas = new Pane();
        topFlowCanvas.setMinSize(970, 325);
        topFlowCanvas.setPrefSize(970, 325);
        topFlowCanvas.setMaxSize(970, 325);
        Rectangle flowClip = new Rectangle(970, 325);
        flowClip.setArcWidth(36);
        flowClip.setArcHeight(36);
        topFlowCanvas.setClip(flowClip);

        for (int i = 0; i < offsets.length; i++) {
            HeroCoverSlot slot = createHeroCoverSlot(
                    widths[i], widths[i] * 1.42);
            slot.root.setOpacity(opacities[i]);
            slot.root.setCursor(javafx.scene.Cursor.HAND);
            slot.root.setEffect(new DropShadow(
                    offsets[i] == 0 ? 30 : 15,
                    Color.color(0, 0, 0, offsets[i] == 0 ? 0.58 : 0.32)));
            Label rank = new Label("#00");
            rank.setMouseTransparent(true);
            rank.getStyleClass().add("top-rank-number");
            Label metric = new Label();
            metric.setMouseTransparent(true);
            metric.getStyleClass().add("top-rank-metric");
            Region plateSpacer = new Region();
            HBox.setHgrow(plateSpacer, Priority.ALWAYS);
            HBox rankPlate = new HBox(7, rank, plateSpacer, metric);
            rankPlate.setAlignment(Pos.CENTER_LEFT);
            rankPlate.setMaxWidth(offsets[i] == 0 ? 184 : 154);
            rankPlate.getStyleClass().add("top-rank-plate");

            VBox rankedCard = new VBox(8, slot.root, rankPlate);
            rankedCard.setAlignment(Pos.BOTTOM_CENTER);
            rankedCard.setMinSize(194, 322);
            rankedCard.setPrefSize(194, 322);
            rankedCard.setMaxSize(194, 322);
            rankedCard.getStyleClass().add("top-rank-card");
            if (offsets[i] == 0) {
                rankedCard.getStyleClass().add("featured");
                rankPlate.getStyleClass().add("featured");
                rank.getStyleClass().add("featured");
            }
            rankedCard.setLayoutX(i * 194);
            rankedCard.setLayoutY(1);
            installBookLiftHover(
                    rankedCard,
                    offsets[i] == 0 ? 6 : 4,
                    offsets[i] == 0 ? 1.022 : 1.014
            );

            topCoverSlots.add(slot);
            topRankLabels.add(rank);
            topMetricLabels.add(metric);
            topRankCards.add(rankedCard);
            topFlowCanvas.getChildren().add(rankedCard);
        }

        Button previous = flowArrow("‹");
        Button next = flowArrow("›");
        StackPane.setAlignment(previous, Pos.CENTER_LEFT);
        StackPane.setAlignment(next, Pos.CENTER_RIGHT);
        StackPane.setMargin(previous, new Insets(0, 0, 0, 14));
        StackPane.setMargin(next, new Insets(0, 14, 0, 0));
        previous.setOnAction(e -> changeTopFlow(-1));
        next.setOnAction(e -> changeTopFlow(1));
        topFlowStage.getChildren().addAll(topFlowCanvas, previous, next);
    }

    private void renderTopFlow() {
        if (topFlowStage == null) return;
        if (topFlowBooks.isEmpty()) {
            for (HeroCoverSlot slot : topCoverSlots) {
                slot.root.setVisible(false);
            }
            for (Label rank : topRankLabels) {
                rank.setVisible(false);
            }
            for (Label metric : topMetricLabels) {
                metric.setVisible(false);
            }
            for (VBox card : topRankCards) {
                card.setVisible(false);
            }
            topFlowRankBadge.setText("BXH");
            topFlowBookName.setText("Chưa có dữ liệu xếp hạng");
            topFlowBookMeta.setText("Hãy mở hoặc thuê một cuốn sách để bắt đầu.");
            topFlowDetailButton.setDisable(true);
            return;
        }

        topFlowIndex = Math.floorMod(topFlowIndex, topFlowBooks.size());
        int[] offsets = {-2, -1, 0, 1, 2};
        for (int i = 0; i < offsets.length; i++) {
            int offset = offsets[i];
            int index = Math.floorMod(topFlowIndex + offset, topFlowBooks.size());
            Book book = topFlowBooks.get(index);
            HeroCoverSlot slot = topCoverSlots.get(i);
            Label rank = topRankLabels.get(i);
            Label metric = topMetricLabels.get(i);
            VBox card = topRankCards.get(i);
            updateHeroCoverSlot(slot, book);
            slot.root.setVisible(true);
            rank.setVisible(true);
            metric.setVisible(true);
            card.setVisible(true);
            rank.setText(String.format("#%02d", index + 1));
            metric.setText(topMetricText(book));

            card.setOnMouseClicked(e -> {
                if (index == topFlowIndex) {
                    showBookDetailPopup(book);
                }
            });
        }

        Book selected = topFlowBooks.get(topFlowIndex);
        topFlowRankBadge.setText(
                String.format("#%02d  •  %s", topFlowIndex + 1,
                        showingTopReads ? "ĐỌC NHIỀU" : "THUÊ NHIỀU"));
        topFlowBookName.setText(selected.getBookName());
        topFlowBookMeta.setText(selected.getAuthor() + "   •   "
                + topMetricText(selected)
                + "   •   Từ " + formatXu(getHourlyPrice(selected)) + " Xu");
        topFlowDetailButton.setDisable(false);
        resetTopFlowStaticLayout();
    }

    private void changeTopFlow(int step) {
        if (topFlowBooks.size() < 2) return;
        topFlowIndex = Math.floorMod(
                topFlowIndex + step, topFlowBooks.size());
        renderTopFlow();
        animateTopFlowRefresh();
    }

    private void animateTopFlowRefresh() {
        if (topFlowCanvas == null) return;
        final String key = "top-flow-refresh-animation";
        Object running = topFlowCanvas.getProperties().get(key);
        if (running instanceof Animation animation) animation.stop();

        topFlowCanvas.setOpacity(0.72);
        FadeTransition fade = new FadeTransition(
                Duration.millis(170), topFlowCanvas);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        topFlowCanvas.getProperties().put(key, fade);
        fade.play();
    }

    private String topMetricText(Book book) {
        long count = book == null
                ? 0 : topMetricCounts.getOrDefault(book.getBookId(), 0L);
        if (count <= 0) {
            return showingTopReads ? "Đang nổi bật" : "Được quan tâm";
        }
        return formatActivityCount(count)
                + (showingTopReads ? " lượt đọc" : " lượt thuê");
    }

    private String formatActivityCount(long count) {
        return String.format("%,d", Math.max(0, count))
                .replace(',', '.');
    }

    /**
     * Bảng xếp hạng cũng đứng yên; chỉ hai nút < > trong buildTopFlowSlots()
     * được phép thay đổi topFlowIndex.
     */
    private void resetTopFlowStaticLayout() {
        resetNodeMotion(bestSellerContainer);
        resetNodeMotion(topFlowStage);
        resetNodeMotion(topFlowCanvas);
        for (VBox card : topRankCards) {
            resetNodeMotion(card);
        }
        for (HeroCoverSlot slot : topCoverSlots) {
            resetNodeMotion(slot.root);
        }
    }

    private void resetNodeMotion(Node node) {
        if (node == null) return;
        node.setTranslateX(0);
        node.setTranslateY(0);
        node.setScaleX(1);
        node.setScaleY(1);
        node.setRotate(0);
    }

    /**
     * Hiệu ứng chỉ chạy khi rê chuột: nâng nhẹ theo trục Y và phóng rất ít.
     * Không thay đổi translateX nên không thể làm carousel trôi ngang.
     */
    private void installBookLiftHover(
            Node node, double liftPixels, double targetScale
    ) {
        if (node == null) return;
        final String animationKey = "book-lift-animation";

        node.setOnMouseEntered(event -> {
            Object running = node.getProperties().get(animationKey);
            if (running instanceof Animation animation) animation.stop();

            TranslateTransition lift = new TranslateTransition(
                    Duration.millis(165), node);
            lift.setToY(-liftPixels);
            ScaleTransition scale = new ScaleTransition(
                    Duration.millis(165), node);
            scale.setToX(targetScale);
            scale.setToY(targetScale);
            ParallelTransition motion = new ParallelTransition(lift, scale);
            motion.setInterpolator(Interpolator.EASE_OUT);
            node.getProperties().put(animationKey, motion);
            motion.play();
        });

        node.setOnMouseExited(event -> {
            Object running = node.getProperties().get(animationKey);
            if (running instanceof Animation animation) animation.stop();

            TranslateTransition lift = new TranslateTransition(
                    Duration.millis(150), node);
            lift.setToY(0);
            ScaleTransition scale = new ScaleTransition(
                    Duration.millis(150), node);
            scale.setToX(1);
            scale.setToY(1);
            ParallelTransition motion = new ParallelTransition(lift, scale);
            motion.setInterpolator(Interpolator.EASE_BOTH);
            node.getProperties().put(animationKey, motion);
            motion.play();
        });
    }

    /**
     * ScrollPane có fitToWidth nhưng các card lớn phía dưới vẫn có thể làm
     * VBox tính lại chiều rộng vài lần khi mới mở trang. Khóa hai carousel
     * theo viewport sẽ loại bỏ hiện tượng cả cụm bìa bị đẩy sang phải.
     */
    private void lockCarouselSectionsToViewport() {
        if (scrollStore == null) return;

        syncCarouselSectionWidths(scrollStore.getViewportBounds().getWidth());
        if (carouselViewportListenerInstalled) return;

        carouselViewportListenerInstalled = true;
        scrollStore.viewportBoundsProperty().addListener(
                (observable, oldBounds, newBounds) ->
                        syncCarouselSectionWidths(newBounds.getWidth()));
    }

    private void syncCarouselSectionWidths(double viewportWidth) {
        double sectionWidth = viewportWidth - STORE_CONTENT_HORIZONTAL_PADDING;
        if (sectionWidth <= 0) return;

        setFixedSectionWidth(heroCarouselContainer, sectionWidth);
        setFixedSectionWidth(bestSellerContainer, sectionWidth);
        resetHeroStaticLayout();
        resetTopFlowStaticLayout();
    }

    private void setFixedSectionWidth(Region section, double width) {
        if (section == null) return;
        section.setMinWidth(width);
        section.setPrefWidth(width);
        section.setMaxWidth(width);
    }

    private Button flowArrow(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("top-flow-arrow");
        return button;
    }

    private List<Book> queryTopBooksByViews() {
        List<Book> books = new ArrayList<>();
        String viewCount = "(SELECT COUNT(*) FROM bookviewhistory v "
                + "JOIN book viewedBook ON viewedBook.bookID = v.bookID "
                + "WHERE LOWER(TRIM(viewedBook.bookName)) = LOWER(TRIM(b.bookName)) "
                + "AND LOWER(TRIM(viewedBook.author)) = LOWER(TRIM(b.author)))";
        String sql = "SELECT b.*, " + viewCount + " AS metricCount FROM book b "
                + "WHERE b.bookID = (SELECT b2.bookID FROM book b2 "
                + "WHERE LOWER(TRIM(b2.bookName)) = LOWER(TRIM(b.bookName)) "
                + "AND LOWER(TRIM(b2.author)) = LOWER(TRIM(b.author)) "
                + "ORDER BY CASE WHEN b2.readLink IS NOT NULL "
                + "AND TRIM(b2.readLink) <> '' "
                + "AND LOWER(b2.readLink) NOT LIKE '%đang cập nhật%' THEN 1 ELSE 0 END DESC, "
                + "b2.bookID DESC LIMIT 1) "
                + "ORDER BY metricCount DESC, "
                + "b.bookID DESC LIMIT 7";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Book book = mapBook(rs);
                books.add(book);
                topMetricCounts.put(
                        book.getBookId(), rs.getLong("metricCount"));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return topFallback(books);
    }

    private List<Book> queryTopBooksByTransaction(String transType) {
        List<Book> books = new ArrayList<>();
        String transactionCount = "(SELECT COUNT(*) FROM transactionhistory th "
                + "WHERE th.transType = ? "
                + "AND th.description LIKE CONCAT('%', b.bookName, '%'))";
        String sql = "SELECT b.*, " + transactionCount
                + " AS metricCount FROM book b "
                + "WHERE b.bookID = (SELECT b2.bookID FROM book b2 "
                + "WHERE LOWER(TRIM(b2.bookName)) = LOWER(TRIM(b.bookName)) "
                + "AND LOWER(TRIM(b2.author)) = LOWER(TRIM(b.author)) "
                + "ORDER BY CASE WHEN b2.readLink IS NOT NULL "
                + "AND TRIM(b2.readLink) <> '' "
                + "AND LOWER(b2.readLink) NOT LIKE '%đang cập nhật%' THEN 1 ELSE 0 END DESC, "
                + "b2.bookID DESC LIMIT 1) "
                + "ORDER BY metricCount DESC, "
                + "b.bookID DESC LIMIT 7";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, transType);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Book book = mapBook(rs);
                    books.add(book);
                    topMetricCounts.put(
                            book.getBookId(), rs.getLong("metricCount"));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return topFallback(books);
    }

    private List<Book> topFallback(List<Book> books) {
        if (!books.isEmpty()) return books;
        List<Book> all = queryBooks(0, "");
        return all.size() > 7 ? new ArrayList<>(all.subList(0, 7)) : all;
    }

    private void recordBookView(Book book) {
        if (book == null) return;
        String sql = "INSERT INTO bookviewhistory(bookID, customerID) VALUES(?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, book.getBookId());
            if (currentCustomer == null) ps.setNull(2, Types.INTEGER);
            else ps.setInt(2, currentCustomer.getId());
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showBookDetailPopup(Book book) {
        recordBookView(book);
        Stage popup = new Stage();
        popup.initModality(Modality.APPLICATION_MODAL);
        if (getCurrentStage() != null) popup.initOwner(getCurrentStage());
        popup.initStyle(StageStyle.TRANSPARENT);

        Color[] palette = getBookPalette(book.getBookName());
        String[] ownStatus = checkOwnershipStatus(book.getBookId());
        String ownershipText = ownStatus == null
                ? "CHƯA MỞ KHÓA"
                : ("BOUGHT".equals(ownStatus[0]) ? "ĐÃ SỞ HỮU" : "ĐANG THUÊ");

        StackPane root = new StackPane();
        root.setPrefSize(1240, 780);
        root.getStyleClass().addAll(
                "book-detail-root",
                lightTheme ? "light-mode" : "dark-mode");

        Circle glowLeft = new Circle(235, palette[0].deriveColor(0, 1, 1, 0.13));
        glowLeft.setTranslateX(-535);
        glowLeft.setTranslateY(-300);
        glowLeft.setMouseTransparent(true);
        Circle glowRight = new Circle(285, palette[1].deriveColor(0, 1, 1, 0.11));
        glowRight.setTranslateX(535);
        glowRight.setTranslateY(310);
        glowRight.setMouseTransparent(true);

        VBox layout = new VBox(14);
        layout.setPadding(new Insets(22, 24, 24, 24));
        layout.setFillWidth(true);

        HBox nav = new HBox(13);
        nav.setAlignment(Pos.CENTER_LEFT);
        Label logo = new Label("CB");
        logo.getStyleClass().add("book-detail-logo");

        VBox navTitleBox = new VBox(1);
        Label navEyebrow = new Label("CREATIVE BOOK");
        navEyebrow.getStyleClass().add("book-detail-eyebrow");
        Label navTitle = new Label("Trải nghiệm sách");
        navTitle.getStyleClass().add("book-detail-nav-title");
        navTitleBox.getChildren().addAll(navEyebrow, navTitle);

        Region navSpacer = new Region();
        HBox.setHgrow(navSpacer, Priority.ALWAYS);

        String rankName = currentCustomer == null
                ? "KHÁCH"
                : (currentCustomer.getCustomerRank() == null
                        ? "ĐỒNG" : currentCustomer.getCustomerRank().toUpperCase());
        Label rank = new Label("✦  " + rankName);
        rank.getStyleClass().add("book-detail-rank");

        Button close = new Button("✕");
        close.getStyleClass().add("book-detail-close");
        close.setOnAction(e -> popup.close());
        nav.getChildren().addAll(logo, navTitleBox, navSpacer, rank, close);

        VBox heading = new VBox(3);
        Label previewTitle = new Label("Khám phá trước khi mở khóa");
        previewTitle.getStyleClass().add("book-detail-heading");
        Label previewSub = new Label("Xem thông tin, mở tóm tắt và chọn cách thưởng thức cuốn sách phù hợp với bạn.");
        previewSub.getStyleClass().add("book-detail-subheading");
        heading.getChildren().addAll(previewTitle, previewSub);

        HBox content = new HBox(18);
        content.setAlignment(Pos.TOP_CENTER);

        VBox leftPanel = bookDetailPanel(278, 565);
        leftPanel.getStyleClass().add("book-detail-info-panel");
        Label infoEyebrow = new Label("THÔNG TIN SÁCH");
        infoEyebrow.getStyleClass().add("book-detail-eyebrow");
        Label bookName = new Label(book.getBookName());
        bookName.setWrapText(true);
        bookName.getStyleClass().add("book-detail-book-name");
        Label author = new Label(book.getAuthor() == null ? "Creative Book" : book.getAuthor());
        author.getStyleClass().add("book-detail-author");
        Label status = new Label(ownershipText);
        status.getStyleClass().addAll("book-detail-status",
                ownStatus == null ? "status-locked" : "status-unlocked");

        Separator infoDivider = new Separator();
        infoDivider.getStyleClass().add("book-detail-separator");

        Label descTitle = new Label("Một chạm, đủ trải nghiệm");
        descTitle.getStyleClass().add("book-detail-section-title");
        Label desc = new Label("Bìa sách sẽ chuyển thành trang mở khi bạn chọn Tóm tắt. "
                + "Việc xem tóm tắt hoàn toàn miễn phí và không làm thay đổi quyền sở hữu.");
        desc.setWrapText(true);
        desc.getStyleClass().add("book-detail-description");

        VBox chips = new VBox(8,
                createBookPriceChip("⚡", "Thuê 1 giờ", formatXu(getHourlyPrice(book)) + " Xu"),
                createBookPriceChip("◷", "Thuê 24 giờ", formatXu(getDailyPrice(book)) + " Xu"),
                createBookPriceChip("◇", "Sở hữu vĩnh viễn", formatXu(getPermanentPrice(book)) + " Xu")
        );
        Region infoSpacer = new Region();
        VBox.setVgrow(infoSpacer, Priority.ALWAYS);
        Label safeNote = new Label("✓ Giá được tính tự động theo hạng thành viên");
        safeNote.setWrapText(true);
        safeNote.getStyleClass().add("book-detail-safe-note");
        leftPanel.getChildren().addAll(infoEyebrow, bookName, author, status,
                infoDivider, descTitle, desc, infoSpacer, chips, safeNote);

        VBox centerColumn = new VBox(10);
        centerColumn.setAlignment(Pos.TOP_CENTER);
        centerColumn.setPrefWidth(470);

        StackPane bookStage = new StackPane();
        bookStage.setPrefSize(470, 480);
        bookStage.setMaxSize(470, 480);
        bookStage.getStyleClass().add("book-detail-stage");

        StackPane bigCover = buildBookCover(book, 238, 357);
        bigCover.setRotate(0);
        bigCover.setEffect(new DropShadow(38, Color.color(0, 0, 0, 0.58)));

        HBox openBook = buildOpenSummaryBook(book);
        openBook.setOpacity(0);
        openBook.setScaleX(0.94);
        openBook.setScaleY(0.98);
        openBook.setMouseTransparent(true);
        openBook.setCache(true);
        openBook.setCacheHint(CacheHint.SPEED);
        bigCover.setCache(true);
        bigCover.setCacheHint(CacheHint.SPEED);
        bookStage.getChildren().addAll(openBook, bigCover);

        RotateTransition coverWobble = new RotateTransition(Duration.millis(1750), bigCover);
        coverWobble.setFromAngle(-1.15);
        coverWobble.setToAngle(1.15);
        coverWobble.setAutoReverse(true);
        coverWobble.setCycleCount(Animation.INDEFINITE);

        Button summaryButton = previewButton("✦  TÓM TẮT", true);
        summaryButton.getStyleClass().add("summary-toggle-button");
        summaryButton.setMaxWidth(245);

        Label summaryHint = new Label("Nhấn để mở sách • Tóm tắt miễn phí");
        summaryHint.getStyleClass().add("book-detail-stage-hint");

        boolean[] summaryOpen = {false};
        summaryButton.setOnAction(e -> {
            if (summaryButton.isDisabled()) return;
            summaryButton.setDisable(true);

            if (!summaryOpen[0]) {
                coverWobble.stop();
                bigCover.setRotate(0);
                bigCover.setCache(true);
                bigCover.setCacheHint(CacheHint.SPEED);
                openBook.setCache(true);
                openBook.setCacheHint(CacheHint.SPEED);

                FadeTransition coverFade = new FadeTransition(
                        Duration.millis(180), bigCover);
                coverFade.setToValue(0.08);
                coverFade.setInterpolator(Interpolator.EASE_BOTH);
                ScaleTransition coverClose = new ScaleTransition(
                        Duration.millis(180), bigCover);
                coverClose.setToX(0.10);
                coverClose.setToY(0.98);
                coverClose.setInterpolator(Interpolator.EASE_BOTH);
                RotateTransition coverTurn = new RotateTransition(
                        Duration.millis(180), bigCover);
                coverTurn.setToAngle(-5);
                coverTurn.setInterpolator(Interpolator.EASE_BOTH);

                ParallelTransition closeCover = new ParallelTransition(
                        coverFade, coverClose, coverTurn);
                closeCover.setOnFinished(closed -> {
                    bigCover.setVisible(false);
                    openBook.setOpacity(0);
                    openBook.setScaleX(0.94);
                    openBook.setScaleY(0.98);

                    FadeTransition pagesFade = new FadeTransition(
                            Duration.millis(245), openBook);
                    pagesFade.setToValue(1);
                    pagesFade.setInterpolator(Interpolator.EASE_OUT);
                    ScaleTransition pagesOpen = new ScaleTransition(
                            Duration.millis(245), openBook);
                    pagesOpen.setToX(1);
                    pagesOpen.setToY(1);
                    pagesOpen.setInterpolator(Interpolator.EASE_OUT);

                    ParallelTransition revealPages = new ParallelTransition(
                            pagesFade, pagesOpen);
                    revealPages.setOnFinished(done -> {
                        openBook.setCache(false);
                        summaryOpen[0] = true;
                        summaryButton.setText("↶  ĐÓNG TÓM TẮT");
                        summaryHint.setText(
                                "Tóm tắt nội dung • Không tiết lộ đoạn kết");
                        summaryButton.setDisable(false);
                    });
                    revealPages.play();
                });
                closeCover.play();
            } else {
                bigCover.setVisible(true);
                bigCover.setOpacity(0);
                bigCover.setScaleX(0.10);
                bigCover.setScaleY(0.98);
                bigCover.setRotate(-5);
                bigCover.setCache(true);
                bigCover.setCacheHint(CacheHint.SPEED);
                openBook.setCache(true);
                openBook.setCacheHint(CacheHint.SPEED);

                FadeTransition pagesFade = new FadeTransition(
                        Duration.millis(155), openBook);
                pagesFade.setToValue(0);
                pagesFade.setInterpolator(Interpolator.EASE_BOTH);
                ScaleTransition pagesClose = new ScaleTransition(
                        Duration.millis(155), openBook);
                pagesClose.setToX(0.94);
                pagesClose.setToY(0.98);
                pagesClose.setInterpolator(Interpolator.EASE_BOTH);

                ParallelTransition hidePages = new ParallelTransition(
                        pagesFade, pagesClose);
                hidePages.setOnFinished(hidden -> {
                    FadeTransition coverFade = new FadeTransition(
                            Duration.millis(220), bigCover);
                    coverFade.setToValue(1);
                    coverFade.setInterpolator(Interpolator.EASE_OUT);
                    ScaleTransition coverOpen = new ScaleTransition(
                            Duration.millis(220), bigCover);
                    coverOpen.setToX(1);
                    coverOpen.setToY(1);
                    coverOpen.setInterpolator(Interpolator.EASE_OUT);
                    RotateTransition coverTurn = new RotateTransition(
                            Duration.millis(220), bigCover);
                    coverTurn.setToAngle(0);
                    coverTurn.setInterpolator(Interpolator.EASE_OUT);

                    ParallelTransition restoreCover = new ParallelTransition(
                            coverFade, coverOpen, coverTurn);
                    restoreCover.setOnFinished(done -> {
                        bigCover.setCache(false);
                        openBook.setCache(true);
                        openBook.setCacheHint(CacheHint.SPEED);
                        summaryOpen[0] = false;
                        summaryButton.setText("✦  TÓM TẮT");
                        summaryHint.setText(
                                "Nhấn để mở sách • Tóm tắt miễn phí");
                        summaryButton.setDisable(false);
                        coverWobble.playFromStart();
                    });
                    restoreCover.play();
                });
                hidePages.play();
            }
        });

        centerColumn.getChildren().addAll(bookStage, summaryButton, summaryHint);

        VBox rightPanel = bookDetailPanel(360, 565);
        Label actionEyebrow = new Label("MỞ KHÓA NỘI DUNG");
        actionEyebrow.getStyleClass().add("book-detail-eyebrow");
        Label actionTitle = new Label("Chọn trải nghiệm");
        actionTitle.getStyleClass().add("book-detail-action-title");
        Label actionSub = new Label("Thuê linh hoạt hoặc sở hữu cuốn sách trong thư viện của bạn.");
        actionSub.setWrapText(true);
        actionSub.getStyleClass().add("book-detail-description");

        VBox actionZone = new VBox(9);
        actionZone.setFillWidth(true);
        if (ownStatus != null) {
            Label owned = new Label("BOUGHT".equals(ownStatus[0])
                    ? "✓ Đã sở hữu vĩnh viễn"
                    : "◷ Quyền thuê đang còn hiệu lực");
            owned.setWrapText(true);
            owned.getStyleClass().add("book-detail-owned");
            Button read = previewButton("▣  ĐỌC SÁCH NGAY", true);
            read.setOnAction(e -> {
                popup.close();
                openBookAndTrack(book);
            });
            actionZone.getChildren().addAll(owned, read);
            if ("RENTED".equals(ownStatus[0])) {
                Button upgrade = previewButton(
                        "◇  NÂNG CẤP SỞ HỮU  •  " + formatXu(getPermanentPrice(book)) + " Xu",
                        false);
                upgrade.setOnAction(e -> processPurchaseBook(book, popup, true));
                actionZone.getChildren().add(upgrade);
            }
        } else {
            Label rentTitle = new Label("GÓI THUÊ LINH HOẠT");
            rentTitle.getStyleClass().add("book-detail-mini-title");
            actionZone.getChildren().add(rentTitle);
            actionZone.getChildren().addAll(
                    createPreviewRentOption(book, "Thuê 1 giờ", getHourlyPrice(book), 1, popup),
                    createPreviewRentOption(book, "Thuê 24 giờ", getDailyPrice(book), 24, popup),
                    createPreviewRentOption(book, "Thuê 7 ngày", getWeeklyPrice(book), 24 * 7, popup)
            );
            Button buy = previewButton(
                    "◇  MUA VĨNH VIỄN  •  " + formatXu(getPermanentPrice(book)) + " Xu",
                    true);
            buy.setOnAction(e -> processPurchaseBook(book, popup, false));
            actionZone.getChildren().add(buy);
        }
        Button support = previewButton("⚙  CẦN TƯ VẤN / BÁO LỖI", false);
        support.setOnAction(e -> showSupportPopup(0, "Sách", book.getBookName()));

        ScrollPane actionScroll = new ScrollPane(actionZone);
        actionScroll.setFitToWidth(true);
        actionScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        actionScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        actionScroll.getStyleClass().add("book-detail-action-scroll");
        VBox.setVgrow(actionScroll, Priority.ALWAYS);
        rightPanel.getChildren().addAll(actionEyebrow, actionTitle, actionSub,
                actionScroll, support);

        content.getChildren().addAll(leftPanel, centerColumn, rightPanel);
        layout.getChildren().addAll(nav, heading, content);
        root.getChildren().addAll(glowLeft, glowRight, layout);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        URL detailCss = getClass().getResource("/qlchs.fxml/book-detail.css");
        if (detailCss != null) {
            scene.getStylesheets().add(detailCss.toExternalForm());
        }
        popup.setScene(scene);
        root.applyCss();
        root.layout();

        root.setOpacity(0);
        root.setScaleX(0.96);
        root.setScaleY(0.96);
        popup.setOnShown(e -> {
            FadeTransition fade = new FadeTransition(Duration.millis(260), root);
            fade.setFromValue(0);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Duration.millis(260), root);
            scale.setToX(1);
            scale.setToY(1);
            ParallelTransition entrance = new ParallelTransition(fade, scale);
            entrance.setOnFinished(done -> coverWobble.playFromStart());
            entrance.play();
        });
        popup.setOnHidden(e -> coverWobble.stop());
        popup.showAndWait();
        if (showingTopReads) {
            loadBestSellerStrip();
        }
    }

    private VBox bookDetailPanel(double width, double height) {
        VBox panel = new VBox(11);
        panel.setPrefSize(width, height);
        panel.setMinSize(width, height);
        panel.setMaxWidth(width);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("book-detail-panel");
        return panel;
    }

    private HBox createBookPriceChip(String iconText, String title, String value) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("book-detail-price-chip");
        Label icon = new Label(iconText);
        icon.getStyleClass().add("book-detail-price-icon");
        VBox txt = new VBox(1);
        Label t = new Label(title);
        t.getStyleClass().add("book-detail-price-title");
        Label v = new Label(value);
        v.getStyleClass().add("book-detail-price-value");
        txt.getChildren().addAll(t, v);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().addAll(icon, txt, spacer);
        return row;
    }

    private VBox createPreviewRentOption(Book book, String name, double price, int hours, Stage popup) {
        VBox box = new VBox(7);
        box.getStyleClass().add("book-detail-rent-option");
        HBox line = new HBox(8);
        line.setAlignment(Pos.CENTER_LEFT);
        Label n = new Label(name);
        n.getStyleClass().add("book-detail-rent-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label p = new Label(formatXu(price) + " Xu");
        p.getStyleClass().add("book-detail-rent-price");
        line.getChildren().addAll(n, spacer, p);
        Button action = previewButton("THUÊ NGAY", false);
        action.getStyleClass().add("book-detail-rent-button");
        action.setOnAction(e -> processRentBookLogic(book, price, hours, popup));
        box.getChildren().addAll(line, action);
        return box;
    }

    private Button previewButton(String text, boolean primary) {
        Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().addAll("book-detail-button",
                primary ? "book-detail-button-primary" : "book-detail-button-secondary");
        return btn;
    }

    private HBox buildOpenSummaryBook(Book book) {
        VBox leftPage = new VBox(12);
        leftPage.setPrefSize(205, 365);
        leftPage.setMaxSize(205, 365);
        leftPage.getStyleClass().addAll("book-summary-page", "book-summary-left-page");

        Label brand = new Label("CREATIVE BOOK");
        brand.getStyleClass().add("book-summary-brand");
        Label title = new Label(book.getBookName());
        title.setWrapText(true);
        title.getStyleClass().add("book-summary-title");
        Label author = new Label(book.getAuthor() == null
                ? "Creative Book" : book.getAuthor());
        author.setWrapText(true);
        author.getStyleClass().add("book-summary-author");
        Region leftSpacer = new Region();
        VBox.setVgrow(leftSpacer, Priority.ALWAYS);
        Label chapter = new Label("BẢN TÓM TẮT");
        chapter.getStyleClass().add("book-summary-chapter");
        Label free = new Label("Miễn phí • Không tiết lộ đoạn kết");
        free.setWrapText(true);
        free.getStyleClass().add("book-summary-page-note");
        leftPage.getChildren().addAll(brand, title, author, leftSpacer, chapter, free);

        VBox rightPage = new VBox(10);
        rightPage.setPrefSize(220, 365);
        rightPage.setMaxSize(220, 365);
        rightPage.getStyleClass().addAll("book-summary-page", "book-summary-right-page");

        Label summaryEyebrow = new Label("TÓM TẮT NỘI DUNG");
        summaryEyebrow.getStyleClass().add("book-summary-brand");
        Label summary = new Label(bookSummaryService.getSummary(book));
        summary.setWrapText(true);
        summary.setMaxWidth(190);
        summary.getStyleClass().add("book-summary-text");
        VBox.setVgrow(summary, Priority.ALWAYS);
        Label pageNumber = new Label("CREATIVE BOOK  •  01");
        pageNumber.getStyleClass().add("book-summary-page-number");
        rightPage.getChildren().addAll(summaryEyebrow, summary, pageNumber);

        HBox openBook = new HBox(0, leftPage, rightPage);
        openBook.setAlignment(Pos.CENTER);
        openBook.getStyleClass().add("book-summary-open");
        openBook.setEffect(new DropShadow(32, Color.color(0, 0, 0, 0.48)));
        return openBook;
    }

    private VBox createRentOption(Book book, String name, double price, int hours, Stage popup) {
        VBox box = new VBox(8);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(14));
        box.setPrefWidth(110);
        box.setStyle("-fx-background-color: #f4f6fb; -fx-background-radius: 16; -fx-cursor: hand;");
        Label l1 = new Label(name);
        l1.setFont(Font.font("System", FontWeight.BOLD, 14));
        Label l2 = new Label(formatXu(price) + " Xu");
        l2.setTextFill(Color.web("#5e5ce6"));
        l2.setFont(Font.font("System", FontWeight.BOLD, 13));
        box.getChildren().addAll(l1, l2);
        box.setOnMouseClicked(e -> processRentBookLogic(book, price, hours, popup));
        return box;
    }

    private String[] checkOwnershipStatus(int bookId) {
        if (currentCustomer == null) return null;
        String sql = "SELECT status, expiryDate FROM mylibrary WHERE customerID = ? AND bookID = ? ORDER BY id DESC LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            ps.setInt(2, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String status = rs.getString("status");
                    Timestamp expiryTs = rs.getTimestamp("expiryDate");
                    if ("BOUGHT".equalsIgnoreCase(status)) {
                        return new String[]{"BOUGHT", ""};
                    }
                    if (expiryTs != null) {
                        LocalDateTime expiry = expiryTs.toLocalDateTime();
                        if (LocalDateTime.now().isBefore(expiry)) {
                            return new String[]{"RENTED", expiry.toString()};
                        }
                        try (PreparedStatement del = conn.prepareStatement("DELETE FROM mylibrary WHERE customerID = ? AND bookID = ? AND status = 'RENTED'")) {
                            del.setInt(1, currentCustomer.getId());
                            del.setInt(2, bookId);
                            del.executeUpdate();
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private void addOrUpdateLibrary(int bookId, String status, int hours) {
        if (currentCustomer == null) return;
        String checkSql = "SELECT id FROM mylibrary WHERE customerID = ? AND bookID = ? ORDER BY id DESC LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement check = conn.prepareStatement(checkSql)) {
            check.setInt(1, currentCustomer.getId());
            check.setInt(2, bookId);
            ResultSet rs = check.executeQuery();
            boolean exists = rs.next();
            String sql = exists
                    ? "UPDATE mylibrary SET status = ?, expiryDate = ?, unlockDate = CURRENT_TIMESTAMP WHERE id = ?"
                    : "INSERT INTO mylibrary(status, expiryDate, customerID, bookID) VALUES(?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status);
                if ("RENTED".equals(status)) {
                    ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now().plusHours(hours)));
                } else {
                    ps.setTimestamp(2, null);
                }
                if (exists) {
                    ps.setInt(3, rs.getInt("id"));
                } else {
                    ps.setInt(3, currentCustomer.getId());
                    ps.setInt(4, bookId);
                }
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void processRentBookLogic(Book selected, double price, int hours, Stage popup) {
        if (!requireCustomer(selected == null ? null : selected.getBookId(),
                "thuê sách và lưu vào thư viện cá nhân")) {
            if (popup != null) popup.close();
            return;
        }
        VoucherService.CommerceResult result =
                voucherService.processBookCheckout(
                        currentCustomer.getId(),
                        selected.getBookId(),
                        price,
                        hours,
                        false,
                        "Thuê " + hours + "h: "
                                + selected.getBookName());
        if (!result.success()) {
            showAlert(
                    "Chưa thể thuê sách",
                    result.message(),
                    Alert.AlertType.WARNING);
            return;
        }
        applyCommerceResult(result);
        lblWallet.setText(formatXu(currentCustomer.getWalletBalance()) + " Xu");
        rewardService.recordCommerceEvent(
                currentCustomer.getId(), selected.getBookId());
        loadBestSellerStrip();
        loadMyLibrary();

        if (popup != null) {
            popup.close();
        }

        Platform.runLater(() -> showOperationReceipt(
                "Thuê sách thành công",
                "Bạn đã mở khóa \"" + selected.getBookName() + "\" trong " + hours + " giờ.",
                commerceReceiptValue(result),
                "Đọc sách ngay",
                () -> openBookAndTrack(selected)
        ));
    }

    private void processPurchaseBook(Book selected, Stage popup, boolean isUpgrade) {
        if (!requireCustomer(selected == null ? null : selected.getBookId(),
                isUpgrade ? "nâng cấp sách thành sở hữu vĩnh viễn" : "mua sách và đọc vĩnh viễn")) {
            if (popup != null) popup.close();
            return;
        }
        double price = getPermanentPrice(selected);
        VoucherService.CommerceResult result =
                voucherService.processBookCheckout(
                        currentCustomer.getId(),
                        selected.getBookId(),
                        price,
                        0,
                        true,
                        (isUpgrade
                                ? "Nâng cấp vĩnh viễn: "
                                : "Mua vĩnh viễn: ")
                                + selected.getBookName());
        if (!result.success()) {
            showAlert(
                    "Chưa thể mua sách",
                    result.message(),
                    Alert.AlertType.WARNING);
            return;
        }
        applyCommerceResult(result);
        lblWallet.setText(formatXu(currentCustomer.getWalletBalance()) + " Xu");
        rewardService.recordCommerceEvent(
                currentCustomer.getId(), selected.getBookId());
        loadBestSellerStrip();
        loadMyLibrary();

        if (popup != null) {
            popup.close();
        }

        Platform.runLater(() -> showOperationReceipt(
                "Mua sách thành công",
                "\"" + selected.getBookName() + "\" đã được thêm vào thư viện của bạn.",
                commerceReceiptValue(result),
                "Đọc sách ngay",
                () -> openBookAndTrack(selected)
        ));
    }

    private void applyCommerceResult(
            VoucherService.CommerceResult result) {
        currentCustomer.setWalletBalance(
                result.walletBalance());
        currentCustomer.setRewardPoints(
                result.rewardPoints());
        currentCustomer.setCustomerRank(
                result.customerRank());
        renderSidebarAvatar();
    }

    private String commerceReceiptValue(
            VoucherService.CommerceResult result) {
        String charged =
                formatXu(result.chargedXu()) + " Xu";
        if (result.voucherCode() == null
                || result.voucherDiscountXu() <= 0) {
            return charged;
        }
        return charged + "  •  "
                + result.voucherCode()
                + " giảm "
                + formatXu(result.voucherDiscountXu())
                + " Xu";
    }

    private void syncCustomerToDatabase() {
        if (currentCustomer == null) return;
        String sql = "UPDATE customer SET walletBalance = ?, rewardPoints = ?, customerRank = ? WHERE customerID = ?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, currentCustomer.getWalletBalance());
            ps.setInt(2, currentCustomer.getRewardPoints());
            ps.setString(3, currentCustomer.getCustomerRank());
            ps.setInt(4, currentCustomer.getId());
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void logTransaction(String type, double amount, String desc) {
        if (currentCustomer == null) return;
        String sql = "INSERT INTO transactionhistory(customerID, transType, amount, description) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            ps.setString(2, type);
            ps.setDouble(3, amount);
            ps.setString(4, desc);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadMyLibrary() {
        if (libraryContainer == null) return;
        libraryContainer.getChildren().clear();
        if (AppSession.isGuestMode() || currentCustomer == null) {
            libraryContainer.getChildren().add(createGuestGate(
                    "Thư viện cá nhân đang chờ bạn",
                    "Đăng nhập để lưu sách đã mua, theo dõi thời hạn thuê và đọc lại bất cứ lúc nào."
            ));
            return;
        }
        String sql = "SELECT b.* FROM book b JOIN mylibrary ml ON b.bookID = ml.bookID WHERE ml.customerID = ? GROUP BY b.bookID, b.bookName, b.author, b.price, b.quantity, b.rentPrice, b.readLink, b.categoryID ORDER BY MAX(ml.unlockDate) DESC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Book book = mapBook(rs);
                    VBox card = createBookCard(book, true);
                    String[] own = checkOwnershipStatus(book.getBookId());
                    Label ownBadge = new Label(own != null && "BOUGHT".equals(own[0]) ? "Đã sở hữu" : "Đang thuê");
                    ownBadge.setStyle("-fx-background-color: #eef2ff; -fx-text-fill: #4f46e5; -fx-font-weight: bold; -fx-background-radius: 14; -fx-padding: 6 10;");
                    Button readBtn = ghostButton("Đọc sách");
                    readBtn.setMaxWidth(Double.MAX_VALUE);
                    readBtn.setOnAction(e -> openBookAndTrack(book));
                    card.getChildren().addAll(ownBadge, readBtn);
                    libraryContainer.getChildren().add(card);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadHistory() {
        if (historyContainer == null) return;
        historyContainer.getChildren().clear();
        historySupportButtons.clear();
        historySupportStates.clear();
        historyTransactionTypes.clear();
        historyTransactionDescriptions.clear();
        if (AppSession.isGuestMode() || currentCustomer == null) {
            historyContainer.getChildren().add(createGuestGate(
                    "Theo dõi mọi giao dịch",
                    "Lịch sử nạp Xu, thuê sách, mua sách và điểm danh sẽ được lưu an toàn sau khi bạn đăng nhập."
            ));
            return;
        }
        historySupportStates.putAll(loadTransactionSupportStates());
        String sql = "SELECT * FROM transactionhistory WHERE customerID = ? ORDER BY transDate DESC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int transId = rs.getInt("id");
                    String type = rs.getString("transType");
                    double amount = rs.getDouble("amount");
                    Timestamp date = rs.getTimestamp("transDate");
                    String desc = rs.getString("description");
                    historyTransactionTypes.put(transId, type);
                    historyTransactionDescriptions.put(transId, desc);
                    historyContainer.getChildren().add(createHistoryCard(
                            transId, type, amount, date, desc,
                            historySupportStates.get(transId)));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private VBox createGuestGate(String titleText, String detailText) {
        VBox card = new VBox(15);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(42));
        card.setPrefWidth(760);
        card.setMinHeight(280);
        card.setStyle("-fx-background-color: linear-gradient(to bottom right, #141C34, #0D1427); "
                + "-fx-background-radius: 28; -fx-border-color: rgba(139,124,246,0.22); "
                + "-fx-border-radius: 28; -fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.36), 26, 0, 0, 9);");

        Label icon = new Label("🔐");
        icon.setFont(Font.font(42));

        Label title = new Label(titleText);
        title.setTextFill(Color.WHITE);
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 23));

        Label detail = new Label(detailText);
        detail.setWrapText(true);
        detail.setMaxWidth(590);
        detail.setTextAlignment(TextAlignment.CENTER);
        detail.setTextFill(Color.web("#8B96B2"));
        detail.setFont(Font.font(13.5));

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER);
        Button login = ThemeUtil.ghostBtn("Đăng nhập");
        login.setStyle("-fx-background-color: rgba(255,255,255,0.07); -fx-text-fill: #DDE3F4; "
                + "-fx-font-weight: bold; -fx-background-radius: 17; -fx-padding: 11 17; -fx-cursor: hand;");
        login.setOnAction(e -> navigateToLogin(false, null));
        Button register = ThemeUtil.primaryBtn("Tạo tài khoản miễn phí");
        register.setStyle("-fx-background-color: linear-gradient(to right, #7568F7, #4F46E5); "
                + "-fx-text-fill: white; -fx-font-weight: 900; -fx-background-radius: 17; "
                + "-fx-padding: 11 17; -fx-cursor: hand;");
        register.setOnAction(e -> navigateToLogin(true, null));
        actions.getChildren().addAll(login, register);

        card.getChildren().addAll(icon, title, detail, actions);
        ThemeUtil.popIn(card);
        return card;
    }

    @FXML
    public void handleGuestLogin() {
        navigateToLogin(false, null);
    }

    @FXML
    public void handleGuestRegister() {
        navigateToLogin(true, null);
    }

    /**
     * Khách vẫn được xem toàn bộ cửa hàng. Chỉ các hành động gắn với tài khoản
     * (mua, thuê, nạp Xu, lịch sử, hỗ trợ riêng) mới đi qua cổng xác thực này.
     */
    private boolean requireCustomer(Integer bookId, String actionText) {
        if (!AppSession.isGuestMode() && currentCustomer != null) {
            return true;
        }
        showGuestAuthDialog(bookId, actionText);
        return false;
    }

    private void showGuestAuthDialog(Integer bookId, String actionText) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        if (getCurrentStage() != null) dialog.initOwner(getCurrentStage());
        dialog.initStyle(StageStyle.TRANSPARENT);

        StackPane root = new StackPane();
        root.setPadding(new Insets(18));
        root.setPrefSize(540, 500);

        VBox card = new VBox(17);
        card.setAlignment(Pos.TOP_LEFT);
        card.setPadding(new Insets(30));
        card.setMaxWidth(500);
        card.setStyle("-fx-background-color: linear-gradient(to bottom right, #FFFFFF, #F5F3FF); "
                + "-fx-background-radius: 30; -fx-border-color: rgba(139,124,246,0.24); "
                + "-fx-border-radius: 30; -fx-effect: dropshadow(three-pass-box, rgba(14,20,45,0.28), 34, 0, 0, 12);");

        HBox top = new HBox();
        top.setAlignment(Pos.CENTER_LEFT);
        Label brand = new Label("CREATIVE BOOK");
        brand.setStyle("-fx-background-color: #ECEBFF; -fx-text-fill: #5B5CF0; "
                + "-fx-font-size: 11px; -fx-font-weight: 900; -fx-background-radius: 20; -fx-padding: 7 12;");
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        Button close = new Button("✕");
        close.setStyle("-fx-background-color: rgba(37,42,82,0.07); -fx-text-fill: #252A52; "
                + "-fx-font-weight: bold; -fx-background-radius: 50; -fx-cursor: hand;");
        close.setOnAction(e -> dialog.close());
        top.getChildren().addAll(brand, topSpacer, close);

        Label icon = new Label("🔐");
        icon.setFont(Font.font(38));

        Label title = new Label("Mở khóa trải nghiệm của bạn");
        title.setTextFill(Color.web("#20264A"));
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 25));

        String action = actionText == null || actionText.isBlank()
                ? "sử dụng tính năng cá nhân"
                : actionText;
        Label detail = new Label("Đăng nhập hoặc tạo tài khoản miễn phí để " + action
                + ". Vị trí cuốn sách bạn đang xem sẽ được giữ lại.");
        detail.setWrapText(true);
        detail.setTextFill(Color.web("#68718D"));
        detail.setFont(Font.font(13.5));

        HBox benefits = new HBox(8);
        benefits.getChildren().addAll(
                authBenefit("✓ Lưu thư viện"),
                authBenefit("✓ Tích điểm"),
                authBenefit("✓ Đồng bộ lịch sử")
        );

        Button login = solidButton("Đăng nhập để tiếp tục", "#5B5CF0");
        login.setMaxWidth(Double.MAX_VALUE);
        login.setOnAction(e -> {
            dialog.close();
            navigateToLogin(false, bookId);
        });

        Button register = ghostButton("Tạo tài khoản miễn phí");
        register.setMaxWidth(Double.MAX_VALUE);
        register.setOnAction(e -> {
            dialog.close();
            navigateToLogin(true, bookId);
        });

        Button continueViewing = new Button("Tiếp tục khám phá cửa hàng");
        continueViewing.setMaxWidth(Double.MAX_VALUE);
        continueViewing.setStyle("-fx-background-color: transparent; -fx-text-fill: #68718D; "
                + "-fx-font-weight: bold; -fx-cursor: hand; -fx-padding: 9;");
        continueViewing.setOnAction(e -> dialog.close());

        card.getChildren().addAll(top, icon, title, detail, benefits, login, register, continueViewing);
        root.getChildren().add(card);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        dialog.setScene(scene);
        dialog.setOnShown(e -> {
            FadeTransition fade = new FadeTransition(Duration.millis(260), card);
            fade.setFromValue(0);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Duration.millis(320), card);
            scale.setFromX(0.86);
            scale.setFromY(0.86);
            scale.setToX(1);
            scale.setToY(1);
            scale.setInterpolator(Interpolator.EASE_OUT);
            TranslateTransition lift = new TranslateTransition(Duration.millis(320), card);
            lift.setFromY(25);
            lift.setToY(0);
            lift.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(fade, scale, lift).play();
        });
        dialog.showAndWait();
    }

    private Label authBenefit(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-background-color: rgba(91,92,240,0.08); -fx-text-fill: #525B78; "
                + "-fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 16; -fx-padding: 7 9;");
        return label;
    }

    private void navigateToLogin(boolean openRegistration, Integer bookId) {
        try {
            AppSession.requestAuthentication(bookId, openRegistration);
            AdminController.loggedInCustomerUser = "";

            URL url = getClass().getResource("/qlchs.fxml/login.fxml");
            if (url == null) url = getClass().getResource("/qlchs/fxml/login.fxml");
            if (url == null) {
                showAlert("Lỗi", "Không tìm thấy giao diện đăng nhập.", Alert.AlertType.ERROR);
                return;
            }

            Parent root = FXMLLoader.load(url);
            Stage stage = getCurrentStage();
            if (stage == null) return;
            stage.setMaximized(false);
            stage.setScene(new Scene(root, 1180, 700));
            stage.setTitle("Creative Book • Đăng nhập");
            stage.setMinWidth(980);
            stage.setMinHeight(620);
            stage.setWidth(1180);
            stage.setHeight(700);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi", "Không thể mở màn hình đăng nhập: " + ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private HBox createHistoryCard(
            int transId,
            String type,
            double amount,
            Timestamp date,
            String desc,
            TransactionSupportState supportState) {
        HBox row = new HBox(16);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(16, 18, 16, 18));
        row.getStyleClass().add("history-card");

        Label icon = new Label(iconForTransaction(type));
        icon.setFont(Font.font(24));
        icon.setMinWidth(34);
        icon.getStyleClass().add("history-card-icon");

        VBox textBox = new VBox(6);
        Label title = new Label(desc == null || desc.isBlank() ? type : desc);
        title.setFont(Font.font("System", FontWeight.BOLD, 15));
        title.getStyleClass().add("history-card-title");
        Label sub = new Label(type + "  •  " + (date == null ? "" : DATE_TIME_FMT.format(date.toLocalDateTime())));
        sub.setFont(Font.font(12.5));
        sub.getStyleClass().add("history-card-subtitle");
        textBox.getChildren().addAll(title, sub);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        boolean incomeTransaction = isIncomeTransaction(type);
        Label money = new Label((incomeTransaction ? "+" : "-")
                + formatXu(Math.abs(amount)) + " Xu");
        money.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 16));
        money.getStyleClass().addAll(
                "history-card-money",
                incomeTransaction ? "income" : "expense");

        Button report = new Button("Báo cáo / Cần tư vấn");
        report.getStyleClass().add("history-support-button");
        historySupportButtons.put(transId, report);
        applyHistorySupportState(
                report, supportState, transId, type, desc);

        row.getChildren().addAll(icon, textBox, spacer, money, report);
        return row;
    }

    private Map<Integer, TransactionSupportState>
            loadTransactionSupportStates() {
        Map<Integer, TransactionSupportState> states = new HashMap<>();
        if (currentCustomer == null) return states;

        String sql = "SELECT sr.id, sr.relatedTransactionID, sr.status, "
                + "SUM(CASE WHEN sm.senderType IN "
                + "('EMPLOYEE','MANAGER','ADMIN') "
                + "AND COALESCE(sm.isRead,0)=0 THEN 1 ELSE 0 END) unreadReplies "
                + "FROM supportrequest sr "
                + "LEFT JOIN supportmessage sm ON sm.requestID=sr.id "
                + "WHERE sr.customerID=? "
                + "AND sr.relatedTransactionID IS NOT NULL "
                + "AND sr.relatedTransactionID>0 "
                + "GROUP BY sr.id, sr.relatedTransactionID, sr.status, sr.createdAt "
                + "ORDER BY sr.createdAt DESC, sr.id DESC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int transactionId =
                            rs.getInt("relatedTransactionID");
                    if (!states.containsKey(transactionId)) {
                        states.put(
                                transactionId,
                                new TransactionSupportState(
                                        rs.getInt("id"),
                                        transactionId,
                                        rs.getString("status"),
                                        rs.getInt("unreadReplies")));
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return states;
    }

    private void applyHistorySupportState(
            Button button,
            TransactionSupportState state,
            int transactionId,
            String transactionType,
            String description) {
        if (button == null) return;
        button.getStyleClass().removeAll(
                "sent", "new-reply", "answered", "resolved");
        button.setDisable(false);

        if (state == null) {
            button.setText("Báo cáo / Cần tư vấn");
            button.setOnAction(event -> showSupportPopup(
                    transactionId, transactionType, description));
            return;
        }

        button.setOnAction(event -> showTransactionSupportThread(
                state, transactionType, description));
        if (state.isResolved()) {
            button.setText("Báo cáo đã được xử lý");
            button.getStyleClass().add("resolved");
        } else if (state.unreadReplies > 0) {
            button.setText(
                    "Có phản hồi mới  •  " + state.unreadReplies);
            button.getStyleClass().add("new-reply");
        } else if ("Đã phản hồi".equalsIgnoreCase(state.status)) {
            button.setText("Đã có phản hồi");
            button.getStyleClass().add("answered");
        } else {
            button.setText("Đã gửi báo cáo");
            button.getStyleClass().add("sent");
            button.setDisable(true);
        }
    }

    private void refreshHistorySupportStates() {
        if (currentCustomer == null || AppSession.isGuestMode()) return;
        Map<Integer, TransactionSupportState> latest =
                loadTransactionSupportStates();
        historySupportStates.clear();
        historySupportStates.putAll(latest);
        for (Map.Entry<Integer, Button> entry
                : historySupportButtons.entrySet()) {
            int transactionId = entry.getKey();
            applyHistorySupportState(
                    entry.getValue(),
                    latest.get(transactionId),
                    transactionId,
                    historyTransactionTypes.getOrDefault(
                            transactionId, "Giao dịch"),
                    historyTransactionDescriptions.getOrDefault(
                            transactionId, ""));
        }
        updateHistoryNotificationBadge();
    }

    private void configureCustomerSupportStatusRefresh() {
        if (customerSupportStatusTimeline != null) {
            customerSupportStatusTimeline.stop();
        }
        if (currentCustomer == null || AppSession.isGuestMode()) return;
        customerSupportStatusTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(4),
                        event -> {
                            if (historyView != null
                                    && historyView.isVisible()) {
                                refreshHistorySupportStates();
                            } else {
                                updateHistoryNotificationBadge();
                            }
                        }));
        customerSupportStatusTimeline.setCycleCount(Animation.INDEFINITE);
        customerSupportStatusTimeline.play();
        updateHistoryNotificationBadge();
    }

    private void updateHistoryNotificationBadge() {
        if (btnMenuHistory == null || currentCustomer == null) return;
        int unread = 0;
        String sql = "SELECT COUNT(*) FROM supportmessage sm "
                + "JOIN supportrequest sr ON sr.id=sm.requestID "
                + "WHERE sr.customerID=? "
                + "AND sm.senderType IN ('EMPLOYEE','MANAGER','ADMIN') "
                + "AND COALESCE(sm.isRead,0)=0";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) unread = rs.getInt(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        btnMenuHistory.setText(unread > 0
                ? "Lịch sử  • " + unread
                : "Lịch sử");
    }

    private String iconForTransaction(String type) {
        if (type == null) return "🧾";
        String t = type.toLowerCase();
        if (t.contains("nạp") || t.contains("điểm danh")
                || t.contains("nhiệm vụ") || t.contains("vòng quay")
                || t.contains("vong quay")) return "💰";
        if (t.contains("mua")) return "🛒";
        if (t.contains("thuê")) return "📚";
        return "🧾";
    }

    private boolean isIncomeTransaction(String type) {
        if (type == null) return false;
        String t = type.toLowerCase();
        return t.contains("nạp") || t.contains("điểm danh")
                || t.contains("nhiệm vụ") || t.contains("hoàn")
                || t.contains("vòng quay") || t.contains("vong quay");
    }

    private void showSupportPopup(int transId, String type, String desc) {
        if (!requireCustomer(null, "gửi yêu cầu và trò chuyện riêng với nhân viên hỗ trợ")) {
            return;
        }
        Stage popup = new Stage();
        popup.initModality(Modality.APPLICATION_MODAL);
        if (getCurrentStage() != null) popup.initOwner(getCurrentStage());
        popup.initStyle(StageStyle.TRANSPARENT);

        StackPane sceneRoot = new StackPane();
        sceneRoot.setPrefSize(680, 650);
        sceneRoot.setPadding(new Insets(22));
        sceneRoot.getStyleClass().addAll(
                "support-dialog-root",
                lightTheme ? "light-mode" : "dark-mode");

        VBox card = new VBox(15);
        card.setPadding(new Insets(25));
        card.setMaxWidth(636);
        card.getStyleClass().add("support-dialog-card");

        HBox header = new HBox(13);
        header.setAlignment(Pos.CENTER_LEFT);
        StackPane logo = new StackPane();
        logo.setMinSize(48, 48);
        logo.setMaxSize(48, 48);
        logo.getStyleClass().add("support-dialog-logo");
        Label logoIcon = new Label("✦");
        logoIcon.getStyleClass().add("support-dialog-logo-icon");
        logo.getChildren().add(logoIcon);

        VBox titleBox = new VBox(2);
        Label eyebrow = new Label("CREATIVE CARE");
        eyebrow.getStyleClass().add("support-dialog-eyebrow");
        Label title = new Label("Báo cáo & Cần tư vấn");
        title.getStyleClass().add("support-dialog-title");
        Label headerSub = new Label(
                "Yêu cầu được chuyển thẳng tới Nhân viên hỗ trợ.");
        headerSub.getStyleClass().add("support-dialog-subtitle");
        titleBox.getChildren().addAll(eyebrow, title, headerSub);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Label online = new Label("●  TRỰC TUYẾN");
        online.getStyleClass().add("support-dialog-online");
        Button close = new Button("✕");
        close.getStyleClass().add("support-dialog-close");
        close.setOnAction(e -> popup.close());
        header.getChildren().addAll(
                logo, titleBox, headerSpacer, online, close);

        VBox relatedCard = new VBox(4);
        relatedCard.getStyleClass().add("support-related-card");
        Label relatedLabel = new Label(
                transId > 0
                        ? "GIAO DỊCH LIÊN QUAN  •  #" + transId
                        : "NỘI DUNG ĐANG CẦN HỖ TRỢ");
        relatedLabel.getStyleClass().add("support-related-label");
        Label relatedTitle = new Label(
                type == null || type.isBlank() ? "Creative Book" : type);
        relatedTitle.getStyleClass().add("support-related-title");
        Label relatedDescription = new Label(
                desc == null || desc.isBlank()
                        ? "Chưa có mô tả bổ sung." : desc);
        relatedDescription.setWrapText(true);
        relatedDescription.setMaxWidth(555);
        relatedDescription.getStyleClass().add(
                "support-related-description");
        relatedCard.getChildren().addAll(
                relatedLabel, relatedTitle, relatedDescription);

        Label issueHeading = new Label("Bạn đang gặp vấn đề gì?");
        issueHeading.getStyleClass().add("support-field-title");
        ToggleGroup issueGroup = new ToggleGroup();
        FlowPane issueOptions = new FlowPane();
        issueOptions.setHgap(9);
        issueOptions.setVgap(9);
        issueOptions.setPrefWrapLength(560);
        issueOptions.getChildren().addAll(
                createSupportIssueOption(
                        issueGroup, "⌁", "Link sách bị hỏng"),
                createSupportIssueOption(
                        issueGroup, "◈", "Nạp tiền chưa vào"),
                createSupportIssueOption(
                        issueGroup, "▣", "Không mở được sách"),
                createSupportIssueOption(
                        issueGroup, "↶", "Thuê/Mua nhầm sách"),
                createSupportIssueOption(
                        issueGroup, "☏", "Cần nhân viên tư vấn"),
                createSupportIssueOption(
                        issueGroup, "•••", "Khác")
        );

        TextArea details = new TextArea();
        details.setPromptText(
                "Mô tả chi tiết để Nhân viên hỗ trợ bạn nhanh hơn...");
        details.setPrefRowCount(4);
        details.setWrapText(true);
        details.getStyleClass().add("support-details-input");

        Label privacyNote = new Label(
                "🔒 Thông tin chỉ được dùng để xử lý yêu cầu này.");
        privacyNote.getStyleClass().add("support-privacy-note");

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button cancel = new Button("Đóng");
        cancel.getStyleClass().addAll(
                "support-dialog-button", "secondary");
        cancel.setOnAction(e -> popup.close());
        Button send = new Button("Gửi tới Nhân viên  →");
        send.getStyleClass().addAll(
                "support-dialog-button", "primary");
        send.setDisable(true);
        issueGroup.selectedToggleProperty().addListener(
                (observable, oldToggle, newToggle) ->
                        send.setDisable(newToggle == null));
        send.setOnAction(e -> {
            Toggle selectedIssue = issueGroup.getSelectedToggle();
            if (selectedIssue == null) {
                showAlert("Thiếu thông tin", "Vui lòng chọn loại vấn đề.", Alert.AlertType.WARNING);
                return;
            }
            String selectedType = String.valueOf(
                    selectedIssue.getUserData());
            activeSupportRequestId = saveSupportRequest(
                    transId, selectedType, type,
                    details.getText().trim());
            if (activeSupportRequestId <= 0) {
                showAlert(
                        "Chưa thể gửi yêu cầu",
                        "Hệ thống chưa lưu được yêu cầu. Vui lòng thử lại.",
                        Alert.AlertType.ERROR);
                return;
            }
            refreshHistorySupportStates();
            popup.close();
            isChatVisible = true;
            chatPanel.setVisible(true);
            setChatMode("Nhân viên");
            String relatedText = transId > 0
                    ? "giao dịch #" + transId
                    : (type == null ? "nội dung này" : type);
            addSupportMessage(
                    "👩‍💼 Nhân viên",
                    "Mình đã nhận yêu cầu \"" + selectedType
                            + "\" cho " + relatedText
                            + ". Bên mình sẽ hỗ trợ sớm nhất nhé.");
            showOperationReceipt(
                    "Đã gửi tới Nhân viên",
                    "Yêu cầu hỗ trợ của bạn đã được ghi nhận. "
                            + "Nhân viên sẽ phản hồi trong khung trò chuyện.",
                    "Support", "Đóng", null);
        });
        actions.getChildren().addAll(cancel, send);

        HBox footer = new HBox(12, privacyNote, new Region());
        HBox.setHgrow(footer.getChildren().get(1), Priority.ALWAYS);
        footer.getChildren().add(actions);
        footer.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(
                header, relatedCard, issueHeading,
                issueOptions, details, footer);
        sceneRoot.getChildren().add(card);

        Scene scene = new Scene(sceneRoot);
        scene.setFill(Color.TRANSPARENT);
        URL css = getClass().getResource("/qlchs.fxml/elibrary.css");
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        popup.setScene(scene);
        sceneRoot.applyCss();
        sceneRoot.layout();
        card.setOpacity(0);
        card.setScaleX(0.96);
        card.setScaleY(0.96);
        card.setTranslateY(12);
        popup.setOnShown(e -> {
            FadeTransition fade = new FadeTransition(
                    Duration.millis(220), card);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(
                    Duration.millis(240), card);
            scale.setToX(1);
            scale.setToY(1);
            scale.setInterpolator(Interpolator.EASE_OUT);
            TranslateTransition lift = new TranslateTransition(
                    Duration.millis(240), card);
            lift.setToY(0);
            lift.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(fade, scale, lift).play();
        });
        popup.showAndWait();
    }

    private void showTransactionSupportThread(
            TransactionSupportState state,
            String transactionType,
            String description) {
        if (state == null || currentCustomer == null) return;
        if (!customerOwnsSupportRequest(state.requestId)) {
            showAlert(
                    "Không thể mở phản hồi",
                    "Yêu cầu hỗ trợ này không thuộc tài khoản đang đăng nhập.",
                    Alert.AlertType.ERROR);
            return;
        }

        Stage popup = new Stage();
        popup.initModality(Modality.APPLICATION_MODAL);
        if (getCurrentStage() != null) {
            popup.initOwner(getCurrentStage());
        }
        popup.initStyle(StageStyle.TRANSPARENT);

        StackPane root = new StackPane();
        root.setPrefSize(760, 690);
        root.setPadding(new Insets(22));
        root.getStyleClass().addAll(
                "support-dialog-root",
                lightTheme ? "light-mode" : "dark-mode");

        VBox card = new VBox(14);
        card.setMaxWidth(716);
        card.setPadding(new Insets(24));
        card.getStyleClass().addAll(
                "support-dialog-card",
                "support-thread-card");

        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        StackPane logo = new StackPane();
        logo.setMinSize(48, 48);
        logo.setMaxSize(48, 48);
        logo.getStyleClass().add("support-dialog-logo");
        Label logoIcon = new Label("✦");
        logoIcon.getStyleClass().add("support-dialog-logo-icon");
        logo.getChildren().add(logoIcon);

        VBox heading = new VBox(3);
        Label eyebrow = new Label(
                "PHẢN HỒI YÊU CẦU  •  #" + state.requestId);
        eyebrow.getStyleClass().add("support-dialog-eyebrow");
        Label title = new Label("Creative Care đang hỗ trợ bạn");
        title.getStyleClass().add("support-dialog-title");
        Label sub = new Label(
                safeText(transactionType, "Giao dịch")
                        + "  •  #" + state.transactionId);
        sub.getStyleClass().add("support-dialog-subtitle");
        heading.getChildren().addAll(eyebrow, title, sub);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Label status = new Label(state.isResolved()
                ? "✓  ĐÃ XỬ LÝ"
                : "●  ĐANG HỖ TRỢ");
        status.getStyleClass().add(
                state.isResolved()
                        ? "support-thread-status-resolved"
                        : "support-dialog-online");
        Button close = new Button("✕");
        close.getStyleClass().add("support-dialog-close");
        close.setOnAction(event -> popup.close());
        header.getChildren().addAll(
                logo, heading, headerSpacer, status, close);

        VBox related = new VBox(4);
        related.getStyleClass().add("support-related-card");
        Label relatedTitle = new Label(
                safeText(description, "Giao dịch đang được hỗ trợ"));
        relatedTitle.setWrapText(true);
        relatedTitle.getStyleClass().add("support-related-title");
        Label privacy = new Label(
                "🔒 Chỉ bạn và Nhân viên đang xử lý yêu cầu này "
                        + "được xem nội dung hội thoại.");
        privacy.setWrapText(true);
        privacy.getStyleClass().add("support-privacy-note");
        related.getChildren().addAll(relatedTitle, privacy);

        VBox messages = new VBox(10);
        messages.setPadding(new Insets(4, 7, 12, 3));
        ScrollPane messageScroll = new ScrollPane(messages);
        messageScroll.setFitToWidth(true);
        messageScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        messageScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        messageScroll.setPrefViewportHeight(330);
        messageScroll.getStyleClass().add("support-thread-scroll");
        VBox.setVgrow(messageScroll, Priority.ALWAYS);

        TextArea reply = new TextArea();
        reply.setPromptText(
                state.isResolved()
                        ? "Yêu cầu này đã hoàn thành."
                        : "Nhắn thêm thông tin cho Nhân viên...");
        reply.setWrapText(true);
        reply.setPrefRowCount(3);
        reply.setDisable(state.isResolved());
        reply.getStyleClass().add("support-details-input");

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Label live = new Label("Tự cập nhật mỗi 3 giây");
        live.getStyleClass().add("support-thread-live");
        Region actionSpacer = new Region();
        HBox.setHgrow(actionSpacer, Priority.ALWAYS);
        Button closeButton = new Button("Đóng");
        closeButton.getStyleClass().addAll(
                "support-dialog-button", "secondary");
        closeButton.setOnAction(event -> popup.close());
        Button send = new Button("Gửi phản hồi  →");
        send.setDisable(state.isResolved());
        send.getStyleClass().addAll(
                "support-dialog-button", "primary");
        actions.getChildren().addAll(
                live, actionSpacer, closeButton, send);

        Runnable renderMessages = () ->
                renderTransactionSupportMessages(
                        state.requestId, messages, messageScroll);
        send.setOnAction(event -> {
            String message = reply.getText() == null
                    ? "" : reply.getText().trim();
            if (message.isBlank()) {
                showAlert(
                        "Thiếu nội dung",
                        "Anh nhập nội dung cần gửi cho Nhân viên.",
                        Alert.AlertType.WARNING);
                return;
            }
            insertCustomerSupportMessage(state.requestId, message);
            reply.clear();
            renderMessages.run();
            refreshHistorySupportStates();
        });

        card.getChildren().addAll(
                header, related, messageScroll, reply, actions);
        root.getChildren().add(card);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        URL css = getClass().getResource("/qlchs.fxml/elibrary.css");
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        popup.setScene(scene);

        Timeline refresh = new Timeline(new KeyFrame(
                Duration.seconds(3),
                event -> renderMessages.run()));
        refresh.setCycleCount(Animation.INDEFINITE);
        popup.setOnShown(event -> {
            renderMessages.run();
            refresh.play();
        });
        popup.setOnHidden(event -> {
            refresh.stop();
            refreshHistorySupportStates();
        });
        popup.showAndWait();
    }

    private boolean customerOwnsSupportRequest(int requestId) {
        String sql = "SELECT 1 FROM supportrequest "
                + "WHERE id=? AND customerID=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void renderTransactionSupportMessages(
            int requestId,
            VBox container,
            ScrollPane scrollPane) {
        if (container == null || currentCustomer == null) return;
        container.getChildren().clear();
        String sql = "SELECT senderType, senderName, message, createdAt "
                + "FROM supportmessage sm "
                + "WHERE sm.requestID=? "
                + "AND EXISTS (SELECT 1 FROM supportrequest sr "
                + "WHERE sr.id=sm.requestID AND sr.customerID=?) "
                + "ORDER BY sm.createdAt ASC, sm.messageID ASC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                boolean hasMessage = false;
                while (rs.next()) {
                    hasMessage = true;
                    String senderType = rs.getString("senderType");
                    String message = rs.getString("message");
                    Timestamp createdAt = rs.getTimestamp("createdAt");
                    if ("CUSTOMER".equalsIgnoreCase(senderType)) {
                        container.getChildren().add(
                                createThreadUserBubble(
                                        message, createdAt));
                    } else {
                        container.getChildren().add(
                                createThreadStaffBubble(
                                        safeText(
                                                rs.getString("senderName"),
                                                "Creative Care"),
                                        message,
                                        createdAt));
                    }
                }
                if (!hasMessage) {
                    Label empty = new Label(
                            "Yêu cầu đã được gửi. Nhân viên sẽ phản hồi "
                                    + "ngay khi tiếp nhận.");
                    empty.setWrapText(true);
                    empty.getStyleClass().add("support-thread-empty");
                    container.getChildren().add(empty);
                }
            }

            try (PreparedStatement read = conn.prepareStatement(
                    "UPDATE supportmessage sm "
                            + "JOIN supportrequest sr "
                            + "ON sr.id=sm.requestID "
                            + "SET sm.isRead=1, sm.readAt=NOW() "
                            + "WHERE sm.requestID=? AND sr.customerID=? "
                            + "AND sm.senderType IN "
                            + "('EMPLOYEE','MANAGER','ADMIN') "
                            + "AND COALESCE(sm.isRead,0)=0")) {
                read.setInt(1, requestId);
                read.setInt(2, currentCustomer.getId());
                read.executeUpdate();
            }
            updateHistoryNotificationBadge();
        } catch (Exception e) {
            e.printStackTrace();
            Label failed = new Label(
                    "Chưa tải được hội thoại. Hệ thống sẽ thử lại.");
            failed.getStyleClass().add("support-thread-empty");
            container.getChildren().add(failed);
        }
        Platform.runLater(() -> {
            if (scrollPane != null) scrollPane.setVvalue(1);
        });
    }

    private HBox createThreadUserBubble(
            String message,
            Timestamp createdAt) {
        Label time = new Label(
                createdAt == null
                        ? "Bạn"
                        : "Bạn  •  " + DATE_TIME_FMT.format(
                                createdAt.toLocalDateTime()));
        time.getStyleClass().add("support-thread-time");
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(470);
        text.getStyleClass().addAll(
                "support-thread-bubble", "customer");
        VBox bubble = new VBox(4, time, text);
        HBox row = new HBox(bubble);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    private HBox createThreadStaffBubble(
            String sender,
            String message,
            Timestamp createdAt) {
        Label time = new Label(
                sender + (createdAt == null
                        ? ""
                        : "  •  " + DATE_TIME_FMT.format(
                                createdAt.toLocalDateTime())));
        time.getStyleClass().add("support-thread-time");
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(470);
        text.getStyleClass().addAll(
                "support-thread-bubble", "staff");
        VBox bubble = new VBox(4, time, text);
        HBox row = new HBox(bubble);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private String safeText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private ToggleButton createSupportIssueOption(
            ToggleGroup group, String icon, String issueType) {
        ToggleButton option = new ToggleButton(
                icon + "  " + issueType);
        option.setToggleGroup(group);
        option.setUserData(issueType);
        option.setPrefWidth(181);
        option.setMinHeight(43);
        option.getStyleClass().add("support-issue-option");
        return option;
    }

    private int saveSupportRequest(int transId, String issueType, String transType, String details) {
        if (currentCustomer == null) return -1;
        if (transId > 0) {
            String existingSql = "SELECT id FROM supportrequest "
                    + "WHERE customerID=? AND relatedTransactionID=? "
                    + "AND COALESCE(status,'Mới') NOT IN "
                    + "('Đã hoàn thành','Đã đóng','Closed') "
                    + "ORDER BY createdAt DESC LIMIT 1";
            try (Connection conn = DBConnect.getConnection();
                 PreparedStatement ps =
                         conn.prepareStatement(existingSql)) {
                ps.setInt(1, currentCustomer.getId());
                ps.setInt(2, transId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getInt("id");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        String sql = "INSERT INTO supportrequest(customerID, relatedTransactionID, issueType, title, details, status, priority, channel) VALUES (?, ?, ?, ?, ?, 'Mới', 'Bình thường', 'ELIBRARY')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, currentCustomer.getId());
            ps.setInt(2, transId);
            ps.setString(3, issueType);
            ps.setString(4, "Hỗ trợ giao dịch " + transType);
            ps.setString(5, details == null ? "" : details);
            ps.executeUpdate();

            int requestId = -1;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) requestId = keys.getInt(1);
            }
            if (requestId > 0) {
                insertCustomerSupportMessage(requestId, details == null || details.isBlank()
                        ? "Khách cần hỗ trợ về: " + issueType
                        : details);
            }
            return requestId;
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    @FXML
    public void showTopUpPopup() {
        if (!requireCustomer(
                null,
                "nạp Xu vào ví và sử dụng cho việc thuê hoặc mua sách")) {
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/qlchs.fxml/topup.fxml"));
            Parent root = loader.load();
            root.getStyleClass().add(
                    lightTheme ? "light-mode" : "dark-mode");

            Stage popup = new Stage();
            popup.initModality(Modality.APPLICATION_MODAL);
            if (getCurrentStage() != null) {
                popup.initOwner(getCurrentStage());
            }
            popup.initStyle(StageStyle.TRANSPARENT);

            TopUpController controller =
                    loader.getController();
            controller.setContext(
                    currentCustomer,
                    this::handleTopUpSuccess
            );

            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);
            popup.setScene(scene);
            popup.setTitle("Creative Wallet • Nạp Xu");
            popup.showAndWait();
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Chưa mở được Nạp Xu",
                    "Không thể tải giao diện Nạp Xu. "
                            + "Hãy Clean and Build lại dự án.",
                    Alert.AlertType.ERROR
            );
        }
    }

    private void handleTopUpSuccess(
            TopUpService.TopUpResult result
    ) {
        currentCustomer.setWalletBalance(
                result.walletBalance());
        currentCustomer.setRewardPoints(
                result.rewardPoints());
        currentCustomer.setCustomerRank(
                result.customerRank());

        if (lblWallet != null) {
            lblWallet.setText(
                    formatXu(result.walletBalance())
                            + " Xu");
        }
        renderSidebarAvatar();
        renderRewardsRankOverview();
        renderAvatarFrames();
        renderMissions();
        loadHistory();

        Platform.runLater(() -> showDigitalReceipt(
                result.paymentMethod()
                        + " • " + result.referenceCode(),
                result.moneyVnd(),
                result.xuReceived()
        ));
    }

    private void showDigitalReceipt(String method, double money, double xu) {
        showOperationReceipt("Nạp Xu thành công", "Biên lai điện tử đã được tạo thành công.", formatXu(xu) + " Xu", "Đóng biên lai", null, method, money, xu);
    }

    private HBox infoRow(String left, String right) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(left);
        l.setTextFill(Color.web("#63708d"));
        l.setFont(Font.font(13));
        Label r = new Label(right);
        r.setTextFill(Color.web("#111827"));
        r.setFont(Font.font("System", FontWeight.BOLD, 13));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().addAll(l, spacer, r);
        return row;
    }

    private void showOperationReceipt(String titleText, String subtitle, String accentValue, String primaryText, Runnable primaryAction) {
        showOperationReceipt(titleText, subtitle, accentValue, primaryText, primaryAction, null, 0, 0);
    }

    private void showOperationReceipt(String titleText, String subtitle, String accentValue, String primaryText, Runnable primaryAction, String method, double money, double xu) {
        Stage receiptStage = new Stage();
        receiptStage.initModality(Modality.APPLICATION_MODAL);
        if (getCurrentStage() != null) receiptStage.initOwner(getCurrentStage());
        receiptStage.initStyle(StageStyle.TRANSPARENT);

        StackPane root = new StackPane();
        root.setPadding(new Insets(10));
        root.setPrefSize(520, 420);
        VBox card = new VBox(16);
        card.setAlignment(Pos.TOP_LEFT);
        card.setPadding(new Insets(24));
        card.setPrefWidth(470);
        card.setStyle("-fx-background-color: linear-gradient(to bottom right, #ffffff, #f6f8ff); -fx-background-radius: 26; -fx-border-color: rgba(91,92,240,0.16); -fx-border-radius: 26; -fx-effect: dropshadow(three-pass-box, rgba(29,40,66,0.22), 28, 0, 0, 10);");

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(titleText);
        title.setFont(Font.font("System", FontWeight.EXTRA_BOLD, 24));
        title.setTextFill(Color.web("#182033"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label success = new Label("✔");
        success.setStyle("-fx-background-color: #e7fff0; -fx-text-fill: #16a34a; -fx-font-size: 22px; -fx-font-weight: bold; -fx-background-radius: 50; -fx-padding: 8 13;");
        header.getChildren().addAll(title, spacer, success);

        Label sub = new Label(subtitle);
        sub.setWrapText(true);
        sub.setTextFill(Color.web("#61708d"));
        sub.setFont(Font.font(13.5));

        Label accent = new Label(accentValue);
        accent.setStyle("-fx-background-color: linear-gradient(to right, #5b5cf0, #7c3aed); -fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: 900; -fx-background-radius: 18; -fx-padding: 10 16;");

        VBox details = new VBox(10);
        details.setPadding(new Insets(16));
        details.setStyle("-fx-background-color: white; -fx-background-radius: 18; -fx-border-color: #edf1fb; -fx-border-radius: 18;");
        details.getChildren().add(infoRow("Thời gian", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))));
        details.getChildren().add(infoRow("Mã tham chiếu", "ELB-" + System.currentTimeMillis()));
        if (method != null) {
            details.getChildren().add(infoRow("Phương thức", method));
            details.getChildren().add(infoRow("Số tiền", formatVnd(money)));
            details.getChildren().add(infoRow("Xu nhận được", formatXu(xu) + " Xu"));
        }

        HBox buttons = new HBox(10);
        Button secondary = ghostButton("Đóng");
        secondary.setOnAction(e -> receiptStage.close());
        Button primary = solidButton(primaryText, "#5b5cf0");
        primary.setOnAction(e -> {
            receiptStage.close();
            if (primaryAction != null) {
                Platform.runLater(primaryAction);
            }
        });
        buttons.getChildren().addAll(primary, secondary);

        card.getChildren().addAll(header, sub, accent, details, buttons);
        root.getChildren().add(card);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        receiptStage.setScene(scene);
        root.setOpacity(0);
        card.setTranslateY(12);
        receiptStage.setOnShown(e -> {
            FadeTransition fade = new FadeTransition(Duration.millis(220), root);
            fade.setFromValue(0);
            fade.setToValue(1);
            TranslateTransition slide = new TranslateTransition(Duration.millis(240), card);
            slide.setFromY(16);
            slide.setToY(0);
            new ParallelTransition(fade, slide).play();
        });
        receiptStage.show();
    }

    private void updateCustomerRankLogic() {
        if (currentCustomer == null) return;
        membershipService.refresh(currentCustomer);
    }

    @FXML
    public void showCustomerProfile() {
        if (!requireCustomer(
                null,
                "mở hồ sơ, xem hạng thành viên và quản lý ví Xu")) {
            return;
        }

        try {
            rewardService.recordProfileVisit(
                    currentCustomer.getId());
            MembershipService.MembershipSnapshot snapshot =
                    membershipService.refresh(currentCustomer);
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/qlchs.fxml/customer-profile.fxml"));
            Parent root = loader.load();
            root.getStyleClass().add(
                    lightTheme ? "light-mode" : "dark-mode");

            Stage profileStage = new Stage();
            profileStage.initModality(Modality.APPLICATION_MODAL);
            if (getCurrentStage() != null) {
                profileStage.initOwner(getCurrentStage());
            }
            profileStage.initStyle(StageStyle.TRANSPARENT);

            CustomerProfileController controller =
                    loader.getController();
            controller.setContext(
                    currentCustomer,
                    snapshot,
                    () -> Platform.runLater(this::showTopUpPopup),
                    () -> Platform.runLater(this::showRewardsView)
            );

            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);
            profileStage.setScene(scene);
            profileStage.setTitle("Hồ sơ thành viên Creative Book");
            profileStage.setOnHidden(event -> controller.dispose());
            profileStage.showAndWait();

            /*
             * Profile có thể mở luồng Nạp Xu nên luôn làm mới ví và hạng sau
             * khi cửa sổ đóng.
             */
            updateCustomerRankLogic();
            if (lblWallet != null) {
                lblWallet.setText(
                        formatXu(currentCustomer.getWalletBalance())
                                + " Xu");
            }
            renderSidebarAvatar();
            if (rewardsView != null
                    && rewardsView.isVisible()) {
                renderAvatarFrames();
                renderMissions();
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            showAlert(
                    "Chưa mở được hồ sơ",
                    "Không thể tải giao diện Profile. Hãy Clean and Build "
                            + "lại dự án rồi thử lại.",
                    Alert.AlertType.ERROR
            );
        }
    }

    private void renderSidebarAvatar() {
        if (avatarContainer == null || currentCustomer == null) return;
        if (sidebarRankPulse != null) sidebarRankPulse.stop();
        if (sidebarRankSpin != null) sidebarRankSpin.stop();
        avatarContainer.getChildren().clear();
        String equippedBeastRank =
                avatarFrameService.getEquippedBeastRank(
                        currentCustomer.getId(),
                        currentCustomer.getCustomerRank()
                );
        RankVisual rank = getRankVisual(equippedBeastRank);
        AvatarFrameService.FrameDefinition equippedFrame =
                avatarFrameService.getEquippedFrame(
                        currentCustomer.getId(),
                        currentCustomer.getCustomerRank()
                );

        Circle aura = new Circle(40);
        aura.setFill(new RadialGradient(
                0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, rank.primary.deriveColor(0, 1, 1, 0.38)),
                new Stop(1, rank.secondary.deriveColor(0, 1, 1, 0.04))
        ));
        aura.setEffect(new Glow(0.48));

        Circle ring = new Circle(44);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(rank.edge);
        ring.setStrokeWidth(2.4);
        ring.getStrokeDashArray().addAll(13d, 7d);

        Circle innerRing = new Circle(39);
        innerRing.setFill(Color.color(0.03, 0.05, 0.11, 0.82));
        innerRing.setStroke(rank.primary.deriveColor(0, 1, 1, 0.40));
        innerRing.setStrokeWidth(1.2);

        ImageView beast = new ImageView(
                RankAssetService.getImage(equippedBeastRank));
        beast.setFitWidth(82);
        beast.setFitHeight(82);
        beast.setPreserveRatio(true);
        beast.setSmooth(true);
        beast.setMouseTransparent(true);

        Circle frameRing = null;
        Circle frameSparkRing = null;
        if (!"NONE".equals(equippedFrame.code())) {
            Color framePrimary = Color.web(
                    equippedFrame.primaryColor());
            Color frameSecondary = Color.web(
                    equippedFrame.secondaryColor());
            Color frameGlow = Color.web(
                    equippedFrame.glowColor());

            frameRing = new Circle(47);
            frameRing.setFill(Color.TRANSPARENT);
            frameRing.setStroke(new LinearGradient(
                    0, 0, 1, 1, true,
                    CycleMethod.NO_CYCLE,
                    new Stop(0, framePrimary),
                    new Stop(0.5, frameGlow),
                    new Stop(1, frameSecondary)
            ));
            frameRing.setStrokeWidth(3.1);
            frameRing.setEffect(new DropShadow(
                    14, frameGlow.deriveColor(
                            0, 1, 1, 0.72)));

            frameSparkRing = new Circle(45.5);
            frameSparkRing.setFill(Color.TRANSPARENT);
            frameSparkRing.setStroke(
                    frameGlow.deriveColor(0, 1, 1, 0.72));
            frameSparkRing.setStrokeWidth(1.0);
            frameSparkRing.getStrokeDashArray().addAll(
                    2d, 8d, 13d, 8d);

            avatarContainer.getChildren().addAll(
                    aura, frameRing, innerRing, ring,
                    frameSparkRing, beast);

            for (int index = 0; index < 4; index++) {
                double angle = Math.toRadians(index * 90.0);
                Label spark = new Label("✦");
                spark.setMouseTransparent(true);
                spark.setTextFill(frameGlow);
                spark.setFont(Font.font(
                        "Segoe UI", FontWeight.BOLD, 8));
                spark.setTranslateX(Math.cos(angle) * 46);
                spark.setTranslateY(Math.sin(angle) * 46);
                spark.setEffect(new Glow(0.75));
                avatarContainer.getChildren().add(spark);
            }
        } else {
            avatarContainer.getChildren().addAll(
                    aura, innerRing, ring, beast);
        }
        avatarContainer.setCursor(javafx.scene.Cursor.HAND);
        avatarContainer.setOnMouseClicked(
                event -> showCustomerProfile());

        RotateTransition sidebarSpin = new RotateTransition(
                Duration.seconds(16), ring);
        sidebarSpin.setByAngle(360);
        sidebarSpin.setCycleCount(Animation.INDEFINITE);
        sidebarSpin.setInterpolator(Interpolator.LINEAR);
        if (frameSparkRing != null) {
            RotateTransition frameSpin = new RotateTransition(
                    Duration.seconds(11), frameSparkRing);
            frameSpin.setByAngle(-360);
            frameSpin.setCycleCount(Animation.INDEFINITE);
            frameSpin.setInterpolator(Interpolator.LINEAR);
            sidebarRankSpin = new ParallelTransition(
                    sidebarSpin, frameSpin);
        } else {
            sidebarRankSpin = sidebarSpin;
        }
        sidebarRankSpin.play();

        ScaleTransition pulse = new ScaleTransition(
                Duration.seconds(2.6), aura);
        pulse.setFromX(0.96);
        pulse.setFromY(0.96);
        pulse.setToX(1.08);
        pulse.setToY(1.08);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.setInterpolator(Interpolator.EASE_BOTH);
        sidebarRankPulse = pulse;
        sidebarRankPulse.play();

        if (lblSidebarName != null) {
            lblSidebarName.setMinWidth(108);
            lblSidebarName.setPrefWidth(108);
            lblSidebarName.setMaxWidth(108);
            lblSidebarName.setAlignment(Pos.CENTER);
            lblSidebarName.setTextAlignment(TextAlignment.CENTER);
            lblSidebarName.setText(
                    currentCustomer.getName() + "\n"
                            + currentCustomer.getCustomerRank());
        }
        if (lblSidebarRankProgress != null) {
            MembershipService.MembershipSnapshot snapshot =
                    membershipService.refresh(currentCustomer);
            lblSidebarRankProgress.setMinWidth(108);
            lblSidebarRankProgress.setPrefWidth(108);
            lblSidebarRankProgress.setMaxWidth(108);
            lblSidebarRankProgress.setAlignment(Pos.CENTER);
            lblSidebarRankProgress.setTextAlignment(
                    TextAlignment.CENTER);
            lblSidebarRankProgress.setText(
                    rank.title + "  •  "
                            + snapshot.overallPercent()
                            + "% lên hạng");
        }
    }

    private record RankVisual(
            Color primary,
            Color secondary,
            Color edge,
            String title
    ) {
    }

    private RankVisual getRankVisual(String rank) {
        if (rank == null) rank = "Đồng";
        return switch (rank) {
            case "Bạc" -> new RankVisual(
                    Color.web("#e6ecf7"), Color.web("#91a1ba"),
                    Color.web("#cad5e8"), "Bạch Hổ");
            case "Vàng" -> new RankVisual(
                    Color.web("#ffd45c"), Color.web("#e14f21"),
                    Color.web("#ffbd36"), "Phượng Hoàng");
            case "Bạch Kim" -> new RankVisual(
                    Color.web("#9fe9ff"), Color.web("#2d8ff0"),
                    Color.web("#76dfff"), "Thanh Long");
            case "Kim Cương" -> new RankVisual(
                    Color.web("#c9b6ff"), Color.web("#5d4de8"),
                    Color.web("#9a8cff"), "Kỳ Lân");
            default -> new RankVisual(
                    Color.web("#e2a35d"), Color.web("#7c421f"),
                    Color.web("#c98343"), "Kim Quy");
        };
    }

    private void loadRewardsView() {
        if (currentCustomer == null) return;
        updateCustomerRankLogic();
        syncRewardsClock();
        try {
            renderRewardsRankOverview();
            renderCheckInWeek();
            renderDailyWheel();
            renderAvatarFrames();
            renderMissions();
        } catch (RuntimeException e) {
            e.printStackTrace();
            showAlert(
                    "Chưa tải được Phúc lợi",
                    "Không thể tải dữ liệu điểm danh và nhiệm vụ. "
                            + "Hãy kiểm tra kết nối MySQL rồi thử lại.",
                    Alert.AlertType.ERROR
            );
        }
    }

    private void syncRewardsClock() {
        LocalDateTime databaseNow = rewardService.getVietnamNow();
        vietnamClockOffset = java.time.Duration.between(
                LocalDateTime.now(), databaseNow);
        updateRewardsClockLabel();

        if (rewardsClockTimeline != null) rewardsClockTimeline.stop();
        rewardsClockTimeline = new Timeline(new KeyFrame(
                Duration.seconds(1), event -> updateRewardsClockLabel()));
        rewardsClockTimeline.setCycleCount(Animation.INDEFINITE);
        rewardsClockTimeline.play();
    }

    private void updateRewardsClockLabel() {
        if (lblRewardsClock == null) return;
        LocalDateTime vietnamNow = LocalDateTime.now()
                .plus(vietnamClockOffset);
        lblRewardsClock.setText(
                "GIỜ VIỆT NAM  •  "
                        + REWARDS_CLOCK_FMT.format(vietnamNow));

        java.time.LocalDate today = vietnamNow.toLocalDate();
        boolean dateChanged = rewardsDisplayedDate != null
                && !rewardsDisplayedDate.equals(today);
        rewardsDisplayedDate = today;
        if (dateChanged && currentCustomer != null
                && rewardsView != null && rewardsView.isVisible()) {
            renderCheckInWeek();
            renderDailyWheel();
            renderMissions();
        }
    }

    private void renderDailyWheel() {
        if (dailyWheelContainer == null || currentCustomer == null) return;
        if (wheelSpinAnimation != null
                && wheelSpinAnimation.getStatus()
                == Animation.Status.RUNNING) {
            return;
        }

        dailyWheelContainer.getChildren().clear();
        DailyWheelService.WheelStatus status =
                dailyWheelService.loadStatus(
                        currentCustomer.getId());
        List<DailyWheelService.WheelPrize> prizes =
                dailyWheelService.prizes();

        final double canvasSize = 302;
        final double center = canvasSize / 2.0;
        final double radius = 141;
        final double sectorAngle = 360.0 / prizes.size();

        Pane disc = new Pane();
        disc.setMinSize(canvasSize, canvasSize);
        disc.setPrefSize(canvasSize, canvasSize);
        disc.setMaxSize(canvasSize, canvasSize);
        disc.getStyleClass().add("wheel-disc");

        String[] sectorColors = {
            "#4937ae", "#172e61", "#6e3e9f", "#163d69",
            "#6c4b20", "#3c2b76", "#7b2f73", "#173b66"
        };

        for (int index = 0; index < prizes.size(); index++) {
            DailyWheelService.WheelPrize prize = prizes.get(index);
            double startAngle = 90 - index * sectorAngle;
            Arc sector = new Arc(
                    center,
                    center,
                    radius,
                    radius,
                    startAngle,
                    -sectorAngle
            );
            sector.setType(ArcType.ROUND);
            sector.setFill(Color.web(sectorColors[index]));
            sector.setStroke(
                    Color.color(1, 1, 1, 0.10));
            sector.setStrokeWidth(1.2);
            sector.setMouseTransparent(true);
            disc.getChildren().add(sector);

            double middleAngle = Math.toRadians(
                    startAngle - sectorAngle / 2.0);
            double labelRadius = 101;
            Label prizeLabel = new Label(prize.shortLabel());
            prizeLabel.setAlignment(Pos.CENTER);
            prizeLabel.setTextAlignment(TextAlignment.CENTER);
            prizeLabel.setWrapText(true);
            prizeLabel.setPrefSize(72, 36);
            prizeLabel.setLayoutX(
                    center + Math.cos(middleAngle)
                            * labelRadius - 36);
            prizeLabel.setLayoutY(
                    center - Math.sin(middleAngle)
                            * labelRadius - 18);
            prizeLabel.getStyleClass().add(
                    "wheel-prize-label");
            if (prize.type()
                    == DailyWheelService.PrizeType.FRAME) {
                prizeLabel.getStyleClass().add("rare");
            }
            prizeLabel.setMouseTransparent(true);
            disc.getChildren().add(prizeLabel);
        }

        Circle outerEdge = new Circle(
                center, center, radius + 3);
        outerEdge.setFill(Color.TRANSPARENT);
        outerEdge.setStroke(new LinearGradient(
                0, 0, 1, 1, true,
                CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#c4b5fd")),
                new Stop(0.48, Color.web("#6366f1")),
                new Stop(1, Color.web("#f5c96b"))
        ));
        outerEdge.setStrokeWidth(5);
        outerEdge.setEffect(new DropShadow(
                20, Color.color(
                        0.38, 0.32, 0.96, 0.42)));
        outerEdge.setMouseTransparent(true);
        disc.getChildren().add(outerEdge);

        StackPane hub = new StackPane();
        hub.setMinSize(92, 92);
        hub.setPrefSize(92, 92);
        hub.setMaxSize(92, 92);
        hub.getStyleClass().add("wheel-hub");
        Label hubTitle = new Label(
                status.canSpin() ? "VẬN MAY" : "ĐÃ QUAY");
        hubTitle.getStyleClass().add("wheel-hub-title");
        Label hubBonus = new Label(
                "+" + (int) Math.round(
                        RankService.rewardBonusRate(
                                currentCustomer.getCustomerRank())
                                * 100)
                        + "% HẠNG");
        hubBonus.getStyleClass().add("wheel-hub-bonus");
        VBox hubText = new VBox(2, hubTitle, hubBonus);
        hubText.setAlignment(Pos.CENTER);
        hub.getChildren().add(hubText);

        Polygon pointer = new Polygon(
                0.0, 0.0,
                22.0, 0.0,
                11.0, 24.0
        );
        pointer.setFill(Color.web("#ffd66b"));
        pointer.setStroke(Color.web("#fff4c3"));
        pointer.setStrokeWidth(1.2);
        pointer.setEffect(new DropShadow(
                12, Color.color(1, 0.75, 0.22, 0.62)));
        pointer.setTranslateY(-145);
        pointer.setMouseTransparent(true);

        StackPane wheelShell = new StackPane(
                disc, hub, pointer);
        wheelShell.setMinSize(326, 326);
        wheelShell.setPrefSize(326, 326);
        wheelShell.setMaxSize(326, 326);
        dailyWheelContainer.getChildren().add(wheelShell);
        wheelDisc = disc;

        if (btnDailySpin != null) {
            btnDailySpin.setDisable(!status.canSpin());
            btnDailySpin.setText(
                    status.canSpin()
                            ? "QUAY NGAY  ✦"
                            : "HẸN BẠN NGÀY MAI");
        }
        if (lblWheelStatus != null) {
            if (status.canSpin()) {
                lblWheelStatus.setText(
                        "Lượt quay ngày "
                                + DateTimeFormatter.ofPattern("dd/MM")
                                .format(status.spinDate())
                                + " đang sẵn sàng.");
                lblWheelStatus.getStyleClass().remove(
                        "claimed");
            } else {
                lblWheelStatus.setText(
                        "Hôm nay đã nhận: "
                                + status.resultLabel()
                                + "  •  Lượt mới mở lúc 00:00.");
                if (!lblWheelStatus.getStyleClass()
                        .contains("claimed")) {
                    lblWheelStatus.getStyleClass().add(
                            "claimed");
                }
            }
        }
    }

    @FXML
    public void handleDailySpin() {
        if (currentCustomer == null || wheelDisc == null) return;
        if (wheelSpinAnimation != null
                && wheelSpinAnimation.getStatus()
                == Animation.Status.RUNNING) {
            return;
        }

        if (btnDailySpin != null) {
            btnDailySpin.setDisable(true);
            btnDailySpin.setText("ĐANG QUAY...");
        }

        DailyWheelService.WheelResult result =
                dailyWheelService.spin(currentCustomer.getId());
        if (!result.success()) {
            showAlert(
                    "Vòng quay mỗi ngày",
                    result.message(),
                    Alert.AlertType.WARNING
            );
            renderDailyWheel();
            return;
        }

        int prizeCount = dailyWheelService.prizes().size();
        double sectorAngle = 360.0 / prizeCount;
        double landingOffset = sectorAngle / 2.0
                + result.winningIndex() * sectorAngle;
        RotateTransition spin = new RotateTransition(
                Duration.seconds(3.7), wheelDisc);
        spin.setByAngle(
                360 * 6 - landingOffset);
        spin.setInterpolator(Interpolator.SPLINE(
                0.12, 0.72, 0.16, 1.0));
        wheelSpinAnimation = spin;
        spin.setOnFinished(event -> {
            currentCustomer.setWalletBalance(
                    result.walletBalance());
            if (lblWallet != null) {
                lblWallet.setText(
                        formatXu(result.walletBalance())
                                + " Xu");
            }
            renderDailyWheel();
            renderAvatarFrames();
            renderSidebarAvatar();
            loadHistory();

            String accent = result.frameCode() != null
                    ? "KHUNG HIẾM  •  " + result.resultLabel()
                    : "+" + result.rewardXu() + " Xu";
            String subtitle = result.frameCode() != null
                    ? "Khung mới đã được cất vào Kho khung avatar."
                    : "Xu thưởng đã được cộng an toàn vào tài khoản.";
            showOperationReceipt(
                    "Vòng quay dừng tại phần thưởng",
                    subtitle,
                    accent,
                    "Nhận quà",
                    null
            );
        });
        spin.play();
    }

    private void renderAvatarFrames() {
        if (avatarFrameContainer == null
                || currentCustomer == null) {
            return;
        }
        avatarFrameContainer.getChildren().clear();
        List<AvatarFrameService.FrameInventoryItem> inventory =
                avatarFrameService.loadInventory(
                        currentCustomer.getId(),
                        currentCustomer.getCustomerRank()
                );

        AvatarFrameService.FrameInventoryItem equipped =
                inventory.stream()
                        .filter(
                                AvatarFrameService.FrameInventoryItem
                                        ::equipped)
                        .findFirst()
                        .orElse(null);
        if (lblEquippedFrame != null) {
            lblEquippedFrame.setText(
                    "ĐANG DÙNG  •  "
                            + (equipped == null
                            ? "Tinh Khiết"
                            : equipped.frame().shortName()));
        }

        for (AvatarFrameService.FrameInventoryItem item
                : inventory) {
            AvatarFrameService.FrameDefinition frame =
                    item.frame();
            VBox card = new VBox(7);
            card.setAlignment(Pos.TOP_CENTER);
            card.setMinWidth(162);
            card.setPrefWidth(170);
            card.setMaxWidth(178);
            card.setMinHeight(178);
            card.getStyleClass().add("avatar-frame-item");
            if (item.equipped()) {
                card.getStyleClass().add("equipped");
            } else if (!item.owned()) {
                card.getStyleClass().add("locked");
            } else {
                card.getStyleClass().add("owned");
            }
            if (frame.wheelExclusive()) {
                card.getStyleClass().add("rare");
            }

            StackPane preview = createFramePreview(
                    frame, item.owned());
            Label name = new Label(frame.name());
            name.setAlignment(Pos.CENTER);
            name.setTextAlignment(TextAlignment.CENTER);
            name.setWrapText(true);
            name.setMaxWidth(150);
            name.getStyleClass().add("avatar-frame-name");

            Label source = new Label(
                    item.owned()
                            ? frame.source()
                            : item.lockedMessage());
            source.setAlignment(Pos.CENTER);
            source.setTextAlignment(TextAlignment.CENTER);
            source.setWrapText(true);
            source.setMaxWidth(150);
            source.getStyleClass().add("avatar-frame-source");

            Button equip = new Button();
            equip.getStyleClass().add("avatar-frame-button");
            if (item.equipped()) {
                equip.setText("✓ ĐANG DÙNG");
                equip.setDisable(true);
            } else if (!item.owned()) {
                equip.setText("CHƯA MỞ");
                equip.setDisable(true);
            } else {
                equip.setText(
                        "NONE".equals(frame.code())
                                ? "GỠ KHUNG"
                                : "TRANG BỊ");
                equip.setOnAction(event ->
                        handleEquipFrame(frame.code()));
            }

            card.getChildren().addAll(
                    preview, name, source, equip);
            avatarFrameContainer.getChildren().add(card);
        }
    }

    private StackPane createFramePreview(
            AvatarFrameService.FrameDefinition frame,
            boolean owned
    ) {
        StackPane preview = new StackPane();
        preview.setMinSize(70, 70);
        preview.setPrefSize(70, 70);
        preview.setMaxSize(70, 70);

        Color primary = Color.web(frame.primaryColor());
        Color secondary = Color.web(frame.secondaryColor());
        Color glow = Color.web(frame.glowColor());
        Circle aura = new Circle(31);
        aura.setFill(new RadialGradient(
                0, 0, 0.5, 0.5, 0.5, true,
                CycleMethod.NO_CYCLE,
                new Stop(0, glow.deriveColor(
                        0, 1, 1, owned ? 0.34 : 0.10)),
                new Stop(1, Color.TRANSPARENT)
        ));
        Circle portrait = new Circle(24);
        portrait.setFill(Color.web("#10172a"));
        portrait.setStroke(
                Color.color(1, 1, 1, 0.08));

        Circle frameRing = new Circle(30);
        frameRing.setFill(Color.TRANSPARENT);
        frameRing.setStroke(new LinearGradient(
                0, 0, 1, 1, true,
                CycleMethod.NO_CYCLE,
                new Stop(0, primary),
                new Stop(1, secondary)
        ));
        frameRing.setStrokeWidth(
                "NONE".equals(frame.code()) ? 1.4 : 3.2);
        frameRing.setOpacity(owned ? 1.0 : 0.32);
        if (!"NONE".equals(frame.code()) && owned) {
            frameRing.setEffect(new DropShadow(
                    11, glow.deriveColor(
                            0, 1, 1, 0.64)));
        }

        Label symbol = new Label(
                "NONE".equals(frame.code()) ? "CB"
                        : frame.wheelExclusive() ? "✦" : "◆");
        symbol.setTextFill(
                owned ? glow : Color.web("#59637b"));
        symbol.setFont(Font.font(
                "Segoe UI", FontWeight.BOLD,
                "NONE".equals(frame.code()) ? 13 : 20));
        preview.getChildren().addAll(
                aura, portrait, frameRing, symbol);
        return preview;
    }

    private void handleEquipFrame(String frameCode) {
        if (currentCustomer == null) return;
        AvatarFrameService.EquipResult result =
                avatarFrameService.equipFrame(
                        currentCustomer.getId(), frameCode);
        if (!result.success()) {
            showAlert(
                    "Kho khung avatar",
                    result.message(),
                    Alert.AlertType.WARNING
            );
            renderAvatarFrames();
            return;
        }

        renderAvatarFrames();
        renderSidebarAvatar();
        showOperationReceipt(
                "Đã cập nhật avatar",
                "Khung được lưu riêng cho tài khoản này.",
                result.equippedFrame().shortName(),
                "Hoàn tất",
                null
        );
    }

    private void renderRewardsRankOverview() {
        if (rankOverviewContainer == null || currentCustomer == null) return;
        if (rewardsRankPulse != null) rewardsRankPulse.stop();
        if (rewardsRankSpin != null) rewardsRankSpin.stop();
        rankOverviewContainer.getChildren().clear();

        MembershipService.MembershipSnapshot snapshot =
                membershipService.refresh(currentCustomer);
        RankVisual rank = getRankVisual(snapshot.currentRank());
        int points = snapshot.rewardPoints();
        int percent = snapshot.overallPercent();
        double progress = snapshot.overallProgress();

        StackPane emblem = new StackPane();
        emblem.setMinSize(220, 220);
        emblem.setPrefSize(220, 220);
        emblem.setMaxSize(220, 220);

        Circle glow = new Circle(88);
        glow.setFill(new RadialGradient(
                0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, rank.primary.deriveColor(0, 1, 1, 0.34)),
                new Stop(1, rank.secondary.deriveColor(0, 1, 1, 0.02))
        ));
        glow.setEffect(new Glow(0.62));

        Circle orbit = new Circle(98);
        orbit.setFill(Color.TRANSPARENT);
        orbit.setStroke(rank.edge);
        orbit.setStrokeWidth(2.2);
        orbit.getStrokeDashArray().addAll(20d, 11d, 5d, 11d);

        Circle inner = new Circle(89);
        inner.setFill(Color.color(0.025, 0.04, 0.085, 0.84));
        inner.setStroke(rank.primary.deriveColor(0, 1, 1, 0.32));

        ImageView beast = new ImageView(
                RankAssetService.getImage(currentCustomer.getCustomerRank()));
        beast.setFitWidth(205);
        beast.setFitHeight(205);
        beast.setPreserveRatio(true);
        beast.setSmooth(true);
        emblem.getChildren().addAll(glow, inner, orbit, beast);

        RotateTransition spin = new RotateTransition(
                Duration.seconds(20), orbit);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        rewardsRankSpin = spin;
        rewardsRankSpin.play();

        ScaleTransition pulse = new ScaleTransition(
                Duration.seconds(3.0), glow);
        pulse.setFromX(0.95);
        pulse.setFromY(0.95);
        pulse.setToX(1.08);
        pulse.setToY(1.08);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.setInterpolator(Interpolator.EASE_BOTH);
        rewardsRankPulse = pulse;
        rewardsRankPulse.play();

        VBox information = new VBox(11);
        information.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(information, Priority.ALWAYS);

        Label kicker = new Label("THẦN THÚ THÀNH VIÊN");
        kicker.setStyle("-fx-text-fill: " + toRGBCode(rank.edge)
                + "; -fx-font-size: 10px; -fx-font-weight: 900;");

        Label title = new Label(
                snapshot.currentRank() + "  •  " + rank.title);
        title.setStyle(
                "-fx-text-fill: white; -fx-font-size: 29px; "
                        + "-fx-font-weight: 900;");

        Label subtitle = new Label(
                RankService.discountDescription(
                        snapshot.currentRank()));
        subtitle.setWrapText(true);
        subtitle.setStyle(
                "-fx-text-fill: #919dbb; -fx-font-size: 12px;");

        HBox metrics = new HBox(
                10,
                createRankMetric("EXP HIỆN TẠI", formatInteger(points)),
                createRankMetric(
                        "TỔNG XU ĐÃ NẠP",
                        formatXu(snapshot.lifetimeTopupXu()) + " Xu"),
                createRankMetric(
                        "MỐC TIẾP THEO",
                        snapshot.isMaximumRank()
                                ? "Tối đa" : snapshot.nextRank())
        );

        StackPane progressWrap = new StackPane();
        progressWrap.setMinSize(560, 18);
        progressWrap.setPrefSize(560, 18);
        progressWrap.setMaxSize(560, 18);
        Region barBackground = new Region();
        barBackground.setPrefSize(560, 14);
        barBackground.setMaxSize(560, 14);
        barBackground.setStyle(
                "-fx-background-color: rgba(255,255,255,0.10); "
                        + "-fx-background-radius: 20;");
        Region barFill = new Region();
        barFill.setPrefSize(0, 14);
        barFill.setMaxHeight(14);
        barFill.setStyle(
                "-fx-background-color: linear-gradient(to right, "
                        + toRGBCode(rank.primary) + ", "
                        + toRGBCode(rank.secondary)
                        + "); -fx-background-radius: 20; "
                        + "-fx-effect: dropshadow(three-pass-box, "
                        + toRgba(rank.edge, 0.38) + ", 14, 0.20, 0, 0);");
        Label percentLabel = new Label(percent + "%");
        percentLabel.setStyle(
                "-fx-text-fill: white; -fx-font-size: 9px; "
                        + "-fx-font-weight: 900;");
        progressWrap.getChildren().addAll(
                barBackground, barFill, percentLabel);
        StackPane.setAlignment(barBackground, Pos.CENTER_LEFT);
        StackPane.setAlignment(barFill, Pos.CENTER_LEFT);

        Label detail = new Label(snapshot.isMaximumRank()
                ? formatInteger(points)
                        + " EXP  •  "
                        + formatXu(snapshot.lifetimeTopupXu())
                        + " Xu đã nạp  •  Đã đạt hạng cao nhất"
                : formatInteger(points) + " / "
                        + formatInteger(
                                snapshot.nextRequiredPoints())
                        + " EXP  •  "
                        + formatXu(snapshot.lifetimeTopupXu())
                        + " / "
                        + formatXu(
                                snapshot.nextRequiredTopupXu())
                        + " Xu đã nạp");
        detail.setStyle(
                "-fx-text-fill: #77839f; -fx-font-size: 10.5px; "
                        + "-fx-font-weight: bold;");

        information.getChildren().addAll(
                kicker, title, subtitle, metrics, progressWrap, detail);
        HBox layout = new HBox(27, emblem, information);
        layout.setAlignment(Pos.CENTER_LEFT);
        layout.setPadding(new Insets(22, 30, 22, 24));
        layout.setCursor(javafx.scene.Cursor.HAND);
        layout.setOnMouseClicked(event -> showCustomerProfile());
        rankOverviewContainer.getChildren().add(layout);

        Timeline fillAnimation = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(barFill.prefWidthProperty(), 0)),
                new KeyFrame(Duration.millis(650),
                        new KeyValue(
                                barFill.prefWidthProperty(),
                                560 * progress,
                                Interpolator.EASE_BOTH))
        );
        fillAnimation.play();
    }

    private VBox createRankMetric(String key, String value) {
        Label keyLabel = new Label(key);
        keyLabel.setStyle(
                "-fx-text-fill: #65718e; -fx-font-size: 8.5px; "
                        + "-fx-font-weight: 900;");
        Label valueLabel = new Label(value);
        valueLabel.setStyle(
                "-fx-text-fill: #eef2ff; -fx-font-size: 12px; "
                        + "-fx-font-weight: 900;");
        VBox box = new VBox(3, keyLabel, valueLabel);
        box.setMinWidth(150);
        box.setPadding(new Insets(9, 12, 9, 12));
        box.setStyle(
                "-fx-background-color: rgba(255,255,255,0.045); "
                        + "-fx-background-radius: 13; "
                        + "-fx-border-color: rgba(255,255,255,0.055); "
                        + "-fx-border-radius: 13;");
        return box;
    }

    private void renderCheckInWeek() {
        if (checkInWeekContainer == null || currentCustomer == null) return;
        checkInWeekContainer.getChildren().clear();
        List<RewardService.CheckInDay> days =
                rewardService.loadCurrentWeek(currentCustomer.getId());

        DateTimeFormatter dateFormatter =
                DateTimeFormatter.ofPattern("dd/MM");
        int claimedDays = 0;
        int weeklyReward = 0;

        for (int index = 0; index < days.size(); index++) {
            RewardService.CheckInDay day = days.get(index);
            weeklyReward += day.rewardXu();
            if (day.state() == RewardService.CheckInState.CLAIMED) {
                claimedDays++;
            }

            VBox card = new VBox(8);
            card.setAlignment(Pos.CENTER);
            card.setMinWidth(86);
            card.setPrefWidth(116);
            card.setMaxWidth(Double.MAX_VALUE);
            card.setMinHeight(188);
            card.getStyleClass().add("checkin-day-card");
            card.getStyleClass().add(
                    day.state().name().toLowerCase());
            if (day.date().getDayOfWeek()
                    == java.time.DayOfWeek.SUNDAY) {
                card.getStyleClass().add("sunday");
            }
            HBox.setHgrow(card, Priority.ALWAYS);

            Label sequence = new Label("NGÀY " + (index + 1));
            sequence.getStyleClass().add("checkin-day-sequence");
            Label dayName = new Label(day.dayLabel());
            dayName.getStyleClass().add("checkin-day-title");

            StackPane giftShell = new StackPane();
            giftShell.getStyleClass().add("checkin-gift-shell");
            Label gift = new Label(
                    day.date().getDayOfWeek()
                            == java.time.DayOfWeek.SUNDAY
                            ? "🎁" : "◆");
            gift.getStyleClass().add("checkin-gift-icon");
            giftShell.getChildren().add(gift);

            Label date = new Label(dateFormatter.format(day.date()));
            date.getStyleClass().add("checkin-day-date");
            Label reward = new Label("+" + day.rewardXu() + " Xu");
            reward.getStyleClass().add("checkin-day-reward");
            card.getChildren().addAll(
                    sequence, dayName, giftShell, reward, date);

            if (day.state() == RewardService.CheckInState.TODAY) {
                Button claim = new Button("ĐIỂM DANH");
                claim.getStyleClass().add("checkin-claim-button");
                claim.setOnAction(event -> handleClaimCheckIn());
                card.getChildren().add(claim);
            } else {
                String statusText = switch (day.state()) {
                    case CLAIMED -> "✓ Đã nhận";
                    case MISSED -> "× Đã bỏ lỡ";
                    case FUTURE -> "◆ Chưa đến";
                    case TODAY -> "";
                };
                Label status = new Label(statusText);
                status.getStyleClass().add("checkin-status");
                card.getChildren().add(status);
            }
            checkInWeekContainer.getChildren().add(card);
        }

        if (lblCheckInWeekStatus != null) {
            lblCheckInWeekStatus.setText(
                    currentCustomer.getName()
                            + "  •  " + claimedDays + "/7 đã nhận"
                            + "  •  Tổng tuần " + weeklyReward + " Xu");
        }
    }

    private void handleClaimCheckIn() {
        if (currentCustomer == null) return;
        RewardService.RewardResult result =
                rewardService.claimTodayCheckIn(currentCustomer.getId());
        if (!result.success()) {
            showAlert(
                    "Điểm danh",
                    result.message(),
                    Alert.AlertType.WARNING
            );
            renderCheckInWeek();
            return;
        }
        applyRewardResult(result, "Điểm danh thành công");
    }

    private void renderMissions() {
        if (missionsContainer == null || currentCustomer == null) return;
        missionsContainer.getChildren().clear();
        List<RewardService.MissionProgress> missions =
                rewardService.loadMissions(currentCustomer.getId());
        int claimed = 0;

        for (int index = 0; index < missions.size(); index++) {
            RewardService.MissionProgress status =
                    missions.get(index);
            if (index == 0) {
                missionsContainer.getChildren().add(
                        createMissionGroupHeader(
                                "CHẶNG 1  •  KHỞI ĐỘNG",
                                "Nhận đủ 5 nhiệm vụ để mở "
                                        + "kho thưởng Nâng cao.",
                                true
                        )
                );
            } else if (index == 5) {
                missionsContainer.getChildren().add(
                        createMissionGroupHeader(
                                "CHẶNG 2  •  NÂNG CAO",
                                status.unlocked()
                                        ? "Đã mở vĩnh viễn • Tiến độ "
                                        + "tích lũy được giữ nguyên."
                                        : "Đang khóa • Tiến độ nạp Xu "
                                        + "vẫn được ghi nhận ngầm.",
                                status.unlocked()
                        )
                );
            }
            if (status.claimed()) claimed++;
            missionsContainer.getChildren().add(
                    createMissionCard(status));
        }
        if (lblMissionSummary != null) {
            lblMissionSummary.setText(
                    claimed + "/" + missions.size()
                            + " phần thưởng đã nhận");
        }
    }

    private HBox createMissionGroupHeader(
            String titleText,
            String detailText,
            boolean unlocked
    ) {
        Label icon = new Label(unlocked ? "✦" : "▣");
        icon.getStyleClass().add(
                "mission-group-icon");
        Label title = new Label(titleText);
        title.getStyleClass().add(
                "mission-group-title");
        Label detail = new Label(detailText);
        detail.getStyleClass().add(
                "mission-group-detail");
        detail.setWrapText(true);
        VBox text = new VBox(3, title, detail);
        HBox.setHgrow(text, Priority.ALWAYS);

        Label badge = new Label(
                unlocked ? "ĐÃ MỞ" : "ĐANG KHÓA");
        badge.getStyleClass().add(
                "mission-group-badge");
        if (unlocked) {
            badge.getStyleClass().add("unlocked");
        }

        HBox header = new HBox(11, icon, text, badge);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add(
                "mission-group-header");
        if (!unlocked) {
            header.getStyleClass().add("locked");
        }
        return header;
    }

    private HBox createMissionCard(
            RewardService.MissionProgress status
    ) {
        RewardService.MissionDefinition mission = status.mission();
        HBox card = new HBox(13);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("mission-card");
        if (!status.unlocked()) {
            card.getStyleClass().add("locked");
        }

        StackPane iconShell = new StackPane();
        iconShell.getStyleClass().add("mission-icon-shell");
        Label icon = new Label(mission.icon());
        icon.getStyleClass().add("mission-icon");
        iconShell.getChildren().add(icon);

        VBox content = new VBox(5);
        HBox.setHgrow(content, Priority.ALWAYS);
        Label title = new Label(
                mission.title()
                        + switch (mission.period()) {
                            case WEEKLY -> "  •  Tuần";
                            case LIFETIME -> "  •  Tích lũy";
                            default -> "  •  Hôm nay";
                        });
        title.getStyleClass().add("mission-title");
        Label description = new Label(mission.description());
        description.setWrapText(true);
        description.getStyleClass().add("mission-description");

        HBox progressRow = new HBox(9);
        progressRow.setAlignment(Pos.CENTER_LEFT);
        StackPane track = new StackPane();
        track.setMinSize(260, 7);
        track.setPrefSize(260, 7);
        track.setMaxSize(260, 7);
        Region background = new Region();
        background.setPrefSize(260, 7);
        background.setStyle(
                "-fx-background-color: rgba(255,255,255,0.09); "
                        + "-fx-background-radius: 20;");
        Region fill = new Region();
        double ratio = Math.min(
                1.0, status.progress() / (double) mission.target());
        fill.setPrefSize(260 * ratio, 7);
        fill.setStyle(
                "-fx-background-color: linear-gradient(to right, "
                        + "#7568f7, #4f9cf8); "
                        + "-fx-background-radius: 20;");
        track.getChildren().addAll(background, fill);
        StackPane.setAlignment(background, Pos.CENTER_LEFT);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        Label count = new Label(
                formatInteger(status.progress())
                        + "/" + formatInteger(mission.target()));
        count.setStyle(
                "-fx-text-fill: #8792ac; -fx-font-size: 9.5px; "
                        + "-fx-font-weight: 900;");
        progressRow.getChildren().addAll(track, count);
        content.getChildren().addAll(title, description, progressRow);

        Label reward = new Label(
                "+" + status.effectiveRewardXu() + " Xu  •  +"
                        + mission.rewardExp() + " EXP");
        reward.getStyleClass().add("mission-reward");

        Button claim = new Button();
        claim.getStyleClass().add("mission-claim-button");
        if (!status.unlocked()) {
            claim.setText("ĐANG KHÓA");
            claim.setDisable(true);
        } else if (status.claimed()) {
            claim.setText("ĐÃ NHẬN");
            claim.setDisable(true);
        } else if (status.canClaim()) {
            claim.setText("NHẬN XU");
            claim.setOnAction(event ->
                    handleClaimMission(mission.code()));
        } else {
            claim.setText("CHƯA XONG");
            claim.setDisable(true);
        }

        card.getChildren().addAll(
                iconShell, content, reward, claim);
        return card;
    }

    private void handleClaimMission(String missionCode) {
        if (currentCustomer == null) return;
        RewardService.RewardResult result =
                rewardService.claimMission(
                        currentCustomer.getId(), missionCode);
        if (!result.success()) {
            showAlert(
                    "Nhiệm vụ",
                    result.message(),
                    Alert.AlertType.WARNING
            );
            renderMissions();
            return;
        }
        applyRewardResult(result, "Nhận thưởng nhiệm vụ");
    }

    private void applyRewardResult(
            RewardService.RewardResult result, String receiptTitle
    ) {
        currentCustomer.setWalletBalance(result.walletBalance());
        currentCustomer.setRewardPoints(result.rewardPoints());
        currentCustomer.setCustomerRank(result.customerRank());
        lblWallet.setText(
                formatXu(currentCustomer.getWalletBalance()) + " Xu");
        renderSidebarAvatar();
        renderRewardsRankOverview();
        renderCheckInWeek();
        renderAvatarFrames();
        renderMissions();
        loadHistory();

        showOperationReceipt(
                receiptTitle,
                "Phần thưởng đã được cộng an toàn vào tài khoản.",
                "+" + result.rewardXu() + " Xu  •  +"
                        + result.rewardExp() + " EXP",
                "Tuyệt vời",
                null
        );
    }

    private String formatInteger(int value) {
        return String.format("%,d", value).replace(',', '.');
    }

    private String toRgba(Color color, double alpha) {
        int red = (int) Math.round(color.getRed() * 255);
        int green = (int) Math.round(color.getGreen() * 255);
        int blue = (int) Math.round(color.getBlue() * 255);
        return "rgba(" + red + "," + green + "," + blue + ","
                + alpha + ")";
    }

    private double rankDiscount() {
        String rank = currentCustomer == null ? "Đồng" : currentCustomer.getCustomerRank();
        return RankService.discountForRank(rank);
    }

    private double getHourlyPrice(Book book) {
        return applyDiscount(Math.max(100, Math.round(book.getRentPrice() * 0.20)));
    }

    private double getDailyPrice(Book book) {
        return applyDiscount(Math.max(200, Math.round(book.getRentPrice() * 0.50)));
    }

    private double getWeeklyPrice(Book book) {
        return applyDiscount(book.getRentPrice());
    }

    private double getPermanentPrice(Book book) {
        return applyDiscount(book.getRentPrice() * 3);
    }

    private double applyDiscount(double base) {
        return Math.round(base * (1 - rankDiscount()));
    }

    private void initChatHistories() {
        chatHistories.clear();
        chatHistories.put("AI", new ArrayList<>());
        chatHistories.put("Nhân viên", new ArrayList<>());
        chatHistories.put("Manager", new ArrayList<>());
        chatHistories.get("AI").add(new ChatLine(
                false,
                "✦ Creative AI",
                "Xin chào! Mình có thể gợi ý sách, giải thích quyền lợi "
                        + "thành viên và hướng dẫn nhanh các chức năng."
        ));
        chatHistories.get("Nhân viên").add(new ChatLine(
                false,
                "◉ Trung tâm Nhân viên",
                "Nhân viên hỗ trợ giao dịch, nạp Xu, link sách, thuê/mua "
                        + "sách và vấn đề tài khoản. Hội thoại được lưu riêng."
        ));
        chatHistories.get("Manager").add(new ChatLine(
                false,
                "◆ Manager Care",
                "Manager tiếp nhận các trường hợp cần quyết định quản lý, "
                        + "khiếu nại hoặc yêu cầu đã được chuyển cấp."
        ));
    }

    private void setupChatModeButtons() {
        if (chatModeBox == null) return;
        chatModeBox.getChildren().clear();
        for (String mode : new String[]{"AI", "Nhân viên", "Manager"}) {
            Button btn = new Button(mode);
            Label icon = new Label(chatModeIcon(mode));
            icon.setStyle(
                    "-fx-text-fill: #c4baff; -fx-font-size: 12px; "
                            + "-fx-font-weight: 900;");
            btn.setGraphic(icon);
            btn.setGraphicTextGap(6);
            btn.setOnAction(e -> setChatMode(mode));
            btn.setStyle(chatModeStyle(mode.equals(currentChatMode)));
            btn.setCursor(javafx.scene.Cursor.HAND);
            chatModeBox.getChildren().add(btn);
        }
        updateChatHeader();
    }

    private void setChatMode(String mode) {
        if (AppSession.isGuestMode() && !"AI".equals(mode)) {
            showGuestAuthDialog(null, "trò chuyện riêng với " + mode.toLowerCase());
            return;
        }
        currentChatMode = mode;
        if (!chatHistories.containsKey(mode)) {
            chatHistories.put(mode, new ArrayList<>());
        }
        if (isHumanChatMode()) {
            activeSupportRequestId = findOpenSupportTicketForCurrentMode();
        } else {
            activeSupportRequestId = -1;
        }
        if (chatModeBox != null) {
            for (Node node : chatModeBox.getChildren()) {
                if (node instanceof Button b) {
                    b.setStyle(chatModeStyle(b.getText().equals(mode)));
                }
            }
        }
        updateChatHeader();
        configureCustomerChatRefresh();
        renderChatMessages();
    }

    private String chatModeIcon(String mode) {
        return switch (mode) {
            case "Nhân viên" -> "◉";
            case "Manager" -> "◆";
            default -> "✦";
        };
    }

    private void updateChatHeader() {
        if (lblChatLogo != null) {
            lblChatLogo.setText(chatModeIcon(currentChatMode));
        }
        if (lblChatTitle != null) {
            lblChatTitle.setText(switch (currentChatMode) {
                case "Nhân viên" -> "Trung tâm Nhân viên";
                case "Manager" -> "Manager Care";
                default -> "Creative AI";
            });
        }
        if (lblChatStatus != null) {
            lblChatStatus.setText(switch (currentChatMode) {
                case "Nhân viên" ->
                        "●  Đồng bộ với Nhân viên mỗi 4 giây";
                case "Manager" ->
                        "●  Ưu tiên theo hạng thành viên";
                default -> "●  Trả lời tức thì";
            });
        }
        if (txtChatInput != null) {
            txtChatInput.setPromptText(switch (currentChatMode) {
                case "Nhân viên" ->
                        "Nhắn vấn đề cần Nhân viên hỗ trợ...";
                case "Manager" ->
                        "Nhắn khiếu nại hoặc yêu cầu Manager...";
                default -> "Hỏi AI về sách và ứng dụng...";
            });
        }
    }

    private String chatModeStyle(boolean active) {
        return active
                ? "-fx-background-color: #5B5CF0; -fx-text-fill: white; -fx-font-size: 10px; "
                + "-fx-font-weight: 900; -fx-background-radius: 14; -fx-cursor: hand; -fx-padding: 7 12;"
                : "-fx-background-color: rgba(255,255,255,0.06); -fx-text-fill: #8994AF; "
                + "-fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 14; "
                + "-fx-cursor: hand; -fx-padding: 7 12;";
    }

    @FXML
    public void toggleFloatingChat() {
        isChatVisible = !isChatVisible;
        chatPanel.setVisible(isChatVisible);
        if (isChatVisible) {
            FadeTransition ft = new FadeTransition(Duration.millis(220), chatPanel);
            ft.setFromValue(0);
            ft.setToValue(1);
            TranslateTransition tt = new TranslateTransition(Duration.millis(220), chatPanel);
            tt.setFromY(20);
            tt.setToY(0);
            new ParallelTransition(ft, tt).play();
            renderChatMessages();
        }
        configureCustomerChatRefresh();
    }

    private void configureCustomerChatRefresh() {
        if (customerChatRefreshTimeline != null) {
            customerChatRefreshTimeline.stop();
            customerChatRefreshTimeline = null;
        }
        if (!isChatVisible || !isHumanChatMode()) return;

        customerChatRefreshTimeline = new Timeline(
                new KeyFrame(
                        Duration.seconds(4),
                        event -> {
                            if (isChatVisible
                                    && isHumanChatMode()
                                    && currentCustomer != null) {
                                renderCustomerSupportChat();
                            }
                        }
                )
        );
        customerChatRefreshTimeline.setCycleCount(
                Animation.INDEFINITE);
        customerChatRefreshTimeline.play();
    }

    @FXML
    public void handleSendMessage(ActionEvent event) {
        String msg = txtChatInput == null ? "" : txtChatInput.getText().trim();
        if (msg.isBlank()) return;

        if (isHumanChatMode()) {
            sendCustomerSupportChat(msg);
            txtChatInput.clear();
            return;
        }

        addUserMessage(msg);
        txtChatInput.clear();

        PauseTransition pause = new PauseTransition(Duration.millis(420));
        pause.setOnFinished(e -> addSupportMessage(labelForMode(currentChatMode), buildReply(msg)));
        pause.play();
    }

    private String buildReply(String msg) {
        String lower = msg.toLowerCase();
        return switch (currentChatMode) {
            default -> {
                if (lower.contains("kinh doanh")) {
                    yield "Bạn có thể thử Cha Giàu Cha Nghèo, Nhà Đầu Tư Thông Minh hoặc các sách đang nằm trong Top thuê/mua nhiều.";
                }
                if (lower.contains("tóm tắt")) {
                    yield "Bạn nhắn tên sách, mình sẽ tóm tắt nhanh ý chính và gợi ý cách đọc hiệu quả.";
                }
                if (lower.contains("best seller") || lower.contains("bán chạy") || lower.contains("top")) {
                    yield "Mục Top sách cửa hàng đang tách riêng Top thuê nhiều và Top mua nhiều. Bấm vào từng card để xem preview.";
                }
                if (lower.contains("nạp") || lower.contains("xu")) {
                    yield "Bạn mở avatar → Hồ sơ & đặc quyền → Nạp Xu. "
                            + "Nếu giao dịch đã thanh toán nhưng Xu chưa vào, "
                            + "hãy chuyển sang tab Nhân viên và gửi mã giao dịch.";
                }
                if (lower.contains("manager")
                        || lower.contains("khiếu nại")) {
                    yield "Bạn có thể chuyển sang tab Manager cho khiếu nại "
                            + "hoặc trường hợp cần quyết định quản lý. "
                            + "Độ ưu tiên sẽ tự tính theo hạng thành viên.";
                }
                yield "AI đã nhận câu hỏi. Mình có thể gợi ý sách theo "
                        + "thể loại, kỹ năng, mục tiêu học tập hoặc hướng dẫn "
                        + "các chức năng trong ứng dụng.";
            }
        };
    }

    private String labelForMode(String mode) {
        return switch (mode) {
            case "Nhân viên" -> "◉ Nhân viên";
            case "Manager" -> "◆ Manager";
            default -> "✦ Creative AI";
        };
    }

    private void addUserMessage(String text) {
        chatHistories.computeIfAbsent(currentChatMode, k -> new ArrayList<>()).add(new ChatLine(true, "Bạn", text));
        renderChatMessages();
    }

    private void addSupportMessage(String sender, String text) {
        chatHistories.computeIfAbsent(currentChatMode, k -> new ArrayList<>()).add(new ChatLine(false, sender, text));
        renderChatMessages();
    }

    private void renderChatMessages() {
        if (chatMessages == null) return;
        if (isHumanChatMode()) {
            renderCustomerSupportChat();
            return;
        }
        chatMessages.getChildren().clear();
        List<ChatLine> lines = chatHistories.getOrDefault(currentChatMode, new ArrayList<>());
        for (ChatLine line : lines) {
            if (line.fromUser) {
                chatMessages.getChildren().add(createUserBubble(line.text));
            } else {
                chatMessages.getChildren().add(createSupportBubble(line.sender, line.text));
            }
        }
        Platform.runLater(() -> {
            if (scrollChat != null) scrollChat.setVvalue(1.0);
        });
    }

    private HBox createUserBubble(String text) {
        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setMaxWidth(235);
        lbl.setStyle("-fx-background-color: linear-gradient(to bottom right, #6D5DFC, #4F46E5); "
                + "-fx-text-fill: white; -fx-background-radius: 16 16 4 16; -fx-padding: 10 14;");
        HBox box = new HBox(lbl);
        box.setAlignment(Pos.CENTER_RIGHT);
        return box;
    }

    private HBox createSupportBubble(String sender, String text) {
        Label senderLabel = new Label(sender);
        senderLabel.setStyle("-fx-text-fill: #7E89A6; -fx-font-size: 10px; -fx-font-weight: bold;");
        Label msg = new Label(text);
        msg.setWrapText(true);
        msg.setMaxWidth(245);
        msg.setStyle("-fx-background-color: rgba(255,255,255,0.07); -fx-text-fill: #E4E9F6; "
                + "-fx-background-radius: 16 16 16 4; -fx-padding: 10 14; "
                + "-fx-border-color: rgba(255,255,255,0.06); -fx-border-radius: 16 16 16 4;");
        VBox bubble = new VBox(4, senderLabel, msg);
        HBox box = new HBox(bubble);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }


    private boolean isHumanChatMode() {
        return "Nhân viên".equals(currentChatMode)
                || "Manager".equals(currentChatMode);
    }

    private String humanIssueTypeForCurrentMode() {
        return SupportRoutingService.issueTypeForMode(
                currentChatMode);
    }

    private int findOpenSupportTicketForCurrentMode() {
        if (currentCustomer == null) return -1;
        String sql = "SELECT id FROM supportrequest WHERE customerID=? "
                + "AND issueType=? "
                + "AND COALESCE(status,'Mới') NOT IN ('Đã hoàn thành','Đã đóng','Closed') "
                + "ORDER BY createdAt DESC LIMIT 1";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, currentCustomer.getId());
            ps.setString(2, humanIssueTypeForCurrentMode());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    private int getOrCreateSupportTicketForChat(String firstMessage) {
        if (currentCustomer == null) return -1;

        int openId = findOpenSupportTicketForCurrentMode();
        if (openId > 0) return openId;

        String issueType = humanIssueTypeForCurrentMode();
        String title = SupportRoutingService.titleForMode(
                currentChatMode);
        String detail = firstMessage == null || firstMessage.isBlank() ? title : firstMessage;
        String targetRole =
                SupportRoutingService.targetRoleForMode(
                        currentChatMode);
        String priority =
                SupportRoutingService.priorityForRank(
                        currentCustomer.getCustomerRank(),
                        targetRole
                );
        String channel = SupportRoutingService.channelForMode(
                currentChatMode);

        String sql = "INSERT INTO supportrequest("
                + "customerID, relatedTransactionID, issueType, title, "
                + "details, status, priority, channel, targetRole, routedAt"
                + ") VALUES(?, NULL, ?, ?, ?, 'Mới', ?, ?, ?, NOW())";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, currentCustomer.getId());
            ps.setString(2, issueType);
            ps.setString(3, title);
            ps.setString(4, detail);
            ps.setString(5, priority);
            ps.setString(6, channel);
            ps.setString(7, targetRole);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    private void sendCustomerSupportChat(String msg) {
        activeSupportRequestId = getOrCreateSupportTicketForChat(msg);
        if (activeSupportRequestId <= 0) {
            addSupportMessage(labelForMode(currentChatMode), "Không tạo được ticket hỗ trợ. Bạn thử lại sau nhé.");
            return;
        }

        insertCustomerSupportMessage(activeSupportRequestId, msg);
        renderCustomerSupportChat();
    }

    private void insertCustomerSupportMessage(int requestId, String msg) {
        if (currentCustomer == null || requestId <= 0 || msg == null || msg.isBlank()) return;
        if (!isSupportRequestOpenForCustomer(requestId)) return;

        String insert = "INSERT INTO supportmessage(requestID, customerID, senderType, senderName, message, isRead) VALUES(?, ?, 'CUSTOMER', ?, ?, 0)";
        String update = "UPDATE supportrequest SET status='Mới', lastReplyAt=NOW() WHERE id=? AND COALESCE(status,'Mới') NOT IN ('Đã hoàn thành','Đã đóng','Closed')";
        try (Connection conn = DBConnect.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(insert)) {
                ps.setInt(1, requestId);
                ps.setInt(2, currentCustomer.getId());
                ps.setString(3, currentCustomer.getName() == null ? currentCustomer.getUsername() : currentCustomer.getName());
                ps.setString(4, msg);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(update)) {
                ps.setInt(1, requestId);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean isSupportRequestOpenForCustomer(int requestId) {
        String sql = "SELECT 1 FROM supportrequest "
                + "WHERE id=? AND customerID=? "
                + "AND COALESCE(status,'Mới') NOT IN "
                + "('Đã hoàn thành','Đã đóng','Closed')";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, currentCustomer.getId());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void renderCustomerSupportChat() {
        chatMessages.getChildren().clear();

        if (activeSupportRequestId <= 0) {
            activeSupportRequestId = findOpenSupportTicketForCurrentMode();
        }

        if (activeSupportRequestId <= 0) {
            chatMessages.getChildren().add(createSupportBubble(labelForMode(currentChatMode),
                    "Bạn đang chat với " + currentChatMode
                            + ". Nhắn câu hỏi đầu tiên để tạo cuộc trò chuyện "
                            + "riêng. Hệ thống sẽ tự chuyển đúng bộ phận."));
            return;
        }

        String sql = "SELECT * FROM supportmessage WHERE requestID=? ORDER BY createdAt ASC";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, activeSupportRequestId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean has = false;
                while (rs.next()) {
                    has = true;
                    String senderType = rs.getString("senderType");
                    String senderName = rs.getString("senderName");
                    String message = rs.getString("message");

                    if ("CUSTOMER".equalsIgnoreCase(senderType)) {
                        chatMessages.getChildren().add(createUserBubble(message));
                    } else {
                        chatMessages.getChildren().add(createSupportBubble(
                                senderName == null || senderName.isBlank() ? labelForMode(currentChatMode) : senderName,
                                message
                        ));
                    }
                }
                if (!has) {
                    chatMessages.getChildren().add(createSupportBubble(labelForMode(currentChatMode),
                            "Ticket đã tạo. Bạn hãy nhắn vấn đề cần hỗ trợ."));
                }
            }

            try (PreparedStatement read = conn.prepareStatement(
                    "UPDATE supportmessage SET isRead=1, readAt=NOW() "
                            + "WHERE requestID=? AND senderType "
                            + "IN ('EMPLOYEE','MANAGER','ADMIN')")) {
                read.setInt(1, activeSupportRequestId);
                read.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
            chatMessages.getChildren().add(createSupportBubble(labelForMode(currentChatMode),
                    "Không tải được chat hỗ trợ. Bạn thử mở lại chat nhé."));
        }

        Platform.runLater(() -> {
            if (scrollChat != null) scrollChat.setVvalue(1.0);
        });
    }

    private void updateMenuButtonUI(Button btn, boolean active) {
        if (btn == null) return;
        btn.getStyleClass().remove("active");
        if (active) btn.getStyleClass().add("active");
    }

    private void configureSidebarLayout() {
        if (sidebar == null) return;
        sidebar.setManaged(true);
        sidebar.setVisible(true);
        sidebar.setOpacity(1);
        sidebar.setTranslateX(0);
        sidebar.setMinWidth(SIDEBAR_EXPANDED_WIDTH);
        sidebar.setPrefWidth(SIDEBAR_EXPANDED_WIDTH);
        sidebar.setMaxWidth(SIDEBAR_EXPANDED_WIDTH);

        Rectangle sidebarClip = new Rectangle();
        sidebarClip.widthProperty().bind(sidebar.widthProperty());
        sidebarClip.heightProperty().bind(sidebar.heightProperty());
        sidebar.setClip(sidebarClip);
    }

    @FXML
    public void toggleSidebar() {
        if (sidebar == null) return;
        if (sidebarLayoutAnimation != null
                && sidebarLayoutAnimation.getStatus()
                == Animation.Status.RUNNING) {
            return;
        }

        boolean collapsing = isSidebarExpanded;
        isSidebarExpanded = !collapsing;

        if (!collapsing) {
            sidebar.setManaged(true);
            sidebar.setVisible(true);
            sidebar.setMinWidth(0);
            sidebar.setPrefWidth(0);
            sidebar.setMaxWidth(0);
            sidebar.setOpacity(0);
            sidebar.setTranslateX(-20);
        }

        double targetWidth =
                collapsing ? 0 : SIDEBAR_EXPANDED_WIDTH;
        double targetOpacity = collapsing ? 0 : 1;
        double targetTranslate = collapsing ? -20 : 0;

        sidebarLayoutAnimation = new Timeline(
                new KeyFrame(
                        Duration.millis(240),
                        new KeyValue(
                                sidebar.minWidthProperty(),
                                targetWidth,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.prefWidthProperty(),
                                targetWidth,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.maxWidthProperty(),
                                targetWidth,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.opacityProperty(),
                                targetOpacity,
                                Interpolator.EASE_BOTH),
                        new KeyValue(
                                sidebar.translateXProperty(),
                                targetTranslate,
                                Interpolator.EASE_BOTH)
                )
        );
        sidebarLayoutAnimation.setOnFinished(event -> {
            if (collapsing) {
                sidebar.setVisible(false);
                sidebar.setManaged(false);
                sidebar.setTranslateX(0);
            } else {
                sidebar.setMinWidth(SIDEBAR_EXPANDED_WIDTH);
                sidebar.setPrefWidth(SIDEBAR_EXPANDED_WIDTH);
                sidebar.setMaxWidth(SIDEBAR_EXPANDED_WIDTH);
                sidebar.setOpacity(1);
                sidebar.setTranslateX(0);
            }
        });
        sidebarLayoutAnimation.play();
    }

    @FXML
    public void handleLogout(ActionEvent e) {
        try {
            if (rewardsClockTimeline != null) rewardsClockTimeline.stop();
            if (sidebarRankPulse != null) sidebarRankPulse.stop();
            if (sidebarRankSpin != null) sidebarRankSpin.stop();
            if (rewardsRankPulse != null) rewardsRankPulse.stop();
            if (rewardsRankSpin != null) rewardsRankSpin.stop();
            if (wheelSpinAnimation != null) {
                wheelSpinAnimation.stop();
            }
            if (sidebarLayoutAnimation != null) {
                sidebarLayoutAnimation.stop();
            }
            if (customerChatRefreshTimeline != null) {
                customerChatRefreshTimeline.stop();
            }
            if (customerSupportStatusTimeline != null) {
                customerSupportStatusTimeline.stop();
            }
            if (smoothScrollTimer != null) {
                smoothScrollTimer.stop();
            }
            disposeHomeBannerMedia();
            smoothScrollTimerRunning = false;
            smoothScrollLastFrame = 0;
            scrollTargets.clear();
            currentCustomer = null;
            rewardsDisplayedDate = null;
            activeSupportRequestId = -1;
            chatHistories.clear();
            AdminController.loggedInCustomerUser = "";
            AppSession.reset();
            URL url = getClass().getResource("/qlchs.fxml/login.fxml");
            if (url == null) url = getClass().getResource("/qlchs/fxml/login.fxml");
            if (url == null) {
                showAlert("Lỗi", "Không tìm thấy giao diện đăng nhập.", Alert.AlertType.ERROR);
                return;
            }
            Parent root = FXMLLoader.load(url);
            Stage stage = (Stage) ((Node) e.getSource()).getScene().getWindow();
            stage.setMaximized(false);
            stage.setScene(new Scene(root, 1180, 700));
            stage.setTitle("Creative Book • Đăng nhập");
            stage.setMinWidth(980);
            stage.setMinHeight(620);
            stage.setWidth(1180);
            stage.setHeight(700);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi", "Không thể đăng xuất: " + ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private void openBookAndTrack(Book book) {
        if (book == null) return;
        String url = book.getReadLink();
        if (url != null && !url.isBlank() && currentCustomer != null) {
            rewardService.recordReadEvent(
                    currentCustomer.getId(), book.getBookId());
        }
        openBrowserLink(url);
        if (rewardsView != null && rewardsView.isVisible()) {
            renderMissions();
        }
    }

    private void openBrowserLink(String url) {
        try {
            if (url == null || url.isBlank()) {
                showAlert("Thiếu link", "Sách này hiện chưa có link đọc hợp lệ.", Alert.AlertType.WARNING);
                return;
            }
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                Runtime.getRuntime().exec(new String[]{"rundll32", "url.dll,FileProtocolHandler", url});
            } else if (os.contains("mac")) {
                Runtime.getRuntime().exec(new String[]{"open", url});
            } else {
                Runtime.getRuntime().exec(new String[]{"xdg-open", url});
            }
        } catch (Exception e) {
            showAlert("Lỗi mở link", "Không thể mở link đọc sách. " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private Stage getCurrentStage() {
        return mainViewStack != null && mainViewStack.getScene() != null ? (Stage) mainViewStack.getScene().getWindow() : null;
    }

    private Button solidButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle(ThemeUtil.button(color, "white"));
        return btn;
    }

    private Button ghostButton(String text) {
        Button btn = new Button(text);
        btn.setStyle(ThemeUtil.ghostButton());
        return btn;
    }

    private String formatXu(double xu) {
        return String.format("%,.0f", xu);
    }

    private String formatVnd(double money) {
        return String.format("%,.0f VNĐ", money);
    }

    private String toRGBCode(Color color) {
        return String.format("#%02X%02X%02X",
                (int) (color.getRed() * 255),
                (int) (color.getGreen() * 255),
                (int) (color.getBlue() * 255));
    }

    private void hideInternalScrollBars() {
        if (mainViewStack == null) return;
        mainViewStack.lookupAll(".scroll-bar").forEach(node -> {
            node.setOpacity(0.0);
            node.setManaged(false);
            node.setVisible(false);
        });
        if (chatPanel != null) {
            chatPanel.lookupAll(".scroll-bar").forEach(node -> {
                node.setOpacity(0.0);
                node.setManaged(false);
                node.setVisible(false);
            });
        }
    }

    private void tuneScrolling() {
        speedUpScroll(scrollStore, 0.044);
        speedUpScroll(scrollLibrary, 0.052);
        speedUpScroll(scrollHistory, 0.058);
        speedUpScroll(scrollRewards, 0.052);
        speedUpScroll(scrollChat, 0.070);
    }

    private void speedUpScroll(ScrollPane pane, double step) {
        if (pane == null) return;
        pane.addEventFilter(ScrollEvent.SCROLL, e -> {
            if (e.getDeltaY() == 0) return;
            double base = scrollTargets.getOrDefault(
                    pane, pane.getVvalue());
            double wheelStrength = Math.max(
                    0.70, Math.min(2.35,
                            Math.abs(e.getDeltaY()) / 40.0));
            double next = base + (e.getDeltaY() < 0
                    ? step * wheelStrength
                    : -step * wheelStrength);
            double target = Math.max(
                    0, Math.min(1, next));

            scrollTargets.put(pane, target);
            startSmoothScrollTimer();
            e.consume();
        });
    }

    private void startSmoothScrollTimer() {
        if (smoothScrollTimer == null) {
            smoothScrollTimer = new AnimationTimer() {
                @Override
                public void handle(long now) {
                    if (scrollTargets.isEmpty()) {
                        stop();
                        smoothScrollTimerRunning = false;
                        smoothScrollLastFrame = 0;
                        return;
                    }

                    double frameMillis = smoothScrollLastFrame == 0
                            ? 16.67
                            : Math.min(40,
                                    (now - smoothScrollLastFrame)
                                            / 1_000_000.0);
                    smoothScrollLastFrame = now;
                    double blend = Math.min(
                            0.38, Math.max(0.14,
                                    frameMillis / 72.0));

                    var iterator = scrollTargets.entrySet().iterator();
                    while (iterator.hasNext()) {
                        Map.Entry<ScrollPane, Double> entry =
                                iterator.next();
                        ScrollPane pane = entry.getKey();
                        double current = pane.getVvalue();
                        double target = entry.getValue();
                        double distance = target - current;
                        if (Math.abs(distance) < 0.00045) {
                            pane.setVvalue(target);
                            iterator.remove();
                        } else {
                            pane.setVvalue(
                                    current + distance * blend);
                        }
                    }
                }
            };
        }
        if (!smoothScrollTimerRunning) {
            smoothScrollLastFrame = 0;
            smoothScrollTimerRunning = true;
            smoothScrollTimer.start();
        }
    }

    private void configureHomeScrollPerformance() {
        if (homeBannerPlayer == null) {
            cacheForScrolling(heroCarouselContainer);
        } else if (heroCarouselContainer != null) {
            // MediaView cần render khung hình trực tiếp; cache cả
            // banner sẽ làm video giật hoặc đứng hình khi cuộn.
            heroCarouselContainer.setCache(false);
        }
        cacheForScrolling(bestSellerContainer);
        if (heroBackdropImage != null) {
            heroBackdropImage.setCache(true);
            heroBackdropImage.setCacheHint(CacheHint.SPEED);
        }
    }

    private void cacheForScrolling(Node node) {
        if (node == null) return;
        node.setCache(true);
        node.setCacheHint(CacheHint.SPEED);
    }

}
