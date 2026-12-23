# ShopSmart: online store with an AI shopping assistant

React 19, Spring Boot 4.2, Spring Security 7 (JWT cookie, CSRF, Google OAuth2), Spring AI 2.1,
PostgreSQL, Flyway, Docker, GitHub Actions. Payments run in Razorpay test mode or as a labelled demo, so no money is taken.

## Screenshots
Taken from the frontend with sample data.

| Shop | Checkout |
|---|---|
| ![Shop](docs/screenshots/shop.png) | ![Checkout](docs/screenshots/cart.png) |
| **Admin dashboard** | **Forgot password** |
| ![Admin dashboard](docs/screenshots/admin-dashboard.png) | ![Forgot password](docs/screenshots/forgot-password.png) |

## Features
- Register, log in, Google sign-in, and password reset with an emailed OTP
- Product search, filters, sorting and pagination
- Cart, transactional checkout, delivery address on a map, order history
- Razorpay test-mode payments, demo QR payment and cash on delivery
- AI assistant that searches the catalogue and your orders through tool calling
- Admin: dashboard, stock editing, order status, customer history, users and audit log

## Run on localhost
1. Create an empty PostgreSQL database: `CREATE DATABASE shopsmart;`
2. Add `DB_PASSWORD=...` to `.env` (see `.env.example`). Add `AI_API_KEY=...` for the assistant.
3. In IntelliJ open `backend/pom.xml` and run **ShopSmart (Google)**. The API uses port 8081.
4. In `frontend/`: `npm install`, then `npm run dev`, and open http://localhost:5173.

Or with Docker: `docker compose up --build`, then open http://localhost:9090. For Google sign-in there, add `http://localhost:9090/login/oauth2/code/google` as a redirect URI.

## Interview topics
- Overselling: `ProductRepository.reserve` checks and decrements stock in one statement.
- Checkout is one transaction; prices are read on the server, not taken from the browser.
- The AI tools get the user id from the server, so prompts cannot reach other users' orders.
- Sort options are a fixed list, so clients cannot inject column names.

## Not built yet
Live payments and refunds, product reviews, semantic search with pgvector.
