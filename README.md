# Frontline Tickets: Events API

Starter repository for the **Spring Web Fundamentals** applied lab. Read the lab
brief alongside this repository; it explains the business, what you must deliver,
and how your work is assessed.

## What this is

The working, layered Spring Boot API (Spring Boot 4.1, JDK 21) that Frontline Tickets'
website uses today to list events and the ticket types on sale: controller, service and
repository layers, request and response DTOs with validation, and a global error handler.
It stores data in memory.

## Running it

Needs JDK 21 and Maven.

```bash
mvn spring-boot:run      # starts the API on http://localhost:8080
mvn test                 # runs the existing tests
```

The interactive API description is at `http://localhost:8080/swagger-ui.html`. A copy of the
OpenAPI spec is kept in [`openapi.yaml`](openapi.yaml). It is generated from the running app,
so it always matches the code. After changing an endpoint, start the app and refresh it with
`curl http://localhost:8080/v3/api-docs.yaml -o openapi.yaml`.

## The endpoints today

| Method | Path | What it does |
| --- | --- | --- |
| GET | `/api/events` | List the events |
| GET | `/api/events/{id}` | Fetch one event |
| POST | `/api/events` | Add an event |
| PUT | `/api/events/{id}` | Change an event |
| DELETE | `/api/events/{id}` | Remove an event |
| GET | `/api/events/{eventId}/ticket-types` | List an event's ticket types |
| GET | `/api/events/{eventId}/ticket-types/{id}` | Fetch one ticket type |
| POST | `/api/events/{eventId}/ticket-types` | Add a ticket type |
| PUT | `/api/events/{eventId}/ticket-types/{id}` | Change a ticket type |
| DELETE | `/api/events/{eventId}/ticket-types/{id}` | Remove a ticket type |

The website depends on these endpoints, and the existing tests describe how they
behave today. Both must still hold when you are done.

## Improvement beyond the brief: the sales summary

`GET /api/events/{eventId}/sales-summary` tells the founder how an event is selling. It
returns the tickets sold and the revenue taken for the event as a whole, and the capacity,
tickets sold, remaining seats and revenue for each ticket type. An unknown event returns 404
in the usual error shape.

The claim feature already keeps a full history of every ticket issued, but on its own that
history is a list of individual purchases. The summary turns it into the numbers a small
events business actually runs on: whether a tier is close to selling out, which tier earns the
most, and how much an event has taken so far. Because the platform is about to introduce
standard and VIP tiers, the breakdown is per ticket type, so new tiers appear in it without any
change to the code.

The figures are built to be trusted. Revenue is the sum of the price each buyer actually paid,
which is stored on their claim, so a later price change never rewrites what an event has
earned. A retried claim is counted once, because the retry never created a second ticket.
Remaining seats never go below zero, because the existing update endpoint can lower a capacity
below the tickets already sold and those tickets stay valid. A ticket type that has since been
deleted still appears with its sales, with its name, capacity and remaining seats left empty,
so that no part of the history is lost.

The summary is a new, read-only endpoint, so every existing endpoint behaves exactly as it did
before. It lives in its own controller and service, which read through the existing
repositories and leave the claim code untouched. Like the rest of the API it has no
authentication, so the summary is as visible as the claim history already is; restricting it to
the business would be the natural next step once the API gains users and roles.

## What to hand in

See the lab brief. You will talk through your work in a live review.
