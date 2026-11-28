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

```json
{
  "decision": "CONFIRM_MISUSE",
  "reason": "The evidence confirms intentional misuse."
}
```

Upholding sets the status to `REJECTED`; returning it to work sets `REOPENED`
and assigns an eligible supervisor when one is available. The final decision,
reason, actor, and timestamp are also recorded in the user-visible timeline.
`CONFIRM_MISUSE` is a distinct final decision; a rejection or an upheld
rejection alone is not counted as intentional misuse.
If an appeal later results in `REOPEN_FOR_WORK`, the prior misuse confirmation
is overturned and no longer contributes to the student's rolling count.

After an administrator confirms five intentional-misuse cases for a student
within the preceding 90 days, new non-critical complaints from that student
receive `LOW` priority for as long as at least five confirmations remain in
that rolling window. Force-critical and other `CRITICAL` complaints are never
downgraded. The new complaint's timeline explains when this priority rule
applies.

## Resolution proof

When staff resolves a complaint, provide either a resolution note or a proof
photo. A note is sent in the existing resolve request:

`POST /complaints/{trackingId}/resolve`

```json
{
  "note": "The damaged light was replaced and tested."
}
```

If there is no note, assigned/authorized staff must upload a photo while the
complaint is `IN_PROGRESS`:

`POST /complaints/{complaintId}/attachments` as multipart form data, with
`file` and `purpose=RESOLUTION_PROOF`.

The complainant can inspect attachments and the timeline, then confirm the
resolution or reopen the complaint if it is still unresolved.
