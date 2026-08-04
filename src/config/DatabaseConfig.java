package qlchs.config;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DatabaseConfig {
    private static final Properties props = new Properties();
    private static DatabaseConfig instance;
    private static final String CONFIG_FILE = "application.properties";
    
    private DatabaseConfig() {
        loadProperties();
    }
    
    private void loadProperties() {
        try (InputStream input = DatabaseConfig.class.getClassLoader()
                .getResourceAsStream(CONFIG_FILE)) {
            
            if (input == null) {
                System.err.println("❌ KHÔNG TÌM THẤY FILE " + CONFIG_FILE);
                System.err.println("📁 Đường dẫn tìm kiếm: " + 
                    DatabaseConfig.class.getClassLoader().getResource(""));
                System.err.println("📁 Hãy đảm bảo file nằm trong thư mục src");
                return;
            }
            
            props.load(input);
            System.out.println("✅ Đã tìm thấy file " + CONFIG_FILE);
            
            // In thông tin kết nối (ẩn password)
            System.out.println("📊 URL: " + props.getProperty("db.url"));
            System.out.println("👤 User: " + props.getProperty("db.user"));
            
            // Load MySQL driver
            Class.forName(props.getProperty("db.driver"));
            System.out.println("✅ Đã load driver MySQL thành công!");
            
        } catch (Exception e) {
            System.err.println("❌ Lỗi load cấu hình: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public static DatabaseConfig getInstance() {
        if (instance == null) {
            instance = new DatabaseConfig();
        }
        return instance;
    }
    
    public Connection getConnection() throws SQLException {
        String url = props.getProperty("db.url");
        String user = props.getProperty("db.user");
        String password = props.getProperty("db.password");
        
        if (url == null || url.trim().isEmpty()) {
            throw new SQLException("URL database không được cấu hình");
        }
        
        try {
            Connection conn = DriverManager.getConnection(url, user, password);
            
            // Set character encoding cho tiếng Việt
            try (var stmt = conn.createStatement()) {
                stmt.execute("SET NAMES 'utf8mb4'");
                stmt.execute("SET CHARACTER SET utf8mb4");
            }
            
            System.out.println("✅ Kết nối database thành công!");
            return conn;
            
        } catch (SQLException e) {
            System.err.println("❌ Lỗi kết nối database: " + e.getMessage());
            System.err.println("URL: " + url);
            System.err.println("User: " + user);
            throw e;
        }
    }
    
    public String getProperty(String key) {
        return props.getProperty(key);
    }
}