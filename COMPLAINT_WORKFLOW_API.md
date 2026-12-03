# Complaint workflow APIs

All routes are prefixed with `/api/v1`. Authenticated routes require a bearer
access token; roles are listed per route.

## Logged-in user profile

`GET /auth/me`

Requires the logged-in user's bearer access token. Returns the same profile
fields included as `user` in the login response: `id`, `name`, `email`,
`collegeId`, `branch`, `yearOfStudy`, `role`, `campusId`, `campusName`, `departmentId`,
`departmentName`, `availableForAssignment`, `accountStatus`, and
`emailVerified`. Department fields are `null` when no department is assigned;
`availableForAssignment` is populated for Supervisors and `null` for other
roles. Passwords and password hashes are never returned.

Students can set or update their academic branch and year label using
`PUT /auth/profile` with `{"branch":"Computer Science","yearOfStudy":"Second Year"}`.
This route is only available to the logged-in student; `yearOfStudy` is a text
label such as `First Year` or `Second Year`. `branch` is the student's academic
program/branch, not the complaint-routing department.

The `collegeId` field can be null because current student-import and user
management APIs do not set it. Accounts need a department assignment to show a
Supervisor's department here.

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

## Status, ETA, and photos

| Method and route | Access | Purpose |
|---|---|---|
| `GET /complaints/{trackingId}` | Complaint viewer | Returns complaint details, including current assignee name/ID and department name/ID. |
| `GET /complaints/{trackingId}/timeline` | Complaint viewer | Shows status history; forwarding entries identify the recipient by name and role, and department transfers show source/destination department names and new assignee when available. |
| `GET /complaints/{trackingId}/progress` | Complaint viewer | Returns the current status, visual progress steps, and expected resolution timestamp. |
| `GET /public/status` | Public | Returns institution totals and campus aggregates without complaint or reporter details. |
| `GET /complaints/{complaintId}/attachments` | Complaint viewer | Lists attachments for a complaint the caller can view. |
| `POST /complaints/{complaintId}/attachments` | Complaint viewer; proof upload is staff-only | Upload multipart field `file`; set `purpose=COMPLAINT_EVIDENCE` for the submitted/before photo or `purpose=RESOLUTION_PROOF` for the after photo. |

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
