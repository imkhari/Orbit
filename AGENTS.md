# 🌌 AGENTS.md — ORBIT WORKSPACE AGENT BLUEPRINT
## Intelligent Task Orchestrator for ADHD Minds

> This document is the master instruction file for AI coding agents (Antigravity, Codex, Cursor, Claude Code) operating in this repository. It establishes architectural invariants, cognitive ergonomics, coding boundaries, and the `/goal` autonomous execution protocol.

---

## 1. PROJECT OVERVIEW

- **Project Name:** Orbit
- **Mission:** Cognitive orthotic & task orchestration system engineered specifically for individuals with **Attention Deficit Hyperactivity Disorder (ADHD)** and **Executive Dysfunction** (Analysis Paralysis, Time Blindness, Working Memory Decay).
- **Core Stacks:**
  - **Backend:** Spring Boot 3.x (Java 17/21), Spring Data JPA, PostgreSQL (production) / SQLite (local), Spring Security 6 + JWT.
  - **Mobile Client:** React Native (Expo SDK 58), TypeScript, Zustand + Axios + AsyncStorage. TanStack Query/Reanimated có dependency, không mặc định là state owner hoặc drag/drop đã triển khai.
  - **AI Engine:** Google Gemini qua Spring RestClient (JSON schema/parser), model cấu hình bằng `GEMINI_MODEL`. Spring AI/model cố định là lựa chọn ban đầu, không bắt buộc theo chủ dự án ngày 05/12/2026.

---

## Phạm vi sản phẩm đã chốt — 05/12/2026

[PRD 3.0](docs/prd/02_PRD.md) và [AC 3.0](docs/prd/03_USER_STORIES_AC.md) là baseline hiện tại theo quyết định chủ dự án. Giữ energy thủ công, ba tab/nút và luồng ghi việc → chia bước → tập trung → hoàn thành. Chronotype, kéo thả bốn cột, theme/badges, board rename/restore, nghỉ/lịch sử focus và Calendar push là ứng viên cân nhắc sau, không tự triển khai vì tài liệu lưu trữ từng gọi Must Have. WIP=1, ownership, dữ liệu và retry/idempotency vẫn bắt buộc; test mock không thay nghiệm thu máy thật. Đề xuất tính năng mới phải có nhu cầu và AC trước khi được thực hiện.

---

## 2. DEVELOPMENT PRINCIPLES & KARPATHY GUIDELINES

Every agent working on this codebase MUST adhere strictly to the following engineering axioms:

1. **Think Before Coding:** Fully inspect existing contracts, entities, and open documents before generating code. State architectural assumptions clearly.
2. **Surgical Edits Only:** Make minimal, focused edits. Touch ONLY the lines and files required for the requested feature or fix. Never reformat, reorder, or rewrite unrelated code.
3. **YAGNI (You Aren't Gonna Need It):** Avoid speculative abstractions, premature caching layers, or unnecessary helper hierarchies.
4. **KISS (Keep It Simple, Stupid):** Prefer simple, readable, idiomatic solutions over complex metaprogramming or obscure design patterns.
5. **DRY (Don't Repeat Yourself):** Consolidate shared business logic in service layers (Backend) and reusable hooks/components (Mobile).
6. **Verifiable Success Criteria:** Every task must define verifiable criteria before code changes (e.g., TypeScript compiler pass `tsc --noEmit` with 0 errors, backend compilation, schema validation).

---

## 3. CODING AGENT HARD RULES (RÀNG BUỘC BẤT BIẾN)

### 3.1. ADHD Cognitive Ergonomics (Frontend / Mobile)
* ⛔ **STRICT PROHIBITION: NEVER USE PANIC RED (`#FF0000`, `#EF4444`, `red`):**
  - Bright red triggers **Rejection Sensitive Dysphoria (RSD)** in ADHD minds, leading to anxiety and app abandonment.
  - Use Sand Amber `#FBBF24` for warnings and Soft Coral `#F87171` for high cognitive energy.
  - Never display alarmist text like *"OVERDUE / TRỄ HẠN!"*. Use gentle phrasing: *"Việc này đã qua ngày dự kiến — bạn có thể điều chỉnh lại khi sẵn sàng."*
* 🎨 **Calm Dark Scheme Invariant:** Canvas `#0F172A` (Slate-900), Card `#1E293B` (Slate-800), Border `#334155` (Slate-700), Accent Sky Blue `#38BDF8`.
* 🎯 **Single-Task Prominence & WIP Limit = 1:** The `DOING` column allows strictly **ONE** active task. If a second task is moved into `DOING`, apply spring physics rollback and a supportive toast notice.
* 🛡️ **Gentle Streak Protection:** Honor the **Streak Freeze Shield**, initialized with 1 credit and capped at 2 credits (`color.badge.freeze: #818CF8`) to forgive missed days.
* 👆 **Minimum Touch Target:** All interactive controls (buttons, checkboxes, chips) must be $\ge 44 \times 44\text{ pt}$ with $\ge 8\text{px}$ padding separation.

### 3.2. Clean Architecture & Security (Backend)
* 🏛️ **Inward Dependency Rule:** `Controller -> Service -> Repository -> Entity`.
  - Controllers only handle HTTP routing, DTO validation (`@Valid`), and response encapsulation (`ResponseEntity<ApiResponse<T>>`).
  - Business logic resides strictly in `@Service` classes with explicit `@Transactional`.
  - Never return JPA entities directly over the wire; always map to DTOs.
* 🛡️ **Centralized Error Masking:** All exceptions must pass through `@RestControllerAdvice` (`GlobalExceptionHandler`). Never expose internal SQL traces or stack traces to clients.
* ⏱️ **AI Timeout & Fallback (Edge Case 01 & 12):** Calls to Gemini must enforce a 5000ms total deadline, including any retry (approved by the project owner on 2026-12-05, superseding older 3000ms skill/rule examples). On timeout or failure, activate the Heuristic Fallback Engine with `"isFallback": true`.
* 🧩 **Micro-Step Constraints:** Subtasks generated by AI must be capped at $\le 20\text{ minutes}$, with step 1 strictly $< 5\text{ minutes}$.

---

## 4. GOAL-DRIVEN AUTONOMOUS PROTOCOL (`/goal`)

When the user initiates a request with `/goal`, the AI Agent operates in **autonomous multi-step execution mode**:

```mermaid
flowchart TD
    GoalPrompt["User inputs /goal <Target Feature>"] --> Plan["1. Analyze System Contracts & Draft Execution Plan"]
    Plan --> Backend["2. Implement Backend (Entity -> Repo -> Service -> Controller)"]
    Backend --> Frontend["3. Implement Frontend (Types -> API -> Zustand -> UI Screens)"]
    Frontend --> Verify["4. Verification Gate (tsc --noEmit, schema check)"]
    Verify --> Fix{Errors Found?}
    Fix -- Yes --> SelfHeal["Self-Healing: Surgically fix syntax/type error"]
    SelfHeal --> Verify
    Fix -- No --> Report["5. Final Delivery Report with Verification Evidence"]
```

### Protocol Guidelines for `/goal`:
1. Do not ask for confirmation on micro-steps; proceed autonomously through the full implementation pipeline.
2. Execute the verification command (e.g. `node ./node_modules/typescript/bin/tsc --noEmit` in `mobile/`) and self-correct any issues.
3. Present the final output with clickable file links, commit summary, and testing evidence.

---

## 5. SKILLS & RULES DIRECTORY CATALOG

Custom workspace procedures reside in `.agents/`:

| Path | Type | Purpose |
| :--- | :--- | :--- |
| [`.agents/rules/backend_clean_architecture.md`](.agents/rules/backend_clean_architecture.md) | Always-On Rule | Spring Boot 3 Clean Architecture, DTO validation, security & error formatting. |
| [`.agents/rules/adhd_cognitive_ux_rules.md`](.agents/rules/adhd_cognitive_ux_rules.md) | Always-On Rule | Calm dark scheme, prohibition of red alerts, WIP=1, WCAG 2.1 AA touch targets. |
| [`.agents/skills/ai-task-decomposer/SKILL.md`](.agents/skills/ai-task-decomposer/SKILL.md) | On-Demand Skill | Gemini 1.5 Flash task breakdown, <20m constraint, JSON schema & heuristic fallback. |
| [`.agents/skills/adhd-ui-evaluator/SKILL.md`](.agents/skills/adhd-ui-evaluator/SKILL.md) | On-Demand Skill | 4-step WCAG 2.1 AA audit, contrast checker, haptics latency & UI edge state testing. |
| [`.agents/skills/orbit-feature-builder/SKILL.md`](.agents/skills/orbit-feature-builder/SKILL.md) | On-Demand Skill | Autonomous end-to-end feature pipeline across Spring Boot and React Native. |
| [`.agents/skills/open-code-review/SKILL.md`](.agents/skills/open-code-review/SKILL.md) | On-Demand Skill | AI-powered code review on Git changes using Alibaba OCR CLI (`ocr review` / `ocr delegate`). |
| [`.agents/skills/code-review-skill/SKILL.md`](.agents/skills/code-review-skill/SKILL.md) | On-Demand Skill | Comprehensive multi-ecosystem PR code review guidelines, architecture, security & performance audits. |
| [`.agents/skills/ui-ux-pro-max/SKILL.md`](.agents/skills/ui-ux-pro-max/SKILL.md) | On-Demand Skill | UI/UX design intelligence database (80 styles, 192 product palettes, 74 typography pairings, 119 UX guidelines, 22 stacks including React Native). Run via `python .agents/skills/ui-ux-pro-max/scripts/search.py`. |

---

## 6. KEY DOCUMENTATION REFERENCES

Before starting work, reference the following specifications:
- 📖 [Code Standards Guide](docs/code-standards.md) — Feature layouts & component structure.
- 🗺️ [Codebase Summary](docs/codebase-summary.md) — System identity, state owners, and endpoint map.
- 📋 [Product Requirements Document (PRD)](docs/prd/02_PRD.md) — 12 edge cases & domain model specs.
- 🏗️ [System Architecture](docs/architecture/01_SYSTEM_ARCHITECTURE.md) — Layered diagrams & database ERD.
- 🎨 [UI Wireframes & Prototype](docs/design/02_WIREFRAMES_AND_PROTOTYPE.md) — Design tokens & 8-screen wireframes.
