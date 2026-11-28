# Campus Pulse and SLA risk APIs

All routes below are prefixed with `/api/v1`.

## Campus Pulse

`GET /campuses/{campusId}/pulse?days=90`

Requires a student access token. Students can only view the campus assigned to
their account. `days` defaults to 90 and must be between 7 and 365.

The response contains location hotspots and monthly trends, not individual
complaints. It only uses active, shared complaints in unrestricted
departments/categories. Groups with fewer than three reports are suppressed.
Reporter identity is not included in shared complaint or Campus Pulse
responses; staff access to private complaint details remains unchanged.

The existing location hierarchy and seed data are unchanged.

## Admin SLA risk queue

`GET /admin/complaints/at-risk?withinHours=24&page=0&size=20`

Requires an Admin or Super Admin access token and respects the caller's
department scope. `withinHours` defaults to 24 and must be between 1 and 168.
The paginated result includes open complaints whose first-response deadline
(if not yet answered) or resolution deadline falls within the requested
window.

The SLA scheduler also sends in-app warnings at 75% and 90% of a deadline to
the complainant, assigned supervisor, and authorized department
Admin/Super Admin accounts.
