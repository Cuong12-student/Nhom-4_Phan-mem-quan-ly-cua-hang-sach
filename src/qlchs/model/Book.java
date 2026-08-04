package qlchs.model;

public class Book {
    private int bookId;
    private String bookName;
    private String author;
    private double price;
    private int quantity;
    // 2 BIẾN MỚI CHO E-LIBRARY
    private double rentPrice; 
    private String readLink;  
    
    public Book() {
    }
    
    public Book(int bookId, String bookName, String author, double price, int quantity, double rentPrice, String readLink) {
        this.bookId = bookId;
        this.bookName = bookName;
        this.author = author;
        this.price = price;
        this.quantity = quantity;
        this.rentPrice = rentPrice;
        this.readLink = readLink;
    }
    
    public int getBookId() { return bookId; }
    public void setBookId(int bookId) { this.bookId = bookId; }
    
    public String getBookName() { return bookName; }
    public void setBookName(String bookName) { this.bookName = bookName; }
    
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
    
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public double getRentPrice() { return rentPrice; }
    public void setRentPrice(double rentPrice) { this.rentPrice = rentPrice; }

    public String getReadLink() { return readLink; }
    public void setReadLink(String readLink) { this.readLink = readLink; }
    
    @Override
    public String toString() {
        return bookId + " - " + bookName;
    }
}