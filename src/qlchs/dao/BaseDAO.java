/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.dao;

/**
 *
 * @author 40C LTN
 */
import qlchs.config.DatabaseConfig;
import java.sql.*;
import java.util.List;

public abstract class BaseDAO<T> {
    protected DatabaseConfig dbConfig = DatabaseConfig.getInstance();
    
    protected Connection getConnection() throws Exception {
        return dbConfig.getConnection();
    }
    
    protected void closeResources(Connection conn, PreparedStatement ps, ResultSet rs) {
        try { if (rs != null) rs.close(); } catch (SQLException e) { e.printStackTrace(); }
        try { if (ps != null) ps.close(); } catch (SQLException e) { e.printStackTrace(); }
        try { if (conn != null) conn.close(); } catch (SQLException e) { e.printStackTrace(); }
    }
    
    public abstract boolean insert(T t);
    public abstract boolean update(T t);
    public abstract boolean delete(int id);
    public abstract T findById(int id);
    public abstract List<T> getAll();
}
