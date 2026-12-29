# Unstoppable Fitness — SubscriptionManager UI

Modern React + Vite + Framer Motion frontend for the SubscriptionManager backend. Connected exclusively to the live `/api/v1` API (no dummy/mock data).

## Features
- **Single animated Login page** calling `POST /api/v1/auth/login` and routing automatically from the returned user role (`SUPER_ADMIN`, `ADMIN`, `OPS`, or restricted view for `CLIENT`).
- **Role-specific dashboards:**
  - `SUPER_ADMIN`: Full control (create Admins/Ops/Clients, manage plans & discounts, activate/renew/expire subscriptions, view payments & late reports).
  - `ADMIN`: Manage Ops/Clients, plans & discounts, subscriptions, payments, and late reports.
  - `OPS`: Front-desk focus (activate, renew repeating last plan or switching plan, expire 10+ day overdue queue, client history, read-only plans).
  - `CLIENT`: Graceful restricted access notice (no client-facing operations yet).
- **Live JWT Countdown:** Displays remaining session time dynamically from the backend JWT expiration claim.

## Run Locally

Start the Spring Boot backend on `http://localhost:8080`, then:

```bash
cd ui
npm install
npm run dev
```

Opens at `http://localhost:5173` and proxies `/api/v1` to `http://localhost:8080`.
