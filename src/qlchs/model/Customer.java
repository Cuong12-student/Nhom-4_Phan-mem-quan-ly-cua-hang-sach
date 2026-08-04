package qlchs.model;

import java.sql.Timestamp;
import qlchs.service.RankService;

public class Customer {
    private int id;
    private String name;
    private String gender;
    private String phone;
    private String address;
    
    private double walletBalance;
    private int rewardPoints;
    private String customerRank;
    private Timestamp subEndDate;
    
    // 3 TRƯỜNG MỚI ĐỂ QUẢN LÝ TÀI KHOẢN APP
    private String username;
    private String password;
    private Timestamp createdAt;
    
    public Customer() {}
    
    public Customer(int id, String name, String gender, String phone, String address, 
                    double walletBalance, int rewardPoints, String customerRank, 
                    Timestamp subEndDate, String username, String password, Timestamp createdAt) {
        this.id = id;
        this.name = name;
        this.gender = gender;
        this.phone = phone;
        this.address = address;
        this.walletBalance = walletBalance;
        this.rewardPoints = rewardPoints;
        this.customerRank = customerRank;
        this.subEndDate = subEndDate;
        this.username = username;
        this.password = password;
        this.createdAt = createdAt;
    }
    
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    
    public double getWalletBalance() { return walletBalance; }
    public void setWalletBalance(double walletBalance) { this.walletBalance = walletBalance; }
    
    public String getCustomerRank() { return customerRank; }
    public void setCustomerRank(String customerRank) { this.customerRank = customerRank; }
    
    public Timestamp getSubEndDate() { return subEndDate; }
    public void setSubEndDate(Timestamp subEndDate) { this.subEndDate = subEndDate; }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public int getRewardPoints() { return rewardPoints; }
    
    // TỰ ĐỘNG CHỐT RANK DỰA VÀO ĐIỂM
    public void setRewardPoints(int rewardPoints) { 
        this.rewardPoints = rewardPoints;
        this.customerRank = RankService.rankForPoints(rewardPoints);
    }
    
    @Override
    public String toString() {
        return id + " - " + name + " (" + customerRank + ")";
    }
}
