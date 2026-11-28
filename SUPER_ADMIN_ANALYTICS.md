# Super Admin complaint analytics

All routes below are prefixed with `/api/v1` and require a Super Admin bearer
access token.

## Get complaint analytics

`GET /super-admin/analytics`

By default, the report covers the last 12 months through today (UTC). An
optional inclusive date range can be supplied:

`GET /super-admin/analytics?startDate=2025-01-01&endDate=2025-12-31`

Both dates use ISO `YYYY-MM-DD` format. `startDate` must not be after
`endDate`. If only `endDate` is supplied, `startDate` defaults to 12 months
before it. If only `startDate` is supplied, `endDate` defaults to today.

The response contains total complaints and current status counts, priority
and category breakdowns, monthly complaint and SLA-breach trends, and
department response/resolution breach counts and rates. A department's rate
uses the complaints created for that department in the selected range as its
denominator. Breach totals reflect the current breach flags on those
complaints, not an historical snapshot.

Review metrics include rejection timeline events, appeal timeline events, and
administrator-confirmed intentional-misuse cases. Those event metrics use the
event timestamps; the other report groupings use complaint creation time.
Monthly trend rows are returned for months with complaint activity. Analytics
are aggregate-only and contain no complainant identity or complaint text.
