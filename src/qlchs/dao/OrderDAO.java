/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.dao;

import qlchs.model.Order;
import qlchs.model.OrderView;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO extends BaseDAO<Order> {
    
    @Override
    public boolean insert(Order o) {
        String sql = "INSERT INTO Orders(orderID, customerID, employeeID, setTime, total) VALUES (?, ?, ?, ?, ?)";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, o.getOrderId());
            ps.setInt(2, o.getCustomerId());
            ps.setInt(3, o.getEmployeeId());
            ps.setTimestamp(4, Timestamp.valueOf(o.getOrderTime()));
            ps.setBigDecimal(5, o.getTotal());
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            closeResources(conn, ps, null);
        }
    }
    
    @Override
    public boolean update(Order o) {
        String sql = "UPDATE Orders SET customerID=?, employeeID=?, setTime=?, total=? WHERE orderID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, o.getCustomerId());
            ps.setInt(2, o.getEmployeeId());
            ps.setTimestamp(3, Timestamp.valueOf(o.getOrderTime()));
            ps.setBigDecimal(4, o.getTotal());
            ps.setInt(5, o.getOrderId());
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            closeResources(conn, ps, null);
        }
    }
    
    @Override
    public boolean delete(int id) {
        String sql = "DELETE FROM Orders WHERE orderID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            closeResources(conn, ps, null);
        }
    }
    
    @Override
    public Order findById(int id) {
        String sql = "SELECT * FROM Orders WHERE orderID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                return new Order(
                    rs.getInt("orderID"),
                    rs.getInt("customerID"),
                    rs.getInt("employeeID"),
                    rs.getTimestamp("setTime").toLocalDateTime(),
                    rs.getBigDecimal("total")
                );
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return null;
    }
    
    public OrderView findOrderViewById(int id) {
        String sql = """
            SELECT o.orderID,
                   c.customerName,
                   e.employeeName,
                   o.setTime,
                   o.total
            FROM Orders o
            JOIN Customer c ON o.customerID = c.customerID
            JOIN Employee e ON o.employeeID = e.employeeID
            WHERE o.orderID = ?
            """;
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                return new OrderView(
                    rs.getInt("orderID"),
                    rs.getString("customerName"),
                    rs.getString("employeeName"),
                    rs.getTimestamp("setTime").toLocalDateTime(),
                    rs.getBigDecimal("total")
                );
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return null;
    }
    
    @Override
    public List<Order> getAll() {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT * FROM Orders";
        Connection conn = null;
        Statement st = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            st = conn.createStatement();
            rs = st.executeQuery(sql);
            
            while (rs.next()) {
                Order o = new Order(
                    rs.getInt("orderID"),
                    rs.getInt("customerID"),
                    rs.getInt("employeeID"),
                    rs.getTimestamp("setTime").toLocalDateTime(),
                    rs.getBigDecimal("total")
                );
                list.add(o);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try {
                if (rs != null) rs.close();
                if (st != null) st.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
        return list;
    }
    
    public List<OrderView> getAllOrderViews() {
        List<OrderView> list = new ArrayList<>();
        String sql = """
            SELECT o.orderID,
                   c.customerName,
                   e.employeeName,
                   o.setTime,
                   o.total
            FROM Orders o
            JOIN Customer c ON o.customerID = c.customerID
            JOIN Employee e ON o.employeeID = e.employeeID
            ORDER BY o.setTime DESC
            """;
        Connection conn = null;
        Statement st = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            st = conn.createStatement();
            rs = st.executeQuery(sql);
            
            while (rs.next()) {
                OrderView ov = new OrderView(
                    rs.getInt("orderID"),
                    rs.getString("customerName"),
                    rs.getString("employeeName"),
                    rs.getTimestamp("setTime").toLocalDateTime(),
                    rs.getBigDecimal("total")
                );
                list.add(ov);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try {
                if (rs != null) rs.close();
                if (st != null) st.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
        return list;
    }
    
    public BigDecimal getTotalRevenue() {
        String sql = "SELECT SUM(total) FROM Orders";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                BigDecimal result = rs.getBigDecimal(1);
                return result != null ? result : BigDecimal.ZERO;
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return BigDecimal.ZERO;
    }
    
    public List<Integer> getAllOrderIDs() {
        List<Integer> list = new ArrayList<>();
        String sql = "SELECT orderID FROM Orders";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            
            while (rs.next()) {
                list.add(rs.getInt("orderID"));
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return list;
    }
    
    /**
     * Lấy mã hóa đơn lớn nhất hiện có
     * @return mã lớn nhất, nếu chưa có trả về 0
     */
    public int getMaxOrderId() {
        String sql = "SELECT MAX(orderID) FROM Orders";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return 0;
    }
}