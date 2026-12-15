package Tasks;

import java.sql.*;
import java.util.*;

public class SqlInjectionDemo {
    private static final String URL = "jdbc:mysql://localhost:3306/medilink_lab";
    private static final String BASE = "SELECT id, name, diagnosis FROM patients WHERE name = ";

    /** Modes: vuln, valid (input validation), safe (prepared statement), least (limited DB account). */
    public static String search(String mode, String name) {
        if (mode.equals("valid") && !name.matches("[A-Za-z ]{1,30}")) return "BLOCKED: invalid input\n";
        boolean limited = mode.equals("least");   // each fix is tested alone to compare
        try (Connection c = DriverManager.getConnection(URL, limited ? "ml_limited" : "ml_full",
                                                        limited ? "Lab#Limit123" : "Lab#Full123");
             PreparedStatement ps = c.prepareStatement(mode.equals("safe") ? BASE + "?" : BASE + "'" + name + "'")) {
            if (mode.equals("safe")) ps.setString(1, name);
            StringBuilder out = new StringBuilder();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.append(rs.getString(1) + " | " + rs.getString(2) + " | " + rs.getString(3) + "\n");
            }
            return out.length() == 0 ? "No rows\n" : out.toString();
        } catch (SQLException e) {
            System.out.println("[DB LOG] " + e.getMessage());   // details stay on the server
            return "BLOCKED: query failed\n";
        }
    }

    public static void main(String[] args) {
        String[] attacks = {"' OR '1'='1", "' UNION SELECT id, username, password_hash FROM staff#"};
        for (String attack : attacks) {
            System.out.println("\n=== Attack: " + attack);
            for (String mode : List.of("vuln", "valid", "safe", "least"))
                System.out.print("--- " + mode + "\n" + search(mode, attack));
        }
    }
}
