package qlchs.dao;

import qlchs.model.Book;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BookDAO extends BaseDAO<Book> {
    
    @Override
    public boolean insert(Book b) {
        String sql = "INSERT INTO Book(bookID, bookName, author, price, quantity, rentPrice, readLink) VALUES (?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null; PreparedStatement ps = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, b.getBookId()); ps.setString(2, b.getBookName());
            ps.setString(3, b.getAuthor()); ps.setDouble(4, b.getPrice());
            ps.setInt(5, b.getQuantity()); ps.setDouble(6, b.getRentPrice());
            ps.setString(7, b.getReadLink());
            return ps.executeUpdate() > 0;
        } catch (Exception e) { e.printStackTrace(); return false; } 
        finally { closeDBConnection(conn, ps, null); }
    }
    
    @Override
    public boolean delete(int id) {
        String sql = "DELETE FROM Book WHERE bookID=?";
        Connection conn = null; PreparedStatement ps = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, id); return ps.executeUpdate() > 0;
        } catch (Exception e) { e.printStackTrace(); return false; } 
        finally { closeDBConnection(conn, ps, null); }
    }
    
    @Override
    public boolean update(Book b) {
        String sql = "UPDATE Book SET bookName=?, author=?, price=?, quantity=?, rentPrice=?, readLink=? WHERE bookID=?";
        Connection conn = null; PreparedStatement ps = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setString(1, b.getBookName()); ps.setString(2, b.getAuthor());
            ps.setDouble(3, b.getPrice()); ps.setInt(4, b.getQuantity());
            ps.setDouble(5, b.getRentPrice()); ps.setString(6, b.getReadLink());
            ps.setInt(7, b.getBookId());
            return ps.executeUpdate() > 0;
        } catch (Exception e) { e.printStackTrace(); return false; } 
        finally { closeDBConnection(conn, ps, null); }
    }
    
    @Override
    public Book findById(int id) {
        String sql = "SELECT * FROM Book WHERE bookID=?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, id); rs = ps.executeQuery();
            if (rs.next()) {
                return new Book(
                    rs.getInt("bookID"), rs.getString("bookName"), rs.getString("author"),
                    rs.getDouble("price"), rs.getInt("quantity"), rs.getDouble("rentPrice"), rs.getString("readLink")
                );
            }
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, ps, rs); }
        return null;
    }
    
    @Override
    public List<Book> getAll() {
        List<Book> list = new ArrayList<>();
        String sql = "SELECT * FROM Book";
        Connection conn = null; Statement st = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); st = conn.createStatement(); rs = st.executeQuery(sql);
            while (rs.next()) {
                list.add(new Book(
                    rs.getInt("bookID"), rs.getString("bookName"), rs.getString("author"),
                    rs.getDouble("price"), rs.getInt("quantity"), rs.getDouble("rentPrice"), rs.getString("readLink")
                ));
            }
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, null, rs); }
        return list;
    }
    
    public List<Integer> getAllBookID() {
        List<Integer> list = new ArrayList<>();
        String sql = "SELECT bookID FROM Book ORDER BY bookID";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql); rs = ps.executeQuery();
            while (rs.next()) list.add(rs.getInt("bookID"));
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, ps, rs); }
        return list;
    }
    
    public double getPriceById(int bookId) {
        String sql = "SELECT price FROM Book WHERE bookID=?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, bookId); rs = ps.executeQuery();
            if (rs.next()) return rs.getDouble("price");
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, ps, rs); }
        return 0;
    }
    
    public String getBookNameById(int bookId) {
        String sql = "SELECT bookName FROM Book WHERE bookID=?";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql);
            ps.setInt(1, bookId); rs = ps.executeQuery();
            if (rs.next()) return rs.getString("bookName");
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, ps, rs); }
        return "Không xác định";
    }
    
    public int getMaxBookId() {
        String sql = "SELECT MAX(bookID) FROM Book";
        Connection conn = null; PreparedStatement ps = null; ResultSet rs = null;
        try {
            conn = DBConnect.getConnection(); ps = conn.prepareStatement(sql); rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (Exception e) { e.printStackTrace(); } 
        finally { closeDBConnection(conn, ps, rs); }
        return 0;
    }

    private static void closeDBConnection(Connection conn, PreparedStatement ps, ResultSet rs) {
        try { if (rs != null) rs.close(); if (ps != null) ps.close(); if (conn != null) conn.close(); } catch (SQLException e) {}
    }
}