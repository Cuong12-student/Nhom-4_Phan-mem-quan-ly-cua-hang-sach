/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.dao;

import qlchs.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.SQLException;

public class DBConnect {
    private static final DatabaseConfig dbConfig = DatabaseConfig.getInstance();
    
    public static Connection getConnection() throws SQLException {
        return dbConfig.getConnection();
    }
    
    // Method to test connection
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            System.out.println("✅ Kết nối database thành công!");
            System.out.println("📊 Database: " + conn.getCatalog());
            return true;
        } catch (SQLException e) {
            System.err.println("❌ Lỗi kết nối database: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
}