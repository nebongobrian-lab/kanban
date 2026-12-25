package com.kanban;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Runs against an in-memory H2 database built from database/schema.sql, so MySQL is not needed. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:t;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "app.upload-dir=target/test-uploads"})
@AutoConfigureMockMvc
class KanbanTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;

    @BeforeEach
    void resetDatabase() throws Exception {
        db.sql("DROP ALL OBJECTS").update();
        String script = Files.readString(Path.of("database/schema.sql"))
                .replaceAll("(?m)^\\s*--.*$", "").replaceAll("--[^\n]*", "")
                .replaceAll("(DROP DATABASE|CREATE DATABASE|USE )[^;]*;", "");
        for (String statement : script.split(";"))
            if (!statement.isBlank()) db.sql(statement).update();
    }

    private void post_(String user, MockHttpServletRequestBuilder request, int expected) throws Exception {
        mvc.perform(request.with(user(user)).with(csrf())).andExpect(status().is(expected));
    }

    private String taskStatus(int id) {
        return db.sql("SELECT status FROM task WHERE id = ?").param(id).query(String.class).single();
    }

    private long count(String table) {
        return db.sql("SELECT COUNT(*) FROM " + table).query(Long.class).single();
    }

    @Test void anonymousUserIsSentToLogin() throws Exception {
        mvc.perform(get("/projects/1")).andExpect(status().isFound());
    }

    @Test void seededAccountCanLogIn() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "leader1").param("password", "Test@123"))
           .andExpect(redirectedUrl("/"));
    }

    @Test void everyRoleSeesTheProjectButOutsidersDoNot() throws Exception {
        for (String u : new String[]{"leader1", "member1", "advisor1"})
            mvc.perform(get("/projects/1").with(user(u))).andExpect(status().isOk());
        post_("x", post("/register").param("username", "outsider").param("password", "Password1")
                .param("fullName", "Out Sider"), 302);
        mvc.perform(get("/projects/1").with(user("outsider"))).andExpect(status().isForbidden());
    }

    @Test void memberMovesOwnTaskOnlyAndCannotSkipSteps() throws Exception {
        post_("member1", post("/tasks/3/status").param("status", "COMPLETED"), 302);
        assertEquals("TODO", taskStatus(3));
        post_("member1", post("/tasks/3/status").param("status", "IN_PROGRESS"), 302);
        assertEquals("IN_PROGRESS", taskStatus(3));
        post_("member1", post("/tasks/1/status").param("status", "IN_PROGRESS"), 403);
        post_("advisor1", post("/tasks/3/status").param("status", "COMPLETED"), 403);
    }

    @Test void onlyLeaderManagesTasks() throws Exception {
        post_("member1", post("/tasks/3/delete"), 403);
        post_("leader1", post("/tasks/3/delete"), 302);
        assertEquals(2, count("task"));
    }

    @Test void duplicateAndInvalidTasksAreRejected() throws Exception {
        var duplicate = post("/projects/1/tasks").param("title", "Design database")
                .param("startDate", "2026-01-01").param("dueDate", "2026-01-02");
        var backwards = post("/projects/1/tasks").param("title", "Other")
                .param("startDate", "2026-01-02").param("dueDate", "2026-01-01");
        post_("leader1", duplicate, 302);
        post_("leader1", backwards, 302);
        assertEquals(3, count("task"));
    }

    @Test void lastLeaderCannotBeRemovedAndStudentsCannotAdvise() throws Exception {
        post_("leader1", post("/projects/1/members/1/remove"), 302);
        post_("leader1", post("/projects/1/members/2/role").param("role", "ADVISOR"), 302);
        assertEquals(3, count("project_member"));
    }

    @Test void uploadRulesAndFeedbackRules() throws Exception {
        mvc.perform(multipart("/projects/1/documents").file(new MockMultipartFile("file", "a.exe", null, new byte[]{1}))
                .param("category", "OTHER").with(user("member1")).with(csrf()));
        assertEquals(0, count("document"));
        mvc.perform(multipart("/projects/1/documents").file(new MockMultipartFile("file", "../spec.pdf", null, new byte[]{1}))
                .param("category", "DESIGN").with(user("member1")).with(csrf()));
        mvc.perform(get("/documents/1").with(user("advisor1"))).andExpect(status().isOk());
        post_("member1", post("/projects/1/feedback").param("content", "hi"), 403);
        post_("advisor1", post("/projects/1/feedback").param("content", "Good"), 302);
    }
}
