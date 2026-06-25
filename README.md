# AI志愿填报顾问

AI志愿填报顾问是一个面向高考志愿咨询场景的后端与网页一体化项目。系统基于 Spring Boot、LangChain4j、DeepSeek、通义千问 Embedding、Redis 和 MySQL，实现院校/专业知识库问答、多轮对话记忆、流式输出，以及通过 AI 工具调用创建和查询一对一志愿指导预约。

## 效果展示

### 首页

![首页](docs/pictures/首页.png)

### RAG 知识库问答

![RAG问答](docs/pictures/rag问答.png)

### AI 预约服务

![预约服务](docs/pictures/预约服务.png)

### 预约数据落库

![预约数据落库](docs/pictures/预防服务写入数据库.png)

## 功能特性

- **流式对话**：聊天接口返回流式响应，用户可以逐步看到模型输出，降低等待感。
- **RAG 知识库问答**：将高校和专业相关 PDF 资料向量化后写入 Redis 向量库，回答时结合检索结果生成更贴近资料的答复。
- **多轮会话记忆**：使用 Redis 存储 LangChain4j 会话记忆，通过 `memoryId` 区分不同会话。
- **预约工具调用**：模型在收集完整预约信息后调用后端工具，将预约单写入 MySQL。
- **预约查询**：支持通过手机号查询预约记录。
- **Markdown 渲染**：前端对 AI 返回的 Markdown 内容进行渲染，支持标题、列表、加粗和代码样式。
- **并发与降级保护**：对大模型调用链路增加全局并发闸门、单用户限流、请求超时和限流降级提示。
- **配置安全**：API Key、数据库连接、Redis 地址和 RAG 导入开关均通过环境变量配置，避免敏感信息写入代码。

## 技术栈

| 模块 | 技术 |
| --- | --- |
| 后端框架 | Spring Boot 3.5 |
| AI 编排 | LangChain4j |
| 大模型 | DeepSeek Chat Model |
| Embedding | 通义千问 `text-embedding-v3` |
| Web 接口 | Spring WebFlux / Spring MVC |
| 向量库 | Redis Vector Store |
| 会话记忆 | Redis |
| 数据库 | MySQL / MyBatis |
| 前端 | Vue 3 静态页面 |
| 构建工具 | Maven |
| 运行环境 | Java 17 |

## 系统架构

```mermaid
flowchart LR
    User["用户浏览器"] --> Web["Vue 聊天页面"]
    Web --> Controller["ChatController"]
    Controller --> Guard["并发闸门 / 单用户限流"]
    Guard --> AI["LangChain4j AiService"]
    AI --> LLM["DeepSeek 流式对话模型"]
    AI --> Retriever["RAG ContentRetriever"]
    Retriever --> Vector["Redis 向量库"]
    AI --> Memory["Redis 会话记忆"]
    AI --> Tool["ReservationTool"]
    Tool --> Service["ReservationService"]
    Service --> DB["MySQL reservation 表"]
    PDF["PDF 知识资料"] --> Ingest["启动时可选导入"]
    Ingest --> Vector
```

## 项目结构

```text
.
├── docs/
│   ├── schema.sql
│   └── pictures/
├── src/
│   ├── main/
│   │   ├── java/com/itheima/consultant/
│   │   │   ├── aiservice/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── mapper/
│   │   │   ├── pojo/
│   │   │   ├── repository/
│   │   │   ├── service/
│   │   │   └── tools/
│   │   └── resources/
│   │       ├── content/
│   │       ├── static/
│   │       ├── application.yml
│   │       └── system.txt
│   └── test/
├── application-example.yml
├── .env.example
├── pom.xml
└── README.md
```

## 启动前准备

需要提前安装：

- JDK 17
- Maven
- MySQL 8.x
- Redis 或 Redis Stack

创建数据库和预约表：

```bash
mysql -u root -p < docs/schema.sql
```

也可以在数据库客户端中执行 `docs/schema.sql` 的内容。

## 环境变量

项目通过环境变量读取敏感配置。Windows PowerShell 示例：

```powershell
$env:DEEPSEEK_API_KEY="your_deepseek_api_key"
$env:DASHSCOPE_API_KEY="your_dashscope_api_key"

$env:REDIS_HOST="localhost"
$env:REDIS_PORT="6379"

$env:DB_URL="jdbc:mysql://localhost:3306/volunteer?serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
```

如果本机 MySQL 端口不是 `3306`，需要把 `DB_URL` 中的端口改成本机实际端口。

首次导入知识库时可开启：

```powershell
$env:RAG_INGEST_ON_STARTUP="true"
```

导入完成后建议改回 `false`，避免每次启动都重复解析 PDF、生成 Embedding 并写入向量库。

## 启动项目

```bash
mvn spring-boot:run
```

启动后访问：

```text
http://localhost:8080
```

## 接口说明

聊天接口推荐使用 POST：

```http
POST /chat
Content-Type: application/json

{
  "memoryId": "demo-session",
  "message": "请介绍一下西安交通大学适合哪些分数段的考生"
}
```

字段说明：

| 字段 | 说明 |
| --- | --- |
| `memoryId` | 会话标识。同一个 `memoryId` 会共享多轮对话记忆 |
| `message` | 用户输入内容 |

项目也保留 GET 调用方式，便于简单调试：

```http
GET /chat?memoryId=demo-session&message=请介绍西安交通大学
```

## 预约服务流程

预约工具需要收集完整信息后才会创建预约单：

- 考生姓名
- 考生性别
- 考生手机号
- 预约沟通时间，格式为 `yyyy-MM-dd'T'HH:mm`
- 考生所在省份
- 考生预估分数

预约成功后，数据会写入 MySQL 的 `reservation` 表。可以使用以下 SQL 查看最新预约记录：

```sql
SELECT *
FROM reservation
ORDER BY id DESC
LIMIT 20;
```

## 并发保护

聊天接口对大模型调用链路做了轻量保护：

- **全局并发闸门**：通过 `AI_MAX_CONCURRENT_REQUESTS` 控制同时进入模型链路的请求数量。
- **单用户限流**：通过 `AI_USER_RATE_LIMIT` 和 `AI_USER_RATE_WINDOW_SECONDS` 限制同一会话窗口内的提问频率。
- **请求超时**：通过 `AI_REQUEST_TIMEOUT_SECONDS` 控制单次请求最大等待时间。
- **上游降级**：当模型平台超时、429 或异常时，返回用户可理解的友好提示。

当前实现适合单应用实例。如果部署为多实例，单用户限流和并发计数可以进一步迁移到 Redis，实现多节点共享状态。

## 测试

运行单元测试：

```bash
mvn test
```

当前测试覆盖：

- 预约服务参数校验
- 预约工具异常兜底
- 聊天接口并发闸门
- 单用户限流逻辑

## 注意事项

- 不要将真实 API Key、数据库密码或 `.env` 文件提交到 GitHub。
- `application.yml` 中的数据库、Redis 和 API Key 配置均支持环境变量覆盖。
- 知识库 PDF 当前作为平台侧资料维护，不开放普通用户上传。
- RAG 导入建议作为初始化或管理员维护流程执行，不建议每次普通启动都开启。

