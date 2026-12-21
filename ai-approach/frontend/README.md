# API Integration Health Frontend

React/Vite dashboard for the Spring Boot integration-health API.

## Run Locally

Start PostgreSQL and the backend:

```powershell
cd ..\backend
docker compose up -d
$env:DEMO_DATA_ENABLED = "true"
.\gradlew.bat bootRun
```

Start the frontend in a separate terminal:

```powershell
npm ci
npm run dev
```

Open `http://localhost:5173`. Use the `API` button to paste a Keycloak access token that includes `health-viewer` or `health-editor`. The token is stored only in session storage.

Vite proxies `/api` and `/actuator` to `http://localhost:8081`, so no browser CORS configuration is required in local development.

## Configuration

- `VITE_API_BASE_URL` defaults to `/api`.
- `VITE_API_TOKEN` can provide a build-time bearer token for automated local environments.

The dashboard loads integration pages, detail projections, deterministic evidence, trend data, explanations, and feedback from the backend. Commands poll the projection until the returned event version is visible.
