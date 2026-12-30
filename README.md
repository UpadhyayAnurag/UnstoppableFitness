# Unstoppable Fitness — Gym Management

Monorepo with a Spring Boot backend, a React/Vite staff admin app, and a static landing website served together behind Nginx in Docker.

## Project Structure

```text
.
├── backend/                # Spring Boot API (Java 21, PostgreSQL, JWT, Thumbnailator, WhatsApp)
│   ├── src/
│   ├── Dockerfile
│   ├── pom.xml
│   └── .dockerignore
├── frontend/               # React/Vite staff dashboard + landing website + Nginx config
│   ├── landing/            # Public gym website served at /
│   ├── public/             # Vite public assets (logo, favicon)
│   ├── src/                # Staff Admin React app served at /staff/
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── package.json
│   └── .dockerignore
├── docker-compose.yml
├── .env.example
└── .gitignore
```

## Request Flow (Docker)

- `http://localhost/` → Landing website (`frontend/landing/`)
- Click **Staff login** → `http://localhost/staff/` (React Staff Admin app)
- `/api/v1/*` → Reverse-proxied by Nginx to `backend:8080/api/v1/*` (same origin, no CORS needed)

## Run with Docker Compose

```bash
cp .env.example .env   # adjust APP_PORT, DB credentials, Super Admin, WhatsApp settings
docker compose up --build -d
```

- Check logs: `docker compose logs -f backend frontend`
- Stop containers: `docker compose down`
- Stop and delete DB + uploaded image volumes: `docker compose down -v`

## Local Development (without Docker)

### Backend
```bash
cd backend
export DB_URL=jdbc:postgresql://localhost:5432/unstoppable_gym
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
./mvnw spring-boot:run
```

### Frontend
```bash
cd frontend
npm install
npm run dev
```
Vite serves the staff app at `http://localhost:5173` and proxies `/api/v1` to `http://localhost:8080`.
