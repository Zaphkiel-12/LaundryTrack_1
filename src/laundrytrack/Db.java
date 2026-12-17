package laundrytrack;

import java.sql.*;

public final class Db {
    private Db() {}
    private static String env(String k, String d) { String v = System.getenv(k); return v == null ? d : v; }
    static final String URL = env("LT_DB_URL", "jdbc:mysql://localhost:3306/laundrytrack?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Manila");
    static final String USER = env("LT_DB_USER", "root");
    static final String PASS = env("LT_DB_PASS", "");

    public static Connection get() throws SQLException {
        try { Class.forName("com.mysql.cj.jdbc.Driver"); }
        catch (ClassNotFoundException e) { throw new SQLException("MySQL driver is missing. Add the MySQL JDBC Driver library to the project."); }
        return DriverManager.getConnection(URL, USER, PASS);
    }
}
