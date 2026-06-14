# AI志愿填报顾问

一个面向高考志愿填报场景的 AI 咨询项目。项目基于 Spring Boot、LangChain4j、DeepSeek、通义千问 Embedding、Redis 和 MySQL，实现流式对话、PDF 知识库问答、多轮会话记忆，以及通过 AI 工具调用完成预约单创建和查询。

## 功能亮点

- 流式对话：使用 WebFlux `Flux` 返回大模型流式响应，降低首字等待时间。
- 多轮记忆：使用 Redis 持久化 LangChain4j 会话记忆，支持按 `memoryId` 隔离不同会话。
- RAG 问答：加载高校和专业相关 PDF，向量化后写入 Redis 向量库，回答时进行知识库检索增强。
- 工具调用：通过 LangChain4j Tool Calling 打通 AI 对话和 MySQL 预约业务。
- 并发保护：针对大模型 API 调用增加全局并发闸门、单用户限流、超时和 429 降级提示。
- 工程化配置：API Key、数据库、Redis、RAG 导入开关都支持环境变量配置，避免敏感信息写入代码。

## 技术栈

- Java 17
- Spring Boot 3.5
- Spring WebFlux
- LangChain4j
- DeepSeek Chat Model
- 通义千问 Embedding
- Redis / Redis Vector Store
- MySQL / MyBatis
- Vue 3 静态页面

## 架构

```mermaid
flowchart LR
    User["用户浏览器"] --> Web["Vue 聊天页面"]
    Web --> Controller["ChatController"]
    Controller --> Guard["并发闸门 / 单用户限流"]
    Guard --> AI["LangChain4j AiService"]
    AI --> LLM["DeepSeek Chat / Streaming Chat"]
    AI --> Retriever["RAG ContentRetriever"]
    Retriever --> Vector["Redis 向量库"]
    AI --> Memory["Redis 会话记忆"]
    AI --> Tool["ReservationTool"]
    Tool --> Service["ReservationService"]
    Service --> DB["MySQL reservation 表"]
    PDF["PDF 知识库"] --> Ingest["可选启动导入"]
    Ingest --> Vector
```

## 启动前准备

1. 安装 JDK 17、Maven、MySQL、Redis。
2. 创建数据库表：

```bash
mysql -u root -p < docs/schema.sql
```

3. 配置环境变量。Windows PowerShell 示例：

```powershell
$env:DEEPSEEK_API_KEY="你的DeepSeek Key"
$env:DASHSCOPE_API_KEY="你的通义千问Key"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="你的MySQL密码"
$env:AI_MAX_CONCURRENT_REQUESTS="20"
$env:AI_USER_RATE_LIMIT="5"
$env:AI_USER_RATE_WINDOW_SECONDS="60"
$env:AI_REQUEST_TIMEOUT_SECONDS="60"
```

首次导入 PDF 知识库时，额外设置：

```powershell
$env:RAG_INGEST_ON_STARTUP="true"
```

导入成功后建议改回 `false`，避免每次启动重复向量化。

知识库资料由平台侧维护，当前项目不面向普通用户开放 PDF 上传。线上用户请求只执行问题向量化、Redis 向量检索和大模型回答；PDF 解析、切分、Embedding 生成和向量入库建议作为部署或管理员维护流程执行。

## 启动项目

```bash
mvn spring-boot:run
```

启动后访问：

```text
http://localhost:8080
```

## 接口说明

推荐使用 POST 调用聊天接口：

```http
POST /chat
Content-Type: application/json

{
  "memoryId": "demo-session",
  "message": "请介绍一下西安交通大学适合哪些分数段的考生"
}
```

项目仍保留 GET `/chat?memoryId=...&message=...`，用于兼容旧调用方式。

## 并发保护

当前聊天接口内置三类保护：

- 全局并发闸门：通过 `AI_MAX_CONCURRENT_REQUESTS` 控制同时进入大模型调用链路的请求数，超过后返回“当前咨询人数较多”。
- 单用户限流：通过 `AI_USER_RATE_LIMIT` 和 `AI_USER_RATE_WINDOW_SECONDS` 控制同一 `memoryId` 在一个时间窗口内的提问次数。
- 超时和 429 降级：通过 `AI_REQUEST_TIMEOUT_SECONDS` 控制单次响应等待时间；当大模型平台超时或返回限流错误时，给用户返回友好提示。

这些保护是单应用实例内的轻量实现。若后续多实例部署，可将限流计数迁移到 Redis，保证多台服务共享同一套限流状态。

## 简历描述参考

可写成：

> 基于 Spring Boot + LangChain4j 开发 AI 志愿填报顾问系统，集成 DeepSeek 流式对话、Redis 会话记忆、Redis 向量库 RAG 检索和 MySQL 预约业务。通过 Tool Calling 实现 AI 对话驱动预约单创建/查询，并将 PDF 高校资料向量化用于知识增强问答；针对大模型 API 调用增加全局并发闸门、单用户限流、超时和 429 降级处理，同时优化配置安全、接口校验、单元测试和 GitHub 项目文档。

## 高并发与扩展说明

当前项目没有引入 RabbitMQ、Kafka 或 RocketMQ。原因是实时聊天链路需要用户等待流式响应，消息队列不适合作为主链路；平台知识库也应由后端或管理员预先维护，不是普通用户高频上传的业务。

如果后续后台管理端需要频繁批量更新知识库，可以再把资料解析、切分、Embedding 生成和向量入库设计成管理员侧的异步任务；在当前项目范围内，重点放在聊天接口的并发保护和大模型 API 降级处理。
