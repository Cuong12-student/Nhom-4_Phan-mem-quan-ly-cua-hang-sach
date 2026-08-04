package qlchs.dao;

import qlchs.model.Customer;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CustomerDAO extends BaseDAO<Customer> {
    
    @Override
    public boolean insert(Customer kh) {
        String sql = "INSERT INTO Customer(customerName, gender, NPhone, Address, walletBalance, rewardPoints, customerRank, username, password) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kh.getName());
            ps.setString(2, kh.getGender() != null ? kh.getGender() : "Khác");
            ps.setString(3, kh.getPhone());
            ps.setString(4, kh.getAddress() != null ? kh.getAddress() : "");
            ps.setDouble(5, 0.0);
            ps.setInt(6, kh.getRewardPoints());
            ps.setString(7, kh.getCustomerRank() != null ? kh.getCustomerRank() : "Đồng");
            ps.setString(8, kh.getUsername());
            ps.setString(9, kh.getPassword()); 
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public boolean update(Customer kh) {
        String sql = "UPDATE Customer SET customerName=?, NPhone=?, username=?, password=?, customerRank=?, rewardPoints=? WHERE customerID=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kh.getName());
            ps.setString(2, kh.getPhone());
            ps.setString(3, kh.getUsername());
            ps.setString(4, kh.getPassword());
            ps.setString(5, kh.getCustomerRank());
            ps.setInt(6, kh.getRewardPoints()); 
            ps.setInt(7, kh.getId());
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public boolean delete(int id) { return false; } 

    @Override
    public Customer findById(int id) { return null; }

    @Override
    public List<Customer> getAll() {
        List<Customer> list = new ArrayList<>();
        String sql = "SELECT * FROM Customer ORDER BY customerID DESC";
        try (Connection conn = DBConnect.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Customer(
                    rs.getInt("customerID"), rs.getString("customerName"), rs.getString("gender"),
                    rs.getString("NPhone"), rs.getString("Address"), rs.getDouble("walletBalance"),
                    rs.getInt("rewardPoints"), rs.getString("customerRank"), rs.getTimestamp("subEndDate"),
                    rs.getString("username"), rs.getString("password"), rs.getTimestamp("createdAt")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public List<String> getAllCustomerName() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT customerName FROM Customer ORDER BY customerName";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(rs.getString("customerName"));
        } catch (Exception e) {}
        return list;
    }
    
    public int getIDByName(String name) {
        String sql = "SELECT customerID FROM Customer WHERE customerName = ?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("customerID");
            }
        } catch (Exception e) {}
        return -1;
    }

    public Customer findByName(String name) {
        String sql = "SELECT * FROM Customer WHERE customerName=?";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Customer(
                        rs.getInt("customerID"), rs.getString("customerName"), rs.getString("gender"),
                        rs.getString("NPhone"), rs.getString("Address"), rs.getDouble("walletBalance"),
                        rs.getInt("rewardPoints"), rs.getString("customerRank"), rs.getTimestamp("subEndDate"),
                        rs.getString("username"), rs.getString("password"), rs.getTimestamp("createdAt")
                    );
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public int countCustomer() {
        String sql = "SELECT COUNT(*) FROM Customer";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }

    public int getMaxCustomerId() {
        String sql = "SELECT MAX(customerID) FROM Customer";
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql); // ĐÃ FIX LỖI THIẾU conn. Ở ĐÂY
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }
}