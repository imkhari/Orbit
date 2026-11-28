# 🌌 Orbit — Intelligent Task Orchestrator for ADHD Minds

<p align="center">
  <img src="https://img.shields.io/badge/Status-Scaffolding%20%26%20PRD%20Baseline-blue?style=for-the-badge" alt="Status" />
  <img src="https://img.shields.io/badge/Architecture-Clean%20Architecture-brightgreen?style=for-the-badge" alt="Architecture" />
  <img src="https://img.shields.io/badge/Mobile-React%20Native%20%7C%20Expo-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React Native" />
  <img src="https://img.shields.io/badge/Backend-Spring%20Boot%203-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/Database-PostgreSQL%2015-336791?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL" />
  <img src="https://img.shields.io/badge/AI-Gemini%20Flash-orange?style=for-the-badge&logo=google&logoColor=white" alt="AI" />
</p>

---

## 📌 Project Overview

**Orbit** is an intelligent task coordination and management system scientifically designed for individuals diagnosed with **ADHD (Attention Deficit Hyperactivity Disorder)** and those who experience severe executive dysfunction (*Time Blindness, Activation Paralysis, Analysis Overload*).

Unlike conventional project management tools (Jira, Trello) that impose multi-step manual data entry and visual clutter, **Orbit** reduces cognitive friction through:
* ⚡ **Instant Capture:** Log emerging tasks in under 5 seconds with zero required dropdowns.
* 🧩 **AI Task Decomposition:** Decompose overwhelming tasks into bite-sized micro-steps (< 20 minutes) with human-in-the-loop preview.
* 🧠 **Energy-Adaptive Prioritization:** Prioritize tasks matching the user's active cognitive energy (☕ Low / ⚡ Medium / 🔥 High).
* 🎯 **WIP Limits & Focus Mode:** Strict cap on in-progress tasks (max 1) and a dedicated distraction-free Pomodoro view.
* 🛡️ **Gentle Gamification:** Encouraging XP rewards and a *Streak Freeze* mechanism to protect motivation across off-days.

---

## 📚 Product Documentation (`docs/`)

All software engineering and product management artifacts are maintained in the [`docs/`](docs/) directory:

1. 📄 [**01. Project Brief**](docs/prd/01_PROJECT_BRIEF.md): Core problem hypothesis, primary persona, MVP scope, explicit exclusions, and the decision log (D1–D13).
2. 📋 [**02. Product Requirements Document (PRD)**](docs/prd/02_PRD.md): Comprehensive PRD covering ADHD psychological background, user personas, empathy mapping, customer journey, functional/non-functional requirements, and AI data contracts.
3. 🎯 [**03. User Stories & Acceptance Criteria**](docs/prd/03_USER_STORIES_AC.md): MoSCoW-prioritized user stories accompanied by observable **Gherkin (`Given - When - Then`)** acceptance criteria.
4. 🏗️ [**04. System Architecture & Design**](docs/architecture/01_SYSTEM_ARCHITECTURE.md): 3-tier layered system design, Mermaid Database ERD, RESTful API endpoint specifications, and offline-first resilience strategy.
5. 🎨 [**05. UI/UX Design & Wireframes**](docs/design/02_WIREFRAMES_AND_PROTOTYPE.md): Complete Design System tokens, 8-screen ASCII Wireframes, UI Edge States, and Haptic/Animation specifications.
6. 🌊 [**06. User Flows Specification**](docs/design/01_USER_FLOWS.md): Sequence diagrams and step-by-step cognitive interaction flows for ADHD users.
7. 🔍 [**07. Design Review & Accessibility Audit**](docs/design/03_AI_DESIGN_REVIEW.md): WCAG 2.1 AA audit, contrast ratios, and ADHD cognitive ergonomics analysis.
8. 🤖 [**08. Master Agent Blueprint**](AGENTS.md): Root master blueprint for AI coding agents, Karpathy guidelines, and `/goal` protocol.
9. 📐 [**09. Code Standards & Layout**](docs/code-standards.md): Feature layout, Clean Architecture inward dependency rule, and coding invariants.
10. 🗺️ [**10. Codebase Summary**](docs/codebase-summary.md): High-level system identity, reactive state boundaries, and API registry.

---

## 🏛️ System Architecture

```mermaid
graph LR
    subgraph Mobile ["📱 Mobile Client (React Native + Expo)"]
        A[UI Screens & Kanban] <--> B[Zustand & TanStack Query]
        B <--> C[Local Cache / SQLite]
    end

    subgraph Server ["☕ Backend (Spring Boot 3.x)"]
        D[REST Controllers] --> E[Service Layer]
        E --> F[Spring Data JPA]
        E --> G[Spring AI Engine]
    end

    subgraph Cloud ["☁️ Data & AI Services"]
        H[(PostgreSQL 15)]
        I[Google Gemini Flash]
    end

    Mobile -- "HTTPS / JWT" --> D
    F --> H
    G -- "Prompt JSON Mode" --> I
```

---

## 📂 Repository Structure

```text
orbit_project/
├── AGENTS.md                       # Master Root Blueprint & Agent Protocol (/goal)
├── .gitignore                      # Git exclusion rules (Node, Java, macOS, IDEs)
├── README.md                       # Project overview and development guidelines
├── .agents/                         # Workspace Agentic AI Customization Module
│   ├── rules/                      # Always-on Architectural & Cognitive Rules
│   │   ├── backend_clean_architecture.md # Spring Boot 3 Clean Architecture & API Specs
│   │   └── adhd_cognitive_ux_rules.md    # ADHD Cognitive UX & WCAG 2.1 AA Rules
│   └── skills/                     # On-demand Agent Procedural Skills
│       ├── ai-task-decomposer/     # Gemini Task Decomposition Engine
│       ├── adhd-ui-evaluator/      # Automated WCAG 2.1 AA & Haptics Audit Skill
│       └── orbit-feature-builder/  # Fullstack Autonomous Feature Implementation Skill
├── docs/                           # Software Engineering & Product Documentation
│   ├── code-standards.md           # Clean Architecture & Coding Standards
│   ├── codebase-summary.md         # System Identity & State Boundaries
│   ├── prd/                        # Product Requirements & Analysis Module
│   │   ├── 01_PROJECT_BRIEF.md     # Initial project scope and decision log
│   │   ├── 02_PRD.md               # Full Product Requirements Document (Chapter 3 aligned)
│   │   └── 03_USER_STORIES_AC.md   # MoSCoW User Stories and Gherkin Acceptance Criteria
│   ├── architecture/               # Technical & System Design Module
│   │   └── 01_SYSTEM_ARCHITECTURE.md # Architectural design, ERD, and API contracts
│   └── design/                     # UI/UX & Wireframes Design Module (Chapter 4 aligned)
│       ├── 01_USER_FLOWS.md        # Detailed User Flows & Sequence Diagrams
│       ├── 02_WIREFRAMES_AND_PROTOTYPE.md # 8-Screen Wireframes & Design System Tokens
│       └── 03_AI_DESIGN_REVIEW.md  # WCAG 2.1 AA Audit & ADHD Cognitive Ergonomics
├── mobile/                         # Mobile Client Scaffolding (React Native Expo)
│   ├── src/
│   │   ├── components/             # Reusable UI widgets
│   │   ├── screens/                # Application screens (BoardScreen, FocusScreen)
│   │   ├── services/               # Axios REST API Client
│   │   └── types/                  # TypeScript domain models
│   ├── app.json                    # Expo project configuration
│   ├── package.json                # Mobile dependencies
│   └── tsconfig.json               # Standalone TypeScript compiler options
└── backend/                        # Backend API Scaffolding (Spring Boot 3.x)
    ├── src/
    │   ├── main/
    │   │   ├── java/com/orbit/
    │   │   │   ├── controller/     # REST API Controllers (HealthController)
    │   │   │   ├── entity/         # JPA Entities (User, Task, Subtask)
    │   │   │   └── OrbitApplication.java
    │   │   └── resources/
    │   │       └── application.yml # Datasource, JWT, and AI configurations
    └── pom.xml                     # Maven build and dependency management
```

---

## 🛠️ Technology Stack

| Component | Technology | Rationale |
| :--- | :--- | :--- |
| **Mobile Client** | **React Native (Expo SDK) + TypeScript** | Unified iOS & Android codebase enabling instant task capture on mobile devices anytime. |
| **Mobile State** | **Zustand + TanStack Query** | Lightweight state management with optimistic UI updates and robust offline caching. |
| **Backend API** | **Spring Boot 3.x (Java 17/21)** | Enterprise-grade reliability, strict layered separation, and comprehensive security standards. |
| **Security** | **Spring Security + JWT + OAuth2** | Stateless authentication with one-tap Google Identity sign-in. |
| **Database** | **PostgreSQL 15+** | Robust ACID relational persistence ensuring data integrity and fast indexed queries. |
| **AI Engine** | **Gemini GenerateContent API** | Structured task decomposition with a 3-second deadline and editable fallback suggestions. |

---

## 🚦 Git Commit Guidelines (Conventional Commits)

This repository strictly follows the Conventional Commits specification:
* `docs:` Documentation additions or modifications (`PRD`, `Architecture`, `README`).
* `feat:` Introduction of a new functional capability.
* `fix:` Bug fixes or UI remediation.
* `refactor:` Code refactoring without behavioral alterations.
* `chore:` Build scripts, dependency updates, and environment configuration.

## Chạy Orbit và kiểm tra tài khoản

Từ thư mục `backend`, chạy `./mvnw spring-boot:run -Dspring-boot.run.profiles=sqlite`.
Bản này mặc định yêu cầu đăng nhập. SQLite lưu dữ liệu vào `backend/orbit-local.sqlite`.
Đặt `JWT_SECRET` thành một khóa riêng tối thiểu 32 byte nếu muốn giữ phiên qua các lần khởi động lại backend.
Khi biến này trống, backend tạo khóa ngẫu nhiên cho lần chạy hiện tại.

Để tiếp tục dùng dữ liệu khách của bản thử trên cùng máy, chạy
`ORBIT_DEMO_ANONYMOUS=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=sqlite`.
Chế độ này dành cho kết nối loopback trực tiếp. Giữ tắt khi đưa backend lên mạng hoặc đặt sau proxy.

Từ thư mục `mobile`, dùng `npm run start -- --go --localhost --android` để mở Expo Go.
Chạy kiểm thử bằng `./mvnw test` trong `backend` và
`node ./node_modules/typescript/bin/tsc --noEmit` trong `mobile`.

Để bật Gemini cho “Chia nhỏ việc”, đặt `GEMINI_API_KEY` trong môi trường backend rồi khởi động lại.
`GEMINI_MODEL` mặc định là `gemini-3.5-flash-lite`. Khi thiếu key hoặc Gemini không trả về các bước hợp lệ trong 3 giây, Orbit dùng “Gợi ý nhanh” bằng ngôn ngữ giao diện.

## Đăng nhập Google và đồng bộ Google Calendar

Tạo OAuth client loại **Web application** trong Google Cloud và bật **Google Calendar API**.
Trong cấu hình OAuth, đăng ký URI chuyển hướng trỏ đến `/api/v1/google/callback`
của backend. URI phải khớp chính xác với `GOOGLE_REDIRECT_URI`. Với điện thoại thật,
dùng địa chỉ HTTPS của backend. Để thử trên máy ảo Android cùng máy phát triển,
có thể dùng `http://localhost:8080/api/v1/google/callback` và
`adb reverse tcp:8080 tcp:8080` để trình duyệt trên máy ảo truy cập được địa chỉ đó.
Nếu dự án Google ở chế độ Testing, thêm tài khoản Google dùng thử vào danh sách test users.

Đặt các biến sau trong môi trường **backend** rồi khởi động lại với profile SQLite.

| Biến | Giá trị |
| --- | --- |
| `GOOGLE_CLIENT_ID` | Client ID của OAuth client loại Web application |
| `GOOGLE_CLIENT_SECRET` | Client secret của OAuth client |
| `GOOGLE_REDIRECT_URI` | URI chuyển hướng đã đăng ký |
| `GOOGLE_CALENDAR_ENCRYPTION_KEY` | Chuỗi Base64 của 32 byte, có thể tạo bằng `openssl rand -base64 32` |

Giữ khóa mã hóa ổn định qua các lần khởi động để Orbit đọc được các kết nối đã lưu.
Đăng nhập Google chỉ xin quyền nhận dạng. Nếu email đã có tài khoản Orbit, đăng
nhập bằng mật khẩu rồi vào **Cài đặt → Tài khoản → Liên kết đăng nhập Google**.

Để thử đồng bộ, chọn **Kết nối Google Calendar** trong cùng mục cài đặt. Hoàn tất
trên trình duyệt rồi quay lại Orbit. Tạo một việc và đặt **Ngày hẹn** trong mục
**Chỉnh sửa việc**. Chọn **Đồng bộ ngay** để thấy sự kiện trên lịch **Orbit Tasks**.
Dời giờ sự kiện trong Google Calendar, chọn **Đồng bộ ngay** lần nữa và xem ngày hẹn
đã cập nhật trên Orbit. Thời điểm kết thúc sự kiện là ngày hẹn của việc. Trạng thái
công việc do Orbit quản lý. Khi cả hai bên sửa ngày hẹn, thay đổi mới hơn được ưu tiên.

Backend tự kiểm tra đồng bộ mỗi 60 giây theo mặc định. App tải lại việc khi quay
về từ nền hoặc sau khi nhấn đồng bộ. Orbit chỉ quản lý sự kiện do mình tạo trong
lịch riêng. Sự kiện tạo trực tiếp trong Google Calendar không tự thành việc trong Orbit.
Khi ngắt kết nối, Orbit dừng đồng bộ và giữ các sự kiện hiện có trên lịch Google.

- [Cấu hình OAuth cho máy chủ](https://developers.google.com/identity/protocols/oauth2/web-server)
- [Quyền truy cập Google Calendar](https://developers.google.com/workspace/calendar/api/auth)
