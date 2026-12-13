# 🗺️ CODEBASE SUMMARY & SYSTEM ARCHITECTURE — ORBIT
## High-Level System Map & Architectural Identity

Cập nhật 05/12/2026 theo mã nguồn. [Quyết định công nghệ và giới hạn](architecture/02_IMPLEMENTATION_DECISIONS_2026-12-05.md); đây là mô tả triển khai, không chứng nhận toàn bộ PRD.

| Metadata | Details |
| :--- | :--- |
| **Product** | **Orbit** — Intelligent Task Orchestrator for ADHD Minds |
| **Backend Package** | `com.orbit` (Java target 17, Spring Boot 3.3.3) |
| **Mobile Package** | `orbit-mobile` (React Native 0.88.1, Expo ~58.0.25, TypeScript ~6.0.3) |
| **Database** | Chốt provider deploy 13/12/2026: Supabase PostgreSQL, schema `orbit`, backend Render; SQLite backend local/demo; AsyncStorage trên mobile. Cấu hình không đồng nghĩa đã deploy thành công |
| **AI Engine** | Google Gemini qua Spring RestClient/JDK HttpClient ưu tiên HTTP/2, schema gọn và mapper DTO; GEMINI_MODEL cấu hình, mặc định gemini-3.5-flash-lite |

---

## 1. REPOSITORY STRUCTURE & MODULE INVENTORY

```text
orbit_project/
├── AGENTS.md                                # Root Master Blueprint for AI Coding Agents
├── README.md                                # Project landing page, documentation index & build guide
├── .agents/                                 # Workspace Customization Root (Antigravity & Gemini IDE)
│   ├── rules/
│   │   ├── backend_clean_architecture.md    # Spring Boot 3 & Clean Architecture rules
│   │   └── adhd_cognitive_ux_rules.md       # ADHD ergonomics, WCAG 2.1 AA & Calm Dark rules
│   └── skills/
│       ├── ai-task-decomposer/              # Gemini 1.5 Flash structured task breakdown skill
│       ├── adhd-ui-evaluator/               # Automated WCAG 2.1 AA & haptics audit skill
│       └── orbit-feature-builder/           # End-to-end fullstack feature generation skill
├── docs/                                    # System Documentation & Specifications
│   ├── code-standards.md                    # Feature layout, clean architecture & coding standards
│   ├── codebase-summary.md                  # This file: system identity, state owners & endpoints
│   ├── prd/                                 # Product Requirements Document & Gherkin user stories
│   ├── architecture/                        # System architecture, database ERD & REST contracts
│   └── design/                              # Wireframes, Design Tokens, User Flows & AI review
├── backend/                                 # Backend Microservice (Spring Boot 3.x)
│   ├── src/main/java/com/orbit/             # Controller, Service, Repository, Entity, DTO
│   └── src/main/resources/application.yml   # Spring Datasource, JWT & Gemini AI configurations
└── mobile/                                  # Cross-platform Mobile Client (Expo React Native)
    ├── src/components/                      # Reusable UI widgets (TaskCard, QuickCapture, etc.)
    ├── src/screens/                         # Screen containers (BoardScreen, FocusScreen)
    ├── src/services/                        # Axios API integration
    └── src/types/                           # TypeScript domain models
```

---

## 2. REACTIVE STATE OWNERS & DATA BOUNDARIES

| State Owner | Managed Domain | Persistence Layer | Invariant Enforced |
| :--- | :--- | :--- | :--- |
| **`useTaskStore` (Zustand)** | Active Kanban columns (`BACKLOG`, `TODO`, `DOING`, `DONE`) | In-memory + AsyncStorage | **Doing WIP $\le 1$**; capture/delete + queue sửa/status/checklist; cache tách account, version/conflict. SLA chưa benchmark. |
| **`TanStack Query`** | Dependency có trong package; chưa làm owner server-state | Chưa có QueryClient/useQuery/useMutation trong luồng hiện tại | Không coi dependency là bằng chứng queue hoặc đồng bộ đã chạy. |
| **`useFocusStore` + `focusOutbox`** | Timer, recovery và kết quả phiên | AsyncStorage theo account/API | Persist trước gửi, retry và idempotency; không phải timer chỉ nằm trong component. |
| **`TaskService` (Spring Boot)** | Task entity persistence, state transitions, subtasks | PostgreSQL / SQLite backend | `@Transactional` consistency; validates UUID & ownership. |
| **`AIServiceImpl` (REST)** | Gemini cấu hình, lọc PII theo mẫu, decomposition & fallback | Ephemeral AI response | Subtask $\le 20\text{m}$, step 1 $< 5\text{m}$, 5000ms timeout fallback. |

---

## 3. CORE API ENDPOINT REGISTRY

| Method | Endpoint Path | Description | Access / Security |
| :---: | :--- | :--- | :---: |
| `GET` | `/api/v1/health` | Healthcheck & system status probe | Public |
| `POST` | `/api/v1/auth/login` | User authentication & JWT issuance | Public |
| `GET` | `/api/v1/tasks?boardId={id}` | Retrieve tasks for Kanban board columns | Authenticated (JWT) |
| `POST` | `/api/v1/tasks` | Create new task (Instant Capture <5s) | Authenticated (JWT) |
| `PATCH` | `/api/v1/tasks/{id}/status` | Transition task column (`BACKLOG` $\to$ `TODO` $\to$ `DOING` $\to$ `DONE`) | Authenticated (WIP $\le 1$) |
| `POST` | `/api/v1/tasks/{id}/ai-decompose` | Request Gemini task breakdown (model cấu hình) | Authenticated (Timeout 5s) |
| `POST` | `/api/v1/tasks/{id}/subtasks/bulk` | Commit approved micro-steps to task | Authenticated (Bulk ACID) |

---

## 4. ADHD ERGONOMIC INVARIANTS MATRIX

| Vulnerability Targeted | Orbit Architectural Solution | Technical Enforcement |
| :--- | :--- | :--- |
| **Analysis Paralysis** | Dynamic Cognitive Energy Filtering (☕/⚡/🔥) | Có bộ lọc và gợi ý theo năng lượng; chưa nối toàn bộ P(T) vào thứ tự Bảng, không khẳng định dim 35% đã có. |
| **Chronic Multitasking** | Single-Task WIP Limit = 1 | Client-side rollback physics + backend `409 Conflict` (`WipLimitExceededException`). |
| **Rejection Sensitive Dysphoria (RSD)** | Prohibition of Neon Red `#FF0000` & Guilt Language | UI tokens enforce Soft Coral `#F87171` & Sand Amber `#FBBF24`; non-punitive copy. |
| **Time Blindness & Drift** | Distraction-Free Focus Mode (25:00 Pomodoro) | Viewport strips 100% of non-essential UI chrome; locks attention to single active task. |
| **Motivation Collapse** | Gentle Streak Protection (`🛡️ 2 Freeze`) | Khởi tạo 1, tối đa 2; thêm 1 ở mốc streak chia hết cho 3 khi ghi nhận ngày mới. Đánh giá ngày nghỉ khi đọc/ghi, không cronjob; hết khiên reset 0, hoạt động mới lên 1; giữ XP/kỷ lục. |

### API bổ sung đang sử dụng

| Method | Endpoint | Vai trò |
| --- | --- | --- |
| POST | `/api/v1/tasks/{id}/mutations` | UPDATE/STATUS/SUBTASK với key, expectedVersion; conflict 409 |
| GET | `/api/v1/tasks/prioritized` | Danh sách ưu tiên; không tự chứng minh Bảng đã dùng toàn bộ P(T) |
| POST | `/api/v1/google/sign-in/start`, `/api/v1/google/sign-in/finish` | OAuth authorization code/PKCE và ticket một lần |
| POST | `/api/v1/google/calendar/sync` | Đồng bộ Calendar thủ công; backend còn polling mặc định 60 giây |

Không có webhook/WebSocket Calendar, `/sync/batch-reconcile` hoặc Column entity trong implementation. Schema chuẩn triển khai: migration V1/V2; task dùng status thay Column.

## Bổ sung 07/12/2026 — hỗ trợ một bước đang bị kẹt

- `POST /api/v1/tasks/{taskId}/subtasks/{stepId}/refinement/preview`: reason, context, expectedVersion và language; không ghi checklist.
- `POST /api/v1/tasks/{taskId}/subtasks/{stepId}/refinement/apply`: key, expectedVersion, 2–3 steps; chỉ thay một bước chưa xong, receipt dùng lại bảng task_mutations.
- `POST /api/v1/tasks/{taskId}/subtasks/{stepId}/refinement/check`: chỉ đọc receipt cho cùng key/payload, không áp dụng command; dùng đối soát sau mất ACK.
- `StepRefinementModal` được dùng tại Focus/Chi tiết việc; `StepRefinementSession` giữ command đã duyệt trên AsyncStorage trước gửi, tách theo account/API. Đây là retry theo thao tác người dùng, không phải mở rộng offline outbox.
- Khi replay, đọc lại task hiện tại trước cập nhật cache; không áp bản task cũ trong receipt lên các chỉnh sửa mới. Xóa account cũng xóa command refinement của account đó.
- [AC và phạm vi](prd/04_STEP_REFINEMENT.md).

## Bổ sung 07/12/2026 — bước nhỏ hoàn thành trong tuần

- `GET /api/v1/users/me/progress/weekly-steps`: snapshot đếm subtask hiện completed với completedAt trong [thứ Hai, thứ Hai kế tiếp), theo `X-Timezone-Offset` IANA; chỉ account hiện tại, không lọc board.
- `WeeklyStepsCard` tại Hôm nay dùng server total, không suy từ task cache hay XP; snapshot offline qua `WeeklyStepsSession`, key tách account/API và chỉ hiện đúng tuần/timezone. Response cũ có sequence/owner guard.
- Bỏ tick hoặc xóa bước làm giảm tổng; không triển khai event history vĩnh viễn. [AC WS-01–WS-07](prd/05_WEEKLY_STEPS.md).

## Bổ sung 07/12/2026 — ghi điểm dừng theo công việc

- Task có `resumeNote` (nullable, ≤1000 ký tự), tách `description`; không đưa note vào Gemini/Calendar.
- `ResumeNoteEditor` từ Focus, preview trong Focus/Hôm nay/Chi tiết việc. Không tự thay timer, XP, status hoặc checklist.
- Tái sử dụng UPDATE mutation và outbox hiện tại; null/thiếu không thay note, chuỗi rỗng xóa. Draft guard so note khi enqueue để không đè thay đổi mới trong cache.
- `V3__task_resume_note.sql` thêm cột nullable cho PostgreSQL; SQLite local dùng Hibernate update không reset DB. Giữ hash receipt cũ bằng cách bỏ trường mới khi null trong serialization request.
- [AC RN-01–RN-08](prd/06_RESUME_NOTE.md).
