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

知识检索默认使用本地 BM25 与问法归一化。需要启用语义向量检索时，可另行配置 OpenAI 兼容的 Embeddings 服务：

- `AI_EMBEDDING_API_KEY`、`AI_EMBEDDING_BASE_URL`、`AI_EMBEDDING_MODEL`：三项均配置后启用；`BASE_URL` 填 API 根地址，客户端会请求 `/embeddings`。
- `AI_EMBEDDING_MINIMUM_SIMILARITY`：语义召回阈值，默认 `0.52`，范围建议 `0.4` 到 `0.8`，按所用向量模型评估集调整。
- `AI_EMBEDDING_CONNECT_TIMEOUT_MS`、`AI_EMBEDDING_READ_TIMEOUT_MS`：向量服务超时配置。

语义向量按模型和知识内容摘要缓存在后端进程内（最多 512 条）；执行 `ai_knowledge.sql` 后，FAQ、商品和长文档切片向量也会持久复用，模型标识变化或内容更新会生成新缓存。长文档正文最多 30,000 字，检索时按段落切为不超过 1,200 字的片段。后端先对本次候选文档的所有片段计算 BM25 等词项分数，再取排名靠前的最多 100 个片段参与语义混排。用户问题向量只在进程内缓存，不会写数据库。向量服务未配置、超时或返回异常时，助手自动退回 BM25 检索。当前对话问题和启用知识候选会发送到你配置的 Embeddings 服务；请只配置你允许处理这些内容的服务。

登录用户的逛逛对话可持久化并在重新打开聊天页后恢复。首次启用前执行 `service/ai_chat_history.sql` 创建独立会话与质量指标表；升级旧指标表也可重跑该幂等脚本，补充转人工统计列。未执行时聊天仍可工作，但历史只保留在当前 WebSocket 连接中，指标页回退显示本进程数据。匿名会话不写入数据库。聊天页“清空”会删除当前登录用户当前会话的消息和会话记录；登录会话默认保留 30 天，可通过 `AI_CHAT_HISTORY_RETENTION_DAYS` 配置，过期数据在后续会话请求时清理。管理员指标页汇总近 30 天请求量、检索命中、工具成功率、转人工率、响应时间、Token 用量与估算费用；模型发起但被协议校验拦下的无效、重复或超限工具请求会计为失败。指标事件不保存问题文本或用户身份，默认保留 90 天，可通过 `AI_METRICS_RETENTION_DAYS` 配置。

每次模型请求最多使用最近 12 条有效历史消息；后端只接受 `user`/`assistant` 纯文本角色，并将单条历史限制在 4,000 字符。存储或调用链路出现额外角色和工具字段时会丢弃，不能通过恢复历史伪造系统指令或模型工具调用。

首次启用知识库前，在当前购物应用数据库执行 [`ai_knowledge.sql`](ai_knowledge.sql)。脚本会创建 FAQ 表、幂等补齐启停/来源/版本/更新时间字段、插入缺失的基础配送/售后条目，并幂等增加管理员知识库菜单与权限，不会覆盖已有答案。管理员可在后台“逛逛知识库”维护 FAQ、商城政策和商品说明，设置商品范围、优先级并启停条目；停用条目不会进入模型检索，编辑或切换状态会递增条目版本。接口通过 `/system/ai/knowledge/list`、`POST/PUT/DELETE /system/ai/knowledge` 提供读写，`PUT /system/ai/knowledge/{id}/status?enabled=0|1` 用于启停，通过 `/system/ai/knowledge/metrics` 查看近 30 天持久指标（未初始化指标表时回退本进程累计值）。接口需要 `system:ai:knowledge:list` / `system:ai:knowledge:edit` 权限或管理员角色。

初始检索使用启用的 FAQ、长文档与在售商品简介。模型可用 `search_knowledge` 改写追问，最多补充检索两次。查询范围由服务端使用当前商品上下文确定，包括通用资料和该商品的资料。每次检索最多返回 5 条候选，补充来源按来源类型、记录 ID 和片段合并去重，一并显示在对话的参考资料中。

`search_products` 搜索在售商品，`get_product_offer` 查询实时价格与库存，只接受本次问答中后端已返回的在售商品 ID，并在执行时重新检查在售状态。商品简介进入知识检索，实时价格与库存经数据库工具返回。`get_my_order_status` 仅对已登录消费者开放，使用经签名和 Redis 会话校验的身份，拒绝模型提交的用户 ID 或订单号，仅返回脱敏订单尾号和状态。退款、取消和下单沿用商城现有页面流程。

每次模型响应的工具调用都必须包含非空且不重复的调用 ID、`function` 类型和工具名，ID 最长 128 字符，参数最长 2,048 字符且必须是 JSON 对象。每次问答允许最多三轮工具执行，合计最多 8 次调用，单次模型响应最多 5 次。后端按规范化参数拒绝重复调用，并在收到流结束标记后才执行工具。流中断、协议校验失败或超过总上限时提供人工客服入口。

系统提示 `gogo-system-v2` 由 `GogoPromptFactory` 生成，约定工具选择、依据不足时的处理和来源引用。系统提示转义知识资料中的结构标记并限制单条长度，用户消息和知识资料均按不可信内容处理。工具结果与对应调用 ID 回传后继续生成答案，跨轮会话使用普通文本历史。如果所选模型要求在工具调用中回传思考内容，且供应商支持 `thinking` 扩展，可设置 `ai.gogo.disable-thinking=true` 或 `GOGO_DISABLE_THINKING=true` 关闭思考模式。

没有配置 API Key 时只验证离线逻辑，不能视为真实模型链路已联通。登录用户的历史和质量指标持久化要求先执行 `service/ai_chat_history.sql`；匿名会话不持久化。
