package com.kanban;

import java.security.Principal;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Authorization: what may you do in THIS project? Every controller checks here. */
@Service
public class Access {
    private final JdbcClient db;

    public Access(JdbcClient db) { this.db = db; }

    public Models.UserRow user(Principal principal) {
        return db.sql("SELECT id, username, full_name, email, user_type FROM users WHERE username = ?")
                .param(principal.getName())
                .query(Models.UserRow.class).single();
    }

    /** Returns the caller's role if it is one of the allowed roles, otherwise 403. */
    public String require(long projectId, long userId, String... allowed) {
        String role = db.sql("SELECT role FROM project_member WHERE project_id = ? AND user_id = ?")
                .params(projectId, userId)
                .query(String.class).optional()
                .orElseThrow(Errors::forbidden);
        if (allowed.length > 0 && !List.of(allowed).contains(role)) throw Errors.forbidden();
        return role;
    }
}
