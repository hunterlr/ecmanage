# 更新日志

## v1.4.0

### 新增

- 简易审批流设计器：后台竖向卡片配置「发起 → 审批 → 条件分支 → 结束」，后端把 simpleModel 转 BPMN 并部署（`simple_model` 存 `wf_process_def`，V56）。
- 前端文案支持按模块合并：`lx-ui-admin/src/i18n/modules/<模块>.zh-CN.js` / `.en-US.js` 自动并入语言包，二开不必改共享语言包。
- 迁移版本校验脚本：`node tools/check-migration-versions.mjs`；新迁移改用 14 位时间戳版本号（见 docs/05 §7.1）。
- 二开与升级指南：`docs/32-base-derived-upgrade.md`。

### 修复

- 内容管理 13 个、会员 3 个、工作流 3 个服务类补齐 `@ConditionalOnProperty`，关闭模块开关后启动不再失败、接口返回 404、菜单不下发。
- 页头消息铃铛按工作流模块开关决定是否轮询，关闭时不再每页请求 `unread-count` 报 404。
- 后台登录页默认账号提示改为默认关闭（`VITE_LOGIN_SHOW_DEFAULT_ACCOUNT=true` 才显示），文案不再包含管理员密码。
- 服务器监控物理内存改用 Linux `MemAvailable`，与 `free` 的可用内存口径一致。
- 工作流补齐六种审批人策略、退回上一节点、催办、委托代理、站内信、移动端 H5。

### 升级说明

- 基座从本版本起按 tag 发版；二开项目按 `docs/32` 用 `upstream` 合并升级。
- 历史顺序号保留 V1–V58（含 ecmanage 已用的 V57/V58）；之后新增迁移必须用时间戳版本号。
