# Super Admin management APIs

All routes require a Super Admin bearer token and use the `/api/v1` prefix.

## User management

| Method and route | Purpose |
|---|---|
| `GET /super-admin/users?search=alex&role=ADMIN&status=ACTIVE&departmentId=3&campusId=1` | Search and filter all accounts. Filters are optional. |
| `POST /super-admin/users` | Create a student, Admin, Supervisor, or Super Admin account. |
| `PUT /super-admin/users/{userId}` | Update name, email, campus, and Admin/Supervisor department access. |
| `PUT /super-admin/users/{userId}/role` | Change the role and department access. |
| `PATCH /super-admin/users/{userId}/status` | Set status to `ACTIVE`, `SUSPENDED`, or `DISABLED`. |
| `DELETE /super-admin/users/{userId}` | Soft-delete by setting status to `DISABLED`. |

`DELETE` retains the user and complaint records. The server clears current
complaint assignments, adds complaint timeline entries and an audit record,
revokes refresh tokens, and clears any default-responsible-Admin designation.
The account cannot delete or deactivate itself, and the final active Super
Admin cannot be deactivated, deleted, or demoted. Use the student-specific
endpoints for student roll number, category, branch, academic year, and mobile
number changes.

User list filters accept role values `USER`, `ADMIN`, `SUPERVISOR`, and
`SUPER_ADMIN`, and status values `ACTIVE`, `SUSPENDED`, and `DISABLED`.
The response includes `accountStatus`, `assignedDepartments`, and
`allDepartments`.

## Admin and Supervisor department access

| Method and route | Purpose |
|---|---|
| `GET /super-admin/admins` | List Admin accounts, including inactive accounts. |
| `GET /super-admin/admins/{adminId}/departments` | Retrieve the Admin's department assignments. |
| `PUT /super-admin/admins/{adminId}/departments` | Replace selected-department or all-department access. |
| `GET /super-admin/supervisors` | List Supervisor accounts, including inactive accounts. |

Selected Admin assignments:

```json
{
  "departmentIds": [3, 5],
  "allDepartments": false
}
```

To grant all departments, set `allDepartments` to `true` and send an empty
`departmentIds` array. Multiple Admins may be assigned to the same department.
Selected assignments are enforced for complaint access and actions. All Admins
can access general complaints from unrestricted departments; direct
`DEPARTMENT_HOD` complaints are visible only to Admins assigned to that
department or Admins with all-department access.

Supervisors are assigned independently of Admins. Create a Supervisor using
`POST /super-admin/users` with `role: "SUPERVISOR"` and a `departmentIds` list;
the same Supervisor can serve multiple departments. No Supervisor is created
or paired automatically when an Admin is created.

## Default responsible Admin

Every department should have one active default responsible Admin for direct
HOD complaint routing. The selected Admin must be active and have access to
that department.

The default department catalogue has separate `Mess`, `Canteen`, and `Store`
departments. `Billing problem`, `Refund request`, `Food quality`, `Food
quantity`, `Hygiene`, and `Drinking water` categories belong to Canteen;
`Menu issue`, `Cooking or serving delay`, and food-poisoning concerns remain
under Mess. Existing installations are updated by the data seeder. The old
Mess category records are deactivated and kept for complaint history; active
copies are created under Canteen, so existing complaints keep their recorded
department and category.

| Method and route | Purpose |
|---|---|
| `GET /super-admin/departments/{departmentId}/default-admin` | Retrieve the department and its current default Admin fields. |
| `PUT /super-admin/departments/{departmentId}/default-admin` | Set or replace the responsible Admin. |

Request body:

```json
{
  "adminId": 42
}
```

The department list (`GET /super-admin/departments`) also includes
`defaultResponsibleAdminId` and `defaultResponsibleAdminName`. If the selected
Admin is disabled or loses access, the designation is cleared or the access
change is rejected so direct complaints cannot silently route to an
unauthorized account.

## Student spreadsheet imports

`POST /super-admin/students/import/validate` and
`POST /super-admin/students/import/confirm` accept multipart field `file`.
CSV fields follow standard quoted-field parsing; `.xlsx` is also supported.
Required headers support either `Student Name` or `First Name` plus `Last Name`,
`Enrollment Number` or `Roll Number`, `Degree & Branch` or `Branch`, `Email`,
`Academic Year`, `Campus`, and `Student Category`. `Middle Name` is optional;
phone/mobile number is optional. Enrollment values are stored as strings.
Before confirmation, the validation endpoint reports row-specific errors,
including duplicate emails and enrollment numbers. Confirmation imports valid
rows independently, reports imported, failed, and duplicate counts, and keeps
row errors available through the batch error endpoint. Failed row reports are
stored with their batch and remain available at
`GET /super-admin/students/import/{batchId}/errors` after an application
restart.

Student dashboard list/detail endpoints are `GET /super-admin/students` and
`GET /super-admin/students/{studentId}`. The list is paginated and supports
search plus campus, department, academic year, category, and account-status
filters. Student accounts can be deactivated with
`PATCH /super-admin/students/{studentId}/status` or soft-deleted with
`DELETE /super-admin/students/{studentId}`. Deletion disables the account,
revokes refresh tokens, clears active assignments, and retains complaint and
audit history; it does not physically erase the database record.
