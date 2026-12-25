package com.kanban;

import java.security.Principal;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Task cards and the Kanban status flow. */
@Controller
public class TaskController {
    static final String SELECT_TASK = """
            SELECT t.id, t.project_id, t.title, t.description, t.assignee_id, u.full_name AS assignee,
                   t.status, t.start_date, t.due_date
            FROM task t LEFT JOIN users u ON u.id = t.assignee_id""";

    private final JdbcClient db;
    private final Access access;

    public TaskController(JdbcClient db, Access access) {
        this.db = db;
        this.access = access;
    }

    @PostMapping("/projects/{projectId}/tasks")
    String create(@PathVariable long projectId, Principal principal, String title, String description,
                  @RequestParam(required = false) Long assigneeId,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {
        access.require(projectId, access.user(principal).id(), "LEADER");
        if (dueDate.isBefore(startDate)) throw new Errors.RuleException("Due date cannot be before start date.");
        checkAssignee(projectId, assigneeId);
        try {
            db.sql("INSERT INTO task (project_id, title, description, assignee_id, start_date, due_date) VALUES (?, ?, ?, ?, ?, ?)")
              .params(projectId, Errors.required(title, "Title", 150),
                      description == null ? "" : description.trim(), assigneeId, startDate, dueDate)
              .update();
        } catch (DuplicateKeyException e) {
            throw new Errors.RuleException("This project already has a task with that title.");
        }
        return "redirect:/projects/" + projectId;
    }

    @PostMapping("/tasks/{id}/assign")
    String assign(@PathVariable long id, Principal principal, @RequestParam(required = false) Long assigneeId) {
        Models.TaskRow task = find(id);
        access.require(task.projectId(), access.user(principal).id(), "LEADER");
        checkAssignee(task.projectId(), assigneeId);
        db.sql("UPDATE task SET assignee_id = ? WHERE id = ?").params(assigneeId, id).update();
        return "redirect:/projects/" + task.projectId();
    }

    @PostMapping("/tasks/{id}/status")
    @Transactional
    public String move(@PathVariable long id, Principal principal, String status) {
        Models.TaskRow task = find(id);
        long me = access.user(principal).id();
        String role = access.require(task.projectId(), me, "LEADER", "MEMBER");
        boolean leader = "LEADER".equals(role);
        if (!leader && !Objects.equals(task.assigneeId(), me)) throw Errors.forbidden();

        if (!allowed(task.status(), status, leader))
            throw new Errors.RuleException("A task cannot move from " + task.status() + " to " + status + ".");

        // "AND status = ?" makes a double click or a simultaneous change harmless.
        int changed = db.sql("UPDATE task SET status = ? WHERE id = ? AND status = ?")
                .params(status, id, task.status()).update();
        if (changed == 0) throw new Errors.RuleException("The task was already changed. Please check the board.");
        db.sql("INSERT INTO task_status_log (task_id, old_status, new_status, changed_by) VALUES (?, ?, ?, ?)")
          .params(id, task.status(), status, me).update();
        return "redirect:/projects/" + task.projectId();
    }

    /** The state machine: TODO -> IN_PROGRESS -> COMPLETED; only a leader can reopen. */
    static boolean allowed(String from, String to, boolean leader) {
        return switch (from) {
            case "TODO" -> "IN_PROGRESS".equals(to);
            case "IN_PROGRESS" -> "COMPLETED".equals(to);
            case "COMPLETED" -> leader && "IN_PROGRESS".equals(to);
            default -> false;
        };
    }

    @PostMapping("/tasks/{id}/delete")
    String delete(@PathVariable long id, Principal principal) {
        Models.TaskRow task = find(id);
        access.require(task.projectId(), access.user(principal).id(), "LEADER");
        db.sql("DELETE FROM task WHERE id = ?").param(id).update();
        return "redirect:/projects/" + task.projectId();
    }

    private Models.TaskRow find(long id) {
        return db.sql(SELECT_TASK + " WHERE t.id = ?").param(id)
                .query(Models.TaskRow.class).optional().orElseThrow(Errors::notFound);
    }

    private void checkAssignee(long projectId, Long assigneeId) {
        if (assigneeId == null) return;
        long found = db.sql("SELECT COUNT(*) FROM project_member WHERE project_id = ? AND user_id = ? AND role <> 'ADVISOR'")
                .params(projectId, assigneeId).query(Long.class).single();
        if (found == 0) throw new Errors.RuleException("The assignee must be a leader or member of this project.");
    }
}
