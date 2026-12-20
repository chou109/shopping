const body = document.body
const themeButton = document.querySelector('[data-theme-toggle]')
const langButton = document.querySelector('[data-lang-toggle]')
const savedTheme = localStorage.getItem('eshop-theme')
if (savedTheme === 'night') body.classList.add('theme-night')
themeButton?.addEventListener('click', () => {
  body.classList.toggle('theme-night')
  localStorage.setItem('eshop-theme', body.classList.contains('theme-night') ? 'night' : 'light')
})

const translations = {
  zh: {
    '.main-nav a:nth-child(1)': '三端工作区', '.main-nav a:nth-child(2)': '逛逛 AI', '.main-nav a:nth-child(3)': '交易闭环', '.main-nav a:nth-child(4)': '技术架构',
    '.hero .kicker': '<span class="pulse"></span> THREE WORKSPACES / ONE OPERATING SYSTEM',
    '.hero h1': '让每一笔交易，<br><strong>拥有可见的下一步。</strong>',
    '.hero-lede': 'ESHOP 把买家体验、商家履约和平台治理放进同一条可观测链路。逛逛 AI 负责理解，业务系统负责核验，人始终保留最后确认权。',
    '.hero-actions .btn-primary': '探索系统 <span>↓</span>', '.hero-actions .btn-quiet': '查看源码 <span>↗</span>',
    '.core-card p': '交易 · 履约 · 智能', '.float-buy b': '买家端', '.float-buy small': 'Discovery', '.float-merchant b': '商家端', '.float-merchant small': 'Fulfillment', '.float-admin b': '平台端', '.float-admin small': 'Governance',
    '.section-intro .kicker': '01 / WORKSPACES', '.section-intro h2': '三种视角，<br><em>一套业务事实。</em>', '.section-intro > p:last-child': '不同角色看到不同工作台，库存、订单、客服和售后在同一条业务链上保持一致。',
    '.workspace-tab:nth-child(1)': '<span>01</span>买家端', '.workspace-tab:nth-child(2)': '<span>02</span>商家端', '.workspace-tab:nth-child(3)': '<span>03</span>平台端',
    '[data-workspace-content="buyer"] .kicker': 'STOREFRONT / DISCOVERY', '[data-workspace-content="buyer"] h3': '让用户更快找到<br>值得购买的东西。', '[data-workspace-content="buyer"] > .workspace-copy > p:not(.kicker)': '搜索、收藏、购物车、余额支付、订单履约和售后被串成连续体验。商品对比和逛逛推荐在购买前提供可核验的决策辅助。',
    '[data-workspace-content="merchant"] .kicker': 'MERCHANT / FULFILLMENT', '[data-workspace-content="merchant"] h3': '把店铺经营，<br>变成可执行的节奏。', '[data-workspace-content="merchant"] > .workspace-copy > p:not(.kicker)': '商家只处理自己店铺的商品、库存、订单和售后。AI 文案逐项采用，补货、发货与客服建议都保留人工确认。',
    '[data-workspace-content="admin"] .kicker': 'PLATFORM / GOVERNANCE', '[data-workspace-content="admin"] h3': '用一张看板，<br>看见整个交易网络。', '[data-workspace-content="admin"] > .workspace-copy > p:not(.kicker)': '平台掌握用户、商家、商品大类、热度、账号、日志和售后治理。经营对比按两个等长周期核验，明细随时下查。',
    '#gogo .ai-head .kicker': '02 / GOGO AI', '#gogo .ai-head h2': 'AI 可以给建议，<br><em>系统负责说真话。</em>', '#gogo .ai-head > p': '四个智能入口共享同一套上游配置，却各自拥有最小事实范围、输出校验和人工确认边界。',
    '.ai-card:nth-child(1) h3': '商品对比', '.ai-card:nth-child(1) p': '按预算、库存和购买侧重点比较 2～3 件公开商品，不猜测没有提供的性能和服务。', '.ai-card:nth-child(2) h3': '商家文案', '.ai-card:nth-child(2) p': '只重排已有卖点和规格。数字、事实和承诺经过校验，简述与详情分别采用、随时撤回。', '.ai-card:nth-child(3) h3': '客服草稿', '.ai-card:nth-child(3) p': '脱敏预览当前会话，提炼诉求和待核实事项。建议只能填入回复框，发送永远由人工完成。', '.ai-card:nth-child(4) h3': '经营解读', '.ai-card:nth-child(4) p': '比较近 7 或 30 天与上一等长周期，模型只接收变化方向，订单金额和个人信息留在平台。',
    '.guardrail b': 'HUMAN-IN-THE-LOOP BY DEFAULT', '.guardrail p': '模型不可用、输出越界或事实不完整时，系统回到人工流程或准确的数据库结果。', '.guardrail-status': 'SAFE FALLBACK <i></i>',
    '#flow .section-intro .kicker': '03 / TRANSACTION LOOP', '#flow .section-intro h2': '从发现到评价，<br><em>每一步都有回声。</em>', '#flow .section-intro > p:last-child': '一条完整的交易链路，让前台体验、商家履约和平台治理相互反馈。',
    '.flow-step:nth-of-type(1) b': '发现', '.flow-step:nth-of-type(1) small': '搜索 · 推荐 · 对比', '.flow-step:nth-of-type(2) b': '决策', '.flow-step:nth-of-type(2) small': '收藏 · 加购 · 充值', '.flow-step:nth-of-type(3) b': '履约', '.flow-step:nth-of-type(3) small': '支付 · 补货 · 发货', '.flow-step:nth-of-type(4) b': '反馈', '.flow-step:nth-of-type(4) small': '收货 · 售后 · 评价',
    '.flow-note b': '库存扣减 → 商家补货 → 订单发货 → 买家确认 → 平台指标', '.flow-note em': 'LIVE',
    '.architecture .kicker': '04 / ARCHITECTURE', '.arch-copy h2': '复杂的系统，<br><em>清晰的边界。</em>', '.arch-copy > p': '后端以 Spring Boot 多模块承载业务和权限，三端 Vue 入口共享 UI 组件，Redis、MySQL、WebSocket 与 AI Gateway 共同组成可演进底座。', '.text-link': '阅读技术文档 <span>↗</span>',
    '.final-cta .kicker': 'BUILD THE NEXT STEP', '.final-cta h2': '把商城做成一套<br><em>真正可运营的系统。</em>', '.final-cta .btn-primary': '进入 GitHub <span>↗</span>', '.final-cta .btn-quiet': '回到顶部 <span>↑</span>',
    '.site-footer p': '让交易流程更可靠，让 AI 建议更可核验。', '.footer-links a:nth-child(1)': 'GitHub', '.footer-links a:nth-child(2)': 'Docs', '.footer-links a:nth-child(3)': '联系项目'
  },
  en: {
    '.main-nav a:nth-child(1)': 'Workspaces', '.main-nav a:nth-child(2)': 'Gogo AI', '.main-nav a:nth-child(3)': 'Transaction loop', '.main-nav a:nth-child(4)': 'Architecture',
    '.hero .kicker': '<span class="pulse"></span> THREE WORKSPACES / ONE OPERATING SYSTEM',
    '.hero h1': 'Every transaction,<br><strong>has a visible next step.</strong>',
    '.hero-lede': 'ESHOP connects buyer experience, merchant fulfillment, and platform governance in one observable chain. Gogo AI helps interpret, the business system verifies, and people keep the final say.',
    '.hero-actions .btn-primary': 'Explore system <span>↓</span>', '.hero-actions .btn-quiet': 'View source <span>↗</span>',
    '.core-card p': 'Trade · Fulfillment · Intelligence', '.float-buy b': 'Buyer', '.float-buy small': 'Discovery', '.float-merchant b': 'Merchant', '.float-merchant small': 'Fulfillment', '.float-admin b': 'Platform', '.float-admin small': 'Governance',
    '.section-intro .kicker': '01 / WORKSPACES', '.section-intro h2': 'Three views,<br><em>one business truth.</em>', '.section-intro > p:last-child': 'Each role gets its own workspace while inventory, orders, support, and after-sales stay on the same business chain.',
    '.workspace-tab:nth-child(1)': '<span>01</span>Buyer', '.workspace-tab:nth-child(2)': '<span>02</span>Merchant', '.workspace-tab:nth-child(3)': '<span>03</span>Platform',
    '[data-workspace-content="buyer"] .kicker': 'STOREFRONT / DISCOVERY', '[data-workspace-content="buyer"] h3': 'Help people find<br>what is worth buying.', '[data-workspace-content="buyer"] > .workspace-copy > p:not(.kicker)': 'Search, favorites, cart, balance payment, fulfillment, and after-sales form one continuous experience. Product comparison and Gogo recommendations support decisions with verifiable facts.',
    '[data-workspace-content="merchant"] .kicker': 'MERCHANT / FULFILLMENT', '[data-workspace-content="merchant"] h3': 'Turn store operations<br>into an executable rhythm.', '[data-workspace-content="merchant"] > .workspace-copy > p:not(.kicker)': 'Merchants manage only their own products, inventory, orders, and after-sales. AI copy is adopted item by item, while restocking, shipping, and support suggestions stay human-confirmed.',
    '[data-workspace-content="admin"] .kicker': 'PLATFORM / GOVERNANCE', '[data-workspace-content="admin"] h3': 'See the whole network<br>from one operating board.', '[data-workspace-content="admin"] > .workspace-copy > p:not(.kicker)': 'The platform governs users, merchants, product categories, activity, accounts, logs, and after-sales. Two equal periods are compared and every metric can drill into orders.',
    '#gogo .ai-head .kicker': '02 / GOGO AI', '#gogo .ai-head h2': 'AI can suggest.<br><em>The system tells the truth.</em>', '#gogo .ai-head > p': 'Four intelligent entry points share one upstream configuration. Each keeps a minimal fact scope, output checks, and a human confirmation boundary.',
    '.ai-card:nth-child(1) h3': 'Product comparison', '.ai-card:nth-child(1) p': 'Compare 2–3 public products by budget, stock, and priorities without inventing unsupported performance or service claims.', '.ai-card:nth-child(2) h3': 'Merchant copy', '.ai-card:nth-child(2) p': 'Reorder existing selling points and specifications only. Numbers, facts, and promises are checked before each item is adopted or withdrawn.', '.ai-card:nth-child(3) h3': 'Support draft', '.ai-card:nth-child(3) p': 'Preview the current conversation with sensitive details masked, extract the request and checks, then let a person place the draft in the reply box.', '.ai-card:nth-child(4) h3': 'Business insight', '.ai-card:nth-child(4) p': 'Compare the latest 7 or 30 days with the prior equal period. The model sees direction only, while amounts and personal data stay in the platform.',
    '.guardrail b': 'HUMAN-IN-THE-LOOP BY DEFAULT', '.guardrail p': 'When the model is unavailable, exceeds scope, or lacks facts, the system falls back to a human workflow or accurate database results.', '.guardrail-status': 'SAFE FALLBACK <i></i>',
    '#flow .section-intro .kicker': '03 / TRANSACTION LOOP', '#flow .section-intro h2': 'From discovery to review,<br><em>every step leaves a trace.</em>', '#flow .section-intro > p:last-child': 'A complete transaction chain lets storefront experience, merchant fulfillment, and platform governance feed one another.',
    '.flow-step:nth-of-type(1) b': 'Discover', '.flow-step:nth-of-type(1) small': 'Search · Recommend · Compare', '.flow-step:nth-of-type(2) b': 'Decide', '.flow-step:nth-of-type(2) small': 'Favorite · Cart · Top up', '.flow-step:nth-of-type(3) b': 'Fulfill', '.flow-step:nth-of-type(3) small': 'Pay · Restock · Ship', '.flow-step:nth-of-type(4) b': 'Reflect', '.flow-step:nth-of-type(4) small': 'Receive · After-sales · Review',
    '.flow-note b': 'Stock deducted → Merchant restocks → Order ships → Buyer confirms → Platform metrics', '.flow-note em': 'LIVE',
    '.architecture .kicker': '04 / ARCHITECTURE', '.arch-copy h2': 'A complex system,<br><em>with clear boundaries.</em>', '.arch-copy > p': 'Spring Boot modules carry business and permissions, three Vue entry points share UI components, and Redis, MySQL, WebSocket, and the AI gateway form an evolvable base.', '.text-link': 'Read technical docs <span>↗</span>',
    '.final-cta .kicker': 'BUILD THE NEXT STEP', '.final-cta h2': 'Turn the marketplace into<br><em>a system built to operate.</em>', '.final-cta .btn-primary': 'Open GitHub <span>↗</span>', '.final-cta .btn-quiet': 'Back to top <span>↑</span>',
    '.site-footer p': 'Make every transaction more reliable and every AI suggestion more verifiable.', '.footer-links a:nth-child(1)': 'GitHub', '.footer-links a:nth-child(2)': 'Docs', '.footer-links a:nth-child(3)': 'Contact'
  }
}
const featureText = {
  zh: {
    '[data-workspace-content="buyer"] .feature-list span': ['商品搜索与筛选', '收藏与购物车', '充值与余额支付', '订单与售后'],
    '[data-workspace-content="merchant"] .feature-list span': ['商品与分类管理', '价格、库存与补货', '订单发货与售后', '店铺客服助手'],
    '[data-workspace-content="admin"] .feature-list span': ['经营指标与周期对比', '用户、商家与商品治理', '平台人工客服', '退款、日志与权限']
  },
  en: {
    '[data-workspace-content="buyer"] .feature-list span': ['Search and filters', 'Favorites and cart', 'Top-up and balance pay', 'Orders and after-sales'],
    '[data-workspace-content="merchant"] .feature-list span': ['Products and categories', 'Price, stock, and restock', 'Shipping and after-sales', 'Store support assistant'],
    '[data-workspace-content="admin"] .feature-list span': ['Metrics and period compare', 'User, merchant, and catalog governance', 'Platform human support', 'Refunds, logs, and access']
  }
}
const applyLanguage = language => {
  const text = translations[language]
  Object.entries(text).forEach(([selector, value]) => {
    const element = document.querySelector(selector)
    if (element) element.innerHTML = value
  })
  Object.entries(featureText[language]).forEach(([selector, values]) => {
    document.querySelectorAll(selector).forEach((element, index) => { if (values[index]) element.textContent = values[index] })
  })
  document.documentElement.lang = language === 'en' ? 'en' : 'zh-CN'
  document.title = language === 'en' ? 'ESHOP Shopping · Three-workspace intelligent commerce' : 'ESHOP Shopping · 三端智能电商工作台'
  document.querySelector('meta[name="description"]')?.setAttribute('content', language === 'en' ? 'ESHOP Shopping connects buyers, merchants, the platform, and Gogo AI in one observable commerce workspace.' : 'ESHOP Shopping 三端智能电商工作台，连接买家、商家、平台和逛逛 AI。')
  if (langButton) {
    langButton.textContent = language === 'en' ? '中文' : 'EN'
    langButton.setAttribute('aria-label', language === 'en' ? 'Switch to Chinese' : '切换到英文')
  }
  localStorage.setItem('eshop-lang', language)
}
const initialLanguage = localStorage.getItem('eshop-lang') === 'en' ? 'en' : 'zh'
applyLanguage(initialLanguage)
langButton?.addEventListener('click', () => applyLanguage(document.documentElement.lang === 'en' ? 'zh' : 'en'))

const revealItems = document.querySelectorAll('.reveal')
if ('IntersectionObserver' in window) {
  const observer = new IntersectionObserver(entries => entries.forEach(entry => {
    if (entry.isIntersecting) {
      entry.target.classList.add('in-view')
      observer.unobserve(entry.target)
    }
  }), { threshold: .12 })
  revealItems.forEach(element => observer.observe(element))
} else {
  revealItems.forEach(element => element.classList.add('in-view'))
}
document.querySelectorAll('.workspace-tab').forEach(tab => tab.addEventListener('click', () => {
  const name = tab.dataset.workspace
  document.querySelectorAll('.workspace-tab').forEach(item => {
    const active = item === tab
    item.classList.toggle('active', active)
    item.setAttribute('aria-selected', active)
  })
  document.querySelectorAll('[data-workspace-content]').forEach(panel => panel.classList.toggle('hidden', panel.dataset.workspaceContent !== name))
}))
const counters = document.querySelectorAll('[data-count]')
const animateCounter = node => {
  const target = Number(node.dataset.count)
  const suffix = node.dataset.suffix || ''
  let start = 0
  const step = Math.max(1, Math.ceil(target / 18))
  const tick = () => {
    start = Math.min(target, start + step)
    node.textContent = start + suffix
    if (start < target && 'requestAnimationFrame' in window) requestAnimationFrame(tick)
  }
  tick()
}
if ('IntersectionObserver' in window) {
  const counterObserver = new IntersectionObserver(entries => entries.forEach(entry => {
    if (!entry.isIntersecting) return
    animateCounter(entry.target)
    counterObserver.unobserve(entry.target)
  }), { threshold: .7 })
  counters.forEach(node => counterObserver.observe(node))
} else {
  counters.forEach(animateCounter)
}
const year = document.querySelector('[data-year]')
if (year) year.textContent = new Date().getFullYear()
