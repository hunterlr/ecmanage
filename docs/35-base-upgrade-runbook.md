# 35 · 基座升级运行手册（记录）

> 记录日期：2026-12-26。通用规则见基座 `lingxiao` 的 `docs/32-base-derived-upgrade.md`，本文只记本仓库的操作与待办。

## 已完成

- 合并基座 `v1.4.0`（合并提交 `af111c4`）；本仓库与基座的历史已连通（首次合并用 `git replace --graft` 对齐后已删除 replace），之后正常 `git merge` 基座 tag 即可。
- `lx-boot/pom.xml` 恢复 `lx-module-cms`、`lx-module-member` 依赖，改由 `application.yml` 开关关闭（`cms.enabled=false`、`member.enabled=false`）。
- 电商文案拆到 `lx-ui-admin/src/i18n/modules/ec.zh-CN.js` / `ec.en-US.js`，共享语言包 `zh-CN.js` / `en-US.js` 已恢复为基座版。
- 新增 `tools/upgrade-from-base.ps1`（UTF-8 BOM，兼容 PowerShell 5.1）与 `.github/workflows/upgrade-base.yml`。
- 验证：`mvn test` 414 项 / 70 类全绿；`node tools/check-migration-versions.mjs` 通过（58 个版本）；`lx-ui-admin` 构建通过。

## 基座发新版本时

**基座侧（lingxiao）**

1. 改版本号（根 `pom.xml`、24 个 `pom.xml`、`lx-ui-mobile/package.json`），更新 `CHANGELOG.md`。
2. 跑 `node tools/check-migration-versions.mjs` 与 `mvn -B -ntp test`。
3. `git tag -a vX.Y.Z -m "lingxiao vX.Y.Z"`，推送 `main` 和 tag。

**本仓库（ecmanage）**

- 自动：GitHub Actions 的 `Upgrade base` 工作流，每周一 02:00 UTC 触发，也可在 Actions 页手动 `Run workflow`（`ref` 填基座 tag，留空取最新 `v*` tag）。
  - 合并成功且校验/测试通过：开普通 PR，人工点合并。
  - 合并成功但校验/测试失败：开 Draft PR，同时任务标红。
  - 合并有冲突：任务失败并打印冲突文件，按下面“本地”方式处理。
  - 该版本已经合并过（无新增提交）：直接成功结束，不开 PR。
- 本地：

  ```powershell
  cd E:\java\ecmanage
  powershell -ExecutionPolicy Bypass -File tools\upgrade-from-base.ps1 -Ref vX.Y.Z -RunTests -MavenSettings E:\java\lingxiao\.local\maven-settings.xml
  git checkout main
  git merge chore/upgrade-base-xxxx
  git push origin main
  ```

**升级后必查**：`lx-modules/lx-module-ec/pom.xml` 的 `<parent><version>` 要跟随基座新版本号（基座一改版本号就得同步改），否则 Maven 报 parent POM 找不到。

## 日常写业务时

| 要做的事 | 规则 / 命令 |
|---|---|
| 加数据库表 | 放 `lx-modules/lx-module-ec/src/main/resources/db/migration/ec/V<14位时间戳>__说明.sql`，跑 `node tools/check-migration-versions.mjs` |
| 加前端文案 | 只改 `lx-ui-admin/src/i18n/modules/ec.zh-CN.js` / `ec.en-US.js`，不动共享语言包 |
| 加菜单 / 权限 | 写自己模块的迁移 SQL，不改基座迁移 |
| 改基座 bug | 回 `lingxiao` 修并推 upstream，不在本仓库长期背补丁 |
| 不想用的模块 | 只改 `application.yml` 开关，不从 `lx-boot/pom.xml` 删依赖 |

## 待办 / 注意事项

- [ ] GitHub 仓库 Settings → Actions → General 确认允许 Actions 运行；若 PR 创建失败，勾选 “Allow GitHub Actions to create and approve pull requests”。
- [ ] 定时任务只在默认分支（`main`）生效；`workflow_dispatch` 可随时手动触发。
- [ ] 目前只自动开 PR，不做自动合并（保持人工确认）。
- [ ] 发布副本 `E:\java\ecmanage-github` 不在这条升级链里，后续需单独同步或改为直接从本仓库发布。
- [ ] 若基座以后新增“下游自建模块”约定（如 parent 版本用属性），同步调整本仓库 `lx-module-ec/pom.xml` 与升级脚本。
