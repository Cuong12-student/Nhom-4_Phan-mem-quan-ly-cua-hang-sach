/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.service;

import qlchs.dao.OrderDAO;
import qlchs.model.Order;
import qlchs.model.OrderView;
import java.math.BigDecimal;
import java.util.List;

public class OrderService {
    private OrderDAO dao = new OrderDAO();
    
    public boolean insert(Order order) {
        return dao.insert(order);
    }
    
    public boolean update(Order order) {
        return dao.update(order);
    }
    
    public boolean delete(int id) {
        return dao.delete(id);
    }
    
    public Order findById(int id) {
        return dao.findById(id);
    }
    
    public OrderView findOrderViewById(int id) {
        return dao.findOrderViewById(id);
    }

    public List<Order> getAll() {
        return dao.getAll();
    }
    
    public List<OrderView> getAllOrderViews() {
        return dao.getAllOrderViews();
    }
    
    public BigDecimal getTotalRevenue() {
        return dao.getTotalRevenue();
    }
}