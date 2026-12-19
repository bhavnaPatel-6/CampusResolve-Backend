# Student account onboarding

## First production Super Admin

The production demo-user seeder stays disabled. To create the first real
Super Admin, set `BOOTSTRAP_SUPER_ADMIN_EMAIL` and
`BOOTSTRAP_SUPER_ADMIN_PASSWORD` in Render before redeploying. The password
must be 12-72 characters. On startup, the app creates this account only when
there is no active Super Admin; it never changes an existing account. If the
configured email already belongs to another account, startup fails rather
than elevating that account. After creation, sign in through
`POST /api/v1/auth/login`. The bootstrap variables can then be removed from
Render.

Production already receives the default department, category, location, SLA,
and escalation data from the existing seeders when their tables are empty.

## Creating the other roles

After logging in as Super Admin, use `POST /api/v1/super-admin/users` to add
staff accounts. Example supervisor:

```json
{
  "name": "Supervisor Name",
  "email": "supervisor@example.edu",
  "password": "a-unique-password-at-least-12",
  "role": "SUPERVISOR",
  "departmentId": 1
}
```

For an admin, use `"role": "ADMIN"` and provide a valid `departmentId`.
To create another Super Admin, use `"role": "SUPER_ADMIN"`. Passwords must be
at least 12 characters. Use a separate password for each staff account.

The production demo-user seeder is disabled. A Super Admin imports student
emails using `POST /api/v1/super-admin/users/import`:

```json
{
  "emails": ["student@example.edu"],
  "campusId": 1
}
```

`campusId` is optional. Configure `STUDENT_INITIAL_PASSWORD` in Render before
importing students. It must be 12-72 characters. Every newly imported student
uses this shared password; the server stores only its BCrypt hash. The password
is not returned by the import API, so the Super Admin must securely share it
with students outside the application. Do not commit the value or send it in
chat.

After login, a student can change their password using the authenticated
endpoint `POST /api/v1/auth/change-password`:

```json
{
  "currentPassword": "the-shared-initial-password",
  "newPassword": "a-private-password-at-least-12-characters"
}
```

Existing verified accounts are not overwritten by another import. Previously
unverified student accounts are initialized with the configured shared
password, so accounts created by the removed email-OTP flow can continue to
log in. Password changes revoke refresh tokens; existing access tokens remain
valid until they expire.

The shared initial password increases the risk of account takeover until each
student changes it. Changing `STUDENT_INITIAL_PASSWORD` only affects future
imports; it does not change passwords already stored for existing accounts.
Avoid reusing it as an administrator password.

## Student management and category

For user lifecycle, Admin/Supervisor department access, and default
responsible Admin assignment, see [Super Admin management APIs](./SUPER_ADMIN_MANAGEMENT.md).

Super Admin APIs are available at:

- `GET /api/v1/super-admin/students?page=0&size=20&search=alex&campusId=1&departmentId=3&academicYear=2028&studentCategory=HOSTELER&status=ACTIVE`
- `GET /api/v1/super-admin/students/{studentId}`
- `GET /api/v1/super-admin/students/summary`
- `POST /api/v1/super-admin/students`
- `PUT /api/v1/super-admin/students/{studentId}`
- `PATCH /api/v1/super-admin/students/{studentId}/category`
- `PATCH /api/v1/super-admin/students/{studentId}/status`
- `DELETE /api/v1/super-admin/students/{studentId}`
- `POST /api/v1/super-admin/students/import/validate`
- `POST /api/v1/super-admin/students/import/confirm`
- `GET /api/v1/super-admin/students/import/{batchId}/errors`

Spreadsheet validation and confirmation accept multipart field `file` and only
support `.xlsx` and `.csv`. Required fields are student name (either a combined
`Student Name` field or `First Name` and `Last Name`), enrollment/roll number,
email, `Degree & Branch` (also accepted as `Branch`), academic year, campus,
and student category. `Middle Name` is optional, and phone/mobile number is
optional. Enrollment values are read as strings; for Excel, format the column
as text if leading zeroes must be retained. Student Category must be
`DAY_SCHOLAR` or `HOSTELER`.

For student create/update JSON, the existing `rollNumber`, `branch`, and
`yearOfStudy` properties remain supported; `enrollmentNumber`,
`degreeAndBranch`, and `academicYear` are accepted as aliases. Student
responses include both the existing properties (`collegeId`, `branch`,
`yearOfStudy`) and the clearer aliases (`enrollmentNumber`, `degreeAndBranch`,
`academicYear`). The combined degree-and-branch value is stored in the
existing branch field.

The paginated student response includes `items`, `page`, `size`,
`totalElements`, `totalPages`, `first`, and `last`. Search matches student
name, email, and enrollment number. Filters can be combined. If `status` is
omitted, all account statuses are included.

Student deletion is a soft delete: the account is disabled, refresh tokens are
revoked, active complaint assignments are returned to the unassigned queue,
and complaint/audit history is retained. The Super Admin may also deactivate
or suspend a student through the status endpoint. Permanent database deletion
is intentionally not performed.

`GET /api/v1/auth/me` and login/profile responses include `collegeId` and
`enrollmentNumber` as the roll number, plus `mobileNumber` and
`studentCategory`. A student with
`DAY_SCHOLAR` category cannot submit a complaint to Hostel Administration.
This is enforced by the backend, not only by the Flutter application.
