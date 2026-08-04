/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.dao;

import qlchs.model.OrderDetails;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class OrderDetailsDAO extends BaseDAO<OrderDetails> {
    
    @Override
    public boolean insert(OrderDetails od) {
        String sql = "INSERT INTO OrderDetails(orderID, bookID, quantity, price, total) VALUES(?, ?, ?, ?, ?)";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, od.getOrderId());
            ps.setInt(2, od.getBookId());
            ps.setInt(3, od.getQuantity());
            ps.setBigDecimal(4, od.getUnitPrice());
            ps.setBigDecimal(5, od.getTotalPrice());
            
            int result = ps.executeUpdate();
            
            if (result > 0) {
                ResultSet rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    od.setDetailId(rs.getInt(1));
                }
                rs.close();
            }
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            closeResources(conn, ps, null);
        }
    }
    
    @Override
    public boolean update(OrderDetails od) {
        String sql = "UPDATE OrderDetails SET orderID=?, bookID=?, quantity=?, price=?, total=? WHERE ODID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, od.getOrderId());
            ps.setInt(2, od.getBookId());
            ps.setInt(3, od.getQuantity());
            ps.setBigDecimal(4, od.getUnitPrice());
            ps.setBigDecimal(5, od.getTotalPrice());
            ps.setInt(6, od.getDetailId());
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
        String sql = "DELETE FROM OrderDetails WHERE ODID=?";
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
    public OrderDetails findById(int id) {
        String sql = "SELECT * FROM OrderDetails WHERE ODID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            rs = ps.executeQuery();
            
            if (rs.next()) {
                return new OrderDetails(
                    rs.getInt("ODID"),
                    rs.getInt("orderID"),
                    rs.getInt("bookID"),
                    rs.getInt("quantity"),
                    rs.getBigDecimal("price"),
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
    public List<OrderDetails> getAll() {
        List<OrderDetails> list = new ArrayList<>();
        String sql = "SELECT * FROM OrderDetails";
        Connection conn = null;
        Statement st = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            st = conn.createStatement();
            rs = st.executeQuery(sql);
            
            while (rs.next()) {
                OrderDetails od = new OrderDetails(
                    rs.getInt("ODID"),
                    rs.getInt("orderID"),
                    rs.getInt("bookID"),
                    rs.getInt("quantity"),
                    rs.getBigDecimal("price"),
                    rs.getBigDecimal("total")
                );
                list.add(od);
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
        String sql = "SELECT SUM(total) FROM OrderDetails";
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
    
    public int getTotalQuantity() {
        String sql = "SELECT SUM(quantity) FROM OrderDetails";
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
    
    /**
     * Lấy danh sách chi tiết hóa đơn theo mã hóa đơn
     * @param orderId mã hóa đơn cần lấy chi tiết
     * @return danh sách chi tiết hóa đơn
     */
    public List<OrderDetails> getByOrderId(int orderId) {
        List<OrderDetails> list = new ArrayList<>();
        String sql = "SELECT * FROM OrderDetails WHERE orderID = ?";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, orderId);
            rs = ps.executeQuery();
            
            while (rs.next()) {
                OrderDetails od = new OrderDetails(
                    rs.getInt("ODID"),
                    rs.getInt("orderID"),
                    rs.getInt("bookID"),
                    rs.getInt("quantity"),
                    rs.getBigDecimal("price"),
                    rs.getBigDecimal("total")
                );
                list.add(od);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            closeResources(conn, ps, rs);
        }
        return list;
    }
    
    /**
     * Xóa tất cả chi tiết hóa đơn theo mã hóa đơn
     * @param orderId mã hóa đơn cần xóa chi tiết
     * @return true nếu xóa thành công
     */
    public boolean deleteByOrderId(int orderId) {
        String sql = "DELETE FROM OrderDetails WHERE orderID=?";
        Connection conn = null;
        PreparedStatement ps = null;
        
        try {
            conn = DBConnect.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, orderId);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            closeResources(conn, ps, null);
        }
    }
}