/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.service;

import qlchs.dao.OrderDetailsDAO;
import qlchs.model.OrderDetails;
import java.math.BigDecimal;
import java.util.List;

public class OrderDetailsService {
    private OrderDetailsDAO dao = new OrderDetailsDAO();
    
    public boolean insert(OrderDetails detail) {
        return dao.insert(detail);
    }
    
    public boolean update(OrderDetails detail) {
        return dao.update(detail);
    }
    
    public boolean delete(int id) {
        return dao.delete(id);
    }
    
    public OrderDetails findById(int id) {
        return dao.findById(id);
    }
    
    public List<OrderDetails> getAll() {
        return dao.getAll();
    }
    
    public BigDecimal getTotalRevenue() {
        return dao.getTotalRevenue();
    }
}