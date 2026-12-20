<div align="center">

# ESHOP Shopping

### 面向买家、商家与平台运营的三端智能电商工作台

<p>商品交易 · 店铺经营 · 平台治理 · 逛逛 AI 客服与决策助手</p>

[![项目验证](https://github.com/chou109/shopping/actions/workflows/verify.yml/badge.svg)](https://github.com/chou109/shopping/actions/workflows/verify.yml)
[![Vue 3](https://img.shields.io/badge/Vue-3-42b883?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.5-6db33f?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479a1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](service/LICENSE)

[项目官网](https://chou109.github.io/shopping/) · [功能概览](#功能概览) · [AI 能力](#逛逛-ai) · [快速开始](#快速开始) · [配置](#配置) · [测试与验收](#测试与验收) · [开发](#开发) · [安全边界](#安全边界) · [路线图](#路线图)

**文档语言** · 简体中文 · [English](README.en.md)

</div>

---

## 项目简介

ESHOP Shopping 是一个三端并行的 B2C 商城系统。

- **买家端**承载搜索、详情、收藏、购物车、余额支付、订单履约、评价、售后和在线客服。
- **商家端**承载店铺商品、分类、价格、库存、补货、发货、售后和店铺客服。
- **平台端**承载用户、商家、商品大类、经营数据、账号、日志、退款治理、平台人工客服和 AI 客服。

逛逛通过 OpenAI 兼容上游接入。业务代码将模型调用限制在明确资料范围内，采用预览、校验、人工确认和安全降级，避免模型直接执行交易或客服动作。

> 项目仅用于已授权的开发、测试和业务系统集成。接入上游模型时请遵守服务条款及适用法规。

## 官网与语言版本

项目官网采用与商城一致的 ESHOP 视觉系统，展示三端工作区、交易闭环、四个逛逛 AI 入口和技术架构。右上角 `EN / 中文` 可切换官网语言，主题按钮可切换明暗模式。官网是静态展示页，不承载业务登录和真实交易。

| 语言 | 文档 |
| --- | --- |
| 简体中文 | 当前页面 |
| English | [README.en.md](README.en.md) |

## 功能概览

| 工作区 | 核心能力 |
| --- | --- |
| 买家端 | 搜索、店铺浏览、收藏、购物车、余额充值、支付、订单、退款、收货、评价、客服、逛逛对话 |
| 商家端 | 店铺商品与分类、价格库存、补货、发货、售后、店铺客服、AI 商品文案 |
| 平台端 | 用户与商家治理、商品分类、订单退款、经营看板、日志、平台人工客服、AI 解读 |
| 交易闭环 | 浏览 → 收藏 → 加购 → 充值 → 购买 → 扣库存 → 补货 → 发货 → 收货 → 售后 → 评价 |
| 工程能力 | Spring Boot 多模块、Vue 3 多入口、MyBatis、Redis、JWT、WebSocket、OpenAPI、限流、幂等和隔离验收 |

## 逛逛 AI

| 场景 | 入口 | 模型资料 | 安全策略 |
| --- | --- | --- | --- |
| 商品对比 | 商品列表、详情、推荐卡 | 2～3 件公开商品、预算、侧重点 | 实时复核库存与价格，预算不满足时不调用模型 |
| 商家文案 | 商家商品编辑 | 商品名、已有卖点、规格和补充说明 | 数字与事实校验，逐项采用或撤回，不自动保存 |
| 店铺客服 | 商家客服会话 | 当前会话最近文字，脱敏后预览 | 只允许本店会话，回复需人工填入和发送 |
| 平台客服 | 平台受理会话 | 当前受理人可见的会话片段 | 校验受理人和 requestId，禁止越权和自动发送 |
| 经营解读 | 平台经营看板 | 两期销售、订单、成交、退款的变化方向 | 金额、订单号和个人信息不发送给模型，模型不可用时保留报表 |

### AI 技术设计

- OpenAI 兼容流式 Chat Completions，支持 JLT 等上游。
- 商品问答使用受限工具调用、调用 ID 去重、工具轮数上限和协议校验。
- 知识检索支持 BM25、FAQ、商品资料和可选向量混合排序。
- 业务助手使用独立事实对象，不读取无关历史，不开放业务工具。
- 生成结果经过长度、敏感信息、数字幻觉、承诺措辞和格式校验。
- 超时、鉴权失败、协议异常或内容不合规时降级到人工流程或数据库结果。
- AI 指标记录请求量、检索命中、工具成功率、转人工率、延迟、Token 和估算成本，不保存问题正文和用户身份。

详细说明见 [AI_ASSISTANT.md](service/AI_ASSISTANT.md)。

## 系统架构

~~~mermaid
flowchart LR
  Buyer[买家端 Vue 3] --> API[Spring Boot API]
  Merchant[商家端 Vue 3] --> API
  Admin[平台端 Vue 3] --> API
  API --> MySQL[(MySQL)]
  API --> Redis[(Redis)]
  API --> Gogo[逛逛 AI Gateway]
  API <--> WS[AI WebSocket]
~~~

### 目录

~~~text
shopping/
├── service/     Spring Boot 多模块后端、SQL、AI 助手
├── user/        买家端与商家端 Vue 3 应用
├── admin/       平台管理端 Vue 3 应用
├── ui/          三端共享交互组件
├── scripts/     项目验证和工程检查脚本
└── docs/        影响面、部署和验收记录
~~~

## 快速开始

### 环境要求

| 组件 | 版本 |
| --- | --- |
| Node.js | 20+，CI 使用 24.21.0 |
| pnpm | 12.3.4 |
| JDK | 17 |
| Maven | 3.8+ |
| MySQL | 8.0+ |
| Redis | 6+ |

### 本地开发

~~~bash
git clone https://github.com/chou109/shopping.git
cd shopping
cd user
pnpm install --frozen-lockfile
pnpm dev
~~~

另开终端启动平台端和后端：

~~~bash
cd admin
pnpm install --frozen-lockfile
pnpm dev
cd service
mvn -pl Neuedu-admin -am spring-boot:run
~~~

买家端和商家端通过 Vite mode 区分：

~~~bash
pnpm dev
pnpm dev:merchant
pnpm dev:auth
~~~

## 配置

### 逛逛上游

本地开发配置放在仓库外，不要提交 Key：

C:/Users/<用户名>/.config/shopping/gogo.properties

~~~properties
ai.gogo.base-url=https://jlt-llm.smabbit.com/v1
ai.gogo.model=deepseek/deepseek-flash
ai.gogo.api-key=<手动填写>
~~~

修改配置后必须重启后端。生产环境建议使用环境变量或密钥管理系统，并限制配置文件权限。

### 数据库

首次升级按 AI_ASSISTANT.md 和 docs/production-deployment.md 执行幂等 SQL。正式升级前备份数据库，验收环境和生产库必须分离。

## 测试与验收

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

GitHub Actions 会执行 Node、pnpm、JDK、后端测试、前端测试和四个入口构建。

验收记录见 docs/three-workspace-acceptance.md，覆盖交易闭环、三套客服、AI 事实校验、越权拒绝、模型降级和多视口生产包检查。

## 开发

| 模块 | 责任 |
| --- | --- |
| service/Neuedu-admin | API、鉴权、业务编排、AI 入口 |
| service/Neuedu-system | 系统管理和持久化 |
| service/Neuedu-framework | 安全、配置、日志和基础设施 |
| user/src | 买家端、商家端和登录入口 |
| admin/src | 平台端、经营看板和客服 |
| ui | 三端共享交互组件 |
| docs | 影响面、部署和验收文档 |

提交前运行：

~~~bash
git diff --check
scripts/verify-project.sh
~~~

## 安全边界

- Key、密码、JWT、地址、电话和原始聊天内容不得提交到 Git。
- AI 只接收当前功能需要的最小资料，客服建议必须人工确认后发送。
- 平台客服校验当前受理人和 requestId。
- 经营解读只接收变化方向，订单明细由平台端单独查询。
- 充值、扣款、物流和测试库使用隔离环境模拟。
- 生产升级前备份数据库，并先执行回滚演练。

## 路线图

1. **结构化输出协议**：为商品文案、客服草稿和经营建议引入 JSON Schema、版本号和可回放校验。
2. **模型路由与熔断**：按任务选择快速模型和高质量模型，增加超时预算、退避和供应商健康评分。
3. **可观测 AI**：以 requestId 关联 Prompt 版本、检索片段、工具调用、延迟、Token 和人工修改差异。
4. **评测门禁**：建立商品事实一致性、客服安全、引用准确率和经营建议可执行性的固定语料集。
5. **隐私增强检索**：向量索引分租户、加密敏感字段，并设置客服会话保留周期。
6. **人工反馈闭环**：采集采用、撤回、编辑和转人工事件，用于离线评测和提示词回归。

## 相关文档

- 三端改造影响面计划：docs/three-workspace-impact-plan.md
- AI 改造影响面计划：docs/ai-assistant-impact-plan.md
- 前端重构影响面计划：docs/frontend-refactor-impact-plan.md
- 部署说明：docs/production-deployment.md
- AI 客服配置与边界：service/AI_ASSISTANT.md

## 许可证

项目后端模块许可证见 service/LICENSE。第三方依赖按各自许可证使用。

<div align="center">由 ESHOP Shopping 团队维护 · 让交易流程更可靠，让 AI 建议更可核验</div>
