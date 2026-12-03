# KnowNexus 开发规范

本文档描述当前仓库的实际结构、分层边界、配置约定和交付检查项。修改代码前先阅读本文档；如果代码结构发生变化，应同步更新本文档。

## 项目概况

- 项目名称：KnowNexus
- 类型：单模块 Spring Boot 后端服务
- 开发运行 JDK：21（`pom.xml` 未显式设置 `java.version`，当前 Spring Boot 父工程实际编译目标为 Java 17；使用 Java 21 语法前应先明确配置并验证编译目标）
- Spring Boot：3.5.6
- 构建工具：Maven
- 应用入口：`cn.lwccxy.knownexus.KnowNexusApplication`
- 默认端口：`8082`（以 `src/main/resources/config/application.yml` 为准）
- 默认数据库：MySQL `knowhub`（连接地址和账号必须通过本地配置或环境变量提供）
- 数据库初始化脚本：`sql/init.sql`

项目当前已使用或在 `pom.xml` 中声明的主要组件包括 Spring Web、MyBatis-Plus、MySQL、Druid、Redis/Redisson、Sa-Token、Lombok、MapStruct、LangChain4j、MinIO、EasyExcel、XXL-Job 和 Fastjson2。新增依赖前先确认现有依赖是否已经提供相同能力，并固定可验证的版本。

## 目录和分层

源码根包为 `src/main/java/cn/lwccxy/knownexus/`：

- `business/`：知识库、文档、检索等业务模块。
- `business/document/`：文档上传、版本和分块处理；`domain/dto` 接收版本分块请求，分块事务提交后由 `DocumentAsyncConfiguration` 的专用线程池执行向量化，历史版本处理不得修改当前激活指针。
- `business/chat/`：会话、消息展示 CRUD 和 RAG 对话流式接口；`conversation` 与 `message` 分别提供 DTO/VO、Entity、Mapper、Service 和 Controller，`ChatController` 与 `ChatStreamService` 负责 SSE 流式生成及消息落库。流式入口在请求线程校验身份并提交任务，完整 RAG 前置流程由 `ChatAsyncConfiguration` 的专用有界线程池执行，后台持久化显式沿用已认证的用户作用域。
- `rag/`：LangChain4j RAG 意图识别、查询改写和检索编排适配；前置识别器使用当前问题与已认证会话最近十条消息，校验 `intent`、`reasoning`、`confidence` 三字段 JSON，失败时继续知识检索。`CHAT` 分支按既有 SSE 协议推送固定回答并落库，随后失效会话记忆缓存；`KNOWLEDGE_RETRIEVAL` 分支继续原有 RAG 流程。查询改写器从 `Query` 元数据读取会话记忆，保留原查询元数据并记录模型调用指标。
- `system/`：用户、角色、部门和认证等系统模块；按数据库表职责拆分：`system/auth/` 负责注册、登录、登出、当前用户会话及跨模块授权策略，`system/user/` 负责 `users` 和 `user_roles`，`system/role/` 负责 `roles` 和 `role_departments`，`system/department/` 负责 `departments`。各表模块分别提供自己的 Entity、Mapper、DTO/VO、Service 和 Controller；跨表关联放在主要实体归属模块中维护。
- `common/response/`：统一响应对象，如 `Response`、`PageResponse`。
- `common/exception/`：业务异常及异常接口。
- `common/utils/`：跨模块通用工具；只有至少两个模块复用时才放入这里。
- `config/`：全局异常处理、框架和基础设施配置。
- `src/main/resources/config/`：Spring 配置文件。
- `src/main/resources/mapper/`：MyBatis-Plus 自定义 Mapper XML（新增 XML 时按模块划分子目录）。
- `src/test/java/`：单元测试和 Spring 测试。
- `sql/`：数据库初始化脚本和独立迁移脚本。
- `doc/`：项目文档，不存放密码、Token 或生产导出数据。

每个业务模块按以下边界组织代码：

- `controller`：只负责 HTTP 参数接收、校验触发和响应返回，不编写业务流程。
- `domain/dto`：接收请求的 DTO/Form，只表达接口输入，不直接映射数据库表。
- `domain/vo`：返回给前端的视图对象，只表达接口输出，不直接暴露 Entity。
- `domain/entity`：当前模块对应的数据库实体，只映射表字段和持久化元数据。
- `mapper`：数据库访问接口和必要的 XML 查询。
- `service`：业务规则、事务边界、权限校验、状态流转和 DTO/Entity/VO 转换。

DTO、VO、Entity 统一使用 Lombok 简化无业务逻辑的访问方法；存在参数归一化、派生字段或其他业务行为时，才手写方法。不要为了“预留”而创建空类或把跨模块业务放入 `common`。

## 接口和数据约定

1. 接口成功和失败响应优先使用 `cn.lwccxy.knownexus.common.response.Response` 或 `PageResponse`，保持现有字段、成功标识和错误信息结构。
2. 请求对象使用独立 DTO/Form，并在边界层使用 Jakarta Validation；新增校验依赖前先确认 `pom.xml` 是否已直接提供 `spring-boot-starter-validation`。
3. 返回对象使用 VO。禁止把数据库 Entity、Mapper 或内部异常对象直接作为接口返回值。
4. 分页接口统一明确页码、页大小、总记录数和总页数，并限制页大小上限。
5. JSON 字段命名遵循现有接口约定；数据库字段使用下划线命名，Java 属性使用驼峰命名，并依赖 MyBatis-Plus 的映射配置完成转换。
6. 日期、时间、枚举和状态字段在 DTO、Entity、VO 之间显式转换，避免依赖隐式字符串转换。
7. 错误由统一异常处理器转换为 `Response`；不要在 Controller 中重复拼装同一套错误结构，也不要向客户端返回堆栈和敏感信息。

## 数据库和持久化

- 真实表结构以 `sql/init.sql` 和目标数据库为准，不能只根据 Entity 猜测字段、索引、约束或软删除规则。
- 当前初始化脚本包含 `users`、`roles`、`user_roles`、`departments`、`role_departments`、`document`、`document_version`、`document_segment`、`document_acl` 和 `table_meta` 等表。新增 Entity、Mapper 查询列和 SQL 必须与实际表结构一致。
- 数据库变更必须同时更新 `sql/init.sql`，并为已存在环境提供独立、带执行顺序和回滚说明的迁移脚本。不要在应用启动时执行 `ALTER TABLE`、删表、删数据或其他破坏性操作。
- `user_roles.department_id` 允许为 `NULL` 时，MySQL 唯一索引不会阻止同一用户和角色的多条 `NULL` 作用域记录；需要唯一约束时，使用生成列归一化全局作用域并同步维护初始化脚本和迁移脚本。
- 写入、更新和删除应明确事务边界；涉及缓存、搜索索引、对象存储或异步任务时，必须说明一致性策略、失败补偿和旧 key/旧索引清理方式。
- SQL 中不得提交密码、Token、真实个人信息或生产数据。初始化脚本只保留可公开的结构和必要的演示数据。

## 配置和安全

- `src/main/resources/config/application.yml` 只能保存不敏感的默认配置和环境变量占位符；本地覆盖使用被 `.gitignore` 忽略的 `application-local.yml` 或环境变量。
- 数据库、Redis、对象存储、第三方 API、Sa-Token、DingTalk 等账号、密码、Token、私钥和证书不得提交到 Git。发现已跟踪的敏感值时，先清理文件和 Git 索引，并按需轮换凭据。
- `application-sample.yml` 或 `.env.example` 只提供字段示例和占位符，不提供可用密码。
- 用户密码必须使用 BCrypt 等经验证的单向密码哈希保存和校验；禁止明文回退、明文日志和密码字段进入 VO。Sa-Token 会话必须持久化到 Redis，Redis 不可用时受保护请求必须失败关闭。
- 固定开发管理员凭据只能通过被 `.gitignore` 忽略的本地配置提供；共享配置、SQL、源码、测试和示例配置不得含可用凭据。非本地环境必须显式提供管理员初始化凭据。
- 日志不得输出密码、Token、完整手机号、身份证号、文件内容或其他敏感数据。排查 SQL 时临时提高日志级别，验证后恢复。

## 编码和注释

- 新增或修改代码中的注释使用中文；类名、方法名、变量名和其他标识符使用英文。
- 每个手写方法（包括构造方法、私有方法和测试方法）上方添加简短 Javadoc，说明职责、参数、返回值、异常和关键约束；接口方法同样需要说明。
- 方法体中只为关键业务步骤添加注释，重点解释权限校验、事务边界、状态流转、并发控制、持久化、缓存同步和异常处理的原因，不要复述显而易见的代码。
- 修改逻辑时同步维护注释，避免注释描述与实现不一致。Lombok 自动生成的方法无需补充注释。
- 认证与 RBAC 代码的 Javadoc 和关键行内注释必须说明权限边界、角色/部门作用域、事务一致性、会话撤销、密码哈希和幂等初始化等安全约束；测试方法同样添加简短中文 Javadoc。
- 优先复用现有 Spring、MyBatis-Plus、响应和异常处理设施，避免引入重复基础设施或无关重构。

## 开发和验证流程

1. 先阅读目标模块、响应类、异常处理器、Entity、Mapper、Service、Controller 和对应 SQL；确认当前工作区已有改动，不覆盖他人修改。
2. 按“领域对象/DTO、Entity 和 Mapper → Service → Controller → 测试”的顺序实现，并同步考虑缓存、索引和事务影响。
3. 对分支、边界条件、权限和数据转换补充有实际价值的测试；接口行为变化时补充 Web 层测试。
4. 使用仓库指定的 Java 和 Maven：

   ```powershell
   & 'E:\environment\java\21\bin\java.exe' -version
   & 'E:\maven\apache-maven-3.9.12\bin\mvn.cmd' test
   & 'E:\maven\apache-maven-3.9.12\bin\mvn.cmd' -DskipTests compile
   ```

5. 修改依赖、配置、Mapper、Entity、数据库字段或启动流程时，额外执行 `clean test` 和 `clean package`。启动验证前确认 MySQL/Redis 已按本地配置运行，数据库已执行 `sql/init.sql`，并检查端口 `8082`。
6. 提交前检查 `git diff`、`git status`、敏感信息和被 `.gitignore` 忽略的文件；确认没有提交 `target/`、IDE 文件、日志、本地配置、密钥或无关改动。

## Git 协作约定

- 只提交源码、测试、SQL 结构/迁移、文档和不含敏感信息的示例配置。
- `.gitignore` 已覆盖 Maven 构建产物、IDE 配置、日志、临时文件、本地配置、证书和本地数据库文件；被 Git 跟踪的文件即使后来加入忽略规则仍需使用 `git rm --cached <文件>` 清理索引。
- 修改范围保持聚焦。不要使用强制重置、覆盖或删除命令处理不属于本任务的改动。
