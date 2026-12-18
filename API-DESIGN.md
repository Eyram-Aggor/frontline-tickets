# API Design Note: Claim a Ticket

## 1. Resource model

A **Claim** represents one ticket issued to one buyer. It holds an `id`, the `eventId`, the `ticketTypeId`, the `buyerEmail`, the `pricePaid`, the `idempotencyKey` it was created with, and the time it was claimed (`claimedAt`). The service copies `pricePaid` from `TicketType.price` at the moment of the claim, and the client never sends it. Because a ticket type's price can still be changed through the existing `PUT /api/events/{eventId}/ticket-types/{id}`, keeping this snapshot on the claim means a disputed purchase can always be reconstructed with the price the buyer actually paid. Claims are append-only: they are never updated or deleted, so the history is never lost. Capacity is checked per ticket type, using the `capacity` field that `TicketType` already has.

## 2. URIs and verbs

The feature adds three routes, all nested under the event they belong to:

| Verb | URI | Purpose |
|---|---|---|
| POST | `/api/events/{eventId}/claims` | Claim a ticket |
| GET | `/api/events/{eventId}/claims/{claimId}` | Read one claim (the `Location` target) |
| GET | `/api/events/{eventId}/claims` | Read the claim history for an event |

The request body is `{ "ticketTypeId": 1, "buyerEmail": "buyer@example.com" }`, and both fields are validated. The `Idempotency-Key` header is required on the claim POST only, and no other endpoint uses it. Since claims are never changed, `PUT` and `DELETE` on a claim return `405 Method Not Allowed`.

The existing endpoints stay exactly as they are. These are `GET` and `POST` on `/api/events`, `GET`, `PUT` and `DELETE` on `/api/events/{id}`, and the same five operations on `/api/events/{eventId}/ticket-types` and `/api/events/{eventId}/ticket-types/{id}`. Every change in this design is additive, and errors reuse the existing `ApiError` shape.

## 3. Status codes

A successful first claim returns `201 Created` with a `Location: /api/events/{eventId}/claims/{claimId}` header and the claim in the body. A retry of a claim that already exists returns `200 OK` with the original claim, because nothing new is created. The API returns `400 Bad Request` when the `Idempotency-Key` header is missing or blank, or when the body is invalid, with field-level detail in `fields`. It returns `404 Not Found` when the event, the ticket type or the claim does not exist, or when the ticket type belongs to a different event. It returns `409 Conflict` when the ticket type is sold out, or when a key is reused with a different body.

A successful claim looks like this:

```json
{ "id": 7, "eventId": 1, "ticketTypeId": 2, "buyerEmail": "buyer@example.com",
  "pricePaid": 150.00, "claimedAt": "2026-12-18T12:00:00Z" }
```

A sold-out claim looks like this:

```json
{ "timestamp": "2026-12-18T12:00:00Z", "status": 409, "error": "Conflict",
  "message": "Ticket type 2 is sold out", "fields": {} }
```

## 4. When the same claim arrives twice

The client generates one UUID for each purchase and sends it as the `Idempotency-Key`. This is a contract the client must keep, because the server cannot tell a retry from a new purchase on its own: every retry of a purchase must reuse the same key, and a new key is always treated as a new purchase.

On the first request, the service looks up the key, checks capacity, issues the claim with the current price, stores it under the key and returns `201`. If the same key arrives again with the same body, no new ticket is issued, and the service returns `200` with the original claim, including the original `pricePaid` even if the price has changed since. The key is looked up before capacity is checked, so a retry still returns `200` after the ticket type has sold out, because that buyer's ticket already exists. If the same key arrives with a different body, the service returns `409`, since that key already belongs to a different purchase. Only successful claims are stored against a key, so when a first attempt fails with `400`, `404` or `409`, a retry is evaluated again from scratch. Finally, the key lookup, capacity check and save run as one atomic step in the service layer over the in-memory `ConcurrentHashMap`. This means two identical requests that arrive at the same moment still produce one ticket, and the last seat can never be sold twice.

## 5. Why an Idempotency-Key header

Claiming a ticket creates a new resource, so POST is the correct verb, and the key is what makes that POST safe to retry. I rejected PUT with a client-chosen claim ID, because it would make clients responsible for resource IDs and would suggest that a claim can be replaced, which should never happen. I also rejected de-duplicating on buyer email and ticket type, because that would wrongly block a buyer who genuinely wants two tickets.

## 6. Ready for tiers (standard and VIP)

A tier is simply a ticket type with its own capacity and price, and `TicketType` already has both. Because a claim references a `ticketTypeId`, capacity is counted per ticket type and `pricePaid` comes from that ticket type, adding a VIP tier only means creating another ticket type, and the claim URIs, body and rules stay the same. If an explicit tier label is ever needed, it can be added as an optional field on ticket types, which does not break existing clients.
