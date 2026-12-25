package com.kanban;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Document upload/download and advisor feedback. */
@Controller
public class DocumentController {
    static final String SELECT_DOC = """
            SELECT d.id, d.project_id, d.category, d.original_name, d.stored_name,
                   u.full_name AS uploader, d.uploaded_at
            FROM document d JOIN users u ON u.id = d.uploaded_by""";
    private static final Set<String> TYPES = Set.of("pdf", "doc", "docx", "xlsx", "pptx", "txt", "md", "png", "jpg", "zip");
    private static final Set<String> CATEGORIES = Set.of("REQUIREMENT", "DESIGN", "TEST_REPORT", "OTHER");

    private final JdbcClient db;
    private final Access access;
    private final Path folder;

    public DocumentController(JdbcClient db, Access access, @Value("${app.upload-dir}") String dir) {
        this.db = db;
        this.access = access;
        this.folder = Path.of(dir).toAbsolutePath();
    }

    @PostMapping("/projects/{projectId}/documents")
    String upload(@PathVariable long projectId, Principal principal, String category,
                  @RequestParam MultipartFile file) throws IOException {
        long me = access.user(principal).id();
        access.require(projectId, me, "LEADER", "MEMBER");
        if (category == null || !CATEGORIES.contains(category)) throw new Errors.RuleException("Unknown category.");
        if (file.isEmpty()) throw new Errors.RuleException("Choose a non-empty file.");

        // Keep only the last part of the name, so "../../x" cannot escape the folder.
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "");
        name = Errors.required(name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1), "File name", 200);
        String type = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) throw new Errors.RuleException("File type not allowed. Allowed: " + TYPES);

        String stored = UUID.randomUUID() + "." + type;   // never trust the user's name on disk
        Files.createDirectories(folder);
        file.transferTo(folder.resolve(stored));
        db.sql("INSERT INTO document (project_id, category, original_name, stored_name, uploaded_by) VALUES (?, ?, ?, ?, ?)")
          .params(projectId, category, name, stored, me).update();
        return "redirect:/projects/" + projectId;
    }

    @GetMapping("/documents/{id}")
    @ResponseBody
    ResponseEntity<Resource> download(@PathVariable long id, Principal principal) {
        Models.DocumentRow doc = db.sql(SELECT_DOC + " WHERE d.id = ?").param(id)
                .query(Models.DocumentRow.class).optional().orElseThrow(Errors::notFound);
        access.require(doc.projectId(), access.user(principal).id());   // stops guessing other ids
        Resource file = new FileSystemResource(folder.resolve(doc.storedName()));
        if (!file.exists()) throw Errors.notFound();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(doc.originalName(), StandardCharsets.UTF_8).build().toString())
                .body(file);
    }

    @PostMapping("/projects/{projectId}/feedback")
    String feedback(@PathVariable long projectId, Principal principal, String content) {
        long me = access.user(principal).id();
        access.require(projectId, me, "ADVISOR");
        db.sql("INSERT INTO feedback (project_id, advisor_id, content) VALUES (?, ?, ?)")
          .params(projectId, me, Errors.required(content, "Feedback", 2000)).update();
        return "redirect:/projects/" + projectId;
    }
}
