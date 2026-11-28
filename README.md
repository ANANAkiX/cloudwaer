# Cloudwaer

**学习 / 交流向的集合平台底座** —— 认证、RBAC、网关、文件中心、全局设置、站内信、全局检索由平台统一提供；其上以独立模块扩展博客、自研工作流、知识库、代码生成等业务。

| | |
|---|---|
| 🌐 产品入口 | [https://www.cloudwaer.cn/](https://www.cloudwaer.cn/) |
| 🛠 管理端 | [https://admin.cloudwaer.cn/](https://admin.cloudwaer.cn/) |
| 📝 博客前台 | [https://blog.cloudwaer.cn/](https://blog.cloudwaer.cn/) |
| 技术栈 | Java 17 · Spring Boot 3.2 · Spring Cloud 2023 · MyBatis-Plus · MySQL · Redis |
| 配套前端 | [cloudwaer-ui](https://github.com/ANANAkiX/cloudwaer-ui) · [cloudwaer-blog-ui](https://github.com/ANANAkiX/cloudwaer-blog-ui) |

---

## 在线预览

| 端 | 地址 | 说明 |
|----|------|------|
| 产品门户 | https://www.cloudwaer.cn/ | 各端入口与开源仓库导航 |
| 管理后台 | https://admin.cloudwaer.cn/ | 用户/角色/权限、工作流、博客治理、知识库、代码生成 |
| 博客前台 | https://blog.cloudwaer.cn/ | 文章阅读、微论坛、写作与个人中心 |

### 界面预览

**管理端 · 工作流模型设计**

![管理端工作流](docs/screenshots/admin-workflow.png)

**管理端 · 博客文章管理（卡片）**

![文章管理](docs/screenshots/admin-blog.png)

**博客前台 · 首页**

![博客首页](docs/screenshots/blog-home.png)

**博客前台 · 文章详情**

![文章详情](docs/screenshots/blog-article.png)

更多截图见 [`docs/screenshots/`](docs/screenshots/)。

---

## 功能亮点

- **平台能力**
  - 可插拔登录（账号密码 / 邮箱 / GitHub OAuth）+ 多端 Token 隔离（`clientId: admin | blog`）
  - RBAC：`@PermissionCode` ↔ SQL 种子 ↔ 前端按钮码三方一致；角色变更热刷新在线 Token
  - 多数据源路由（单体 boot 一进程多库）、动态网关路由、文件中心 / OSS、全局动态设置、站内信 WebSocket
  - **全局检索**（`Ctrl+Shift+S`）：按模块聚合命中，`@blog` / `@wiki` / `@admin` 过滤，检索源可配置
- **自研工作流**
  - 自由画布 + 拖拽表单；10 种节点（会签/或签、条件、并行、定时、触发器、子流程…）
  - 版本控制、节点动作/监听器、流程监控与任务中心
- **博客业务**
  - Markdown 文章、标签/分类/合集、热度、审核中心、站点配置驱动前台
  - 微论坛话题、两级评论、点赞、博客主申请与行级隔离
- **知识库 / 代码生成**
  - Wiki 空间与文档树、分享链接
  - 连接目标库 → 表单配置 → 生成后端/前端/权限代码

---

## 仓库结构

```text
cloudwaer/                          # 本仓库（后端）
├── cloudwaer-common/               # core / security / datasource / log / swagger / redis / ws
├── cloudwaer-authentication/       # 登录、注册、OAuth
├── cloudwaer-gateway/              # 微服务网关（reactive）
├── cloudwaer-admin/                # RBAC、用户、全局设置、站内信、文件中心
├── cloudwaer-integration-serve/
│   ├── cloudwaer-workflow/         # 自研工作流
│   ├── cloudwaer-search/           # 全局检索
│   ├── cloudwaer-blog/             # 博客
│   ├── cloudwaer-wiki/             # 知识库
│   ├── cloudwaer-codegen/          # 代码生成
│   └── cloudwaer-qa|learn|res/     # 业务骨架
├── cloudwaer-boot/                 # 单体启动（本地默认，:9999）
├── db/                             # 全量 SQL + db/changes/ 增量
└── docs/                           # 项目文档与截图
```

| 仓库 | 角色 | 默认端口 |
|------|------|----------|
| **cloudwaer**（本仓） | 后端 API | boot **9999** |
| [cloudwaer-ui](https://github.com/ANANAkiX/cloudwaer-ui) | 管理端 | **4000** |
| [cloudwaer-blog-ui](https://github.com/ANANAkiX/cloudwaer-blog-ui) | 博客前台 | **4100** |

---

## 快速开始（单体 · 推荐本地）

> 需要：JDK 17+、Maven 3.6+、Node 18+、MySQL 8、Redis 6。**无需 Nacos。**

### 1. 初始化数据库

```bash
# 按需导入（至少 cloudwaer + 业务库）
mysql -uroot -p < db/cloudwaer.sql
mysql -uroot -p < db/cloudwaer_workflow.sql   # 若存在
mysql -uroot -p < db/cloudwaer_blog.sql
mysql -uroot -p < db/cloudwaer_wiki.sql
mysql -uroot -p < db/cloudwaer_search.sql
mysql -uroot -p < db/cloudwaer_codegen_config.sql
```

> 全量脚本以 `db/*.sql` 为准；增量变更放 `db/changes/作用-时间.sql`。

### 2. 配置并启动后端

编辑 `cloudwaer-boot/src/main/resources/application.yml` 中的 MySQL / Redis 连接，然后：

```bash
mvn -pl cloudwaer-boot -am -DskipTests package
java -jar cloudwaer-boot/target/cloudwaer-boot-1.0.0.jar
# → http://localhost:9999
```

### 3. 启动前端

```bash
# 管理端
cd ../cloudwaer-ui && npm install && npm run dev     # :4000

# 博客前台
cd ../cloudwaer-blog-ui && npm install && npm run dev  # :4100
```

前端 `.env` 中 `VITE_GATEWAY_ORIGIN` 指向后端（默认 `http://localhost:9999`）。

### 4. 微服务模式（可选）

1. 启动 Nacos，导入 `db/cloudwaer_config.sql` 或控制台配置  
2. 启动顺序：**Authentication → Admin-Serve → 业务 Serve → Gateway（最后）**  
3. 动态路由来自 `/admin/gateway-route/list`；业务前缀 **勿加 StripPrefix**

---

## 构建与校验

```bash
# 后端（在 cloudwaer/ 下）
mvn -DskipTests clean package
mvn -DskipTests spring-javaformat:apply   # 格式化
bash scripts/check-rbac.sh                # RBAC 注解/种子/前端码比对

# 管理端
cd ../cloudwaer-ui && npm run build && npm run typecheck
```

---

## 数据库

| 脚本 | 库 | 说明 |
|------|-----|------|
| `db/cloudwaer.sql` | `cloudwaer` | 平台 `sys_*`、网关路由、权限种子 |
| `db/cloudwaer_workflow.sql` | `cloudwaer_workflow` | 自研工作流 `wf_*` |
| `db/cloudwaer_blog.sql` | `cloudwaer_blog` | 博客 `blog_*` |
| `db/cloudwaer_wiki.sql` | `cloudwaer_wiki` | 知识库 |
| `db/cloudwaer_search.sql` | `cloudwaer_search` | 全局检索源 |
| `db/cloudwaer_codegen_config.sql` | `cloudwaer_codegen_config` | 代码生成连接/表单 |
| `db/cloudwaer_config.sql` | Nacos 存储 | 仅微服务模式 |

**不存在** `sql/init.sql`；请勿依赖过时的 `nacos-config-example/`。

---

## 关键约定

| 主题 | 约定 |
|------|------|
| 运行模式 | 单体 boot 与微服务**互斥**；本地默认单体 |
| Token | 对外 UUID + `X-Client-Id`；admin / blog 两端不通用 |
| RBAC | `模块:资源:动作`；注解 ↔ SQL ↔ `permission.ts` 三方一致 |
| 业务库 | 一模块一库；文件元数据在平台库 `sys_file` |
| 网关 | 业务路径保留前缀（`/workflow/**`、`/blog/**`、`/search/**`…） |
| 工作流 | 仅 `cloudwaer-workflow`；旧 Flowable 已移除 |

启动与结构详见 [`PROJECT_GUIDE.md`](PROJECT_GUIDE.md)；截图见 [`docs/screenshots/`](docs/screenshots/)。

---

## 相关链接

- 管理端源码：[ANANAkiX/cloudwaer-ui](https://github.com/ANANAkiX/cloudwaer-ui)
- 博客前台源码：[ANANAkiX/cloudwaer-blog-ui](https://github.com/ANANAkiX/cloudwaer-blog-ui)
- 产品入口：[https://www.cloudwaer.cn/](https://www.cloudwaer.cn/)

---

## License

以仓库内开源协议与站点 [开源协议页](https://www.cloudwaer.cn/License) 为准。
