# AI志愿填报顾问

一个面向高考志愿填报场景的 AI 咨询项目。项目基于 Spring Boot、LangChain4j、DeepSeek、通义千问 Embedding、Redis 和 MySQL，实现流式对话、PDF 知识库问答、多轮会话记忆，以及通过 AI 工具调用完成预约单创建和查询。

## 功能亮点

- 流式对话：使用 WebFlux `Flux` 返回大模型流式响应，降低首字等待时间。
- 多轮记忆：使用 Redis 持久化 LangChain4j 会话记忆，支持按 `memoryId` 隔离不同会话。
- RAG 问答：加载高校和专业相关 PDF，向量化后写入 Redis 向量库，回答时进行知识库检索增强。
- 工具调用：通过 LangChain4j Tool Calling 打通 AI 对话和 MySQL 预约业务。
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
    Controller --> AI["LangChain4j AiService"]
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
```

首次导入 PDF 知识库时，额外设置：

```powershell
$env:RAG_INGEST_ON_STARTUP="true"
```

导入成功后建议改回 `false`，避免每次启动重复向量化。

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

## 简历描述参考

可写成：

> 基于 Spring Boot + LangChain4j 开发 AI 志愿填报顾问系统，集成 DeepSeek 流式对话、Redis 会话记忆、Redis 向量库 RAG 检索和 MySQL 预约业务。通过 Tool Calling 实现 AI 对话驱动预约单创建/查询，并将 PDF 高校资料向量化用于知识增强问答；同时优化配置安全、接口校验、单元测试和 GitHub 项目文档。

## 高并发与扩展说明

当前项目没有引入 RabbitMQ、Kafka 或 RocketMQ。已有的 WebFlux 流式响应主要解决 AI 输出等待体验，不等同于消息队列削峰。

如果要继续增强高并发能力，推荐把“PDF 上传、解析、向量化、入库”改为异步任务，通过消息队列削峰，由后台消费者完成知识库导入。
