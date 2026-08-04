package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Quản lý điểm danh và nhiệm vụ bằng thời gian của MySQL.
 *
 * Mọi thao tác nhận thưởng đều chạy trong transaction và được bảo vệ bằng
 * UNIQUE KEY, vì vậy bấm nhiều lần hoặc mở nhiều cửa sổ cũng không thể nhận
 * trùng phần thưởng.
 */
public final class RewardService {

    public enum CheckInState {
        CLAIMED, TODAY, MISSED, FUTURE
    }

    public enum MissionPeriod {
        DAILY, WEEKLY, LIFETIME
    }

    public record CheckInDay(
            LocalDate date,
            String dayLabel,
            int rewardXu,
            CheckInState state
    ) {
    }

    public record MissionDefinition(
            String code,
            String title,
            String description,
            String icon,
            MissionPeriod period,
            int target,
            int rewardXu,
            int rewardExp,
            int group
    ) {
    }

    public record MissionProgress(
            MissionDefinition mission,
            int progress,
            boolean claimed,
            boolean canClaim,
            int effectiveRewardXu,
            boolean unlocked
    ) {
    }

    public record RewardResult(
            boolean success,
            String message,
            double walletBalance,
            int rewardPoints,
            String customerRank,
            int rewardXu,
            int rewardExp
    ) {
    }

    private record CustomerBalance(
            double wallet,
            int points,
            String rank
    ) {
    }

    private static final int DAILY_CHECK_IN_EXP = 5;

    private static final List<MissionDefinition> MISSIONS = List.of(
            new MissionDefinition(
                    "VIEW_3_BOOKS",
                    "Nhà thám hiểm tri thức",
                    "Xem chi tiết 3 cuốn sách khác nhau trong hôm nay.",
                    "⌕",
                    MissionPeriod.DAILY,
                    3,
                    20,
                    2,
                    1
            ),
            new MissionDefinition(
                    "READ_1_BOOK",
                    "Mở trang sách",
                    "Mở đọc một cuốn sách đã mua hoặc đang thuê.",
                    "▤",
                    MissionPeriod.DAILY,
                    1,
                    30,
                    3,
                    1
            ),
            new MissionDefinition(
                    "RENT_OR_BUY_1",
                    "Ủng hộ tác giả",
                    "Thuê hoặc mua ít nhất một cuốn sách trong hôm nay.",
                    "◇",
                    MissionPeriod.DAILY,
                    1,
                    80,
                    8,
                    1
            ),
            new MissionDefinition(
                    "CHECKIN_TODAY",
                    "Mở quà hôm nay",
                    "Điểm danh đúng ngày và nhận quà trong lịch tuần.",
                    "✓",
                    MissionPeriod.DAILY,
                    1,
                    40,
                    4,
                    1
            ),
            new MissionDefinition(
                    "CHECKIN_5_WEEK",
                    "Kiên trì cả tuần",
                    "Điểm danh ít nhất 5 ngày từ Thứ 2 đến Chủ nhật.",
                    "✦",
                    MissionPeriod.WEEKLY,
                    5,
                    150,
                    10,
                    1
            ),
            new MissionDefinition(
                    "OPEN_PROFILE",
                    "Khám phá hồ sơ thành viên",
                    "Mở Hồ sơ & đặc quyền ít nhất một lần.",
                    "◎",
                    MissionPeriod.LIFETIME,
                    1,
                    250,
                    20,
                    2
            ),
            new MissionDefinition(
                    "TOPUP_10000",
                    "Kho Xu Khởi Sắc",
                    "Tổng số Xu đã nạp đạt 10.000 Xu.",
                    "◈",
                    MissionPeriod.LIFETIME,
                    10_000,
                    500,
                    40,
                    2
            ),
            new MissionDefinition(
                    "TOPUP_30000",
                    "Kho Xu Rực Rỡ",
                    "Tổng số Xu đã nạp đạt 30.000 Xu.",
                    "◈",
                    MissionPeriod.LIFETIME,
                    30_000,
                    1_200,
                    90,
                    2
            ),
            new MissionDefinition(
                    "TOPUP_70000",
                    "Kho Xu Bạch Kim",
                    "Tổng số Xu đã nạp đạt 70.000 Xu.",
                    "◆",
                    MissionPeriod.LIFETIME,
                    70_000,
                    3_000,
                    180,
                    2
            ),
            new MissionDefinition(
                    "TOPUP_150000",
                    "Kho Xu Kim Cương",
                    "Tổng số Xu đã nạp đạt 150.000 Xu.",
                    "✦",
                    MissionPeriod.LIFETIME,
                    150_000,
                    8_000,
                    400,
                    2
            )
    );

    private static final String ADVANCED_STAGE =
            "ADVANCED_MISSIONS";

    public void ensureSchema() {
        try (Connection conn = DBConnect.getConnection();
             Statement statement = conn.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS daily_checkin (
                        checkinID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        checkinDate DATE NOT NULL,
                        rewardXu DECIMAL(18,2) NOT NULL DEFAULT 0,
                        rewardExp INT NOT NULL DEFAULT 0,
                        claimedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (checkinID),
                        UNIQUE KEY uk_daily_checkin_customer_date (customerID, checkinDate),
                        KEY idx_daily_checkin_date (checkinDate)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);

            /*
             * Bảng chuẩn từ phiên bản Phúc lợi V2. Dùng bảng riêng giúp sửa
             * dứt điểm những database cũ từng đặt UNIQUE chỉ trên checkinDate,
             * khiến tài khoản thứ hai không thể điểm danh cùng ngày.
             */
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS customer_daily_checkin (
                        checkinID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        checkinDate DATE NOT NULL,
                        rewardXu DECIMAL(18,2) NOT NULL DEFAULT 0,
                        rewardExp INT NOT NULL DEFAULT 0,
                        claimedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (checkinID),
                        UNIQUE KEY uk_customer_checkin_date
                            (customerID, checkinDate),
                        KEY idx_customer_checkin_week
                            (customerID, checkinDate)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);

            migrateLegacyCheckIns(statement);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS mission_event (
                        eventID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        eventCode VARCHAR(50) NOT NULL,
                        targetID INT NOT NULL DEFAULT 0,
                        eventDate DATE NOT NULL,
                        createdAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (eventID),
                        UNIQUE KEY uk_mission_event_daily
                            (customerID, eventCode, targetID, eventDate),
                        KEY idx_mission_event_lookup
                            (customerID, eventCode, eventDate)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS mission_claim (
                        claimID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        missionCode VARCHAR(50) NOT NULL,
                        periodKey VARCHAR(30) NOT NULL,
                        rewardXu DECIMAL(18,2) NOT NULL DEFAULT 0,
                        rewardExp INT NOT NULL DEFAULT 0,
                        claimedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (claimID),
                        UNIQUE KEY uk_mission_claim
                            (customerID, missionCode, periodKey),
                        KEY idx_mission_claim_customer (customerID, claimedAt)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS customer_mission_stage (
                        customerID INT NOT NULL,
                        stageCode VARCHAR(40) NOT NULL,
                        unlockedAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (customerID, stageCode),
                        KEY idx_mission_stage_unlocked (unlockedAt)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Không thể khởi tạo dữ liệu điểm danh và nhiệm vụ.", e);
        }
    }

    public LocalDateTime getVietnamNow() {
        try (Connection conn = DBConnect.getConnection()) {
            return getVietnamNow(conn);
        } catch (SQLException e) {
            return LocalDateTime.now();
        }
    }

    public List<CheckInDay> loadCurrentWeek(int customerId) {
        List<CheckInDay> result = new ArrayList<>();
        try (Connection conn = DBConnect.getConnection()) {
            LocalDate today = getVietnamNow(conn).toLocalDate();
            String customerRank = loadCustomerRank(conn, customerId);
            LocalDate monday = today.with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate sunday = monday.plusDays(6);
            Map<LocalDate, Integer> claimedRewards =
                    loadClaimedRewards(
                    conn, customerId, monday, sunday);

            for (int i = 0; i < 7; i++) {
                LocalDate date = monday.plusDays(i);
                CheckInState state;
                if (claimedRewards.containsKey(date)) {
                    state = CheckInState.CLAIMED;
                } else if (date.isBefore(today)) {
                    state = CheckInState.MISSED;
                } else if (date.equals(today)) {
                    state = CheckInState.TODAY;
                } else {
                    state = CheckInState.FUTURE;
                }
                int displayedReward = claimedRewards.getOrDefault(
                        date,
                        RankService.applyRewardBonus(
                                checkInReward(date.getDayOfWeek()),
                                customerRank)
                );
                result.add(new CheckInDay(
                        date,
                        vietnameseDayLabel(date.getDayOfWeek()),
                        displayedReward,
                        state
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể tải lịch điểm danh.", e);
        }
        return result;
    }

    public List<MissionProgress> loadMissions(int customerId) {
        List<MissionProgress> result = new ArrayList<>();
        try (Connection conn = DBConnect.getConnection()) {
            LocalDate today = getVietnamNow(conn).toLocalDate();
            String customerRank = loadCustomerRank(conn, customerId);
            boolean advancedUnlocked =
                    unlockAdvancedIfEligible(
                            conn, customerId);
            for (MissionDefinition mission : MISSIONS) {
                int progress = loadMissionProgress(
                        conn, customerId, mission, today);
                String periodKey = periodKey(mission.period(), today);
                Integer claimedReward = loadMissionClaimReward(
                        conn, customerId, mission.code(), periodKey);
                boolean claimed = claimedReward != null;
                boolean unlocked = mission.group() == 1
                        || advancedUnlocked;
                result.add(new MissionProgress(
                        mission,
                        Math.min(progress, mission.target()),
                        claimed,
                        unlocked && !claimed
                                && progress >= mission.target(),
                        claimed
                                ? claimedReward
                                : RankService.applyRewardBonus(
                                        mission.rewardXu(),
                                        customerRank),
                        unlocked
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể tải nhiệm vụ.", e);
        }
        return result;
    }

    public void recordReadEvent(int customerId, int bookId) {
        recordEvent(customerId, bookId, "READ_BOOK");
    }

    public void recordCommerceEvent(int customerId, int bookId) {
        recordEvent(customerId, bookId, "COMMERCE_BOOK");
    }

    public void recordProfileVisit(int customerId) {
        recordEvent(customerId, 0, "PROFILE_VISIT");
    }

    private void recordEvent(
            int customerId, int targetId, String eventCode
    ) {
        if (customerId <= 0 || targetId < 0) return;
        String sql = """
                INSERT IGNORE INTO mission_event(
                    customerID, eventCode, targetID, eventDate, createdAt
                ) VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection conn = DBConnect.getConnection()) {
            LocalDateTime now = getVietnamNow(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, customerId);
                ps.setString(2, eventCode);
                ps.setInt(3, targetId);
                ps.setObject(4, now.toLocalDate());
                ps.setTimestamp(5, Timestamp.valueOf(now));
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public RewardResult claimTodayCheckIn(int customerId) {
        if (customerId <= 0) {
            return failed("Tài khoản khách hàng không hợp lệ.");
        }

        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                LocalDateTime now = getVietnamNow(conn);
                LocalDate today = now.toLocalDate();
                CustomerBalance customer = lockCustomer(conn, customerId);
                if (customer == null) {
                    conn.rollback();
                    return failed("Không tìm thấy tài khoản khách hàng.");
                }
                int rewardXu = RankService.applyRewardBonus(
                        checkInReward(today.getDayOfWeek()),
                        customer.rank());

                insertDailyCheckIn(
                        conn, customerId, today, rewardXu, now);
                RewardResult result = applyReward(
                        conn,
                        customerId,
                        customer,
                        rewardXu,
                        DAILY_CHECK_IN_EXP,
                        "Điểm Danh",
                        "Quà điểm danh " + vietnameseDayLabel(today.getDayOfWeek())
                );
                conn.commit();
                return result;
            } catch (SQLIntegrityConstraintViolationException duplicate) {
                conn.rollback();
                return failed("Hôm nay bạn đã điểm danh rồi.");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return failed("Điểm danh chưa thành công. Vui lòng thử lại.");
        }
    }

    public RewardResult claimMission(int customerId, String missionCode) {
        MissionDefinition mission = missionByCode(missionCode);
        if (customerId <= 0 || mission == null) {
            return failed("Nhiệm vụ không hợp lệ.");
        }

        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                LocalDateTime now = getVietnamNow(conn);
                LocalDate today = now.toLocalDate();
                if (mission.group() > 1
                        && !isAdvancedUnlocked(
                                conn, customerId)) {
                    conn.rollback();
                    return failed(
                            "Hãy nhận đủ 5 nhiệm vụ Khởi động "
                                    + "để mở nhóm Nâng cao.");
                }
                int progress = loadMissionProgress(
                        conn, customerId, mission, today);
                if (progress < mission.target()) {
                    conn.rollback();
                    return failed("Nhiệm vụ chưa hoàn thành.");
                }

                CustomerBalance customer = lockCustomer(conn, customerId);
                if (customer == null) {
                    conn.rollback();
                    return failed("Không tìm thấy tài khoản khách hàng.");
                }
                int effectiveRewardXu = RankService.applyRewardBonus(
                        mission.rewardXu(), customer.rank());

                insertMissionClaim(
                        conn, customerId, mission, effectiveRewardXu,
                        today, now);
                RewardResult result = applyReward(
                        conn,
                        customerId,
                        customer,
                        effectiveRewardXu,
                        mission.rewardExp(),
                        "Nhiệm vụ",
                        "Hoàn thành nhiệm vụ: " + mission.title()
                );
                if (mission.group() == 1) {
                    unlockAdvancedIfEligible(
                            conn, customerId);
                }
                conn.commit();
                return result;
            } catch (SQLIntegrityConstraintViolationException duplicate) {
                conn.rollback();
                return failed("Phần thưởng nhiệm vụ này đã được nhận.");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return failed("Chưa thể nhận thưởng. Vui lòng thử lại.");
        }
    }

    private void insertDailyCheckIn(
            Connection conn,
            int customerId,
            LocalDate today,
            int rewardXu,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO customer_daily_checkin(
                    customerID, checkinDate, rewardXu, rewardExp, claimedAt
                ) VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setObject(2, today);
            ps.setInt(3, rewardXu);
            ps.setInt(4, DAILY_CHECK_IN_EXP);
            ps.setTimestamp(5, Timestamp.valueOf(now));
            ps.executeUpdate();
        }
    }

    private void insertMissionClaim(
            Connection conn,
            int customerId,
            MissionDefinition mission,
            int effectiveRewardXu,
            LocalDate today,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO mission_claim(
                    customerID, missionCode, periodKey,
                    rewardXu, rewardExp, claimedAt
                ) VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, mission.code());
            ps.setString(3, periodKey(mission.period(), today));
            ps.setInt(4, effectiveRewardXu);
            ps.setInt(5, mission.rewardExp());
            ps.setTimestamp(6, Timestamp.valueOf(now));
            ps.executeUpdate();
        }
    }

    private RewardResult applyReward(
            Connection conn,
            int customerId,
            CustomerBalance customer,
            int rewardXu,
            int rewardExp,
            String transactionType,
            String description
    ) throws SQLException {
        double newWallet = customer.wallet() + rewardXu;
        int newPoints = customer.points() + rewardExp;
        double lifetimeTopupXu = MembershipService.loadLifetimeTopupXu(
                conn, customerId);
        String newRank = RankService.rankFor(
                newPoints, lifetimeTopupXu);

        String updateCustomer = """
                UPDATE customer
                SET walletBalance = ?, rewardPoints = ?, customerRank = ?
                WHERE customerID = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(updateCustomer)) {
            ps.setDouble(1, newWallet);
            ps.setInt(2, newPoints);
            ps.setString(3, newRank);
            ps.setInt(4, customerId);
            ps.executeUpdate();
        }

        String insertHistory = """
                INSERT INTO transactionhistory(
                    customerID, transType, amount, transDate, description
                ) VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(insertHistory)) {
            ps.setInt(1, customerId);
            ps.setString(2, transactionType);
            ps.setInt(3, rewardXu);
            ps.setTimestamp(4, Timestamp.valueOf(getVietnamNow(conn)));
            ps.setString(5, description);
            ps.executeUpdate();
        }

        return new RewardResult(
                true,
                "Nhận thưởng thành công.",
                newWallet,
                newPoints,
                newRank,
                rewardXu,
                rewardExp
        );
    }

    private CustomerBalance lockCustomer(
            Connection conn, int customerId
    ) throws SQLException {
        String sql = """
                SELECT walletBalance, rewardPoints, customerRank
                FROM customer
                WHERE customerID = ?
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new CustomerBalance(
                        rs.getDouble("walletBalance"),
                        rs.getInt("rewardPoints"),
                        rs.getString("customerRank")
                );
            }
        }
    }

    private String loadCustomerRank(
            Connection conn, int customerId
    ) throws SQLException {
        String sql = """
                SELECT customerRank
                FROM customer
                WHERE customerID = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return RankService.BRONZE;
                String rank = rs.getString("customerRank");
                return rank == null || rank.isBlank()
                        ? RankService.BRONZE : rank;
            }
        }
    }

    private int loadMissionProgress(
            Connection conn,
            int customerId,
            MissionDefinition mission,
            LocalDate today
    ) throws SQLException {
        return switch (mission.code()) {
            case "VIEW_3_BOOKS" -> countDistinctBookViews(
                    conn, customerId, today);
            case "READ_1_BOOK" -> countReadEvents(
                    conn, customerId, today);
            case "RENT_OR_BUY_1" -> countCommerceEvents(
                    conn, customerId, today);
            case "CHECKIN_TODAY" -> countTodayCheckIn(
                    conn, customerId, today);
            case "CHECKIN_5_WEEK" -> countWeeklyCheckIns(
                    conn, customerId, today);
            case "OPEN_PROFILE" -> countProfileVisits(
                    conn, customerId);
            case "TOPUP_10000", "TOPUP_30000",
                    "TOPUP_70000", "TOPUP_150000" ->
                    countLifetimeTopup(conn, customerId);
            default -> 0;
        };
    }

    private int countDistinctBookViews(
            Connection conn, int customerId, LocalDate today
    ) throws SQLException {
        String sql = """
                SELECT COUNT(DISTINCT bookID)
                FROM bookviewhistory
                WHERE customerID = ?
                  AND viewedAt >= ?
                  AND viewedAt < ?
                """;
        return singleCount(
                conn,
                sql,
                customerId,
                Timestamp.valueOf(today.atStartOfDay()),
                Timestamp.valueOf(today.plusDays(1).atStartOfDay())
        );
    }

    private int countReadEvents(
            Connection conn, int customerId, LocalDate today
    ) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM mission_event
                WHERE customerID = ?
                  AND eventCode = 'READ_BOOK'
                  AND eventDate = ?
                """;
        return singleCount(conn, sql, customerId, today);
    }

    private int countCommerceEvents(
            Connection conn, int customerId, LocalDate today
    ) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM mission_event
                WHERE customerID = ?
                  AND eventCode = 'COMMERCE_BOOK'
                  AND eventDate = ?
                """;
        return singleCount(conn, sql, customerId, today);
    }

    private int countWeeklyCheckIns(
            Connection conn, int customerId, LocalDate today
    ) throws SQLException {
        LocalDate monday = today.with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        String sql = """
                SELECT COUNT(*)
                FROM customer_daily_checkin
                WHERE customerID = ?
                  AND checkinDate BETWEEN ? AND ?
                """;
        return singleCount(
                conn, sql, customerId, monday, monday.plusDays(6));
    }

    private int countTodayCheckIn(
            Connection conn, int customerId, LocalDate today
    ) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM customer_daily_checkin
                WHERE customerID = ?
                  AND checkinDate = ?
                """;
        return singleCount(conn, sql, customerId, today);
    }

    private int countProfileVisits(
            Connection conn, int customerId
    ) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM mission_event
                WHERE customerID = ?
                  AND eventCode = 'PROFILE_VISIT'
                """;
        return Math.min(1, singleCount(
                conn, sql, customerId));
    }

    private int countLifetimeTopup(
            Connection conn, int customerId
    ) throws SQLException {
        double lifetimeTopup =
                MembershipService.loadLifetimeTopupXu(
                        conn, customerId);
        return (int) Math.min(
                Integer.MAX_VALUE,
                Math.floor(Math.max(0, lifetimeTopup))
        );
    }

    private boolean unlockAdvancedIfEligible(
            Connection conn,
            int customerId
    ) throws SQLException {
        if (isAdvancedUnlocked(conn, customerId)) {
            return true;
        }

        int claimedStarterMissions = 0;
        for (MissionDefinition mission : MISSIONS) {
            if (mission.group() != 1) continue;
            if (hasAnyMissionClaim(
                    conn,
                    customerId,
                    mission.code())) {
                claimedStarterMissions++;
            }
        }

        if (claimedStarterMissions < 5) return false;

        String sql = """
                INSERT IGNORE INTO customer_mission_stage(
                    customerID, stageCode, unlockedAt
                ) VALUES (?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, ADVANCED_STAGE);
            ps.setTimestamp(
                    3, Timestamp.valueOf(getVietnamNow(conn)));
            ps.executeUpdate();
        }
        return true;
    }

    private boolean hasAnyMissionClaim(
            Connection conn,
            int customerId,
            String missionCode
    ) throws SQLException {
        String sql = """
                SELECT 1
                FROM mission_claim
                WHERE customerID = ?
                  AND missionCode = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, missionCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean isAdvancedUnlocked(
            Connection conn, int customerId
    ) throws SQLException {
        String sql = """
                SELECT 1
                FROM customer_mission_stage
                WHERE customerID = ?
                  AND stageCode = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, ADVANCED_STAGE);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int singleCount(
            Connection conn, String sql, Object... values
    ) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private Integer loadMissionClaimReward(
            Connection conn,
            int customerId,
            String missionCode,
            String periodKey
    ) throws SQLException {
        String sql = """
                SELECT rewardXu
                FROM mission_claim
                WHERE customerID = ?
                  AND missionCode = ?
                  AND periodKey = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, missionCode);
            ps.setString(3, periodKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? rs.getInt("rewardXu") : null;
            }
        }
    }

    private Map<LocalDate, Integer> loadClaimedRewards(
            Connection conn,
            int customerId,
            LocalDate monday,
            LocalDate sunday
    ) throws SQLException {
        Map<LocalDate, Integer> rewards = new HashMap<>();
        String sql = """
                SELECT checkinDate, rewardXu
                FROM customer_daily_checkin
                WHERE customerID = ?
                  AND checkinDate BETWEEN ? AND ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setObject(2, monday);
            ps.setObject(3, sunday);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rewards.put(
                            rs.getObject(
                                    "checkinDate", LocalDate.class),
                            rs.getInt("rewardXu")
                    );
                }
            }
        }
        return rewards;
    }

    private LocalDateTime getVietnamNow(Connection conn) throws SQLException {
        String sql = """
                SELECT UTC_TIMESTAMP() + INTERVAL 7 HOUR AS vietnamNow
                """;
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            if (!rs.next()) return LocalDateTime.now();
            return rs.getTimestamp("vietnamNow").toLocalDateTime();
        }
    }

    private void migrateLegacyCheckIns(Statement statement) {
        try {
            statement.executeUpdate("""
                    INSERT IGNORE INTO customer_daily_checkin(
                        customerID, checkinDate, rewardXu,
                        rewardExp, claimedAt
                    )
                    SELECT
                        customerID, checkinDate, rewardXu,
                        rewardExp, claimedAt
                    FROM daily_checkin
                    WHERE customerID > 0
                    """);
        } catch (SQLException legacySchemaIsDifferent) {
            /*
             * Một số bản database rất cũ không có đủ các cột phía trên.
             * Bảng V2 vẫn hoạt động độc lập, nên không để dữ liệu cũ làm
             * màn hình Phúc lợi bị lỗi khi khởi động.
             */
            System.err.println(
                    "Bỏ qua dữ liệu điểm danh cũ không tương thích: "
                            + legacySchemaIsDifferent.getMessage());
        }
    }

    private int checkInReward(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> 20;
            case TUESDAY -> 25;
            case WEDNESDAY -> 30;
            case THURSDAY -> 35;
            case FRIDAY -> 40;
            case SATURDAY -> 50;
            case SUNDAY -> 100;
        };
    }

    private MissionDefinition missionByCode(String code) {
        if (code == null) return null;
        for (MissionDefinition mission : MISSIONS) {
            if (mission.code().equals(code)) return mission;
        }
        return null;
    }

    private String periodKey(
            MissionPeriod period, LocalDate today
    ) {
        if (period == MissionPeriod.DAILY) {
            return "D:" + today;
        }
        if (period == MissionPeriod.LIFETIME) {
            return "L:ALL";
        }
        LocalDate monday = today.with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return "W:" + monday;
    }

    private String vietnameseDayLabel(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> "THỨ 2";
            case TUESDAY -> "THỨ 3";
            case WEDNESDAY -> "THỨ 4";
            case THURSDAY -> "THỨ 5";
            case FRIDAY -> "THỨ 6";
            case SATURDAY -> "THỨ 7";
            case SUNDAY -> "CHỦ NHẬT";
        };
    }

    private RewardResult failed(String message) {
        return new RewardResult(
                false, message, 0, 0, RankService.BRONZE, 0, 0);
    }
}
