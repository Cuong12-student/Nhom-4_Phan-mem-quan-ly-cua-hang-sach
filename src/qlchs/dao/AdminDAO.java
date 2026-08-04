package qlchs.dao;

import qlchs.model.Admin;
import qlchs.service.PasswordSecurityService;
import qlchs.service.SecurityAuditService;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AdminDAO extends BaseDAO<Admin> {
    
    public static Admin checklogin(String username, String password) {
        SecurityAuditService audit =
                new SecurityAuditService();
        try {
            audit.ensureSchema();
        } catch (Exception exception) {
            exception.printStackTrace();
            return null;
        }

        String safeUsername = username == null
                ? "" : username.trim();
        String sql = """
                SELECT a.adminID, a.username, a.password,
                       a.failedLoginCount, a.lockedUntil,
                       e.status employeeStatus
                FROM admin a
                LEFT JOIN employee e ON e.adminID=a.adminID
                WHERE a.username=?
                LIMIT 1
                FOR UPDATE
                """;
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {
                statement.setString(1, safeUsername);
                try (ResultSet resultSet =
                             statement.executeQuery()) {
                    if (!resultSet.next()) {
                        connection.rollback();
                        audit.recordLoginAttempt(
                                safeUsername,
                                false,
                                "Tài khoản không tồn tại");
                        return null;
                    }
                    int adminId =
                            resultSet.getInt("adminID");
                    String databaseUsername =
                            resultSet.getString("username");
                    String stored =
                            resultSet.getString("password");
                    int failed =
                            resultSet.getInt(
                                    "failedLoginCount");
                    Timestamp lockedUntil =
                            resultSet.getTimestamp(
                                    "lockedUntil");
                    String employeeStatus =
                            resultSet.getString(
                                    "employeeStatus");
                    LocalDateTime now =
                            loadVietnamNow(connection);

                    if (lockedUntil != null
                            && lockedUntil
                            .toLocalDateTime()
                            .isAfter(now)) {
                        connection.rollback();
                        audit.recordLoginAttempt(
                                safeUsername,
                                false,
                                "Tài khoản đang bị khóa tạm thời");
                        return null;
                    }
                    if (employeeStatus == null
                            || !"Đang làm việc"
                            .equalsIgnoreCase(
                                    employeeStatus)) {
                        connection.rollback();
                        audit.recordLoginAttempt(
                                safeUsername,
                                false,
                                "Tài khoản đã ngừng hoạt động");
                        return null;
                    }

                    if (!PasswordSecurityService.verify(
                            password, stored)) {
                        int nextFailed = failed + 1;
                        LocalDateTime nextLock =
                                nextFailed >= 5
                                        ? now.plusMinutes(15)
                                        : null;
                        try (PreparedStatement update =
                                     connection
                                             .prepareStatement("""
                                                     UPDATE admin
                                                     SET failedLoginCount=?,
                                                         lockedUntil=?
                                                     WHERE adminID=?
                                                     """)) {
                            update.setInt(1, nextFailed >= 5
                                    ? 0 : nextFailed);
                            if (nextLock == null) {
                                update.setNull(
                                        2, Types.TIMESTAMP);
                            } else {
                                update.setTimestamp(
                                        2,
                                        Timestamp.valueOf(
                                                nextLock));
                            }
                            update.setInt(3, adminId);
                            update.executeUpdate();
                        }
                        connection.commit();
                        audit.recordLoginAttempt(
                                safeUsername,
                                false,
                                nextLock == null
                                        ? "Sai mật khẩu"
                                        : "Sai mật khẩu 5 lần; "
                                        + "khóa 15 phút");
                        return null;
                    }

                    String upgraded = stored;
                    if (!PasswordSecurityService
                            .isEncoded(stored)) {
                        upgraded =
                                PasswordSecurityService
                                        .hashForMigration(
                                                password);
                    }
                    try (PreparedStatement update =
                                 connection.prepareStatement("""
                                         UPDATE admin
                                         SET password=?,
                                             failedLoginCount=0,
                                             lockedUntil=NULL,
                                             lastLoginAt=?,
                                             passwordChangedAt=
                                               COALESCE(
                                                 passwordChangedAt,
                                                 ?
                                               )
                                         WHERE adminID=?
                                         """)) {
                        update.setString(1, upgraded);
                        update.setTimestamp(
                                2, Timestamp.valueOf(now));
                        update.setTimestamp(
                                3, Timestamp.valueOf(now));
                        update.setInt(4, adminId);
                        update.executeUpdate();
                    }
                    connection.commit();
                    audit.recordLoginAttempt(
                            safeUsername,
                            true,
                            "Thành công");
                    return new Admin(
                            adminId,
                            databaseUsername,
                            upgraded);
                }
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return null;
        }
    }

    public static boolean verifyPasswordForEmployee(
            int employeeId,
            String rawPassword) {
        String sql = """
                SELECT a.password
                FROM employee e
                JOIN admin a ON a.adminID=e.adminID
                WHERE e.employeeID=?
                  AND e.status='Đang làm việc'
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        && PasswordSecurityService.verify(
                        rawPassword,
                        resultSet.getString("password"));
            }
        } catch (SQLException exception) {
            return false;
        }
    }

    private static LocalDateTime loadVietnamNow(
            Connection connection) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT UTC_TIMESTAMP()
                                    +INTERVAL 7 HOUR
                             """);
             ResultSet resultSet =
                     statement.executeQuery()) {
            if (!resultSet.next()) {
                return LocalDateTime.now();
            }
            return resultSet.getTimestamp(1)
                    .toLocalDateTime();
        }
    }
    
    public static boolean register(String username, String password, String phone, String role) {
        String sqlLogin = "INSERT INTO Admin(username, password) VALUES(?, ?)";
        String sqlEmployee = "INSERT INTO Employee(adminID, employeeName, role, phone, status) VALUES(?, ?, ?, ?, 'Đang làm việc')";
        Connection conn = null;
        PreparedStatement psLogin = null;
        PreparedStatement psEmp = null;
        PreparedStatement psCheck = null;
        ResultSet rs = null;
        ResultSet checkRs = null;

        try {
            conn = DBConnect.getConnection();
            conn.setAutoCommit(false);

            String checkSql = "SELECT COUNT(*) FROM Admin WHERE username = ?";
            psCheck = conn.prepareStatement(checkSql);
            psCheck.setString(1, username);
            checkRs = psCheck.executeQuery();
            if (checkRs.next() && checkRs.getInt(1) > 0) {
                return false; 
            }

            psLogin = conn.prepareStatement(sqlLogin, Statement.RETURN_GENERATED_KEYS);
            psLogin.setString(1, username);
            psLogin.setString(
                    2,
                    PasswordSecurityService.hash(password));
            psLogin.executeUpdate();

            rs = psLogin.getGeneratedKeys();
            int adminId = 0;
            if (rs.next()) {
                adminId = rs.getInt(1);
            }

            psEmp = conn.prepareStatement(sqlEmployee);
            psEmp.setInt(1, adminId);
            psEmp.setString(2, username); 
            psEmp.setString(3, role);
            psEmp.setString(4, phone); 

            int rows = psEmp.executeUpdate();
            conn.commit();
            return rows > 0;

        } catch (Exception e) {
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            e.printStackTrace();
        } finally {
            try {
                if (checkRs != null) checkRs.close();
                if (psCheck != null) psCheck.close();
                if (rs != null) rs.close();
                if (psLogin != null) psLogin.close();
                if (psEmp != null) psEmp.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
        return false;
    }
    
    public int getIDByName(String name) {
        String sql = "SELECT e.employeeID FROM Employee e " +
                     "JOIN Admin l ON e.adminID = l.adminID " +
                     "WHERE l.username = ?";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setString(1, name);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                return rs.getInt("employeeID");
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            // ĐÃ ĐỔI TÊN HÀM
            closeDBConnection(conn, ps, rs);
        }
        return -1;
    }
    
    public List<String> getAllEmployeeName() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT employeeName FROM Employee";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            
            while (rs.next()) {
                list.add(rs.getString("employeeName"));
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            // ĐÃ ĐỔI TÊN HÀM
            closeDBConnection(conn, ps, rs);
        }
        return list;
    }

    // ĐỔI TÊN THÀNH closeDBConnection
    private static void closeDBConnection(Connection conn, PreparedStatement ps, ResultSet rs) {
        try {
            if (rs != null) rs.close();
            if (ps != null) ps.close();
            if (conn != null) conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @Override
    public boolean insert(Admin t) { return false; }

    @Override
    public boolean update(Admin t) { return false; }

    @Override
    public boolean delete(int id) { return false; }

    public Admin findById(int id) { return null; }

    @Override
    public List<Admin> getAll() { return null; }
}
