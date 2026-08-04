/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.service;

import qlchs.dao.BookDAO;
import qlchs.model.Book;
import java.util.List;

public class BookService {
    private BookDAO dao = new BookDAO();
    
    public boolean insert(Book book) {
        return dao.insert(book);
    }
    
    public boolean delete(int id) {
        return dao.delete(id);
    }
    
    public boolean update(Book book) {
        return dao.update(book);
    }
    
    public Book findById(int id) {
        return dao.findById(id);
    }
    
    public List<Book> getAll() {
        return dao.getAll();
    }
}