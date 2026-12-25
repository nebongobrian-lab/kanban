# Project Collaboration & Progress Kanban System

Spring Boot 3, Thymeleaf, Spring Security, MySQL 8, ECharts.

**Status:** not yet compiled or run. Run `mvn test`, then the cases in `docs/TEST_CASES.md`, before relying on it.

## Requirements
JDK 17+, MySQL 8, and Maven 3.9+ (or IntelliJ IDEA, which includes Maven).

## Run
1. Create the database (this erases any existing `kanban_db`): open `database/schema.sql` in MySQL Workbench and execute it,
   or run `mysql -u root -p -e "source database/schema.sql"`.
2. Set your MySQL password in `src/main/resources/application.properties`
   (or set the `DB_USER` and `DB_PASSWORD` environment variables). Do not commit a real password.
3. From this folder run `mvn spring-boot:run`.
4. Open http://localhost:8080

## Test
`mvn test` uses an in-memory H2 database, so MySQL is not needed.

## Test accounts (password `Test@123`)
| Username | Account type | Role in Demo Project |
|---|---|---|
| leader1 | Student | Team Leader |
| member1 | Student | Member |
| advisor1 | Faculty | Faculty Advisor |

## Code guide (read in this order)
| File (src/main/java/com/kanban) | What it does |
|---|---|
| SecurityConfig | Login, BCrypt, which pages are public |
| Access | Project role check used by every protected action |
| AccountController | Register, login page, profile |
| ProjectController | Projects, members, project page, chart numbers |
| TaskController | Create, assign, delete; the status state machine |
| DocumentController | Upload, download, advisor feedback |
| Models | Query result types and the overdue rule |
| Errors, ErrorAdvice | How invalid requests are refused |
