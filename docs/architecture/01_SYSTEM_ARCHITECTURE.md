# System Architecture & Technical Design — ORBIT

Cập nhật 05/12/2026: phần runtime/API mô tả mã hiện tại. ERD mục 3 giữ vai trò thiết kế miền ban đầu, không phải schema đã triển khai. Xem [quyết định và phiên bản](02_IMPLEMENTATION_DECISIONS_2026-12-05.md) và [bảng đối chiếu](../requirements-traceability-2026-12-04.md).

| Architectural Specification | Value |
| :--- | :--- |
| **Project** | **Orbit** – Intelligent Task Orchestrator for ADHD Minds |
| **Architecture Paradigm** | 3-Tier Layered REST API + JWT sessions/revocation + Human-in-the-Loop AI |
| **Mobile Client** | Cross-Platform: **React Native (Expo SDK)** with TypeScript |
| **Backend Server** | Enterprise API: **Java target 17 & Spring Boot 3.3.3** |
| **Database** | PostgreSQL production; SQLite backend local/demo; AsyncStorage mobile |
| **AI Orchestration** | Google Gemini REST (Spring RestClient), model configurable; no OpenAI adapter |

---

## 1. High-Level System Architecture

```mermaid
flowchart TB
    subgraph MobileClient ["📱 Client Layer (React Native / Expo)"]
        UI["UI Components (Kanban, Focus Mode, Quick Capture)"]
        State["State + Sync Queues (Zustand)"]
        Offline["Local Cache + Outboxes (AsyncStorage)"]
        UI <--> State
        State <--> Offline
    end

    subgraph Gateway ["🌐 Security & Gateway Layer"]
        CORS["CORS & Security Filter Chain"]
        JWTFilter["JWT Stateless Auth Filter"]
        CORS --> JWTFilter
    end

    subgraph SpringServer ["☕ Application Layer (Spring Boot 3.x)"]
        direction TB
        subgraph Controllers ["Controllers (REST API)"]
            AuthController["AuthController"]
            BoardController["BoardController"]
            TaskController["TaskController"]
            AIController["AIController"]
        end
        subgraph Services ["Service Layer (Business Rules)"]
            AuthService["AuthService & UserProfile"]
            TaskService["TaskService & KanbanRules"]
            AIService["AIService (Decompose & Fallback)"]
            StreakService["Gamification & StreakService"]
        end
        subgraph Repositories ["Data Access (Spring Data JPA)"]
            UserRepo["UserRepository"]
            BoardRepo["BoardRepository"]
            TaskRepo["TaskRepository"]
            SubtaskRepo["SubtaskRepository"]
        end
        Controllers --> Services
        Services --> Repositories
    end

    subgraph ExternalServices ["☁️ External Services"]
        LLM["Google Gemini (configurable model)"]
        GCal["Google Calendar API"]
    end

    subgraph Persistence ["🗄️ Persistence Layer"]
        Postgres[(PostgreSQL / SQLite by profile)]
    end

    MobileClient -- "HTTPS / JSON (REST API)" --> Gateway
    Gateway --> Controllers
    AIService -- "HTTPS / Prompt JSON Mode" --> LLM
    Services -. "OAuth2 Synchronization" .-> GCal
    Repositories --> Postgres
```

---

## 2. Technology Stack & Architectural Justification

### 2.1. Mobile Client Layer
* **Framework:** React Native 0.88.1, Expo ~58.0.25, React 19.3.0, TypeScript ~6.0.3 theo package.json; đây là khai báo dependency, không chứng nhận 60fps hoặc mọi thiết bị tương thích.
* **State:** Zustand + Axios quản lý server data và optimistic UI. TanStack Query có dependency nhưng chưa có QueryClient/useQuery/useMutation trong luồng hiện tại.
* **Animation:** rollback hiện dùng React Native Animated; Reanimated có dependency, chưa có Kanban drag-and-drop được triển khai.
* **Persistence:** AsyncStorage cho task/cache/queue và focus recovery; không có SQLite/WatermelonDB trên client. Bulk thay checklist và quản lý board vẫn cần mạng.

### 2.2. Backend Application Layer
* **Platform:** Java target 17, Spring Boot 3.3.3; JPA, Spring Security, JWT.
* **Sessions:** access JWT có session ID, server đối chiếu refresh/session record và revocation; không phải xác thực hoàn toàn stateless không lưu session.
* **Persistence:** JPA + JDBC receipts, HikariCP. PostgreSQL dùng Flyway V1/V2 + Hibernate validate theo profile; SQLite local dùng Hibernate update/initializer.
* **AI:** RestClient dùng chung JDK HttpClient ưu tiên HTTP/2, JSON schema nội bộ gọn và mapper giữ DTO công khai; `GEMINI_MODEL` mặc định `gemini-3.5-flash-lite`. Không Spring AI/OpenAI adapter. Bounded executor, deadline tối đa 5000ms, heuristic fallback; chưa sliding-window circuit breaker. Sanitizer lọc PII theo mẫu trước provider, chưa bảo đảm Zero-PII.
* **Calendar:** OAuth code/PKCE, scope `calendar.app.created`, calendar riêng; GoogleCalendarService polling mặc định 60000ms và endpoint sync thủ công. Không webhook/WebSocket; không bảo đảm đồng bộ tức thời hoặc lúc backend ngừng chạy.

---

## 3. Domain ERD — thiết kế ban đầu

Sơ đồ bên dưới có Column/AI_LOGS thuộc phương án mục tiêu, chưa phải bảng thật. Schema hiện tại lấy từ [V1](../../backend/src/main/resources/db/migration/V1__orbit_schema.sql) và [V2](../../backend/src/main/resources/db/migration/V2__task_offline_mutations.sql): Task.status thay column_id; bổ sung auth/session/calendar/capture/mutation tables. Không dùng ERD này làm script migration.

```mermaid
erDiagram
    USERS ||--o{ BOARDS : owns
    USERS ||--o{ STREAKS : tracks
    BOARDS ||--|{ COLUMNS : contains
    COLUMNS ||--o{ TASKS : holds
    TASKS ||--o{ SUBTASKS : decomposes_into
    TASKS ||--o{ AI_LOGS : generates

    USERS {
        uuid id PK
        string email UK
        string password_hash
        string display_name
        string avatar_url
        string current_energy_level "LOW, MEDIUM, HIGH"
        timestamp created_at
        timestamp updated_at
    }

    BOARDS {
        uuid id PK
        uuid user_id FK
        string title
        string icon
        string color_theme
        boolean is_archived
        int sort_order
    }

    COLUMNS {
        uuid id PK
        uuid board_id FK
        string name
        string column_type "BACKLOG, TODO, DOING, DONE"
        int wip_limit "Default: Doing = 1"
        int position
    }

    TASKS {
        uuid id PK
        uuid column_id FK
        uuid user_id FK
        string title
        text description
        string urgency_level "LOW, MEDIUM, HIGH, CRITICAL"
        string energy_required "LOW, MEDIUM, HIGH"
        timestamp deadline
        int estimated_minutes
        boolean is_pinned
        int position
        timestamp completed_at
        timestamp created_at
    }

    SUBTASKS {
        uuid id PK
        uuid task_id FK
        string title
        int estimated_minutes
        string energy_level
        int step_order
        boolean is_completed
        timestamp completed_at
    }

    STREAKS {
        uuid id PK
        uuid user_id FK
        int current_streak
        int max_streak
        int freeze_credits "Protects streak across rest days"
        date last_active_date
        int total_xp
    }

    AI_LOGS {
        uuid id PK
        uuid task_id FK
        string prompt_type "DECOMPOSE, PRIORITIZE"
        text raw_response
        boolean is_accepted_by_user
        int response_time_ms
        timestamp created_at
    }
```

---

## 4. RESTful API Endpoints Specification

All protected endpoints require the header: `Authorization: Bearer <JWT_TOKEN>`.

### 4.1. Authentication
* `POST /api/v1/auth/register`, `/login`, `/refresh` — email/password và phiên JWT/refresh.
* `POST /api/v1/google/sign-in/start`, `/sign-in/finish` — OAuth code/PKCE và exchange ticket, không phải `/auth/google` nhận ID token.

### 4.2. Boards and tasks
* `GET/POST /api/v1/boards`; `PUT/DELETE /api/v1/boards/{id}`; `PATCH /api/v1/boards/{id}/archive`.
* `GET /api/v1/tasks?boardId={id}`, `GET /api/v1/tasks/{id}` — task/status, không có `/boards/{id}/kanban` và entity Column.
* `POST /api/v1/tasks` — capture; `PUT/DELETE /api/v1/tasks/{id}`; `PATCH /api/v1/tasks/{id}/status` — WIP trả 409, không endpoint `/move` theo column ID.
* `POST /api/v1/tasks/{id}/mutations` — idempotent UPDATE/STATUS/SUBTASK, expectedVersion và biên nhận transaction.

### 4.3. AI and Calendar
* `POST /api/v1/tasks/{id}/ai-decompose` — ApiResponse chứa suggestedSubtasks/isFallback; preview, chưa persist checklist.
* `POST /api/v1/tasks/{id}/subtasks/bulk` — lưu checklist được duyệt; mỗi bước 1–20 phút.
* `GET /api/v1/tasks/prioritized` — ưu tiên; không có `/boards/{id}/ai-prioritize`.
* `GET/DELETE /api/v1/google/calendar`, `POST /api/v1/google/calendar/sync` — trạng thái/ngắt kết nối/sync. OAuth start/finish qua GoogleController.

## 5. Offline and failure recovery

Task cache và queue thuộc account/API URL. Persist trước network; replay cùng key; `syncVersion` phát hiện stale writes. Lỗi mạng giữ intent, retry 2–30 giây khi app hoạt động. Xung đột 409 dừng task liên quan và yêu cầu chọn bản local/server, không tự LWW hoặc rollback mọi lỗi mạng. WIP=1 giữ ở local và server; status bị từ chối pause focus/rollback và giữ lệnh để xem lại. Task đã xóa không tái tạo khi retry. XP do server quyết định và chống thưởng lặp.

Capture/delete và kết quả focus có cơ chế queue riêng; bulk thay checklist và quản lý board chưa offline. Đóng app không chạy background sync. Xem [giao thức, kiểm thử và giới hạn](../offline-privacy-hardening-2026-12-04.md). SLA là mục tiêu cần đo, không suy ra từ optimistic code.

Đợt tối ưu Gemini ngày05/12: [số đo và giới hạn deadline](../gemini-latency-verification-2026-12-05.md). Bản cuối vẫn timeout5 giây, chỉ retry một HTTP503 sớm trong cùng deadline; không retry quota/auth/Retry-After.
