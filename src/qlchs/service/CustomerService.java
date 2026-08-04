/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.service;

import qlchs.dao.CustomerDAO;
import qlchs.model.Customer;
import java.util.List;

public class CustomerService {
    private CustomerDAO dao = new CustomerDAO();
    
    public boolean insert(Customer customer) {
        return dao.insert(customer);
    }

    public boolean delete(int id) {
        return dao.delete(id);
    }

    public boolean update(Customer customer) {
        return dao.update(customer);
    }

    public Customer findById(int id) {
        return dao.findById(id);
    }
    
    public Customer findByName(String name) {
        return dao.findByName(name);
    }

    public List<Customer> getAll() {
        return dao.getAll();
    }
    
    // ĐÃ XÓA phương thức findAll() vì không có trong DAO
    
    public int countCustomers() {
        return dao.countCustomer();
    }
}