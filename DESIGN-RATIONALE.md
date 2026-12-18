# Design Rationale

This note explains why the claim feature was designed the way it was. The full contract, with every URI, status code and example body, is in [API-DESIGN.md](API-DESIGN.md), so this document focuses on the reasoning behind it rather than repeating it.

## 1. Why an Idempotency-Key for retry safety

The problem in the brief is a retried POST. When a buyer's browser times out and sends the same request again, the server receives two requests that look identical, and on their own they cannot tell it whether the buyer meant to buy one ticket or two. The only party that knows is the client, so the client generates one key for each purchase and sends it with every retry. That key is the single signal that separates a retry from a genuinely new purchase, and it lets the claim stay a normal POST that creates a new resource.

Three details make the mechanism reliable in practice. First, the key is looked up before capacity is checked, so a buyer whose retry arrives after the last seat has gone still gets their ticket back instead of a false "sold out". Second, only successful claims are stored against a key, which means a first attempt that failed with a 400, 404 or 409 never blocks the next attempt from being evaluated properly. Third, the lookup, the capacity check and the save run as one locked step inside `ClaimService`. Keeping this rule in the service rather than the controller means every caller goes through the same check, and it guarantees that two identical requests arriving at the same moment still produce one ticket.

## 2. Why these status codes

The status codes were chosen so that a client can tell what happened without reading the body. A first claim returns `201 Created` with a `Location` header, while a retry returns `200 OK` with the original claim. This difference tells the client plainly whether a ticket was just issued or already existed, and in both cases it receives the same claim.

A sold-out ticket type returns `409 Conflict` rather than `400 Bad Request`. The request itself is perfectly valid, and it is the current state of the resource that refuses it, which is exactly what 409 expresses. A key reused with a different body returns 409 for the same reason, since the key is already tied to another purchase. Input that is genuinely wrong, such as a missing key or an invalid body, returns 400 with field-level detail so the client knows what to fix.

A ticket type that belongs to a different event returns `404 Not Found`, because claims are nested under their event in the URI, and from that event's point of view the ticket type does not exist. Finally, `PUT` and `DELETE` on a claim return `405 Method Not Allowed`. Claims are append-only, and refusing these methods is what guarantees the founder that the purchase history is never rewritten or lost.

## 3. Taking on standard and VIP tiers without a rewrite

The business is about to introduce tiers such as standard and VIP, each with its own capacity and price. The existing `TicketType` already has exactly those two fields, so the design treats a tier as a ticket type. A claim references a `ticketTypeId`, capacity is counted per ticket type, and `pricePaid` is copied from that ticket type at the moment of the claim. Adding a VIP tier therefore only means creating another ticket type, and the claim URIs, request body and rules stay exactly the same. The sales summary already reports its figures per ticket type, so a new tier appears there without any change to the code either. If the business later wants an explicit tier label, it can be added as an optional field on ticket types, which existing clients can safely ignore.

## 4. Leaving the existing endpoints as they were

The website already depends on the events and ticket-types endpoints, so every change in this work is additive. New routes were added, and no existing route, request body or response was changed. For the same reason, malformed JSON and non-numeric path ids on the existing endpoints still return Spring's default 400 body rather than the `ApiError` shape. Changing that body would have been a breaking change for any client that already parses it, so the behaviour was kept and documented honestly in the OpenAPI description instead.

One consequence of this choice is worth stating openly. The existing `PUT /api/events/{eventId}/ticket-types/{id}` can lower a ticket type's capacity below the number of claims already issued. When that happens, new claims are refused as sold out, but the claims that already exist stay valid, because they are real tickets that buyers hold. Adding a 409 guard to that endpoint would change the behaviour of a route the website relies on, so it was deliberately left as it is.

If the business does want that guard, versioning is the safe route. The guard would be added in a v2 of the PUT, v1 would be marked as deprecated, and v1 would be retired once clients have moved over. This was not built now, because v1 would have to stay open during the transition, so a v2 would protect well-behaved clients but not the history itself, and introducing a whole new version for a single rule would be overengineering at this stage.

## 5. The improvement beyond the brief

The sales summary at `GET /api/events/{eventId}/sales-summary` turns the claim history into the figures the founder actually runs the business on: tickets sold, seats remaining and revenue, both per tier and for the whole event. Revenue is summed from the `pricePaid` stored on each claim, so a later price change never rewrites what an event has earned. Remaining seats are clamped at zero, because of the capacity case described in section 4, where a capacity can legitimately fall below the tickets already sold. The README explains the value of the summary in more detail.

## 6. Known limits

The lock that makes claiming safe is held in memory, so it only protects a single running instance. If the API were run as several instances behind a load balancer, two of them could still issue a duplicate or sell the last seat twice. Claims are also kept in memory, so they are lost when the application stops. Both limits would be addressed by moving claims into a shared database, where a unique constraint on the idempotency key and a transactional capacity check would enforce the same rules across every instance.
