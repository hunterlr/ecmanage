<div align="center">

# ecmanage · 电商管理系统

**基于 [lingxiao](https://github.com/hunterlr/lingxiao) 基座搭建的内部电商管理系统：店铺、产品、客户、工单一次管好**

An internal e-commerce management system built on the [lingxiao](https://github.com/hunterlr/lingxiao) admin foundation: shops, products, customers and work orders in one place.

[![Base](https://img.shields.io/badge/基座-lingxiao-2f6fed)](https://github.com/hunterlr/lingxiao)
[![JDK](https://img.shields.io/badge/JDK-8-blue)](https://www.java.com)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F)](pom.xml)
[![Vue](https://img.shields.io/badge/Vue-3.5-42B883)](lx-ui-admin/package.json)
[![MySQL](https://img.shields.io/badge/MySQL-5.7%20%7C%208.0-4479A1)](docs/33-ecommerce-usage.md)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

[English](#english) · [中文](#中文)

</div>

---

## English

### What it is

ecmanage is an admin system for a small e-commerce operations team. It keeps track of the companies and individual / sole-proprietor subjects behind your shops, the shops you run, the products you sell, your customers, and the work orders your team handles for each product.

It is **built on the lingxiao admin foundation** and reuses everything the foundation provides: login and RBAC down to buttons, the file center, dictionaries, runtime settings, scheduled jobs, the code generator, and Flyway migrations. This repository adds one business module, `lx-module-ec`, on top of it.

| Page | What you manage |
|---|---|
| Companies | Company name, contact, phone, unified social credit code, enabled flag |
| Individuals / sole proprietors | Shared page filtered by subject type; name, contact, phone, credit code, enabled flag |
| Shops | Shop name, subject type and subject, platform, link, owner, enabled flag |
| Task types | The subject of a work order, with a default due period |
| Products | Code, name, specification, article number, factory, retail / min / max price |
| Sales info | Purchase prices per supplier, competitor prices and sales, selling points, material status, images |
| Customers | Your shop, Wangwang ID, contact, region, linked products, repurchase count, payment date |
| Work orders | Shop, product, link, task type, notes, status, priority, due date, assignee, attachments |

![Work orders](docs/images/ec-01-workorder.png)

### Highlights

- **Work orders** can be changed in place from the list. Overdue and due-today orders are highlighted. A detail drawer shows every field. Select several rows to assign, change status or delete in bulk. The due date is filled in automatically from the task type.
- **Sales info** allows any number of purchase prices and competitor prices, and multiple images per product.
- **Subjects** manage companies and individuals / sole proprietors; every shop belongs to one subject. Disabling a subject disables its shops, and re-enabling the subject does not restore them automatically. Uniqueness checks on shop, company and personal names are intentionally not enforced yet.
- **Excel import and export** for products, customers and work orders. The whole file is validated first. If any row fails, nothing is imported and every error is reported with its row number. Customer and work order templates include a Platform column and match shops by name + platform.
- **Platforms are a dictionary.** Add or remove platforms in the admin UI without changing code.
- **Chinese and English UI.**

More screenshots: [products](docs/images/ec-02-product.png) · [shops](docs/images/ec-03-shop.png) · [customers](docs/images/ec-04-customer.png) · [sales info](docs/images/ec-05-sales.png) · [login](docs/images/ec-06-login.png)

### Relationship with lingxiao

| Aspect | This repository |
|---|---|
| Code base | Copied from lingxiao at commit `73bb29a`. This repository has its own history and does not include lingxiao's commits |
| Business module | Adds `lx-modules/lx-module-ec` |
| Disabled modules | CMS, workflow and member are switched off. The portal and mobile front ends are not started |
| Fixed in this repository | 19 beans in CMS, member and workflow lacked the module switch annotation, so disabling those modules broke startup. The navbar bell no longer polls a disabled workflow API |

The foundation's own documentation stays in `docs/` (numbered `01` to `31`). Documentation specific to this project:

| Document | Content |
|---|---|
| [docs/33-ecommerce-usage.md](docs/33-ecommerce-usage.md) | User guide: every page, Excel rules, permissions, configuration |
| [AGENTS.md](AGENTS.md) | Repository conventions and ID ranges |

### Requirements

| Tool | Version |
|---|---|
| JDK | 8 |
| Maven | 3.6 or later |
| Node.js | 18 or later |
| MySQL | 5.7 or 8.0 |

MySQL is the only database that has been verified.

### Quick start

**1. Create the database**

```sql
CREATE DATABASE IF NOT EXISTS ecmanage DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

Tables are created automatically by Flyway on the first start. You do not import any SQL file by hand.

**2. Build**

```bash
mvn -DskipTests package
cd lx-ui-admin && npm ci
```

**3. Start the backend**

The database password is never stored in the repository. Pass it through an environment variable.

```bash
export DB_PASSWORD=your-password      # Windows PowerShell: $env:DB_PASSWORD = "your-password"
java -jar lx-boot/target/lingxiao.jar
```

The backend listens on port `8080`.

**4. Start the admin UI**

```bash
cd lx-ui-admin
npm run dev
```

Open <http://127.0.0.1:5173> and sign in with `admin / admin123`. Change the password after the first sign-in.

On Windows you can start and stop both processes with a script instead:

```powershell
.\tools\dev-start.ps1 -DbPassword your-password
.\tools\dev-stop.ps1
```

### Configuration

Database connection and module switches live in `lx-boot/src/main/resources/application.yml`. Every value can be overridden with an environment variable or a command line argument.

| Setting | Default | Description |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` | `127.0.0.1`, `3306`, `ecmanage`, `root` | Database connection |
| `DB_PASSWORD` | none, required | Database password |
| `lx.module.modules.ec.enabled` | `true` | E-commerce module. Off means API returns 404, menus are hidden, `ec_*` tables are not migrated |
| `lx.module.modules.cms.enabled` | `false` | CMS, switched off |
| `lx.module.modules.member.enabled` | `false` | Member portal, switched off |
| `lx.module.modules.workflow.enabled` | `false` | Workflow, switched off |
| `lx.app.name` | `电商管理系统` | Name shown in the admin UI |
| `lx.file.local-path` | `./data/upload` | Upload directory |
| `lx.captcha.enabled` | `true` | Login captcha |

Module switches and database settings need a restart.

### Testing

**Backend unit tests**

```bash
mvn test
```

448 tests in 75 classes should pass. 44 of them belong to the e-commerce module and cover subjects, shop rules, work order rules and Excel import validation. The tests do not start Spring and do not need a database.

To run only the e-commerce module:

```bash
mvn -pl lx-modules/lx-module-ec -am test
```

**Admin UI**

```bash
cd lx-ui-admin
npm run build
node scripts/check-i18n-keys.mjs
```

The build must succeed and the i18n check must print `missing=none`.

**Check that disabled modules stay disabled**

With the backend running and CMS, member and workflow switched off, these URLs must return `404`:

| URL | Module |
|---|---|
| `/api/admin/cms/site/list` | CMS |
| `/api/admin/member/user/list` | Member |
| `/api/admin/workflow/process/list` | Workflow |

After signing in, the sidebar must not list these modules, and no red error toast may appear.

**Check the business flows by hand**

1. Create a company or individual subject, then create a shop belonging to it. Create a task type with a default due period, and a product.
2. Click "Sales info" next to the product. Add two purchase prices and save.
3. Create a customer linked to the shop and the product.
4. Create a work order. The due date is filled in from the task type.
5. Change the status from the list. Completed orders record a finish time.
6. Create an order due yesterday. It shows as overdue in red.
7. Select several orders and assign them in bulk.
8. Export products, download the import template, then import the template. It is rejected because it contains only the example row.

The full checklist is in [docs/33-ecommerce-usage.md](docs/33-ecommerce-usage.md).

### Project structure

```
├── lx-boot/           Spring Boot application and configuration
├── lx-common/         Shared libraries: result types, security, MyBatis, logging
├── lx-framework/      Auto-configuration and module switches
├── lx-modules/
│   ├── lx-module-ec/  E-commerce module (this repository)
│   ├── lx-module-system/, lx-module-file/, lx-module-job/, ...   Foundation modules
├── lx-ui-admin/       Admin UI (Vue 3 + Element Plus)
├── tools/             dev-start.ps1, dev-stop.ps1, SQL converters
└── docs/              Documentation
```

The e-commerce module:

```
lx-modules/lx-module-ec/src/main/java/com/lingxiao/modules/ec
├── controller/    REST API under /api/admin/ec
├── service/       Business rules and Excel import / export
├── mapper/        MyBatis-Plus mappers
├── entity/        Entities mapped to ec_* tables
├── dto/           Request and response objects
└── util/          JSON helpers
```

### Permissions

Every page has `list`, `add`, `edit` and `remove` permissions. Products, customers and work orders also have `import` and `export`. Work orders have `assign`, which controls changing status and bulk assignment. The built-in administrator has all permissions. Grant them to other roles under System → Roles.

### Known limitations

- Orders, stock, purchasing and accounting are not covered.
- Images and attachments can be uploaded but cannot yet be picked from the file library.
- Only MySQL has been verified. PostgreSQL and Dameng migration scripts for the e-commerce module (V57, V58 and V202612271200) have been generated, but have not been verified against real PostgreSQL or Dameng databases.
- Uniqueness checks for shop name + platform, company name and personal name are not implemented yet by product decision.

### License

[MIT](LICENSE)

---

## 中文

### 这是什么

ecmanage 是一个给电商运营团队使用的内部管理系统，用来管理店铺所属的公司 / 个人 / 个体户主体、店铺、产品、客户，以及团队为每个产品处理的工单。

它**基于 lingxiao 后台基座搭建**，登录、按钮级权限、文件中心、字典、参数设置、定时任务、代码生成、数据库迁移都直接使用基座提供的能力。本仓库在基座之上只新增了一个业务模块 `lx-module-ec`。

| 页面 | 管理的内容 |
|---|---|
| 公司管理 | 公司名称、联系人、电话、统一社会信用代码、是否启用 |
| 个人 / 个体户 | 两类主体共用一页按类型筛选；姓名 / 字号名称、联系人、电话、信用代码、是否启用 |
| 店铺管理 | 店铺名称、主体类型与所属主体、平台、链接、负责人、是否启用 |
| 任务类型 | 工单的项目内容，以及默认的截止天数 |
| 产品管理 | 编码、名称、规格、文号、厂家、零售价、最低价、最高价 |
| 销售信息 | 各供应商的采购价、同行价格和销量、卖点、素材状况、图片 |
| 客户档案 | 我方店铺、旺旺号、联系方式、区域、关联产品、复购次数、付款日期 |
| 产品工单 | 店铺、产品、链接、任务类型、执行内容、状态、优先级、截止日期、责任人、附件 |

![产品工单](docs/images/ec-01-workorder.png)

### 主要特点

- **工单**可以在列表里直接改状态。逾期和当天到期的工单会用颜色标出。点击一行可以查看全部字段。勾选多行后可以批量指派、批量改状态、批量删除。新建时按任务类型自动带出截止日期。
- **销售信息**的采购价和同行价可以加任意多行，每个产品可以上传多张图片。
- **主体管理**覆盖公司、个人 / 个体户，每个店铺必须归属一个主体。停用主体会联动停用其下店铺，重新启用不会自动恢复。店铺名、公司名、个人名暂不校验唯一性。
- **Excel 导入导出**覆盖产品、客户和工单。导入时先整批校验，只要有一行出错就整批不导入，并逐行列出行号和原因。客户和工单模板增加「平台」列，按店铺名 + 平台匹配。
- **平台用字典维护**，在后台就能增删平台，不用改代码。
- **界面支持中英文**。

更多截图：[产品管理](docs/images/ec-02-product.png) · [店铺管理](docs/images/ec-03-shop.png) · [客户档案](docs/images/ec-04-customer.png) · [销售信息](docs/images/ec-05-sales.png) · [登录页](docs/images/ec-06-login.png)

### 和 lingxiao 的关系

| 方面 | 本仓库的做法 |
|---|---|
| 代码来源 | 从 lingxiao 的提交 `73bb29a` 复制而来。本仓库使用独立的历史，不包含 lingxiao 的提交 |
| 业务模块 | 新增 `lx-modules/lx-module-ec` |
| 关闭的模块 | 内容管理、工作流、会员。门户和移动端两个前端不启动 |
| 本仓库修复的问题 | 基座的内容管理、会员、工作流里共有 19 个 Bean 缺少模块开关注解，关闭这些模块会导致启动失败；页头的消息铃铛在工作流关闭时仍然请求接口 |

基座自己的文档保留在 `docs/` 下，编号从 `01` 到 `31`。本仓库特有的文档：

| 文档 | 内容 |
|---|---|
| [docs/33-ecommerce-usage.md](docs/33-ecommerce-usage.md) | 使用说明：每个页面、Excel 规则、权限、配置项 |
| [AGENTS.md](AGENTS.md) | 仓库约定和编号段 |

### 环境要求

| 工具 | 版本 |
|---|---|
| JDK | 8 |
| Maven | 3.6 及以上 |
| Node.js | 18 及以上 |
| MySQL | 5.7 或 8.0 |

目前只验证过 MySQL。

### 启动步骤

**第一步，建数据库**

```sql
CREATE DATABASE IF NOT EXISTS ecmanage DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

数据表由后端在第一次启动时自动创建，不需要手工导入 SQL 文件。

**第二步，编译**

```bash
mvn -DskipTests package
cd lx-ui-admin && npm ci
```

**第三步，启动后端**

数据库密码不保存在仓库里，通过环境变量传入。

```bash
export DB_PASSWORD=你的密码      # Windows PowerShell：$env:DB_PASSWORD = "你的密码"
java -jar lx-boot/target/lingxiao.jar
```

后端监听 `8080` 端口。

**第四步，启动后台**

```bash
cd lx-ui-admin
npm run dev
```

打开 <http://127.0.0.1:5173>，用 `admin / admin123` 登录。首次登录后请修改密码。

在 Windows 上也可以用脚本启动和停止：

```powershell
.\tools\dev-start.ps1 -DbPassword 你的密码
.\tools\dev-stop.ps1
```

### 配置项

数据库连接和模块开关在 `lx-boot/src/main/resources/application.yml`，每一项都可以用环境变量或命令行参数覆盖。

| 配置 | 默认值 | 说明 |
|---|---|---|
| `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER` | `127.0.0.1`、`3306`、`ecmanage`、`root` | 数据库连接 |
| `DB_PASSWORD` | 无，必填 | 数据库密码 |
| `lx.module.modules.ec.enabled` | `true` | 电商模块。关闭后接口返回 404，菜单不显示，`ec_` 开头的表不再迁移 |
| `lx.module.modules.cms.enabled` | `false` | 内容管理，已关闭 |
| `lx.module.modules.member.enabled` | `false` | 前台会员，已关闭 |
| `lx.module.modules.workflow.enabled` | `false` | 工作流，已关闭 |
| `lx.app.name` | `电商管理系统` | 后台显示的名称 |
| `lx.file.local-path` | `./data/upload` | 上传文件的保存目录 |
| `lx.captcha.enabled` | `true` | 登录验证码 |

修改模块开关或数据库配置后需要重启后端。

### 测试

**后端单元测试**

```bash
mvn test
```

应该通过 75 个测试类、448 个测试。其中电商模块有 44 个，覆盖主体、店铺规则、工单规则和 Excel 导入校验。测试不启动 Spring，也不需要数据库。

只跑电商模块：

```bash
mvn -pl lx-modules/lx-module-ec -am test
```

**后台前端**

```bash
cd lx-ui-admin
npm run build
node scripts/check-i18n-keys.mjs
```

构建应该成功，语言包自检应该输出 `missing=none`。

**检查关闭的模块确实关闭**

启动后端，在内容管理、会员、工作流都关闭的情况下，下面的地址应该返回 `404`：

| 地址 | 对应模块 |
|---|---|
| `/api/admin/cms/site/list` | 内容管理 |
| `/api/admin/member/user/list` | 会员 |
| `/api/admin/workflow/process/list` | 工作流 |

登录后，侧边栏不应出现这些模块，页面上也不应出现红色的报错提示。

**手工检查业务流程**

1. 新建一个公司或个人 / 个体户主体，再新建一个归属该主体的店铺；新建一个带默认截止天数的任务类型和一个产品。
2. 点产品行上的「销售信息」，加两行采购价后保存。
3. 新建一个客户，关联这个店铺和产品。
4. 新建一张工单，截止日期会按任务类型自动带出。
5. 在列表里修改工单状态。改为「处理完成」后会记录完成时间。
6. 新建一张截止日期是昨天的工单，列表里应该显示为红色的逾期。
7. 勾选几张工单，批量指派。
8. 导出产品，下载导入模板，再把这个模板导入。因为模板里只有示例行，导入会被拦下。

完整的检查清单在 [docs/33-ecommerce-usage.md](docs/33-ecommerce-usage.md)。

### 项目结构

```
├── lx-boot/           Spring Boot 启动工程和配置
├── lx-common/         公共库：统一返回、安全、MyBatis、日志
├── lx-framework/      自动装配和模块开关
├── lx-modules/
│   ├── lx-module-ec/  电商模块（本仓库新增）
│   ├── lx-module-system/、lx-module-file/、lx-module-job/ 等   基座模块
├── lx-ui-admin/       后台前端（Vue 3 + Element Plus）
├── tools/             开发启动脚本、停止脚本、SQL 转换工具
└── docs/              文档
```

电商模块的目录：

```
lx-modules/lx-module-ec/src/main/java/com/lingxiao/modules/ec
├── controller/    接口，前缀 /api/admin/ec
├── service/       业务规则和 Excel 导入导出
├── mapper/        MyBatis-Plus Mapper
├── entity/        实体，对应 ec_ 开头的表
├── dto/           请求和返回结构
└── util/          JSON 工具
```

### 权限

每个页面有查看、新增、修改、删除四项权限。产品、客户、工单另有导入和导出权限。工单还有「指派与改状态」权限，用来控制行内改状态和批量指派。超级管理员拥有全部权限，其他角色在「系统管理 → 角色管理」里分配。

### 已知限制

- 不包含订单、库存、采购和财务。
- 图片和附件目前只能上传，还不能从文件库里选择。
- 只验证了 MySQL。电商模块在 PostgreSQL 和达梦下的建表脚本（V57、V58、V202612271200）已生成，但未在真实 PostgreSQL / 达梦库验证。
- 店铺名 + 平台、公司名、个人名的唯一性校验按确认暂未实现。

### 许可证

[MIT](LICENSE)
