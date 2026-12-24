# SaaS Customer Communication Platform (Backend)

A multi-tenant SaaS customer communication and support platform featuring an embeddable **Live Chat Widget**, **AI RAG Assistant** (Google Gemini) with **Human Handoff**, **Real-time Internal Team Chat**, and **Subscription & SePay Payment Management**.

---

## 1. Tech Stack

- **Language & Framework**: Java 25, Spring Boot 4.1.1, Maven Wrapper (`mvnw`)
- **Database**: MySQL 8, Spring Data JPA / Hibernate
- **Security & Multi-tenancy**: Spring Security, OAuth2 Resource Server (JWT HS256 + HttpOnly Refresh Token Cookie), `TenantFilter` + `TenantContext`
- **Real-time Messaging**: Spring WebSocket + STOMP (`/ws`)
- **AI & Document Processing**: Google Gemini API (`gemini-embedding-001`, `gemini-3.1-flash-lite`), Apache PDFBox 3, Apache POI 5
- **Payments & Email**: SePay (VietQR & Webhook), Spring Boot Mail (SMTP TLS)

---

## 2. Key Features

- **Multi-tenant Architecture**: Company workspace isolation, company switching, role-based access control (`OWNER` / `ADMIN` / `STAFF`), and email-based member invitations (48-hour token).
- **Communication Channels & Live Chat Widget**: Embeddable web chat widget with domain whitelisting (`allowedDomains`), anonymous visitor sessions, and conversation restoration.
- **Knowledge Base & AI RAG**: Upload documents (`.pdf`, `.docx`, `.doc`, `.txt`, `.md`, `.csv`, `.json`), extract text, chunk content (`TextChunker`), generate vector embeddings, perform Cosine Similarity semantic search, and trigger automatic Human Handoff when context is insufficient or requested by the customer.
- **Customer Inbox & Internal Chat**: Real-time messaging between Visitors, AI, and Support Staff, plus internal team chat (`DIRECT` 1-to-1 and `GROUP` rooms with unread message tracking).
- **Subscription & Billing**: Tiered plans (`Starter`, `Pro`, `Enterprise`) with plan limit enforcement (members, channels, storage, AI quota), proration on upgrades, renewals, scheduled downgrades, SePay payment webhooks, and automated expiration jobs.
- **Super Admin Portal**: System-wide management for users, companies (`ACTIVE` / `INACTIVE` / `SUSPENDED`), plans, subscriptions, and payments.

---

## 3. Prerequisites

- **JDK**: 25+
- **MySQL**: 8.0+
- **Maven**: Included via Maven Wrapper (`./mvnw` or `.\mvnw.cmd`)

---

## 4. Getting Started

### Step 1: Configure Environment
Copy the example configuration file and fill in your local credentials:

```bash
cp src/main/resources/application.yaml.example src/main/resources/application.yaml
```

Update `src/main/resources/application.yaml` with your settings:
- `spring.datasource.*`: MySQL connection (`saas_communication_db`)
- `jwt.secret-key`: JWT signing secret (minimum 256-bit)
- `gemini.api-key`: Google AI Studio API key
- `spring.mail.*`: SMTP credentials for invitation emails
- `payment.gateway.sepay.*`: SePay bank account and webhook secret (for live QR payments)

> **Note**: `application.yaml` is ignored in `.gitignore` to prevent committing sensitive credentials.

### Step 2: Run the Application

- **Windows (PowerShell / CMD)**:
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **Linux / macOS**:
  ```bash
  ./mvnw spring-boot:run
  ```

The server starts on `http://localhost:8080`.

### Step 3: Run Tests

```powershell
.\mvnw.cmd test
```

---

## 5. Project Structure

```text
src/main/java/vn/lnt/saas_customer_communication_platform/
├── common/         # Shared utilities and file storage service
├── config/         # Security, JWT, WebSocket, TenantFilter, DataInitializer
├── security/       # CustomUserDetails, CustomUserDetailsService
├── dto/            # Standard ApiResponse and PageResponse wrappers
├── exception/      # GlobalExceptionHandler and custom exceptions
└── feature/        # Package-by-Feature business modules
    ├── auth/           # Registration, login, refresh token
    ├── company/        # Companies, members, email invitations
    ├── channel/        # Channels & Widget configuration
    ├── widget/         # Public endpoints for embeddable chat widget
    ├── conversation/   # Customer conversations, messages, AI handoff
    ├── chatroom/       # Internal team chat (DIRECT / GROUP)
    ├── knowledgebase/  # Knowledge bases, parsers, chunker, embeddings, RAG, LLM
    ├── subscription/   # Plans, quota enforcement, SePay payments, expiration scheduler
    └── superadmin/     # Platform-wide administration
```
