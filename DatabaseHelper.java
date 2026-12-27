import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;

public class DatabaseHelper {
    private static final String URL = System.getenv("DB_URL") != null
        ? System.getenv("DB_URL")
        : "jdbc:mysql://localhost:3306/todo?useSSL=false";
    private static final String USER = System.getenv("DB_USER") != null
        ? System.getenv("DB_USER")
        : "root";
    private static final String PASSWORD = System.getenv("DB_PASS") != null
        ? System.getenv("DB_PASS")
        : "";

    private static Connection getConnection() throws Exception {
        Class.forName("com.mysql.jdbc.Driver");
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    // Load all tasks from MySQL (newest first)
    public static ArrayList<Task1> getAllTasks() {
        ArrayList<Task1> list = new ArrayList<Task1>();
        String sql = "SELECT * FROM tasks ORDER BY id DESC";
        Connection conn = null;
        Statement stmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            stmt = conn.createStatement();
            rs = stmt.executeQuery(sql);

            while (rs.next()) {
                Task1 t = new Task1(
                    rs.getString("title"),
                    rs.getString("category"),
                    rs.getString("priority"),
                    rs.getString("due_date")
                );
                t.setId(rs.getInt("id"));
                t.setCompleted(rs.getBoolean("is_completed"));
                t.setCreatedAt(rs.getString("created_at"));
                list.add(t);
            }
        } catch (Exception e) {
            System.out.println("DB Load Error: " + e.getMessage());
        } finally {
            closeQuietly(rs, stmt, conn);
        }
        return list;
    }

    // Add a new task to MySQL
    public static void addTask(String title, String category, String priority, String createdAt, String dueDate) {
        String sql = "INSERT INTO tasks (title, category, priority, is_completed, created_at, due_date) VALUES (?, ?, ?, false, ?, ?)";
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql);
            ps.setString(1, title);
            ps.setString(2, category);
            ps.setString(3, priority);
            ps.setString(4, createdAt);
            ps.setString(5, (dueDate == null) ? "" : dueDate);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DB Add Error: " + e.getMessage());
        } finally {
            closeQuietly(null, ps, conn);
        }
    }

    // Edit / Update an existing task in MySQL
    public static void updateTask(int id, String title, String category, String priority, String dueDate) {
        String sql = "UPDATE tasks SET title = ?, category = ?, priority = ?, due_date = ? WHERE id = ?";
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql);
            ps.setString(1, title);
            ps.setString(2, category);
            ps.setString(3, priority);
            ps.setString(4, (dueDate == null) ? "" : dueDate);
            ps.setInt(5, id);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DB Update Error: " + e.getMessage());
        } finally {
            closeQuietly(null, ps, conn);
        }
    }

    // Toggle task completed status in MySQL
    public static void toggleTask(int id) {
        String sql = "UPDATE tasks SET is_completed = NOT is_completed WHERE id = ?";
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DB Toggle Error: " + e.getMessage());
        } finally {
            closeQuietly(null, ps, conn);
        }
    }

    // Delete a single task from MySQL
    public static void deleteTask(int id) {
        String sql = "DELETE FROM tasks WHERE id = ?";
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DB Delete Error: " + e.getMessage());
        } finally {
            closeQuietly(null, ps, conn);
        }
    }

    // Delete all completed tasks in one click
    public static void clearCompleted() {
        String sql = "DELETE FROM tasks WHERE is_completed = true";
        Connection conn = null;
        PreparedStatement ps = null;

        try {
            conn = getConnection();
            ps = conn.prepareStatement(sql);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DB Clear Completed Error: " + e.getMessage());
        } finally {
            closeQuietly(null, ps, conn);
        }
    }

    // Safely close database resources (Java 7 compatible)
    private static void closeQuietly(ResultSet rs, Statement stmt, Connection conn) {
        try { if (rs != null) rs.close(); } catch (Exception ignored) {}
        try { if (stmt != null) stmt.close(); } catch (Exception ignored) {}
        try { if (conn != null) conn.close(); } catch (Exception ignored) {}
    }
}