# TicketRush Frontend

React, TypeScript, and Vite client for the TicketRush backend.

## Run locally

```bash
npm install
npm run dev
```

The development server runs at `http://localhost:5173`. Configure the backend and WebSocket URLs in `.env` using `.env.example` as the template.

## Checks

```bash
npm run typecheck
npm test
npm run build
```

## End-to-end test

Start the full Compose stack with `SEED_DEMO_DATA=true`, then run:

```bash
npx playwright install chromium
```

In PowerShell:

```powershell
$env:E2E_BASE_URL = "http://localhost:5173"
npm run test:e2e
```

The seeded customer is `customer@ticketrush.local` with password `DemoPass123!`.

## Reservation load test

With the Compose stack running and k6 installed:

```powershell
$env:VUS = "10"
k6 run ..\load\k6\reserve-seats.js
```

## Included flows

- Registration, login, refresh, and logout
- Event catalog and seat map with STOMP/SockJS seat updates
- Waiting-room admission and reservation creation
- Reservation hold, mock payment confirmation, and ticket display
- Organizer/admin ticket check-in
