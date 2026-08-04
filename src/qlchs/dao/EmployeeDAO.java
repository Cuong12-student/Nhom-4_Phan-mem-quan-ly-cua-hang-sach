package qlchs.dao;

import qlchs.model.Employee;
import qlchs.model.Admin;
import qlchs.service.PasswordSecurityService;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class EmployeeDAO extends BaseDAO<Employee> {
    
    public static Employee getByLoginId(int adminId) {
        String sql = "SELECT e.*, l.username FROM Employee e JOIN Admin l ON e.adminID = l.adminID WHERE e.adminID = ?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, adminId); rs = ps.executeQuery();
            if (rs.next()) {
                Employee emp = new Employee();
                emp.setEmployeeId(rs.getInt("employeeID"));
                emp.setEmployeeName(rs.getString("employeeName"));
                emp.setRole(rs.getString("role"));
                emp.setPhone(rs.getString("phone"));
                emp.setAddress(rs.getString("address"));
                Admin admin = new Admin();
                admin.setAdminId(adminId); admin.setUsername(rs.getString("username"));
                emp.setAdmin(admin);
                return emp;
            }
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, ps, rs); }
        return null;
    }
    
    public static int getIDByName(String name) {
        String sql = "SELECT employeeID FROM Employee WHERE employeeName = ?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setString(1, name); rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("employeeID");
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, ps, rs); }
        return -1;
    }
    
    public List<String> getAllEmployeeName() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT employeeName FROM Employee WHERE status = 'Đang làm việc' ORDER BY employeeName";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql); rs = ps.executeQuery();
            while (rs.next()) list.add(rs.getString("employeeName"));
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, ps, rs); }
        return list;
    }
    
    public Employee findById(int id) {
        String sql = "SELECT e.*, a.username, a.password FROM Employee e JOIN Admin a ON e.adminID = a.adminID WHERE e.employeeID = ?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, id); rs = ps.executeQuery();
            if (rs.next()) {
                return new Employee(
                    rs.getInt("employeeID"), rs.getString("employeeName"), rs.getString("role"),
                    rs.getString("phone"), rs.getString("address"), rs.getString("status"),
                    rs.getString("username"), rs.getString("password")
                );
            }
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, ps, rs); }
        return null;
    }

    @Override
    public boolean insert(Employee t) {
        String sqlAdmin = "INSERT INTO Admin(username, password) VALUES(?, ?)";
        String sqlEmp = "INSERT INTO Employee(adminID, employeeName, role, phone, address, status) VALUES(?, ?, ?, ?, ?, ?)";
        Connection conn = null; PreparedStatement psAdmin = null; PreparedStatement psEmp = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection();
            conn.setAutoCommit(false);

            psAdmin = conn.prepareStatement(sqlAdmin, Statement.RETURN_GENERATED_KEYS);
            psAdmin.setString(1, t.getUsername());
            psAdmin.setString(
                    2,
                    PasswordSecurityService.hash(
                            t.getPassword()));
            psAdmin.executeUpdate();

            rs = psAdmin.getGeneratedKeys();
            int adminId = 0; if (rs.next()) adminId = rs.getInt(1);

            psEmp = conn.prepareStatement(sqlEmp);
            psEmp.setInt(1, adminId); psEmp.setString(2, t.getEmployeeName());
            psEmp.setString(3, t.getRole()); psEmp.setString(4, t.getPhone());
            psEmp.setString(5, t.getAddress()); psEmp.setString(6, "Đang làm việc"); 
            psEmp.executeUpdate();
            
            conn.commit(); return true;
        } catch (Exception e) {
            try { if (conn != null) conn.rollback(); } catch (SQLException ex) {}
            e.printStackTrace(); return false;
        } finally {
            try { if (rs != null) rs.close(); if (psAdmin != null) psAdmin.close(); if (psEmp != null) psEmp.close(); if (conn != null) conn.close(); } catch (SQLException e) {}
        }
    }

    @Override
    public boolean update(Employee t) {
        String sqlEmp = "UPDATE Employee SET employeeName=?, role=?, phone=?, address=?, status=? WHERE employeeID=?";
        String sqlAdmin = "UPDATE Admin SET password=? WHERE username=?";
        Connection conn = null; PreparedStatement psEmp = null; PreparedStatement psAdmin = null;
        try {
            conn = DBConnect.getConnection();
            conn.setAutoCommit(false); // Bật Transaction

            // 1. Cập nhật hồ sơ nhân viên
            psEmp = conn.prepareStatement(sqlEmp);
            psEmp.setString(1, t.getEmployeeName());
            psEmp.setString(2, t.getRole());
            psEmp.setString(3, t.getPhone());
            psEmp.setString(4, t.getAddress());
            psEmp.setString(5, t.getStatus());
            psEmp.setInt(6, t.getEmployeeId());
            psEmp.executeUpdate();

            // 2. KỂM TRA NẾU SẾP GÕ PASS MỚI THÌ CẬP NHẬT LUÔN VÀO BẢNG ADMIN
            if (t.getPassword() != null && !t.getPassword().isEmpty() && !t.getPassword().equals("Bảo mật (Không hiển thị)")) {
                psAdmin = conn.prepareStatement(sqlAdmin);
                psAdmin.setString(
                        1,
                        PasswordSecurityService.hash(
                                t.getPassword()));
                psAdmin.setString(2, t.getUsername());
                psAdmin.executeUpdate();
            }

            conn.commit(); return true;
        } catch (Exception e) {
            try { if (conn != null) conn.rollback(); } catch (SQLException ex) {}
            e.printStackTrace(); return false;
        } finally {
            try { if (psAdmin != null) psAdmin.close(); if (psEmp != null) psEmp.close(); if (conn != null) conn.close(); } catch (SQLException e) {}
        }
    }

    @Override
    public boolean delete(int id) {
        String sql = "UPDATE Employee SET status = 'Đã nghỉ việc' WHERE employeeID=?";
        Connection conn = null; PreparedStatement ps = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, id); return ps.executeUpdate() > 0;
        } catch (Exception e) { e.printStackTrace(); return false; } finally { closeDBConnection(conn, ps, null); }
    }

    @Override
    public List<Employee> getAll() {
        List<Employee> list = new ArrayList<>();
        String sql = "SELECT e.*, a.username, a.password FROM Employee e JOIN Admin a ON e.adminID = a.adminID ORDER BY e.employeeID DESC";
        Connection conn = null; Statement st = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); st = conn.createStatement(); rs = st.executeQuery(sql);
            while (rs.next()) {
                list.add(new Employee(
                    rs.getInt("employeeID"), rs.getString("employeeName"), rs.getString("role"),
                    rs.getString("phone"), rs.getString("address"), rs.getString("status"),
                    rs.getString("username"), rs.getString("password")
                ));
            }
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, null, rs); }
        return list;
    }
    
    public int getMaxEmployeeId() {
        String sql = "SELECT MAX(employeeID) FROM Employee";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql); rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (Exception e) { e.printStackTrace(); } finally { closeDBConnection(conn, ps, rs); }
        return 0;
    }

    // ĐÃ ĐỔI TÊN HÀM NÀY ĐỂ FIX LỖI ĐỤNG HÀNG VỚI BASEDAO
    private static void closeDBConnection(Connection conn, PreparedStatement ps, ResultSet rs) {
        try { if (rs != null) rs.close(); if (ps != null) ps.close(); if (conn != null) conn.close(); } catch (SQLException e) {}
    }
}
