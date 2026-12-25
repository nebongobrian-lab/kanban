package com.kanban;

import java.security.Principal;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** Project list, project page (board, members, documents, feedback, charts) and member management. */
@Controller
public class ProjectController {
    private final JdbcClient db;
    private final Access access;

    public ProjectController(JdbcClient db, Access access) {
        this.db = db;
        this.access = access;
    }

    @GetMapping("/")
    String list(Principal principal, Model model) {
        Models.UserRow me = access.user(principal);
        model.addAttribute("me", me);
        model.addAttribute("projects", db.sql("""
                SELECT p.id, p.name, p.description, m.role
                FROM project p JOIN project_member m ON m.project_id = p.id
                WHERE m.user_id = ? ORDER BY p.id DESC""")
                .param(me.id()).query(Models.ProjectRow.class).list());
        return "projects";
    }

    /** The creator becomes Leader. Both inserts succeed or neither does. */
    @PostMapping("/projects")
    @Transactional
    public String create(Principal principal, String name, String description) {
        Models.UserRow me = access.user(principal);
        if ("FACULTY".equals(me.userType())) throw Errors.forbidden();
        var key = new GeneratedKeyHolder();
        db.sql("INSERT INTO project (name, description, created_by) VALUES (?, ?, ?)")
          .params(Errors.required(name, "Project name", 100),
                  description == null ? "" : description.trim(), me.id())
          .update(key, "id");
        long id = key.getKey().longValue();
        db.sql("INSERT INTO project_member (project_id, user_id, role) VALUES (?, ?, 'LEADER')")
          .params(id, me.id()).update();
        return "redirect:/projects/" + id;
    }

    @GetMapping("/projects/{id}")
    String view(@PathVariable long id, Principal principal, Model model) {
        Models.UserRow me = access.user(principal);
        String role = access.require(id, me.id());

        List<Models.TaskRow> tasks = db.sql(TaskController.SELECT_TASK + " WHERE t.project_id = ? ORDER BY t.due_date, t.id")
                .param(id).query(Models.TaskRow.class).list();
        List<Models.MemberRow> members = db.sql("""
                SELECT u.id AS user_id, u.username, u.full_name, m.role
                FROM project_member m JOIN users u ON u.id = m.user_id
                WHERE m.project_id = ? ORDER BY m.role, u.full_name""")
                .param(id).query(Models.MemberRow.class).list();

        model.addAttribute("me", me);
        model.addAttribute("role", role);
        model.addAttribute("project", db.sql("SELECT id, name, description, ? AS role FROM project WHERE id = ?")
                .params(role, id).query(Models.ProjectRow.class).single());
        model.addAttribute("tasks", tasks);
        model.addAttribute("members", members);
        model.addAttribute("statuses", List.of("TODO", "IN_PROGRESS", "COMPLETED"));
        model.addAttribute("documents", db.sql(DocumentController.SELECT_DOC + " WHERE d.project_id = ? ORDER BY d.category, d.id DESC")
                .param(id).query(Models.DocumentRow.class).list());
        model.addAttribute("feedback", db.sql("""
                SELECT u.full_name AS advisor, f.content, f.created_at
                FROM feedback f JOIN users u ON u.id = f.advisor_id
                WHERE f.project_id = ? ORDER BY f.id DESC""")
                .param(id).query(Models.FeedbackRow.class).list());
        model.addAttribute("history", db.sql("""
                SELECT t.title, l.old_status, l.new_status, u.full_name AS changed_by, l.changed_at
                FROM task_status_log l
                JOIN task t ON t.id = l.task_id JOIN users u ON u.id = l.changed_by
                WHERE t.project_id = ? ORDER BY l.id DESC LIMIT 10""")
                .param(id).query(Models.LogRow.class).list());

        addStatistics(model, tasks, members);
        return "project";
    }

    /** Numbers for the charts, counted from the task list. */
    private void addStatistics(Model model, List<Models.TaskRow> tasks, List<Models.MemberRow> members) {
        Map<String, Long> status = new LinkedHashMap<>();
        for (String s : List.of("TODO", "IN_PROGRESS", "COMPLETED"))
            status.put(s, tasks.stream().filter(t -> t.status().equals(s)).count());

        List<String> names = new ArrayList<>();
        List<Long> load = new ArrayList<>();
        for (Models.MemberRow m : members) {
            if ("ADVISOR".equals(m.role())) continue;
            names.add(m.fullName());
            load.add(tasks.stream().filter(t -> Objects.equals(t.assigneeId(), m.userId())).count());
        }
        model.addAttribute("statusCounts", status);
        model.addAttribute("memberNames", names);
        model.addAttribute("memberLoad", load);
        model.addAttribute("completion", tasks.isEmpty() ? 0 : Math.round(100.0 * status.get("COMPLETED") / tasks.size()));
        model.addAttribute("overdueCount", tasks.stream().filter(Models.TaskRow::overdue).count());
    }

    @PostMapping("/projects/{id}/members")
    String addMember(@PathVariable long id, Principal principal, String username, String role) {
        access.require(id, access.user(principal).id(), "LEADER");
        Models.UserRow user = db.sql("SELECT id, username, full_name, email, user_type FROM users WHERE username = ?")
                .param(Errors.required(username, "Username", 50))
                .query(Models.UserRow.class).optional()
                .orElseThrow(() -> new Errors.RuleException("No user with that username."));
        checkRole(role, user.userType());
        try {
            db.sql("INSERT INTO project_member (project_id, user_id, role) VALUES (?, ?, ?)")
              .params(id, user.id(), role).update();
        } catch (DuplicateKeyException e) {
            throw new Errors.RuleException("That user is already in this project.");
        }
        return "redirect:/projects/" + id;
    }

    @PostMapping("/projects/{id}/members/{userId}/role")
    @Transactional
    public String changeRole(@PathVariable long id, @PathVariable long userId, Principal principal, String role) {
        access.require(id, access.user(principal).id(), "LEADER");
        String type = db.sql("SELECT user_type FROM users u JOIN project_member m ON m.user_id = u.id WHERE m.project_id = ? AND u.id = ?")
                .params(id, userId).query(String.class).optional().orElseThrow(Errors::notFound);
        checkRole(role, type);
        if (!"LEADER".equals(role)) keepOneLeader(id, userId);
        db.sql("UPDATE project_member SET role = ? WHERE project_id = ? AND user_id = ?")
          .params(role, id, userId).update();
        return "redirect:/projects/" + id;
    }

    @PostMapping("/projects/{id}/members/{userId}/remove")
    @Transactional
    public String remove(@PathVariable long id, @PathVariable long userId, Principal principal) {
        access.require(id, access.user(principal).id(), "LEADER");
        keepOneLeader(id, userId);
        db.sql("UPDATE task SET assignee_id = NULL WHERE project_id = ? AND assignee_id = ?").params(id, userId).update();
        db.sql("DELETE FROM project_member WHERE project_id = ? AND user_id = ?").params(id, userId).update();
        return "redirect:/projects/" + id;
    }

    /** Faculty can only advise; students can only lead or be members. */
    private void checkRole(String role, String userType) {
        if (role == null || !List.of("LEADER", "MEMBER", "ADVISOR").contains(role))
            throw new Errors.RuleException("Unknown role.");
        if ("ADVISOR".equals(role) != "FACULTY".equals(userType))
            throw new Errors.RuleException("Only faculty accounts can be advisors, and faculty can only be advisors.");
    }

    private void keepOneLeader(long projectId, long userId) {
        List<Long> leaders = db.sql("SELECT user_id FROM project_member WHERE project_id = ? AND role = 'LEADER' FOR UPDATE")
                .param(projectId).query(Long.class).list();
        if (leaders.equals(List.of(userId)))
            throw new Errors.RuleException("A project must keep at least one leader.");
    }
}
