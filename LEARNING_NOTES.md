# 学习总结：实习助手全栈重构

> 记录把 intern_agent 从 Python 单体应用重构为 React + Spring Boot + Python AI 微服务架构的全过程。

---

## 一、整体架构设计

### 重构前（旧版）

```
命令行 main.py
    ↓
Python LangGraph + FastAPI
    ↓
SQLite（本地文件）
```

问题：只能本地用，数据存在 SQLite 重启后在 Render 上会丢失，前端是原生 JS 维护成本高。

### 重构后（新版）

```
React 前端（localhost:5173）
    ↓ HTTP
Spring Boot 后端（localhost:8081）
    ↓                    ↓
H2/PostgreSQL        Python AI 服务（localhost:8000）
（存工作记录）         （调 Claude 提取记录、生成报告）
```

**关键设计决策：职责分离**
- Spring Boot 只管数据的存取，不碰 AI
- Python 只做 AI，不碰数据库
- 两个服务通过 HTTP 通信，可以独立部署、独立扩展

---

## 二、Spring Boot 新知识

### 1. RestTemplate — 服务间 HTTP 调用

Spring Boot 调用 Python AI 服务，用的是 `RestTemplate`：

```java
// 在 Application 里注册为 Bean
@Bean
public RestTemplate restTemplate() {
    return new RestTemplate();
}

// 在 Service 里注入使用
ExtractedRecord extracted = restTemplate.postForObject(
    "http://localhost:8000/extract",   // 目标 URL
    requestBody,                        // 请求体（自动序列化为 JSON）
    ExtractedRecord.class               // 响应体类型（自动反序列化）
);
```

**类比理解：** RestTemplate 相当于 Java 版的 `fetch`，但自动处理 JSON 序列化/反序列化。

**面试考点：** RestTemplate 是同步阻塞的，新项目推荐用 WebClient（异步非阻塞）。

### 2. @Value — 读取配置文件

```java
@Value("${ai.service.url:http://localhost:8000}")
private String aiServiceUrl;
```

- `${ai.service.url}` 读取 application.properties 里的值
- `:http://localhost:8000` 是默认值，配置文件里没有时使用

**好处：** URL 写在配置文件里，部署时改配置不改代码。

### 3. DTO（数据传输对象）

DTO 是专门用来接收/发送 HTTP 请求数据的类，和 Entity 分开。

```java
// Entity：对应数据库表，有 id、有 JPA 注解
@Entity
public class WorkRecord { ... }

// DTO：只用来接收前端发来的数据，没有 id
public class RawInputRequest {
    private String rawInput;  // 前端发来的原始文本
}
```

**为什么要分开：**
- Entity 有些字段不该让前端随意设置（比如 id、创建时间）
- 前端发来的字段名可能和数据库字段不一样

### 4. H2 数据库

H2 是纯 Java 实现的嵌入式数据库，不需要安装任何外部服务。

```properties
spring.datasource.url=jdbc:h2:file:./intern_agent_db  # 存到本地文件
spring.h2.console.enabled=true                         # 开启浏览器管理界面
spring.h2.console.path=/h2-console                     # 访问 localhost:8081/h2-console
```

**和 PostgreSQL 的区别：**
- H2：开发测试用，不需要安装，存本地文件
- PostgreSQL：生产环境用，功能完整，支持并发

**遇到的坑：** H2 文件版同一时间只允许一个进程连接。上一次 Spring Boot 没有正常关闭时，文件被锁住，下次启动报错 `Database may be already in use`。解决：用 `Stop-Process -Name java` 杀掉旧进程。

### 5. JPA 自动建表

```properties
spring.jpa.hibernate.ddl-auto=update
```

- `update`：启动时自动检查表结构，有变化就更新（不删数据）
- `create`：每次启动都重建表（会清空数据）
- `none`：不自动建表，手动执行 SQL

用 H2 时设置 `update`，Spring Boot 启动后自动创建 `work_records` 表，不需要手动写 SQL。

---

## 三、微服务架构

### 什么是微服务

把一个大应用拆成多个小服务，每个服务独立运行、独立部署。

**这个项目的微服务拆分：**

| 服务 | 技术 | 职责 | 端口 |
|------|------|------|------|
| 前端 | React + Vite | 页面展示 | 5173 |
| 后端 | Spring Boot | 数据存取、业务逻辑 | 8081 |
| AI 服务 | Python FastAPI | 调用 Claude | 8000 |

### 服务间通信

```
前端 → 后端：fetch('http://localhost:8081/api/records/extract')
后端 → AI：restTemplate.postForObject('http://localhost:8000/extract', ...)
```

都是普通 HTTP 请求，和前端调后端一样。

### 跨域问题再讲

三个服务端口不同，每个调用都有跨域问题：
- 前端（5173）调后端（8081）：后端加 `@CrossOrigin`
- 后端（8081）调 AI（8000）：服务器之间调用，没有跨域（跨域只在浏览器里有）

---

## 四、Python AI 服务改造

### 旧版 vs 新版

**旧版 server.py（会话状态机）：**
- 自己管会话状态（idle/waiting_record/waiting_report_confirm）
- 自己操作 SQLite 数据库
- 业务逻辑和 AI 逻辑混在一起

**新版 ai_service.py（纯 AI）：**
- 只有两个接口：`/extract`（提取记录）和 `/generate-report`（生成报告）
- 不管会话状态，不管数据库
- 收到请求 → 调 Claude → 返回结果，简单清晰

```python
@app.post("/extract")
def extract_record(request: ExtractRequest):
    # 只做这一件事：把自然语言变成结构化 JSON
    response = client.messages.create(...)
    return json.loads(response.content[0].text)
```

### 职责分离的好处

以后想换 AI 模型（比如从 Claude 换成其他模型），只改 Python 服务，Spring Boot 和 React 完全不用动。

---

## 五、React 新知识

### useRef — 不触发重渲染的引用

```jsx
const bottomRef = useRef(null)

// 每次消息更新后，自动滚到底部
useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
}, [messages])

// 在 JSX 里绑定
<div ref={bottomRef} />
```

`useRef` 和 `useState` 的区别：
- `useState`：值变了，组件重新渲染
- `useRef`：值变了，不触发重渲染（用于 DOM 引用、定时器 ID 等）

### 前端会话状态机

旧版会话状态存在服务器，新版移到前端管理：

```jsx
const [chatState, setChatState] = useState('idle')

if (chatState === 'waiting_record') {
    // 发给 Spring Boot 保存
    await fetch('/api/records/extract', ...)
    setChatState('idle')
    return
}

if (chatState === 'waiting_report') {
    // 用户输入 y/n 确认
    ...
    setChatState('idle')
    return
}

// 默认：识别意图
```

**好处：** 服务器无状态，多个用户同时使用不会互相干扰。

### JSON.parse 防御性处理

后端返回的 `tasks`、`keywords` 是字符串（`"[\"任务1\"]"`），不是数组。

```jsx
function parseList(val) {
    if (!val) return []
    if (Array.isArray(val)) return val  // 已经是数组直接用
    try { return JSON.parse(val) } catch { return [] }  // 字符串就解析
}
```

这种"防御性处理"很重要：永远不要假设后端返回的格式一定正确。

---

## 六、整个项目的完整流程

**用户说"记录工作"的完整链路：**

```
1. React 识别意图 → chatState = 'waiting_record'
2. 用户输入工作内容
3. React POST → Spring Boot /api/records/extract
4. Spring Boot POST → Python AI /extract
5. Python 调用 Claude → 返回结构化 JSON
6. Spring Boot 解析 JSON → 存入 H2 数据库 → 返回 WorkRecord
7. React 显示"已保存 ✓"
```

**生成报告的完整链路：**

```
1. React 识别"日报"/"周报" → 调 Spring Boot /api/reports/generate
2. Spring Boot 查 H2 数据库，取出该时间段的记录
3. Spring Boot POST → Python AI /generate-report（携带记录数据）
4. Python 调用 Claude → 生成报告文字
5. Spring Boot 返回报告给 React
6. React 显示草稿，等待用户确认
```

---

## 七、踩过的坑

| 坑 | 原因 | 解决 |
|----|------|------|
| Supabase 连接失败 | 免费项目超过 1 周不用自动暂停 | 改用 H2 本地数据库 |
| H2 文件被锁 | 上一次 Spring Boot 没有正常关闭 | `Stop-Process -Name java` 杀掉旧进程 |
| 前端 `.map() is not a function` | 后端把 List 存成 JSON 字符串，前端以为是数组 | 写 `parseList()` 函数做防御性解析 |
| 两次 curl 请求中文乱码 | Windows Git Bash 编码问题 | 改用英文内容测试 |
| Spring Boot 找不到 H2 依赖 | pom.xml 里还是 PostgreSQL | 把依赖换成 `com.h2database:h2` |

---

## 八、面试角度总结

**问：你的项目架构是怎样的？**

> 前端用 React，后端用 Spring Boot，AI 功能单独用 Python FastAPI 实现，三个服务通过 HTTP 通信。Spring Boot 负责数据存取和业务逻辑，Python 服务只负责调用 Claude，职责分离，方便独立扩展和替换。

**问：为什么把 AI 单独拆成一个服务？**

> 因为 AI 层用 Python 生态（LangGraph、Anthropic SDK）更方便，而业务逻辑和数据管理用 Java 更稳健。拆分后两边可以独立迭代，比如换 AI 模型只改 Python 服务，不影响 Java 后端。

**问：Spring Boot 和 FastAPI 怎么通信的？**

> Spring Boot 里用 RestTemplate 发 HTTP 请求到 Python 服务，Python 服务用 FastAPI 暴露 REST 接口，Spring Boot 把响应自动反序列化成 Java 对象。

**问：遇到过什么问题？**

> 最典型的是数据库连接问题，Supabase 免费版超过一周不用会自动暂停。当时时间有限，选择切换到 H2 嵌入式数据库继续开发，保持了开发节奏。这个经验让我理解了技术选型要考虑实际约束，不一定追求最完美的方案。
