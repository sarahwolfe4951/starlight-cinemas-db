import java.io.File;
import java.io.FileNotFoundException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class StarlightDB
{
    private static final List<String> ALLOWED_ROLES = List.of
    (
        "team_member", "shift_supervisor", "general_manager", "hr_payroll"
    );

    // Returns the allowed columns for a valid table, or stops if the table is unknown
    private static List<String> getAllowedColumns(String table)
    {
        if (table.equals("users"))
        {
            return List.of("user_id", "username", "role", "display_name", "work_email", "hourly_wage");
        }
        else if (table.equals("movies"))
        {
            return List.of("movie_id", "title", "rating", "auditorium", "showtime");
        }
        else if (table.equals("loyalty_members"))
        {
            return List.of("member_id", "member_name", "points_balance", "personal_email");
        }
        else if (table.equals("sales"))
        {
            return List.of("sale_id", "movie_id", "recorded_by_user_id", "item_type", "amount", "sale_date");
        }
        else
        {
            throw new IllegalArgumentException("Blocked: unknown table '" + table + "'");
        }
    }

    // Checks that the table and every column name are on the allow list
    private static void validateTableAndColumns(String table, List<String> columns)
    {
        List<String> validCols = getAllowedColumns(table);

        for (String col : columns)
        {
            if (!validCols.contains(col))
            {
                throw new IllegalArgumentException("Blocked: unknown column '" + col + "' in table '" + table + "'");
            }
        }
    }

    // Reads a setting from environment variables first, then falls back to the local .env file
    private static String requireSetting(String key)
    {
        String value = System.getenv(key);

        if (value != null && !value.isBlank())
        {
            return value;
        }

        File envFile = new File(".env");
        if (envFile.exists())
        {
            try (Scanner scanner = new Scanner(envFile))
            {
                while (scanner.hasNextLine())
                {
                    String line = scanner.nextLine().trim();
                    if (line.isEmpty() || line.startsWith("#"))
                    {
                        continue;
                    }

                    int eq = line.indexOf('=');
                    if (eq > 0)
                    {
                        String fileKey = line.substring(0, eq).trim();
                        String fileVal = line.substring(eq + 1).trim();
                        if (fileKey.equals(key) && !fileVal.isBlank())
                        {
                            return fileVal;
                        }
                    }
                }
            }
            catch (FileNotFoundException e)
            {
                throw new IllegalStateException("Could not read .env file.");
            }
        }

        throw new IllegalStateException
        (
            "Missing required setting: " + key + ". Set it in your environment or .env file."
        );
    }

    // Connects to PostgreSQL using one of the 4 least privilege roles
    private static Connection connectAs(String role) throws SQLException
    {
        if (!ALLOWED_ROLES.contains(role))
        {
            throw new IllegalArgumentException("Invalid database role: " + role);
        }

        String host = requireSetting("DB_HOST");
        String port = requireSetting("DB_PORT");
        String dbName = requireSetting("DB_NAME");
        String password = requireSetting(role.toUpperCase() + "_PASSWORD");

        String url = "jdbc:postgresql://" + host + ":" + port + "/" + dbName;
        return DriverManager.getConnection(url, role, password);
    }
    
    
    
    // --- Add Function (Inserts a record using parameterized queries) ---
    public static int addRecord(String role, String table, List<String> columns, List<Object> values) throws SQLException
    {
        if (columns.isEmpty() || columns.size() != values.size())
        {
            throw new IllegalArgumentException("Columns and values must be non-empty and the same size.");
        }

        validateTableAndColumns(table, columns);

        // Build "?, ?, ?" for the parameterized query
        List<String> questionMarks = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++)
        {
            questionMarks.add("?");
        }

        String colList = String.join(", ", columns);
        String placeholders = String.join(", ", questionMarks);
        String sql = "insert into " + table + " (" + colList + ") values (" + placeholders + ")";

        try (Connection conn = connectAs(role);
             PreparedStatement ps = conn.prepareStatement(sql))
        {
            for (int i = 0; i < values.size(); i++)
            {
                ps.setObject(i + 1, values.get(i));
            }

            return ps.executeUpdate();
        }
    }
    
    
    
    // --- Search Function (Finds records using parameterized queries) ---
    public static List<String> searchRecords(String role, String table, List<String> selectColumns,
        String filterColumn, Object filterValue) throws SQLException
    {
        List<String> allCols = new ArrayList<>(selectColumns);
        allCols.add(filterColumn);
        validateTableAndColumns(table, allCols);

        String colList = String.join(", ", selectColumns);
        String sql = "select " + colList + " from " + table + " where " + filterColumn + " = ?";

        List<String> results = new ArrayList<>();

        try (Connection conn = connectAs(role);
             PreparedStatement ps = conn.prepareStatement(sql))
        {
            ps.setObject(1, filterValue);

            try (ResultSet rs = ps.executeQuery())
            {
                ResultSetMetaData meta = rs.getMetaData();
                int colCount = meta.getColumnCount();

                while (rs.next())
                {
                    List<String> rowParts = new ArrayList<>();

                    for (int i = 1; i <= colCount; i++)
                    {
                        rowParts.add(meta.getColumnName(i) + "=" + rs.getObject(i));
                    }

                    results.add(String.join(", ", rowParts));
                }
            }
        }

        return results;
    }
    
    
    
    // --- Demo Runner (Shows 1 allowed & 1 denied call for every role) ---
    public static void main(String[] args)
    {
        System.out.println("--- Starlight Cinemas Database Demo ---");


        // --- Role 1: team_member (Segregation of Duties: can ring up sales, can't view revenue) ---
        System.out.println("\n--- 1. Role: team_member ---");

        System.out.println("Allowed: Ring up a concession sale (insert into sales)");
        try
        {
            List<String> cols = List.of("movie_id", "recorded_by_user_id", "item_type", "amount");
            List<Object> vals = List.of(1, 1, "Medium Popcorn", 8.50);
            int rows = addRecord("team_member", "sales", cols, vals);
            System.out.println("  -> Success! Rows inserted: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }

        System.out.println("Denied: Try to view daily revenue (select from sales)");
        try
        {
            List<String> rows = searchRecords("team_member", "sales",
                List.of("sale_id", "item_type", "amount"), "movie_id", 1);
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }


        // --- Role 2: shift_supervisor (Column-Level Restriction: can view staff, can't view hourly_wage) ---
        System.out.println("\n--- 2. Role: shift_supervisor ---");

        System.out.println("Allowed: Look up staff roster (select non-wage columns from users)");
        try
        {
            List<String> rows = searchRecords("shift_supervisor", "users",
                List.of("user_id", "username", "role", "display_name", "work_email"), "role", "Team Member");
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }

        System.out.println("Denied: Try to view employee pay (select hourly_wage from users)");
        try
        {
            List<String> rows = searchRecords("shift_supervisor", "users",
                List.of("display_name", "hourly_wage"), "role", "Team Member");
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }


        // --- Role 3: general_manager (Segregation of Duties: can audit sales, can't insert fake sales) ---
        System.out.println("\n--- 3. Role: general_manager ---");

        System.out.println("Allowed: Audit ticket & concession sales (select from sales)");
        try
        {
            List<String> rows = searchRecords("general_manager", "sales",
                List.of("sale_id", "item_type", "amount"), "movie_id", 1);
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }

        System.out.println("Denied: Try to insert a sales transaction (insert into sales)");
        try
        {
            List<String> cols = List.of("movie_id", "recorded_by_user_id", "item_type", "amount");
            List<Object> vals = List.of(1, 3, "Test Override", 0.01);
            int rows = addRecord("general_manager", "sales", cols, vals);
            System.out.println("  -> Rows inserted: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }


        // --- Role 4: hr_payroll (Least Privilege: can view wages, can't access sales) ---
        System.out.println("\n--- 4. Role: hr_payroll ---");

        System.out.println("Allowed: View employee wage info (select hourly_wage from users)");
        try
        {
            List<String> rows = searchRecords("hr_payroll", "users",
                List.of("display_name", "role", "hourly_wage"), "username", "jdoe");
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }

        System.out.println("Denied: Try to access ticket sales (select from sales)");
        try
        {
            List<String> rows = searchRecords("hr_payroll", "sales",
                List.of("sale_id", "amount"), "movie_id", 1);
            System.out.println("  -> Results: " + rows);
        }
        catch (SQLException e)
        {
            System.out.println("  -> Blocked by database: " + e.getMessage());
        }
    }
}