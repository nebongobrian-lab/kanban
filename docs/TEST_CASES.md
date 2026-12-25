# Test cases
Fill in Result only after you have run each case yourself.

| # | Steps | Expected | Result |
|---|---|---|---|
| 1 | Open a project URL while logged out | Login page | |
| 2 | Log in with a wrong password | Error message | |
| 3 | Register an existing username | Rejected | |
| 4 | Outsider opens /projects/1 | 403 | |
| 5 | Member starts own task | Moves to In Progress | |
| 6 | Member changes another person's task | No buttons; direct request gets 403 | |
| 7 | Create a task with the same title twice | Second rejected | |
| 8 | Due date before start date | Rejected | |
| 9 | Unfinished task with past due date | Marked OVERDUE | |
| 10 | Remove the only leader | Rejected | |
| 11 | Upload an .exe file | Rejected | |
| 12 | Upload a file over 10 MB | Blocked | |
| 13 | Advisor downloads a document and comments | Works | |
| 14 | Outsider requests /documents/{id} | 403 | |
