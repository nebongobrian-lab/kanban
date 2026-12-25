# Design

## Requirements
- Users register, log in and edit their profile. Self-registered accounts are students; faculty accounts are seeded.
- A student who creates a project becomes its Team Leader.
- Leader: manage members and roles; create, assign, delete and reopen tasks; upload documents.
- Member: move own tasks; upload documents.
- Faculty Advisor: view progress, download documents, leave feedback.
- Overdue = not completed and due date before today.
- Charts: completion rate, status distribution, tasks per member.
- Out of scope: real-time co-editing, online preview.

## ER diagram
```mermaid
erDiagram
  users ||--o{ project : creates
  users ||--o{ project_member : joins
  project ||--o{ project_member : has
  project ||--o{ task : contains
  users |o--o{ task : "is assigned"
  task ||--o{ task_status_log : records
  users ||--o{ task_status_log : changes
  project ||--o{ document : stores
  users ||--o{ document : uploads
  project ||--o{ feedback : receives
  users ||--o{ feedback : writes
```

## Task status flow
```mermaid
stateDiagram-v2
  [*] --> TODO
  TODO --> IN_PROGRESS : assignee or leader starts
  IN_PROGRESS --> COMPLETED : assignee or leader completes
  COMPLETED --> IN_PROGRESS : leader reopens
```

## Core workflow
```mermaid
flowchart LR
  A[Register / log in] --> B[Create project] --> C[Add members and advisor]
  C --> D[Create and assign tasks] --> E[Members update status]
  E --> F[Upload documents] --> G[Advisor reviews and comments]
```

## Wireframes
```
Project list                     Project page
+---------------------------+    +------------------------------------+
| nav                       |    | nav                                |
| [project] [project]       |    | name + role                        |
| New project: name, desc   |    | New task form (leader)             |
+---------------------------+    | [To Do] [In Progress] [Completed]  |
                                 | Charts | Team | Documents          |
                                 | Feedback | Status history          |
                                 +------------------------------------+
```

## Development plan
1. Setup and database  2. Accounts  3. Projects and permissions  4. Tasks and board (MVP)
5. Documents and feedback  6. Charts  7. Testing and documentation
