package com.kanban;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Read-only data objects; each one is one row of a query result. */
public final class Models {
    private Models() {}

    public record UserRow(long id, String username, String fullName, String email, String userType) {}

    public record ProjectRow(long id, String name, String description, String role) {}

    public record MemberRow(long userId, String username, String fullName, String role) {}

    public record TaskRow(long id, long projectId, String title, String description, Long assigneeId,
                          String assignee, String status, LocalDate startDate, LocalDate dueDate) {
        /** Overdue is calculated, never stored. A task due today is not yet overdue. */
        public boolean overdue() {
            return !"COMPLETED".equals(status) && dueDate.isBefore(LocalDate.now());
        }
    }

    public record DocumentRow(long id, long projectId, String category, String originalName,
                              String storedName, String uploader, LocalDateTime uploadedAt) {}

    public record FeedbackRow(String advisor, String content, LocalDateTime createdAt) {}

    public record LogRow(String title, String oldStatus, String newStatus, String changedBy,
                         LocalDateTime changedAt) {}
}
