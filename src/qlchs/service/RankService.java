package qlchs.service;

/**
 * Nguồn quy tắc duy nhất cho hệ thống hạng thành viên.
 *
 * Mọi màn hình và model phải dùng lớp này để tránh mỗi nơi tính một mốc khác
 * nhau. Phần trăm tiến độ được tính trong chính khoảng của hạng hiện tại.
 */
public final class RankService {

    public static final String BRONZE = "Đồng";
    public static final String SILVER = "Bạc";
    public static final String GOLD = "Vàng";
    public static final String PLATINUM = "Bạch Kim";
    public static final String DIAMOND = "Kim Cương";

    public static final int SILVER_POINTS = 500;
    public static final int GOLD_POINTS = 2_000;
    public static final int PLATINUM_POINTS = 5_000;
    public static final int DIAMOND_POINTS = 10_000;

    public static final double SILVER_TOPUP_XU = 10_000;
    public static final double GOLD_TOPUP_XU = 30_000;
    public static final double PLATINUM_TOPUP_XU = 70_000;
    public static final double DIAMOND_TOPUP_XU = 150_000;

    private RankService() {
    }

    /**
     * Xếp hạng chính thức: khách phải đồng thời đủ EXP và tổng Xu đã nạp.
     */
    public static String rankFor(int points, double lifetimeTopupXu) {
        int allowedIndex = Math.min(
                rankIndexForPoints(points),
                rankIndexForTopup(lifetimeTopupXu)
        );
        return rankAt(allowedIndex);
    }

    /**
     * Giữ lại cho các màn hình quản trị cũ chỉ cần xem mốc EXP.
     * Luồng Khách hàng phải dùng rankFor(points, lifetimeTopupXu).
     */
    public static String rankForPoints(int points) {
        return rankAt(rankIndexForPoints(points));
    }

    public static int currentFloor(int points) {
        int safePoints = Math.max(0, points);
        if (safePoints >= DIAMOND_POINTS) return DIAMOND_POINTS;
        if (safePoints >= PLATINUM_POINTS) return PLATINUM_POINTS;
        if (safePoints >= GOLD_POINTS) return GOLD_POINTS;
        if (safePoints >= SILVER_POINTS) return SILVER_POINTS;
        return 0;
    }

    public static int nextThreshold(int points) {
        int safePoints = Math.max(0, points);
        if (safePoints < SILVER_POINTS) return SILVER_POINTS;
        if (safePoints < GOLD_POINTS) return GOLD_POINTS;
        if (safePoints < PLATINUM_POINTS) return PLATINUM_POINTS;
        if (safePoints < DIAMOND_POINTS) return DIAMOND_POINTS;
        return 0;
    }

    public static double progress(int points) {
        int safePoints = Math.max(0, points);
        int next = nextThreshold(safePoints);
        if (next == 0) return 1.0;
        int floor = currentFloor(safePoints);
        return Math.max(0.0, Math.min(1.0,
                (safePoints - floor) / (double) (next - floor)));
    }

    public static int progressPercent(int points) {
        return (int) Math.round(progress(points) * 100.0);
    }

    public static double discountForRank(String rank) {
        if (rank == null) return 0.0;
        return switch (rank) {
            case SILVER -> 0.03;
            case GOLD -> 0.05;
            case PLATINUM -> 0.08;
            case DIAMOND -> 0.12;
            default -> 0.0;
        };
    }

    public static double rewardBonusRate(String rank) {
        if (rank == null) return 0.0;
        return switch (rank) {
            case SILVER -> 0.05;
            case GOLD -> 0.10;
            case PLATINUM -> 0.15;
            case DIAMOND -> 0.20;
            default -> 0.0;
        };
    }

    public static int applyRewardBonus(int baseReward, String rank) {
        return (int) Math.round(
                Math.max(0, baseReward)
                        * (1.0 + rewardBonusRate(rank)));
    }

    public static int rankIndex(String rank) {
        if (rank == null) return 0;
        return switch (rank) {
            case SILVER -> 1;
            case GOLD -> 2;
            case PLATINUM -> 3;
            case DIAMOND -> 4;
            default -> 0;
        };
    }

    public static String nextRank(String rank) {
        return switch (rankIndex(rank)) {
            case 0 -> SILVER;
            case 1 -> GOLD;
            case 2 -> PLATINUM;
            case 3 -> DIAMOND;
            default -> null;
        };
    }

    public static int requiredPointsForRank(String rank) {
        return switch (rankIndex(rank)) {
            case 1 -> SILVER_POINTS;
            case 2 -> GOLD_POINTS;
            case 3 -> PLATINUM_POINTS;
            case 4 -> DIAMOND_POINTS;
            default -> 0;
        };
    }

    public static double requiredTopupForRank(String rank) {
        return switch (rankIndex(rank)) {
            case 1 -> SILVER_TOPUP_XU;
            case 2 -> GOLD_TOPUP_XU;
            case 3 -> PLATINUM_TOPUP_XU;
            case 4 -> DIAMOND_TOPUP_XU;
            default -> 0;
        };
    }

    public static int voucherMaxPercent(String rank) {
        return switch (rankIndex(rank)) {
            case 1 -> 7;
            case 2 -> 10;
            case 3 -> 12;
            case 4 -> 15;
            default -> 5;
        };
    }

    public static int voucherMaxXu(String rank) {
        return switch (rankIndex(rank)) {
            case 1 -> 700;
            case 2 -> 1_500;
            case 3 -> 3_000;
            case 4 -> 6_000;
            default -> 300;
        };
    }

    /**
     * Tổng số lượt voucher tối đa một tài khoản được dùng trong một tháng.
     * Hạn mức này áp dụng trên toàn bộ chiến dịch để không thể nhận nhiều mã
     * rồi vượt quyền lợi của hạng thành viên.
     */
    public static int voucherMonthlyUses(String rank) {
        return switch (rankIndex(rank)) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 4;
            case 4 -> 5;
            default -> 1;
        };
    }

    public static String discountDescription(String rank) {
        if (rank == null) rank = BRONZE;
        return switch (rank) {
            case SILVER -> "Giảm 3% và cộng thêm 5% Xu từ Phúc lợi.";
            case GOLD -> "Giảm 5% và cộng thêm 10% Xu từ Phúc lợi.";
            case PLATINUM -> "Giảm 8% và cộng thêm 15% Xu từ Phúc lợi.";
            case DIAMOND -> "Giảm 12% và cộng thêm 20% Xu từ Phúc lợi.";
            default -> "Điểm danh, nhiệm vụ và vòng quay cơ bản.";
        };
    }

    private static int rankIndexForPoints(int points) {
        int safePoints = Math.max(0, points);
        if (safePoints >= DIAMOND_POINTS) return 4;
        if (safePoints >= PLATINUM_POINTS) return 3;
        if (safePoints >= GOLD_POINTS) return 2;
        if (safePoints >= SILVER_POINTS) return 1;
        return 0;
    }

    private static int rankIndexForTopup(double lifetimeTopupXu) {
        double safeTopup = Math.max(0, lifetimeTopupXu);
        if (safeTopup >= DIAMOND_TOPUP_XU) return 4;
        if (safeTopup >= PLATINUM_TOPUP_XU) return 3;
        if (safeTopup >= GOLD_TOPUP_XU) return 2;
        if (safeTopup >= SILVER_TOPUP_XU) return 1;
        return 0;
    }

    private static String rankAt(int index) {
        return switch (Math.max(0, Math.min(4, index))) {
            case 1 -> SILVER;
            case 2 -> GOLD;
            case 3 -> PLATINUM;
            case 4 -> DIAMOND;
            default -> BRONZE;
        };
    }
}
