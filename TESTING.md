# Test Coverage Note

The suite has 40 tests, and all of them pass. They run with `mvn test` and need no database or other external service, because the repositories keep their data in memory.

## How the tests are organised

`EventApiTest` and `TicketTypeApiTest` are the original 12 tests that pin the existing events and ticket-types contract. They have not been changed, and they still pass, which shows that the claim feature did not break the endpoints the website already depends on.

`ClaimApiTest` drives the claim endpoints through MockMvc, so each request goes through the real controller, validation, service and exception handler, just as it would over HTTP. Every test starts from a fresh application context, so the seeded events and ticket types are always the same and no claim from one test leaks into another. Ticket type 3 is seeded with a capacity of 5, which makes it practical to fill completely when a test needs a sold-out ticket type.

`ClaimConcurrencyTest` sends the same claim from ten threads at the same moment. It calls `ClaimService` directly, because MockMvc is not designed to be driven from several threads, and the retry-safety rule lives in the service anyway. To check that this test can actually fail, the lock in `ClaimService` was removed temporarily. The test then failed on every run, with between 2 and 10 tickets issued instead of one.

`OpenApiSpecTest` compares the committed `openapi.yaml` with the spec that the running application generates. Both documents are parsed and compared as data, so formatting and key order do not matter. The `servers` entry is ignored because the test server's URL differs from the exported one. If a controller changes and the file is not re-exported from `/v3/api-docs.yaml`, this test fails and says so.

`SalesSummaryApiTest` covers the sales summary, which is the improvement beyond the brief. It creates claims through the real claim endpoint and then reads the summary, so the numbers it checks come from the same history a buyer's purchase writes. It checks an event with no sales, totals across two ticket types, a retried claim that is counted once, revenue that stays at the price paid after a price change, remaining seats that stop at zero when capacity is lowered below the tickets sold, a deleted ticket type whose sales are still reported, and a 404 for an unknown event.

## What is covered

The happy path is covered by a first claim, which returns 201 with a `Location` header and a `pricePaid` copied from the ticket type. A GET on that location returns the same claim, and the history endpoint lists every claim for the event.

Retry safety is covered in four ways. Sending the same key and body twice returns 201 and then 200 with the same claim, and the history still holds exactly one claim, which proves that no duplicate was issued. A retry after the ticket type has sold out still returns 200 with the original claim. A retry that follows a failed first attempt is evaluated from scratch and succeeds, which shows that only successful claims are stored against a key. Finally, the concurrency test shows that ten identical requests arriving together produce one ticket.

Every error status in the contract has at least one test. A missing key, a blank key and an invalid body each return 400 with field-level detail. An unknown event, an unknown ticket type, a ticket type that belongs to another event, an unknown claim and the history of an unknown event each return 404. A sold-out ticket type and a key reused for a different claim each return 409, and the sold-out test also checks that no extra claim was stored. PUT and DELETE on a claim each return 405, and the claim is still there afterwards.

## What is not covered

The concurrency test only proves safety inside one running instance. The lock is held in memory, so two instances behind a load balancer could still issue a duplicate or oversell the last seat, and no test can show otherwise until claims are stored in a shared database.

Lowering a ticket type's capacity below the number of claims already issued through the existing PUT endpoint is only tested from the sales summary's side, which shows zero remaining seats. No test checks that new claims are then refused while the existing ones are kept. This behaviour is deliberate, but it is not pinned by a test.

Malformed JSON and non-numeric path ids are not tested. They return Spring Boot's default 400 body rather than `ApiError`, as the OpenAPI description explains, and that behaviour comes from the framework rather than from this code.

The tests do not cover persistence across restarts, because the in-memory repositories lose every claim when the application stops. They also do not cover performance under load, and they do not test the running application over a real network connection, because MockMvc calls the application without starting a server.
