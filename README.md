# 科技发布会日历 · Tech Launch Calendar

> 中文科技圈的发布会、上市、开售节点，整理成机器可读数据 + 可订阅的日历。
> 覆盖 **手机 / 数码 / AI / 汽车 / 互联网 / 芯片** 六个方向，分 **国内 / 海外**，按北京时间（UTC+8）标注。
> 收的不只是国内发布会，还有 CES / MWC / GTC / COMPUTEX / IFA / ISSCC 这类海外展会与开发者大会。

大多数人做科技内容，卡的不是「不会讲」，而是「不知道明天有什么」。
这个仓库把发布会时间线变成一份可以订阅的 `.ics`，加一次，之后自动更新。

- 🗓 **在线浏览（中文）**：<https://islon.github.io/tech-launch-calendar/>
- 🌐 **English site**：<https://islon.github.io/tech-launch-calendar/?lang=en>（页面右上角也可一键切换）
- 📥 **订阅（全部）**：`https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/all.ics`
- 📊 **表格版**：[`data/events.csv`](data/events.csv)
- 🧾 **原始数据**：[`data/events.json`](data/events.json)

## 订阅源

| 订阅源 | 内容 | 链接 |
| --- | --- | --- |
| `all.ics` | 全部场次（含已举办，作归档） | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/all.ics) |
| `upcoming.ics` | 只含尚未举办的场次 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/upcoming.ics) |
| `cn.ics` | 只看国内场次 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/cn.ics) |
| `global.ics` | 只看海外场次 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/global.ics) |
| `phone.ics` | 手机 / 终端 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/phone.ics) |
| `gadget.ics` | 数码 / 消费电子 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/gadget.ics) |
| `ai.ics` | AI | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/ai.ics) |
| `auto.ics` | 汽车 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/auto.ics) |
| `internet.ics` | 互联网 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/internet.ics) |
| `chip.ics` | 芯片 / 半导体 | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/chip.ics) |
| `event.ics` | 综合展会（CES 等） | [订阅](https://raw.githubusercontent.com/islon/tech-launch-calendar/main/dist/event.ics) |

### 怎么加进自己的日历

- **飞书**：日历 → 左下「+ 添加日历」→「订阅日历」→ 粘贴上面的 `https://` 链接。
- **Google 日历**：其他日历「+」→「通过网址添加」→ 粘贴链接。
- **Apple 日历**：把链接里 `https://` 换成 `webcal://` 后打开，或 文件 → 新建日历订阅。
- **Outlook**：添加日历 →「从 Web 订阅」→ 粘贴链接。

> 订阅链接同时托管在 `https://islon.github.io/tech-launch-calendar/dist/` 下（同一份文件），国内访问比 `raw.githubusercontent.com` 稳，任选其一。
> 日历里所有事件都是 `TRANSP:TRANSPARENT`（空闲）状态，只会提醒你「今天有发布会」，不会把你的会议挡掉。
> 客户端通常 6–24 小时拉取一次更新，飞书的刷新节奏取决于客户端缓存。

### 手机上怎么订阅

**iPhone / iPad（系统日历）**

1. 复制任意订阅链接（页面上「复制订阅链接」，例如 `dist/all.ics`）。
2. 「日历」App → 点「日历」按钮 →「添加日历」→「添加订阅日历」。
3. 粘贴链接 →「查找」→ 起名、选颜色 → 账户选 **iCloud** → 完成。
4. 老系统路径：设置 → App → 日历 → 日历账户 → 添加账户 → 其他 → 添加已订阅的日历。
5. 刷新频率：设置 → App → 日历 → 账户 → 获取新数据（15 分钟 / 每小时 / 手动）。iOS 只认 `https`，不要把链接换成 `webcal://`。

**Android**

1. Google 日历 App **不能**按 URL 订阅（Google 官方明确说明），需在网页版添加：手机浏览器打开 `calendar.google.com` → 切「桌面版网站」→ 左下「其他日历 +」→「通过网址添加」→ 粘贴 → 添加；回 App 勾选并确认同步已开启。
2. 不想依赖 Google：装开源 App [ICSx⁵](https://icsx5.bitfire.at/)（F-Droid / Play 均有）→「+」→ 粘贴 `.ics` 链接 → Next → 命名 → 完成，事件会同步进系统日历。已知坑：日历里含一年以上的远期事件时，ICSx⁵ 可能把个别事件时间显示成 01:00，日期正确。
3. 小米 / 华为 / 荣耀 / OPPO / vivo 自带日历多数不支持 URL 订阅，用上面任一条。

## 日程新闻（页面板块）

页面从上到下是「**日程新闻 → 订阅到日历 → 日程列表**」，打开先看到最近在发生什么，再决定要不要订阅。

- **首页这一行**：只收与即将举办场次相关的新闻，卡片上直接写「关联日程 12/24 某发布会」，点开进入全屏新闻页。
- **全屏新闻页**：整页就是一条可一直往下滑的信息流。顶部是「← 返回日历」+ 方向分类标签（全部 / 手机 / AI / 汽车 / 芯片 / 展会，各自带条数）；每条新闻最上面先放它关联的日程条（日期·星期·时间 + 活动名 + 「在日历里看」），再是大图、导语、关键事实、原文链接。点「在日历里看」会关掉新闻页、切到对应月份并把那张日程卡高亮。
- **不做单条弹窗**：新闻是给人从头刷到尾的，所以只提供整页浏览这一种形态。

- **更新频率**：白天（07:00–23:00）每 2 小时、夜间 23:00 → 03:00 → 07:00 每 4 小时刷新一次；页面会按同样的节奏自动重取，切到后台再回来也会补一次。
- **数据文件**：[`data/news.json`](data/news.json)，与 `events.json` 解耦——只刷新新闻不需要重建整页。
- **来源优先**：官方发布优先（`source_kind: "official"`，页面会标「官方」），官方没公开才用可核查的三方报道（`media`）。所有条目都带原文链接与发布时间，不写无法溯源的传闻。
- **配图**：`assets/news/<img>.jpg` 为全屏大图（1200×675），`-thumb.jpg` 为卡片缩略图（560×315）。图片由 AI 生成、无第三方版权风险，同名可被多条新闻复用（新增变体只需按 `<方向>-2`、`<方向>-3` 命名）。

字段结构：

```json
{
  "updated_at": "2026-12-23 19:45",
  "refresh": { "day_minutes": 120, "night_minutes": 240, "night_from": 23, "night_to": 7 },
  "items": [
    {
      "id": "zeekr-001-batman-presale",
      "event_id": "zeekr-001-2027-presale",
      "category": "auto",
      "img": "auto",
      "title": "…", "title_en": "…",
      "lead": "一句话摘要", "lead_en": "…",
      "points": ["关键事实 1", "关键事实 2"], "points_en": ["…"],
      "source": "新浪科技 / 快科技",
      "source_kind": "media",
      "url": "https://…",
      "published_at": "2026-12-23T16:03+08:00"
    }
  ]
}
```

`event_id` 为空表示「行业动态」，页面会退化成按方向展示（如 `AI · 行业动态`）。

## 国内访问慢怎么办

先明确瓶颈：页面 181 KB，GitHub Pages 会 gzip 到 ~51 KB，所以**慢的不是体积，是 github.io 在大陆的边缘节点**（常见表现是首包 3–5 秒，或直接 503，重试即好）。同一条 CDN 也影响日历客户端拉取 `.ics`，那更要紧——拉取失败等于订阅不更新。

已经内置的缓解：

- 每张订阅卡上的 **「⇄ 镜像」** 复制 jsDelivr 备用地址（`cdn.jsdelivr.net/gh/islon/tech-launch-calendar@main/dist/*.ics`）。实测可用、`Content-Type: text/calendar` 正确，代价是缓存 `s-maxage=12h`，最多滞后半天。
- 页面 `<link rel="preload">` 预加载头图，减少首屏等待。

还想更快，只能换承载：

| 方案 | 大陆速度 | 成本 | 前提/坑 |
| --- | --- | --- | --- |
| jsDelivr 镜像（已内置） | 中上 | 0 | 只能加速静态文件；HTML 会被当成 `text/plain` 返回，**不能当网页用** |
| 自定义域名 + Cloudflare 代理 | 中 | 域名钱 | 免费版海外节点快，大陆一般；需在仓库 Settings → Pages 绑域名 |
| 腾讯云 EdgeOne Pages / 阿里云 OSS+COS+CDN | 快 | 几元/月起 | 大陆节点**必须 ICP 备案**；EdgeOne 选「全球（不含中国大陆）」可免备案但大陆走境外节点 |
| Gitee Pages | — | — | **已于 2024 年下线**，官方回复「不可抗原因，暂无恢复计划」，别再考虑 |
| Netlify / Vercel | 慢 | 0 | Vercel 默认域名在大陆有 DNS 污染，必须绑自定义域名 |

最省事的长期方案：买个域名（几十元/年）→ 大陆线路解析到国内 CDN/OSS，海外线路 CNAME 到 `islon.github.io`，按线路分流；订阅链接同时保留 github.io 与 jsDelivr 两条。

## 访问量怎么看

GitHub Pages **不提供**访问统计；仓库 `Insights → Traffic` 只统计仓库页面（代码页）的浏览，不包含 Pages 站点，所以那里常年是 0，不代表没人看。

想看到真实访问量，用**百度统计**（已接好埋点，只差一个站点 ID）：

1. 打开 https://tongji.baidu.com 注册（百度账号即可）→「管理」→「网站列表」→ 新增站点，域名填 `islon.github.io`（有自有域名就填自己的）。
2. 站点建好后进「代码获取」，复制 `hm.js?` 后面那串 **32 位站点 ID**。
3. 打开 `templates/index.html`，搜索 `BAIDU_TONGJI_ID`，把 ID 填进引号，然后 `python3 scripts/build.py --repo islon/tech-launch-calendar` 并提交推送。
4. 之后在 https://tongji.baidu.com 后台看：PV/UV、实时访客、来源、地域、设备、热门页面。打开全屏新闻页会额外记一次虚拟 PV（`/news/<条目 id>` 或 `/news/all`），可以直接看「有多少人在读新闻」。
5. 页脚「百度统计后台 ↗」是快捷入口；ID 留空时页面完全不上报。

> 旧的「不蒜子」公开计数已停用：它按 `github.io` 域名汇总，返回的是全网加总的数字（曾显示 1100 万 PV），不能代表本站真实访问。

其他可选：[GoatCounter](https://www.goatcounter.com/)（免费非商业、无 Cookie）、Google Analytics 4 / Umami / Plausible（要更全的行为分析时再接）。

## 数据长什么样

`data/events.json` 是唯一数据源，一个数组，每条：

```json
{
  "id": "redmi-note18-2026",
  "title": "REDMI Note 18 系列新品发布会",
  "category": "phone",
  "company": "小米 / REDMI",
  "start": "2026-12-22T19:00:00+08:00",
  "end": "2026-12-22T20:30:00+08:00",
  "all_day": false,
  "status": "confirmed",
  "region": "cn",
  "location": "线上直播",
  "tags": [],
  "details": "- 三款齐发：Note 18 / Note 18 Pro / Note 18 Pro Max",
  "source_note": "REDMI 官方 / 卢伟冰微博（12月16日官宣）",
  "sources": [
    { "title": "REDMI 官方微博", "url": "https://m.weibo.cn/detail/5377812651577461", "date": "2026-12-16" }
  ]
}
```

字段说明见 [`schema/event.schema.json`](schema/event.schema.json)。三条约定：

1. **`status`** 只有三档：`confirmed`（官方已定档）/ `unconfirmed`（媒体报道、官方未确认，导出为 `TENTATIVE`）/ `ended`（已举办）。
2. **`all_day: true`** 表示只占日期。很多发布会官方只给「某天」，不给钟点——这时就按全天记，**不编造开始时刻**。
3. **`source_pending: true`** 表示目前只有文字来源、缺可点击链接。这类条目欢迎补 PR。
4. **`tags` 里有 `预估`** 表示官方尚未公布具体日期，条目里的日期是按往年档期推定的，只用于提前规划，**不是官方档期**。页面上这类条目会显示「日期为预估」角标。

### 关于「预估」条目

年度型大会（WWDC、Google I/O、IFA、上海车展…）通常只提前 1–6 个月公布档期。
为了让时间线不至于缺一整年，本项目会收录一部分**官方尚未定档**的年度大会：
日期取往年档期的中间日，`status` 一律为 `unconfirmed`，`tags` 带 `预估`，`details` 里写清参照的是哪一年的档期。
一旦官方公布，改 `status` 为 `confirmed`、去掉 `预估` 标签、按官方日期修正即可。

只认官方来源：CES / MWC / GTC / COMPUTEX / IFA / ISSCC 这类已经公布 2027 档期的，直接取官网日期，不标 `预估`。

**只知道月份的怎么办？** 研发大会、学术会议、行业沙龙多数只公布「某月」，甚至不定期。
这类条目统一记为「当月 1 日」并打 `月份待定` 标签，页面上同样是「日期为预估」，
详情第一行会写明「本条落在该月 1 日，不代表真实举办日期」。
这样你只会看到「11 月有 OPPO 开发者大会」，而不会看到一个假的 11 月 18 日。

## 中英文双语

站点是单页 + 前端切换，不依赖任何构建期翻译服务：

- 界面文案（标题、筛选、订阅说明、页脚）在 `templates/index.html` 的 `T.zh` / `T.en` 两个字典里。
- 事件级英文在 `data/i18n/en.json`：`{"events": {"<event id>": {"title": "...", "summary": "..."}}}`。
  只给「英文标题 + 一句话摘要」，**不翻译中文详情** —— 避免二手翻译把事实细节改错。缺英文的条目在英文模式下自动回退中文，不会出现空白卡。
- 语言优先级：`?lang=zh` / `?lang=en` 参数 > 上次选择（localStorage）> 浏览器语言。
- 想直接分享英文版：把 `?lang=en` 拼在站点地址后面即可，例如
  `https://islon.github.io/tech-launch-calendar/?lang=en`。

## 来源优先级：官方 > 三方

每条事件的 `sources[]` 最多几条，展示顺序即优先级：

1. **官方**（`"title": "官方"`）：厂商官网、活动官网、官方新闻室、投资者关系页。页面上标成绿色的「官方来源」。
2. **三方**（`"title": "来源1"` …）：主流科技媒体。官方没公布细节时才用，并在 `source_note` 里写清「官方未公布…；往年 X 月」。
3. 两者都没有的条目，`source_pending: true`，页面上明确标「待补可点击来源」——**不编 URL**。

## 本地构建

零第三方依赖，Python 3.9+ 即可：

```bash
python3 scripts/build.py            # 校验 + 生成 dist/*.ics、data/events.csv、index.html
python3 scripts/build.py --repo you/repo-name   # 手动指定仓库地址（影响订阅链接与页脚）
```

构建会做三件事：

- 校验 `data/events.json`（id 唯一性、日期格式、时区偏移、枚举值、来源 URL 合法性），不通过直接退出 1；
- 生成 11 个 `.ics`，并自检 CRLF、75 字节折行、VEVENT 数量；
- 渲染 `index.html`（单文件、无外部依赖，靠 GitHub Pages 托管）。

## 从飞书日历导入（可选）

数据最初来自作者自己的飞书日历。如果你也用飞书管理发布会日程，可以导出再导入：

```bash
lark-cli calendar +agenda --start 2026-10-01 --end 2027-12-31 > /tmp/agenda.json
python3 scripts/import_feishu.py /tmp/agenda.json
```

脚本会保留人工维护的 `category / company / status / location`（见脚本里的 `META` 表），
只更新标题、起止时间、详情与来源。新增条目需要先在 `META` 里登记一行。

## 贡献

欢迎 PR。详见 [CONTRIBUTING.md](CONTRIBUTING.md)。三条底线：

- **必须有可核查来源**：官方公告 > 厂商新闻室 > 主流科技媒体。不要引用内容农场、聚合站、需要登录或付费的页面。
- **不编造**：官方没说的钟点就按全天记；官方没公布的价格、配置写「待公布」，不要填媒体推测。
- **一事件一条**：同一场发布会不要因为媒体转了几手就重复录入；跨场次只保留「新增进展」。

## 许可

- 代码：[MIT](LICENSE)
- 数据（`data/`、`dist/`）：[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.zh)

## 免责声明

本项目是公开信息的整理，不构成任何官方发布。时间、价格、配置以厂商官方公告为准。
收录的「待官方确认」条目为媒体报道，可能变更或取消。
