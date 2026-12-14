# BridgeTalk

BridgeTalk is a translation platform for conversations between visitors and consultants. The current backend provides conversation session management; AI translation, WebSockets, and frontend functionality are not implemented yet.

## Project structure

- `backend/` — Java 21 and Spring Boot REST API
- `frontend/` — frontend workspace
- `docs/` — project documentation

## Requirements

- JDK 21
- PostgreSQL

## Configure PostgreSQL

Create a PostgreSQL database named `bridgetalk_db`, or set `DB_URL` to another database. The backend reads its connection details from environment variables:

- `DB_URL` — defaults to `jdbc:postgresql://localhost:5432/bridgetalk_db`
- `DB_USERNAME` — defaults to `postgres`
- `DB_PASSWORD` — required; set this to your local PostgreSQL password

For PowerShell, set the password in the current terminal before starting the backend:

```powershell
$env:DB_PASSWORD = "your-local-database-password"
```

Do not commit real passwords, `.env` files, or other credentials.

## Run the backend

From the `backend/` directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on port `8082` by default.

## Test and compile

From the `backend/` directory:

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd test
```

The Spring application-context test requires a reachable PostgreSQL database with valid credentials.

## Conversation API

All endpoints are under `/api/v1/conversations`.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/conversations` | Create a waiting conversation and its visitor/consultant participants |
| `POST` | `/api/v1/conversations/{id}/participants/{role}/join` | Connect a participant (`VISITOR` or `CONSULTANT`) |
| `GET` | `/api/v1/conversations/{id}` | Retrieve a conversation and its participants |
| `POST` | `/api/v1/conversations/{id}/end` | End the conversation and disconnect participants |

Create a conversation with JSON such as:

```json
{
  "visitorLanguage": "en",
  "consultantLanguage": "zu"
}
```

The response includes the session status and participant details. The visitor's output language is the consultant's language, and vice versa.