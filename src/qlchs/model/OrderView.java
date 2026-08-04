package qlchs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class OrderView {
    private int orderId;
    private String customerName;
    private String employerName;
    private LocalDateTime orderTime;
    private BigDecimal total;
    
    public OrderView() {
    }
    
    public OrderView(int orderId, String customerName, String employerName, LocalDateTime orderTime, BigDecimal total) {
        this.orderId = orderId;
        this.customerName = customerName;
        this.employerName = employerName;
        this.orderTime = orderTime;
        this.total = total;
    }
    
    public int getOrderId() {
        return orderId;
    }
    
    public void setOrderId(int orderId) {
        this.orderId = orderId;
    }
    
    public String getCustomerName() {
        return customerName;
    }
    
    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }
    
    public String getEmployerName() {
        return employerName;
    }
    
    public void setEmployerName(String employerName) {
        this.employerName = employerName;
    }
    
    public LocalDateTime getOrderTime() {
        return orderTime;
    }
    
    public void setOrderTime(LocalDateTime orderTime) {
        this.orderTime = orderTime;
    }
    
    public BigDecimal getTotal() {
        return total;
    }
    
    public void setTotal(BigDecimal total) {
        this.total = total;
    }
}