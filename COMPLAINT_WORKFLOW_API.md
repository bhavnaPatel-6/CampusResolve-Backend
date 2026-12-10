# Complaint workflow APIs

All routes are prefixed with `/api/v1`. Authenticated routes require a bearer
access token; roles are listed per route.

## Logged-in user profile

`GET /auth/me`

Requires the logged-in user's bearer access token. Returns the same profile
fields included as `user` in the login response: `id`, `name`, `email`,
`collegeId`, `branch`, `yearOfStudy`, `role`, `campusId`, `campusName`, `departmentId`,
`departmentName`, `availableForAssignment`, `accountStatus`, `emailVerified`,
`mobileNumber`, `studentCategory`, `assignedDepartments`, and `allDepartments`.
Department fields are `null` when no department is assigned;
`availableForAssignment` is populated for Supervisors and `null` for other
roles. Passwords and password hashes are never returned.

Students can set or update their academic branch and year label using
`PUT /auth/profile` with `{"branch":"Computer Science","yearOfStudy":"Second Year"}`.
This route is only available to the logged-in student; `yearOfStudy` is a text
label such as `First Year` or `Second Year`. `branch` is the student's academic
program/branch, not the complaint-routing department.

For students, `collegeId` contains their roll number and can be null when a
legacy account has no roll number. Accounts need a department assignment to
show a Supervisor's department here.

Students/faculty accounts keep the `USER` role. Super Admin can set their
department during user creation or bulk import (`departmentId`); users cannot
change their own department. A department may have multiple active `ADMIN`
accounts. Super Admin designates one default responsible Admin per department
for direct HOD routing. Admins can be assigned one, multiple, or all departments.

## Campus locations

The startup location seeder configures `SISTec-E` and `SISTec-R`. Each campus
has `Pharmacy Block` (BUILDING) and `Ground`, `Swimming Pool`, `Food Stall`,
`Football Ground`, and `Basketball Court` (COMMON_AREA). The former generic
sample campuses (`Main Campus`, `North Campus`, `City Campus`) are deactivated
without deleting complaint-linked records.

Use `GET /campuses` to fetch campuses and `GET /locations?parentId={id}` to
fetch a campus's child locations. Super Admin can inspect the full active
location list with `GET /super-admin/locations` and manage entries using the
Super Admin location endpoints.

## Super Admin all-complaints dashboard

`GET /super-admin/complaints?page=0&size=20&departmentId=12`

Requires a Super Admin access token. Returns complaints across all departments
and statuses, ordered newest first. Optional `status` and `priority` query
parameters (`status`, `priority`, and `departmentId`) filter the results.
`GET /super-admin/departments` returns department IDs for the filter. Each
item includes `assigneeId` and `assigneeName`; both are `null` when the
complaint is unassigned. The response
also includes a `complainant` object containing the submitter's `id`, `name`,
and `email`. This identifying information is only returned by this
Super-Admin-only endpoint. The response uses the standard paginated
`items`, `page`, `size`, `totalElements`,
`totalPages`, `first`, and `last` fields.
The nested `complaint` includes both `assigneeId` and `assigneeName`; the
`complainant` object includes `id`, `name`, and `email`, so the dashboard can
display human-readable names instead of IDs alone.

The analytics endpoint `GET /super-admin/analytics?departmentId=12&startDate=2026-01-01&endDate=2026-12-01`
accepts the same optional `departmentId`. When supplied, total/status/priority/
category counts, SLA breach metrics, monthly trends, review counts, and
misuse-confirmation counts are limited to that department. Without it, results
remain institution-wide and include the per-department breach breakdown.

## Complaint routing choice

`POST /complaints` accepts an optional `routingType`:

- `DEPARTMENT_HOD`: Send directly to the active HOD (`ADMIN`) for the
  complainant's own department. Students and faculty both use this option.
  The complaint's routing department is taken from the user's account, not
  from the selected category. The user must have a department and the
  department must have an active default responsible Admin; otherwise
  submission is rejected with `HOD_DEPARTMENT_REQUIRED` or
  `DEPARTMENT_HOD_UNAVAILABLE`.
- `SUPERVISOR`: Route by the selected category's department. The system
  auto-assigns an available Supervisor with the lowest active workload. If
  none is eligible, the complaint stays `SUBMITTED` and unassigned for Admin
  assignment.

Example HOD complaint:

```json
{
  "title": "Concern for department HOD",
  "description": "Please review this department matter",
  "categoryId": 12,
  "routingType": "DEPARTMENT_HOD"
}
```

For regular complaints such as mess or facilities issues, send
`"routingType": "SUPERVISOR"` or omit `routingType` (defaults to
`SUPERVISOR`). Complaint responses include the selected `routingType` and
the routing `departmentId`/`departmentName`.

`GET /admin/complaints?page=0&size=20&status=ASSIGNED` returns complaints for
the authenticated Admin's department only. A Super Admin can optionally pass
`departmentId` to filter the list; without it they can see all departments.
The response includes the assigned person's name and role (`assigneeName`,
`assigneeRole`). Students/faculty can continue using `GET /complaints/my`.

## Status, ETA, and photos

| Method and route | Access | Purpose |
|---|---|---|
| `GET /complaints/{trackingId}` | Complaint viewer | Returns complaint details, including current assignee name/ID and department name/ID. |
| `GET /complaints/{trackingId}/timeline` | Complaint viewer | Shows status history; forwarding entries identify the recipient by name and role, and department transfers show source/destination department names and new assignee when available. |
| `GET /complaints/{trackingId}/progress` | Complaint viewer | Returns the current status, visual progress steps, and expected resolution timestamp. |
| `GET /public/status` | Public | Returns institution totals and campus aggregates without complaint or reporter details. |
| `GET /complaints/{complaintId}/attachments` | Complaint viewer | Lists attachments for a complaint the caller can view. |
| `POST /complaints/{complaintId}/attachments` | Complaint viewer; proof upload is staff-only | Upload multipart field `file`; set `purpose=COMPLAINT_EVIDENCE` for the submitted/before photo or `purpose=RESOLUTION_PROOF` for the after photo. |

Normal `SUPERVISOR` routing for Water and Plumbing, Civil and Infrastructure,
Housekeeping and Sanitation, and Security and Campus Safety uses the Supervisor
assigned to all four departments. Hostel Administration uses its assigned
departmental Supervisor. Supervisors can be assigned to multiple departments
and do not need to be paired with an Admin.

Normal Admins see general `SUPERVISOR` complaints from unrestricted departments
but not direct `DEPARTMENT_HOD` complaints. An Admin assigned to selected
departments sees those general complaints plus direct HOD complaints in each
assigned department. An Admin with all-department access sees all direct HOD
complaints as well. Restricted departments remain visible only to Admins with
access to that department. Super Admins see every complaint. Complaint
management actions enforce the same visibility scope.

Cloudinary can be selected with `APP_STORAGE_PROVIDER=cloudinary` and the server
environment variables `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and
`CLOUDINARY_API_SECRET`. The API secret must not be sent to the Flutter client.
`GET /attachments/{attachmentId}/download` returns a signed URL for an authenticated
Cloudinary asset. That URL does not expire automatically, so treat it as private.
The database stores attachment metadata and a storage key; the upload response
contract does not expose a Cloudinary public ID.

The resolution API requires at least one complaint-evidence photo and a
resolution-proof photo uploaded after the current work cycle begins. The ETA
is also available as `resolutionDueAt` in complaint details. Campus-level
public aggregates are hidden until at least three eligible complaints exist
for that campus. Public totals only include shared complaints in unrestricted
departments/categories.

## Staff complaint workflows

| Method and route | Access | Purpose |
|---|---|---|
| `GET /supervisor/complaints/{complaintId}/forward-targets` | Assigned Supervisor | Lists active, department-eligible Supervisors and Admins by name, ID, role, and department for the forward picker. |
| `POST /complaints/{trackingId}/forward` | Assigned Supervisor, Admin, Super Admin | Forward to the selected recipient with `{"assigneeId": 123, "note": "..."}`. A Supervisor can choose an eligible Supervisor or department Admin; Super Admin is not a Supervisor forward target. |
| `POST /complaints/{trackingId}/pin` | Supervisor, Admin, Super Admin | Pin a complaint for the current staff user. |
| `DELETE /complaints/{trackingId}/pin` | Supervisor, Admin, Super Admin | Remove the current user's pin. |
| `GET /staff/pinned` | Supervisor, Admin, Super Admin | List pinned complaints the caller is still authorized to view. |
| `PATCH /supervisor/availability` | Supervisor | Set assignment availability with `{"available": false}` or `true`. |
| `POST /complaints/{trackingId}/reassignment-requests` | Assigned Supervisor | Request reassignment with `{"requestedAssigneeId": 123, "reason": "..."}`. The requested assignee is optional. |
| `POST /complaints/{trackingId}/deadline-extension-requests` | Assigned Supervisor | Request up to 168 additional working hours with `{"hours": 8, "reason": "..."}`. |

Supervisors marked unavailable are skipped by automatic and transfer
assignment.

## Admin review and routing

| Method and route | Access | Purpose |
|---|---|---|
| `GET /admin/complaints` | Department Admin/HOD, Super Admin | List complaints in the Admin's department; Super Admin may filter by `departmentId`. |
| `GET /admin/reassignment-requests` | Admin, Super Admin | List pending requests in the caller's complaint scope. |
| `POST /admin/reassignment-requests/{requestId}/decision` | Admin, Super Admin | Approve or reject with `{"approved": true, "reason": "..."}`. |
| `GET /admin/deadline-extension-requests` | Admin, Super Admin | List pending extension requests in the caller's complaint scope. |
| `POST /admin/deadline-extension-requests/{requestId}/decision` | Admin, Super Admin | Approve or reject with `{"approved": true, "reason": "..."}`. |
| `POST /admin/complaints/{trackingId}/transfer` | Admin, Super Admin | Transfer an open complaint with `{"departmentId": 12, "reason": "..."}`. Its category is preserved. Super Admin is required when the source or destination department is restricted. |
| `POST /admin/complaints/bulk-action` | Admin, Super Admin | Atomically assign or change priority for up to 100 open complaints. |

Bulk assignment body:

```json
{
  "complaintIds": [101, 102],
  "action": "ASSIGN",
  "assigneeId": 42,
  "note": "Optional audit note"
}
```

Bulk priority body uses `"action": "CHANGE_PRIORITY"` and a `"priority"` value
instead of `assigneeId`. Duplicate, missing, unauthorized, closed, or otherwise
ineligible complaint IDs reject the entire action; no partial update is
applied.

## Checklists and holidays

| Method and route | Access | Purpose |
|---|---|---|
| `GET /complaints/{trackingId}/checklist` | Complaint viewer | View the complaint's checklist snapshot. |
| `PATCH /complaints/{trackingId}/checklist/{stepId}` | Supervisor, Admin, Super Admin | Mark a step with `{"completed": true}` or `false`. |
| `GET /super-admin/categories/{categoryId}/resolution-checklist` | Super Admin | Read a category's configured steps. |
| `PUT /super-admin/categories/{categoryId}/resolution-checklist` | Super Admin | Replace a category's list, for example `{"items":[{"label":"Inspect"},{"label":"Repair"},{"label":"Test"}]}`; at most 30 steps. |
| `GET /admin/campus-holidays` | Admin, Super Admin | List configured holidays. |
| `POST /admin/campus-holidays` | Admin, Super Admin | Add `{"campusId": 2, "date": "2026-12-25", "name": "Holiday"}`. Use `campusId: null` for an institution-wide holiday. |
| `DELETE /admin/campus-holidays/{holidayId}` | Admin, Super Admin | Remove a configured holiday. |

Configured checklist steps are copied to complaints when they are created.
When a category has checklist steps, every step must be complete before the
complaint can be resolved.

## SLA automation

Working time is Monday through Saturday, 9:00 AM–5:00 PM in `Asia/Kolkata`,
excluding configured holidays. This calendar is applied when calculating new
complaint deadlines and approved deadline extensions; previously stored
deadlines are not recalculated. The scheduler reminds users after a complaint
has remained in `WAITING_FOR_USER` for 48 hours, automatically closes
unconfirmed `RESOLVED` complaints after 7 days, and escalates unresolved
complaints to higher-authority admins 24 hours after the resolution deadline.
