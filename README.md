# ![StockPilot — Inventory & demand forecasting](docs/stockpilot.jpg)

A single-store inventory and demand forecasting app built with Java 21, Spring Boot, Spring AI, PostgreSQL and React. The app tracks stock, shows sales history, forecasts the next 7 or 30 days and explains suggested orders.

## Upgrading an existing installation

For an existing Stockwise database, keep your original database and credentials. In IntelliJ, launch `dev.stockpilot.StockPilotApplication` with `DB_URL=jdbc:postgresql://localhost:5432/stockwise`, `DB_USER=stockwise` and your existing `DB_PASSWORD`. Adjust the host and port if needed.

For Docker Compose, keep the existing volumes by setting `COMPOSE_PROJECT_NAME=stockwise`, `DB_NAME=stockwise`, `DB_USER=stockwise` and your previous `DB_PASSWORD` in the root `.env` before starting. Use your actual previous values if customized. New installations can skip this section.

## Run locally with Docker Desktop

Install Docker Desktop with Compose v2 and start it. On Windows, use Linux containers. Extract the project and open a terminal in the folder containing `compose.yaml`.

```sh
docker compose up -d --build
docker compose logs -f api
```

Wait for `Started StockPilotApplication`. Press Ctrl+C to exit the log viewer. The services keep running. The first build downloads images, dependencies and fonts.

- Open [StockPilot](http://localhost:5173) and sign in with **admin** and **demo1234**.
- Open [Swagger UI](http://localhost:8080/swagger-ui/index.html) for the REST API.
- Stop with `docker compose --profile ai down`. PostgreSQL data and downloaded models stay in named volumes.
- Restart with `docker compose up -d` or `docker compose --profile ai up -d` if using Ollama.

The local defaults work without creating a configuration file. Ports 5173, 8080 and 5432 bind to the host loopback interface. If a port is busy, copy `.env.example` to `.env`, change WEB_PORT, API_PORT or DB_PORT, and run Compose again. If PostgreSQL is already installed locally, DB_PORT=5433 often helps. For an empty catalog, set SEED_DEMO=false before the first startup. Changing the variable later will preserve existing products.

### Enable optional AI explanations

The following commands start Ollama in Docker and download the selected model. You need internet access for the download and enough local disk and memory for inference. No API key or Python environment is needed.

```sh
docker compose --profile ai up -d
docker compose exec ollama ollama pull llama3.2:1b
```

Click **Studio headphones** under **Reorder alerts**. Look for **Spring AI · Ollama**. If the model is unavailable, StockPilot labels its response as calculated and shows the figures. The first request can take longer while the model loads. Retry after the model is ready. Use AI_ENABLED=false to skip model calls. If you set OLLAMA_MODEL in .env, pull that same model name.

## Five-minute demo

1. Start with the ten seeded products. On the first day, Studio headphones has 32 units on hand and a safety stock of 12. Its 185 sales over 28 days imply a 7-day forecast of 47 units, so the suggested order is 27.
2. Open **Record movement**, choose **Sale**, select Studio headphones and enter 2. Stock drops to 30 and the suggested order rises to 29. The forecast changes only after the UTC day closes.
3. Record **Stock received** for 29 units. The product now has 59 units and leaves the 7-day reorder queue. Check both entries under **Activity**.
4. Change to **Next 30 days** and compare the results. Under **Inventory**, add a product and edit its safety stock. A new product uses only its safety stock until it has sales history from a completed UTC day.
5. Try selling more than the available quantity. StockPilot rejects the sale and leaves the balance unchanged.

## Run from source in IntelliJ or a terminal

Use a full JDK 21, Maven 3.9+, Node.js 22.12+ with npm, and PostgreSQL 16. Stop the full Compose stack first if it is running.

1. Start only PostgreSQL with `docker compose up -d db`. Alternatively, connect to a local PostgreSQL server as a database administrator and run the following once, outside an explicit transaction.

```sql
CREATE USER stockpilot WITH PASSWORD 'stockpilot-local';
CREATE DATABASE stockpilot OWNER stockpilot;
```

2. In the first terminal, run the backend. Flyway creates the tables automatically. IntelliJ users can open backend/pom.xml, choose JDK 21 and run StockPilotApplication.

```sh
cd backend
mvn spring-boot:run
```

3. In a second terminal, start the UI.

```sh
cd frontend
npm ci
npm run dev
```

4. Visit http://localhost:5173. Vite proxies /api to 127.0.0.1:8080. To enable local AI, install Ollama, start its server and run `ollama pull llama3.2:1b`. The backend defaults to http://localhost:11434 outside Docker.

For a custom setup, set DB_URL, DB_USER, DB_PASSWORD, ADMIN_PASSWORD, AI_ENABLED, OLLAMA_MODEL, OLLAMA_URL or SEED_DEMO in the backend process environment or IntelliJ run configuration. Compose reads .env automatically. Running Java directly uses the process environment. With a nonstandard host database port, use a URL such as jdbc:postgresql://localhost:5433/stockpilot.

## How it works

- React and Recharts render the dashboard. The chart shows 28 completed UTC days and a flat daily projection equal to total predicted units divided by the horizon. The history excludes archived products. Activity shows the latest 100 movements, including archived products, in browser-local time.
- The Spring Boot controller validates requests. Spring Security checks bearer JWTs. A single local administrator signs in for up to eight hours. The in-memory signing key changes on restart. Signing out removes the tab's token.
- InventoryService uses Spring JDBC and PostgreSQL row locks. A movement and its balance update commit together. Editing a product cannot overwrite stock. Archiving requires zero stock and reserves the SKU.
- Forecast uses a simple moving average. For each product, count up to 28 completed UTC calendar days since tracking began, including zero-sale days. Multiply average daily sales by 7 or 30 and round up once. Suggested order = max(0, predicted demand + safety stock − on-hand stock).
- Live forecasts are calculated when requested. At 00:05 UTC a scheduled job saves both horizons to daily_forecasts while the API is running.
- Advisor passes numeric facts through Spring AI ChatClient to Ollama on demand. The generated text can be wrong. The Java calculation controls the order quantity. There is no automatic purchasing or model training.
- The baseline assumes stable demand. It cannot infer missed sales during stockouts, supplier lead times, seasonal peaks or promotions. The demo history is synthetic and seeded once into an empty database.

## API and tests

In Swagger, execute POST /api/login with `{"username":"admin","password":"demo1234"}`. Copy the returned token into **Authorize** without a Bearer prefix.

| Endpoint | Purpose |
| --- | --- |
| GET /api/dashboard?horizon=7 | Catalog, history and movements |
| GET /api/products/{id}?horizon=30 | One product with forecast |
| POST /api/products | Create with sku, name, category, openingStock and safetyStock |
| PUT /api/products/{id} | Change name, category and safetyStock |
| DELETE /api/products/{id} | Archive an empty product |
| POST /api/products/{id}/movements | Record a SALE or RECEIPT with positive integer quantity |
| POST /api/products/{id}/advice?horizon=7 | Explain the suggested order |

From backend, run `mvn test` for the four forecast tests. To include the concurrent-sale test, use a separate disposable database owned by stockpilot. This test writes rows, snapshots and an archived product. Create the database with `CREATE DATABASE stockpilot_test OWNER stockpilot;` and run in PowerShell from backend.

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/stockpilot_test"
$env:RUN_DB_TESTS="true"
mvn test
Remove-Item Env:RUN_DB_TESTS, Env:DB_URL
```

On macOS or Linux, use `DB_URL=jdbc:postgresql://localhost:5432/stockpilot_test RUN_DB_TESTS=true mvn test`. From frontend, run `npm test` and `npm run build`.

## Troubleshooting

- **502 or connection refused**. Check `docker compose ps` and `docker compose logs api db`. The UI may start before Spring finishes migrating the database. Reload after startup.
- **Database password failed**. Docker initializes credentials on first creation of the data volume. Changing DB_PASSWORD later does not update an existing PostgreSQL role. Use the original password or change the role password in PostgreSQL.
- **Calculated advice only**. Check `docker compose exec ollama ollama list` and `docker compose logs ollama`. Ensure the model tag matches OLLAMA_MODEL and the AI profile is running. New products need a completed day of history first.
- **Sign-in after restart**. The local signing key rotates with the backend. Sign in again.

## Scope

This is a local learning project. Keep demo credentials local. Before any internet deployment, add managed secrets, TLS, user accounts and roles, login throttling, backups, and real-data evaluation. GitHub stores the source. A running deployment also requires a Java runtime, PostgreSQL and a web server.
