# ISMS POC

Information Security Management System proof of concept. The repo has two main parts:

- **`frontend/`** – React + Vite app (see below)
- **`backend/`** – Spring Boot Java API

### Backend (Spring Boot)

**Prerequisites**

- **Java 17**
- **Database:** PostgreSQL. This project can use **[Supabase](https://supabase.com)** (hosted PostgreSQL)—no local PostgreSQL needed. Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in `backend/application-env.properties` from your Supabase project (Project Settings → Database).

**How to start the backend**

From the repo root, go into the backend folder and run the Spring Boot application:

**Linux / macOS:**

```bash
cd backend
./gradlew bootRun
```

**Windows:**

```bash
cd backend
.\gradlew.bat bootRun
```

The API will start (default port is usually `8080`). With Supabase, you don't need to run PostgreSQL locally—just set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and `JWT_EXPIRATION` in `backend/application-env.properties` (using the connection details from your Supabase project).

---


# ISMS Frontend

Frontend for the ISMS (Information Security Management System) POC. Built with **React** and **Vite**. All commands below are run from the **`frontend/`** directory.

## Prerequisites

- **Node.js** 18+ and **npm**

## Setup

From the `frontend/` directory, install dependencies:

```bash
cd frontend
npm install
```

## Run the frontend

Start the development server (with hot reload):

```bash
npm run dev
```

Then open the URL shown in the terminal (usually `http://localhost:5173`) in your browser.

## Other commands

| Command | Description |
|---------|-------------|
| `npm run dev` | Start dev server |
| `npm run build` | Build for production |
| `npm run preview` | Preview the production build locally |

## Project structure (frontend/)

- `src/` – React app source (e.g. `main.jsx`, `App.jsx`)
- `public/` – Static assets
- `index.html` – App entry HTML

## For testing 
- use ./gradlew build --refresh-dependencies
- To get all test output with loggings use : 
  - ./gradlew clean test