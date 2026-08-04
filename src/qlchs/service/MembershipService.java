package qlchs.service;

import qlchs.dao.DBConnect;
import qlchs.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Đọc toàn bộ dữ liệu thành viên từ database và tạo một ảnh chụp thống nhất
 * cho Sidebar, Phúc lợi và Profile.
 */
public final class MembershipService {

    public record MembershipSnapshot(
            String currentRank,
            String nextRank,
            int rewardPoints,
            int nextRequiredPoints,
            double lifetimeTopupXu,
            double nextRequiredTopupXu,
            double expProgress,
            double topupProgress,
            double overallProgress,
            int overallPercent
    ) {
        public boolean isMaximumRank() {
            return nextRank == null;
        }
    }

    /**
     * Tính lại hạng chính thức và sửa cột customerRank nếu dữ liệu cũ bị lệch.
     */
    public MembershipSnapshot refresh(Customer customer) {
        if (customer == null || customer.getId() <= 0) {
            return bronzeSnapshot();
        }

        try (Connection connection = DBConnect.getConnection()) {
            double lifetimeTopupXu = loadLifetimeTopupXu(
                    connection, customer.getId());
            String officialRank = RankService.rankFor(
                    customer.getRewardPoints(), lifetimeTopupXu);

            customer.setCustomerRank(officialRank);
            updateRankIfNeeded(
                    connection, customer.getId(), officialRank);
            return createSnapshot(
                    customer.getRewardPoints(),
                    lifetimeTopupXu,
                    officialRank
            );
        } catch (SQLException exception) {
            exception.printStackTrace();
            String safeRank = RankService.BRONZE;
            customer.setCustomerRank(safeRank);
            return createSnapshot(
                    customer.getRewardPoints(), 0, safeRank);
        }
    }

    public double loadLifetimeTopupXu(int customerId) {
        if (customerId <= 0) return 0;
        try (Connection connection = DBConnect.getConnection()) {
            return loadLifetimeTopupXu(connection, customerId);
        } catch (SQLException exception) {
            exception.printStackTrace();
            return 0;
        }
    }

    static double loadLifetimeTopupXu(
            Connection connection, int customerId
    ) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(
                    CASE WHEN amount > 0 THEN amount ELSE 0 END
                ), 0) AS lifetimeTopup
                FROM transactionhistory
                WHERE customerID = ?
                  AND TRIM(transType) = 'Nạp Xu'
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Math.max(0, resultSet.getDouble("lifetimeTopup"))
                        : 0;
            }
        }
    }

    private MembershipSnapshot createSnapshot(
            int points,
            double lifetimeTopupXu,
            String currentRank
    ) {
        int safePoints = Math.max(0, points);
        double safeTopup = Math.max(0, lifetimeTopupXu);
        String nextRank = RankService.nextRank(currentRank);

        if (nextRank == null) {
            return new MembershipSnapshot(
                    currentRank,
                    null,
                    safePoints,
                    0,
                    safeTopup,
                    0,
                    1.0,
                    1.0,
                    1.0,
                    100
            );
        }

        int currentPointsFloor =
                RankService.requiredPointsForRank(currentRank);
        double currentTopupFloor =
                RankService.requiredTopupForRank(currentRank);
        int nextPoints =
                RankService.requiredPointsForRank(nextRank);
        double nextTopup =
                RankService.requiredTopupForRank(nextRank);

        double expProgress = progressBetween(
                safePoints, currentPointsFloor, nextPoints);
        double topupProgress = progressBetween(
                safeTopup, currentTopupFloor, nextTopup);
        double overallProgress = Math.min(
                expProgress, topupProgress);

        return new MembershipSnapshot(
                currentRank,
                nextRank,
                safePoints,
                nextPoints,
                safeTopup,
                nextTopup,
                expProgress,
                topupProgress,
                overallProgress,
                (int) Math.round(overallProgress * 100)
        );
    }

    private double progressBetween(
            double value, double floor, double target
    ) {
        if (target <= floor) return 1.0;
        double progress = (value - floor) / (target - floor);
        return Math.max(0, Math.min(1, progress));
    }

    private void updateRankIfNeeded(
            Connection connection,
            int customerId,
            String officialRank
    ) throws SQLException {
        String sql = """
                UPDATE customer
                SET customerRank = ?
                WHERE customerID = ?
                  AND (customerRank IS NULL OR customerRank <> ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setString(1, officialRank);
            statement.setInt(2, customerId);
            statement.setString(3, officialRank);
            statement.executeUpdate();
        }
    }

    private MembershipSnapshot bronzeSnapshot() {
        return createSnapshot(0, 0, RankService.BRONZE);
    }
}
