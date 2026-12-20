<div align="center">

# ESHOP Shopping

### A three-workspace intelligent commerce system for buyers, merchants, and platform operations

<p>Commerce · Store operations · Platform governance · Gogo AI support and decision assistance</p>

[![Verification](https://github.com/chou109/shopping/actions/workflows/verify.yml/badge.svg)](https://github.com/chou109/shopping/actions/workflows/verify.yml)
[![Vue 3](https://img.shields.io/badge/Vue-3-42b883?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.5-6db33f?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479a1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](service/LICENSE)

[Project website](https://chou109.github.io/shopping/) · [Capabilities](#capabilities) · [Gogo AI](#gogo-ai) · [Quick start](#quick-start) · [Configuration](#configuration) · [Validation](#validation) · [Development](#development) · [Security](#security) · [Roadmap](#roadmap)

**Documentation language** · [简体中文](README.md) · English

</div>

---

## Overview

ESHOP Shopping is a B2C commerce platform built around three parallel workspaces.

- **Buyer workspace** provides search, product detail, favorites, cart, balance top-up, payment, fulfillment, reviews, after-sales, and online support.
- **Merchant workspace** manages a merchant's own products, categories, prices, inventory, restocking, shipping, after-sales, and store support.
- **Platform workspace** governs users, merchants, product categories, activity, accounts, logs, refunds, platform support, and AI-assisted operations.

Gogo AI connects through an OpenAI-compatible upstream. Each business entry point has a minimal fact scope, output validation, a human confirmation step, and a safe fallback. Models never execute a purchase, refund, shipment, or support reply directly.

> Use this project only for authorized development, testing, and business integration. Follow the upstream model provider's terms and applicable regulations.

## Project website and language support

The [project website](https://chou109.github.io/shopping/) follows the orange ESHOP storefront visual system. It presents the three workspaces, the transaction loop, four Gogo AI entry points, and the technical architecture. The `EN / 中文` control in the header switches the website copy. The website is a static showcase and does not handle business login or real payments.

## Capabilities

| Workspace | Capabilities |
| --- | --- |
| Buyer | Search, store browsing, favorites, cart, balance top-up, payment, orders, refunds, receipt confirmation, reviews, support, and Gogo chat |
| Merchant | Product and category management, price and inventory control, restocking, fulfillment, after-sales, store support, and AI product copy |
| Platform | User and merchant governance, catalog categories, refund review, business dashboard, logs, platform human support, and AI insight |
| Transaction loop | Discover → favorite → add to cart → top up → purchase → deduct stock → restock → ship → receive → after-sales → review |
| Engineering | Spring Boot modules, Vue 3 entries, MyBatis, Redis, JWT, WebSocket, OpenAPI, rate limiting, idempotency, and isolated acceptance tests |

## Gogo AI

| Scenario | Entry point | Fact scope | Guardrail |
| --- | --- | --- | --- |
| Product comparison | Product list, detail, and recommendation cards | 2–3 public products, budget, priorities | Recheck live stock and price. Skip the model when the budget cannot work |
| Merchant copy | Merchant product editor | Product name, existing selling points, specifications, and notes | Validate numbers and facts. Adopt or withdraw each field separately |
| Store support | Merchant support session | Recent text from the current session after masking | Scope to the merchant's store. A human inserts and sends the reply |
| Platform support | Platform-owned support session | The current assignee's visible conversation slice | Check assignee and `requestId`. Reject cross-session access and auto-send |
| Business insight | Platform business dashboard | Direction of change across sales, orders, paid orders, and refunds | Keep amounts, order details, and personal data in the platform |

### AI design

- OpenAI-compatible streaming Chat Completions for JLT and other compatible upstreams.
- Restricted tool calling for product Q&A with call IDs, a tool-round limit, and protocol checks.
- BM25, FAQ, product facts, and optional vector retrieval for knowledge-assisted answers.
- Independent fact objects for business assistants. Unrelated history and business tools stay out of scope.
- Validation for length, sensitive data, numeric hallucinations, promises, and output format.
- Fallback to a human workflow or database facts when the upstream times out, rejects authentication, violates protocol, or returns unsafe content.
- AI metrics for request count, retrieval hits, tool success, handoff rate, latency, tokens, and estimated cost. Prompts and user identity are not stored in the metric record.

See [service/AI_ASSISTANT.md](service/AI_ASSISTANT.md) for the detailed design and configuration boundary.

## Architecture

~~~mermaid
flowchart LR
  Buyer[Buyer Vue 3] --> API[Spring Boot API]
  Merchant[Merchant Vue 3] --> API
  Admin[Platform Vue 3] --> API
  API --> MySQL[(MySQL)]
  API --> Redis[(Redis)]
  API --> Gogo[Gogo AI Gateway]
  API <--> WS[AI WebSocket]
~~~

### Repository layout

~~~text
shopping/
├── service/     Spring Boot modules, SQL, and AI assistants
├── user/        Buyer, merchant, and authentication Vue entries
├── admin/       Platform console Vue entry
├── ui/          Shared workspace interaction components
├── scripts/     Verification and engineering checks
└── docs/        Impact plans, deployment, and acceptance records
~~~

## Quick start

### Requirements

| Component | Version |
| --- | --- |
| Node.js | 20+, CI uses 24.21.0 |
| pnpm | 12.3.4 |
| JDK | 17 |
| Maven | 3.8+ |
| MySQL | 8.0+ |
| Redis | 6+ |

### Local development

~~~bash
git clone https://github.com/chou109/shopping.git
cd shopping
cd user
pnpm install --frozen-lockfile
pnpm dev
~~~

In another terminal, start the platform entry and backend:

~~~bash
cd admin
pnpm install --frozen-lockfile
pnpm dev
cd service
mvn -pl Neuedu-admin -am spring-boot:run
~~~

The buyer and merchant entries use Vite modes:

~~~bash
pnpm dev
pnpm dev:merchant
pnpm dev:auth
~~~

## Configuration

### Gogo upstream

Keep local configuration outside the repository and never commit a key:

`C:/Users/<username>/.config/shopping/gogo.properties`

~~~properties
ai.gogo.base-url=https://jlt-llm.smabbit.com/v1
ai.gogo.model=deepseek/deepseek-flash
ai.gogo.api-key=<fill manually>
~~~

Restart the backend after changing the file. Production deployments should use environment variables or a secret manager with restricted file permissions.

### Database

Back up the database before an upgrade. Run the idempotent SQL described by [AI_ASSISTANT.md](service/AI_ASSISTANT.md) and [production-deployment.md](docs/production-deployment.md) against an isolated acceptance database before production.

## Validation

~~~bash
scripts/verify-project.sh
cd user
pnpm test
pnpm build:prod
pnpm build:merchant
pnpm build:auth
cd ../admin
pnpm test
pnpm build:prod
~~~

GitHub Actions runs the Node, pnpm, JDK, backend test, frontend test, and four-entry build checks.

The acceptance record at [docs/three-workspace-acceptance.md](docs/three-workspace-acceptance.md) covers the transaction loop, three support systems, AI fact validation, authorization rejection, model fallback, and multi-viewport production builds.

## Development

| Module | Responsibility |
| --- | --- |
| `service/Neuedu-admin` | API, authentication, orchestration, and AI entry points |
| `service/Neuedu-system` | System management and persistence |
| `service/Neuedu-framework` | Security, configuration, logs, and infrastructure |
| `user/src` | Buyer, merchant, and authentication entries |
| `admin/src` | Platform console, business dashboard, and support |
| `ui` | Shared workspace components |
| `docs` | Impact, deployment, and acceptance documentation |

Before committing:

~~~bash
git diff --check
scripts/verify-project.sh
~~~

## Security

- Never commit keys, passwords, JWTs, addresses, phone numbers, or raw conversation content.
- Send only the minimum facts needed by the current AI feature. Human confirmation is required before a support draft is sent.
- Platform support checks the current assignee and `requestId`.
- Business insight receives direction-only metrics. The platform retrieves order details separately.
- Top-up, deduction, logistics, and acceptance accounts run in an isolated test environment.
- Back up production data and rehearse rollback before an upgrade.

## Roadmap

1. Add versioned JSON Schema and replayable validation for merchant copy, support drafts, and business advice.
2. Add model routing, circuit breaking, backoff, and provider health scoring.
3. Link prompt versions, retrieval snippets, tool calls, latency, tokens, and human edits through a privacy-safe request trace.
4. Add fixed evaluation corpora for product fact consistency, support safety, citation accuracy, and executable business advice.
5. Isolate vector indexes by tenant, encrypt sensitive fields, and enforce support retention periods.
6. Close the human feedback loop with adoption, withdrawal, editing, and handoff events for offline evaluation.

## License

Backend module licensing is defined in [service/LICENSE](service/LICENSE). Third-party dependencies remain under their respective licenses.

<div align="center">Maintained by the ESHOP Shopping team · Make transactions reliable and AI suggestions verifiable</div>
