# Complaint rejection and review API

All routes below are prefixed with `/api/v1` and require a bearer access token.

## Reject an open complaint

Assigned supervisors and department-authorized admins can call
`POST /complaints/{trackingId}/reject`.

```json
{
  "reason": "Verified duplicate",
  "suspectedMisuse": false
}
```

`reason` is mandatory (up to 400 characters). Set `suspectedMisuse` to `true`
when intentional misuse is suspected. The complaint then enters `ADMIN_REVIEW`
instead of receiving a final rejection.

## Appeal a rejection

The complainant can submit one appeal per rejection using
`POST /complaints/{trackingId}/appeal`.

```json
{
  "reason": "This is not a duplicate; the location differs."
}
```

The complaint moves to `APPEAL_PENDING`. Rejection and appeal reasons, actors,
and timestamps are visible to the complainant through
`GET /complaints/{trackingId}/timeline`.

## Admin review

Admins see review requests within their authorized department scope, and Super
Admins can see all review requests:

`GET /admin/complaints/reviews?page=0&size=20`

To decide a review, call `POST /admin/complaints/{trackingId}/review` with a
mandatory reason and one of these decisions:

```json
{
  "decision": "UPHOLD_REJECTION",
  "reason": "The duplicate was confirmed."
}
```

```json
{
  "decision": "REOPEN_FOR_WORK",
  "reason": "The complaint needs further investigation."
}
```

Upholding sets the status to `REJECTED`; returning it to work sets `REOPENED`
and assigns an eligible supervisor when one is available. The final decision,
reason, actor, and timestamp are also recorded in the user-visible timeline.
