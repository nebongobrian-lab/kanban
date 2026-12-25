-- Project Collaboration & Progress Kanban System (MySQL 8)
-- WARNING: re-running this script deletes all data in kanban_db.
DROP DATABASE IF EXISTS kanban_db;
CREATE DATABASE kanban_db CHARACTER SET utf8mb4;
USE kanban_db;

CREATE TABLE users (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(50)  NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  full_name     VARCHAR(100) NOT NULL,
  email         VARCHAR(100) UNIQUE,
  user_type     ENUM('STUDENT','FACULTY') NOT NULL DEFAULT 'STUDENT',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE project (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(100) NOT NULL,
  description TEXT,
  created_by  BIGINT NOT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (created_by) REFERENCES users(id)
);

-- A role belongs to a user WITHIN a project.
CREATE TABLE project_member (
  project_id BIGINT NOT NULL,
  user_id    BIGINT NOT NULL,
  role       ENUM('LEADER','MEMBER','ADVISOR') NOT NULL,
  PRIMARY KEY (project_id, user_id),  -- blocks adding someone twice
  FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
  FOREIGN KEY (user_id) REFERENCES users(id)
);

-- Overdue is not stored: due_date < today AND status <> 'COMPLETED'
CREATE TABLE task (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  project_id  BIGINT NOT NULL,
  title       VARCHAR(150) NOT NULL,
  description TEXT,
  assignee_id BIGINT,
  status      ENUM('TODO','IN_PROGRESS','COMPLETED') NOT NULL DEFAULT 'TODO',
  start_date  DATE NOT NULL,
  due_date    DATE NOT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (due_date >= start_date),
  UNIQUE (project_id, title),  -- blocks double-submitted tasks
  FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
  FOREIGN KEY (assignee_id) REFERENCES users(id)
);

CREATE TABLE task_status_log (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_id    BIGINT NOT NULL,
  old_status ENUM('TODO','IN_PROGRESS','COMPLETED') NOT NULL,
  new_status ENUM('TODO','IN_PROGRESS','COMPLETED') NOT NULL,
  changed_by BIGINT NOT NULL,
  changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
  FOREIGN KEY (changed_by) REFERENCES users(id)
);

CREATE TABLE document (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  project_id    BIGINT NOT NULL,
  category      ENUM('REQUIREMENT','DESIGN','TEST_REPORT','OTHER') NOT NULL,
  original_name VARCHAR(255) NOT NULL,
  stored_name   VARCHAR(255) NOT NULL UNIQUE,
  uploaded_by   BIGINT NOT NULL,
  uploaded_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
  FOREIGN KEY (uploaded_by) REFERENCES users(id)
);

CREATE TABLE feedback (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  project_id BIGINT NOT NULL,
  advisor_id BIGINT NOT NULL,
  content    TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
  FOREIGN KEY (advisor_id) REFERENCES users(id)
);

-- Test accounts. Password for all three: Test@123
INSERT INTO users (username, password_hash, full_name, user_type) VALUES
  ('leader1',  '$2a$10$snCateU8JTkMRAoWlBEwr.ivUit2xv3Z/8ANI8ZhYZ1ixTQYH/upC', 'Test Leader',  'STUDENT'),
  ('member1',  '$2a$10$snCateU8JTkMRAoWlBEwr.ivUit2xv3Z/8ANI8ZhYZ1ixTQYH/upC', 'Test Member',  'STUDENT'),
  ('advisor1', '$2a$10$snCateU8JTkMRAoWlBEwr.ivUit2xv3Z/8ANI8ZhYZ1ixTQYH/upC', 'Test Advisor', 'FACULTY');

INSERT INTO project (name, description, created_by) VALUES ('Demo Project', 'Sample data', 1);
INSERT INTO project_member VALUES (1,1,'LEADER'), (1,2,'MEMBER'), (1,3,'ADVISOR');
INSERT INTO task (project_id, title, assignee_id, status, start_date, due_date) VALUES
  (1, 'Write requirements', 1, 'COMPLETED',   CURDATE() - INTERVAL 5 DAY, CURDATE() - INTERVAL 3 DAY),
  (1, 'Design database',    2, 'IN_PROGRESS', CURDATE() - INTERVAL 4 DAY, CURDATE() - INTERVAL 1 DAY),
  (1, 'Build login page',   2, 'TODO',        CURDATE(),                  CURDATE() + INTERVAL 3 DAY);
