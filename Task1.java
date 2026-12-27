import java.text.SimpleDateFormat;
import java.util.Date;

public class Task1 {
    private int id;
    private String title;
    private String category;    // Study, Personal, Work, NSS
    private String priority;    // HIGH, MEDIUM, LOW
    private boolean isCompleted;
    private String createdAt;
    private String dueDate;     // Format: YYYY-MM-DD

    private static int nextId = 1;
    private static final SimpleDateFormat FORMATTER =
            new SimpleDateFormat("dd MMM, hh:mm a");

    // Main Constructor
    public Task1(String title, String category, String priority, String dueDate) {
        this.id = nextId++;
        this.title = (title == null) ? "Untitled Task" : title.trim();
        this.category = (category == null || category.trim().isEmpty()) ? "General" : category.trim();
        this.priority = (priority == null || priority.trim().isEmpty()) ? "MEDIUM" : priority.trim().toUpperCase();
        this.isCompleted = false;
        this.createdAt = FORMATTER.format(new Date());
        this.dueDate = (dueDate == null) ? "" : dueDate.trim();
    }

    // Backwards-compatible Constructor
    public Task1(String title, String category, String priority) {
        this(title, category, priority, "");
    }

    public Task1(String title) {
        this(title, "General", "MEDIUM", "");
    }

    // Getters
    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getPriority() { return priority; }
    public boolean isCompleted() { return isCompleted; }
    public String getCreatedAt() { return createdAt; }
    public String getDueDate() { return dueDate; }

    // Setters
    public void setId(int id) { this.id = id; }

    public void setTitle(String title) {
        if (title != null && !title.trim().isEmpty()) {
            this.title = title.trim();
        }
    }

    public void setCategory(String category) {
        if (category != null && !category.trim().isEmpty()) {
            this.category = category.trim();
        }
    }

    public void setPriority(String priority) {
        if (priority != null && !priority.trim().isEmpty()) {
            this.priority = priority.trim().toUpperCase();
        }
    }

    public void setCompleted(boolean completed) { this.isCompleted = completed; }

    public void setCreatedAt(String createdAt) {
        if (createdAt != null && !createdAt.trim().isEmpty()) {
            this.createdAt = createdAt.trim();
        }
    }

    public void setDueDate(String dueDate) {
        this.dueDate = (dueDate == null) ? "" : dueDate.trim();
    }

    public void toggleComplete() { this.isCompleted = !this.isCompleted; }
    public void markAsCompleted() { this.isCompleted = true; }

    public String toJson() {
        return String.format(
            "{\"id\":%d,\"title\":\"%s\",\"category\":\"%s\",\"priority\":\"%s\",\"completed\":%b,\"createdAt\":\"%s\",\"dueDate\":\"%s\"}",
            id,
            escapeJson(title),
            escapeJson(category),
            escapeJson(priority),
            isCompleted,
            escapeJson(createdAt),
            escapeJson(dueDate)
        );
    }

    private String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    public String toString() {
        return (isCompleted ? "[DONE] " : "[TODO] ") + title + " (" + priority + " | " + category + ")";
    }
}