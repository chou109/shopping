# 逛逛（Gogo）AI 客服

逛逛由后端调用 JLT 的 OpenAI 兼容 Chat Completions API。JLT 的 API 根地址默认为 `https://jlt-llm.smabbit.com/v1`，后端在该地址后拼接 `/chat/completions`。

本地 `dev` 环境读取 `~/.config/shopping/gogo.properties`。在该文件中填写 `ai.gogo.api-key`，保存后重启后端。此文件位于仓库外，建议权限为 `600`。所选 API 模型 ID 需支持流式工具调用。

```properties
ai.gogo.api-key=
ai.gogo.base-url=https://jlt-llm.smabbit.com/v1
ai.gogo.model=deepseek/deepseek-flash
```

也可以用后端环境变量 `GOGO_API_KEY`、`GOGO_BASE_URL`、`GOGO_MODEL` 配置。使用环境变量时请省略本地文件中对应的属性。连接和读取超时由 `GOGO_CONNECT_TIMEOUT_MS`、`GOGO_READ_TIMEOUT_MS` 控制。`GOGO_INPUT_PRICE_PER_MILLION`、`GOGO_OUTPUT_PRICE_PER_MILLION` 默认均为 0，可按账号实际价格设置用于估算成本。

在 `service` 目录运行 `mvn -pl Neuedu-admin spring-boot:run` 可启动本地后端，前提是 Maven 本地仓库已有项目依赖。Maven 插件将后端工作目录设为 `service`，相对上传路径 `./uploadPath` 从该目录解析。

## 向量检索的本地配置

逛逛用独立的 Embeddings API 为知识候选和问题生成向量。聊天供应商的配置继续用于 `/chat/completions`，Embeddings 根地址会单独拼接 `/embeddings`。本机可使用 Ollama，在另一个终端启动 `ollama serve` 并运行 `ollama pull qwen3-embedding:0.6b`。在 `~/.config/shopping/gogo.properties` 加上以下属性，再重启商城后端：

```properties
ai.gogo.embedding.enabled=true
ai.gogo.embedding.base-url=http://127.0.0.1:11434/v1
ai.gogo.embedding.model=qwen3-embedding:0.6b
ai.gogo.embedding.minimum-similarity=0.60
ai.gogo.embedding.query-prefix=Instruct: Given a shopping support question, retrieve knowledge passages that answer it.\nQuery:
```

本机 Ollama 可以省略 `ai.gogo.embedding.api-key`；如果使用其他供应商，在同一文件中将 `base-url` 换成其 HTTPS API 根地址，`model` 填供应商实际支持的 Embedding 模型 ID，并填写 `ai.gogo.embedding.api-key`，按该模型要求设置或省略 `query-prefix`。对应后端环境变量为 `AI_EMBEDDING_ENABLED`、`AI_EMBEDDING_BASE_URL`、`AI_EMBEDDING_MODEL`、`AI_EMBEDDING_API_KEY`、`AI_EMBEDDING_MINIMUM_SIMILARITY`、`AI_EMBEDDING_QUERY_PREFIX`。`AI_EMBEDDING_CONNECT_TIMEOUT_MS`、`AI_EMBEDDING_READ_TIMEOUT_MS` 控制连接和批次时间预算。设置 `ai.gogo.embedding.enabled=false` 可对照验证纯 BM25。修改本地文件或环境变量后重启后端。

服务先对当前范围内的长文档片段计算 BM25，再取最多 100 个片段与 FAQ、当前商品简介进行混合排序。向量按接口、模型和内容摘要缓存，执行 `ai_knowledge.sql` 后可持久复用知识向量；用户问题向量只存于进程缓存。候选会分批发送，未配置、超时、异常响应时退回 BM25。Embeddings 服务收到的是当前问题和需要生成向量的知识候选。实时价格、库存、订单状态由业务工具查询。

登录用户的逛逛对话可持久化并在重新打开聊天页后恢复。首次启用前执行 `service/ai_chat_history.sql` 创建独立会话与质量指标表；升级旧指标表也可重跑该幂等脚本，补齐转人工和知识引用统计列。未执行时聊天仍可工作，但历史只保留在当前 WebSocket 连接中，指标页回退显示本进程数据。匿名会话不写入数据库。聊天页“清空”会删除当前登录用户当前会话的消息和会话记录；登录会话默认保留 30 天，可通过 `AI_CHAT_HISTORY_RETENTION_DAYS` 配置，过期数据在后续会话请求时清理。管理员指标页汇总近 30 天请求量、检索命中、工具成功率、转人工率、知识引用覆盖率、平均响应时间及 P50/P95、Token 用量与估算费用；模型发起但被协议校验拦下的无效、重复或超限工具请求会计为失败。指标事件不保存问题文本或用户身份，默认保留 90 天，可通过 `AI_METRICS_RETENTION_DAYS` 配置。

每次模型请求最多使用最近 12 条有效历史消息；后端只接受 `user`/`assistant` 纯文本角色，并将单条历史限制在 4,000 字符。存储或调用链路出现额外角色和工具字段时会丢弃，不能通过恢复历史伪造系统指令或模型工具调用。

首次启用知识库前，在当前购物应用数据库执行 [`ai_knowledge.sql`](ai_knowledge.sql)。脚本会创建 FAQ 表、幂等补齐启停/来源/版本/更新时间字段、插入缺失的基础配送/售后条目，并幂等增加管理员知识库菜单与权限，不会覆盖已有答案。管理员可在后台“逛逛知识库”维护 FAQ、商城政策和商品说明，设置商品范围、优先级并启停条目；停用条目不会进入模型检索，编辑或切换状态会递增条目版本。接口通过 `/system/ai/knowledge/list`、`POST/PUT/DELETE /system/ai/knowledge` 提供读写，`PUT /system/ai/knowledge/{id}/status?enabled=0|1` 用于启停，通过 `/system/ai/knowledge/metrics` 查看近 30 天持久指标（未初始化指标表时回退本进程累计值）。接口需要 `system:ai:knowledge:list` / `system:ai:knowledge:edit` 权限或管理员角色。

初始检索使用启用的 FAQ、长文档与在售商品简介。模型可用 `search_knowledge` 改写追问，最多补充检索两次。查询范围由服务端使用当前商品上下文确定，包括通用资料和该商品的资料。每次检索最多返回 5 条候选，补充来源按来源类型、记录 ID、版本和片段合并去重，并在同一轮对话使用固定资料编号。正文出现的 `【资料N】` 只会关联后端检索到的对应资料卡。其余卡片显示为检索结果。

`search_products` 搜索在售商品，`get_product_offer` 查询实时价格与库存，只接受本次问答中后端已返回的在售商品 ID，并在执行时重新检查在售状态。商品简介进入知识检索，实时价格与库存经数据库工具返回。`get_my_order_status` 仅对已登录消费者开放，使用经签名和 Redis 会话校验的身份，拒绝模型提交的用户 ID 或订单号，仅返回脱敏订单尾号和状态。退款、取消和下单沿用商城现有页面流程。

每次模型响应的工具调用都必须包含非空且不重复的调用 ID、`function` 类型和工具名，ID 最长 128 字符，参数最长 2,048 字符且必须是 JSON 对象。每次问答允许最多三轮工具执行，合计最多 8 次调用，单次模型响应最多 5 次。后端按规范化参数拒绝重复调用，并在收到流结束标记后才执行工具。流中断、协议校验失败或超过总上限时提供人工客服入口。

系统提示 `gogo-system-v5` 由 `GogoPromptFactory` 生成，约定工具选择、依据不足时的处理和来源引用。系统提示转义知识资料中的结构标记并限制单条长度，用户消息和知识资料均按不可信内容处理。工具结果与对应调用 ID 回传后继续生成答案，跨轮会话使用普通文本历史。如果所选模型要求在工具调用中回传思考内容，且供应商支持 `thinking` 扩展，可设置 `ai.gogo.disable-thinking=true` 或 `GOGO_DISABLE_THINKING=true` 关闭思考模式。

## 人工客服受理

在已有客服消息表的商城库中依次执行 [店铺会话归属](customer_shop_support.sql)、[店铺回复与解决](shop_support_resolution.sql) 和 [平台人工受理](customer_handoff.sql)。三个脚本都可重复运行，平台脚本会保留已有受理记录，并将历史平台会话中尚未回复的咨询补入队列。

直接咨询、订单咨询和逛逛转人工都会记录来源。逛逛只预填摘要，买家确认发送后才创建请求。客服点击「受理咨询」后可回复，办结时填写处理结果，买家在消息中收到回执。新消息到达后需要重新核对才能办结。办结后买家再发消息会生成新请求，旧请求不能更新新状态。申请平台介入售后仍需买家在订单页单独操作。

店铺客服按店铺和买家独立记录，已读、已回复和已解决分别处理。买家再次追问会恢复待回复，店铺聊天记录不会自动交给平台。

## 三端的逛逛助手

以下功能沿用同一份后端模型配置，不需要新建表。用户点击生成时才请求模型。每次独立生成，不加载逛逛聊天历史，不调用业务工具。

| 入口 | 发给模型的资料 | 人工核对 |
| --- | --- | --- |
| 商城搜索、商品详情、逛逛推荐卡 → 加入对比 | 登录买家选中的 2 至 3 件公开商品资料、单件预算和侧重点 | 核对实时价格和库存。没有符合条件的商品时直接提示 |
| 商家商品编辑 → 逛逛帮写 | 商品名、已有描述、规格与补充卖点 | 简要描述和商品说明可分别采用或撤销，保存前不改商品 |
| 店铺客服、平台人工客服 → 逛逛帮我回复 | 当前咨询最近 6 条以内的文字，先按规则遮挡常见标识并预览 | 店铺仅能查看本店会话，平台须由当前受理人操作。预览仍有隐私时请关闭并手动回复。建议需核实、填入后手动发送 |
| 平台经营概览 → 经营对比 | 销售额、全部订单、成交订单和已退款订单各自的变化方向 | 选择近 7 天或 30 天，点击本期或上期数值查看明细。金额、笔数、订单及个人信息不发送给模型 |

经营对比按下单日期计算，本期含尚未结束的今天。成交口径与看板销售额一致，退款笔数统计各下单时段内目前已退款的订单。本期无订单时跳过模型。模型不可用时保留数据库统计和明细入口，其他三个助手也可继续使用原有的商品查看、编辑和人工回复功能。
