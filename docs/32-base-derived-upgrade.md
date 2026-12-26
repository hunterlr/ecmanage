# 32 · 基于基座二开与升级指南

> 适用：所有基于 lingxiao 的二次开发项目（如 ecmanage）。目标是把“基座升级”变成可重复、低冲突的合并动作。

## 1. 模型：基座上游，项目下游

| 角色 | 仓库 | 说明 |
|---|---|---|
| 基座（upstream） | `hunterlr/lingxiao` | 只放通用能力，按版本打 tag（如 `v1.4.0`） |
| 项目（downstream） | 如 `hunterlr/ecmanage` | 自己的远程 + 新增业务；保留一个 `upstream` 指向基座 |

升级 = 把基座的 tag（或 main）合并进下游分支，跑测试，通过后合并。**不是复制文件夹，也不是重新生成项目。**

```powershell
# 下游仓库一次配置
git remote add upstream https://github.com/hunterlr/lingxiao.git
git fetch upstream --tags

# 每次升级
git checkout -b chore/upgrade-base-v1.5.0
git merge v1.5.0          # 或 upstream/main
mvn -B -ntp test
npm run build             # lx-ui-admin
```

## 2. 三条纪律（决定升级顺不顺）

1. **只增不改**：下游只新增模块、页面、迁移、文案文件；不改基座已有源码。
2. **用开关，不删模块**：不需要 cms / member / workflow 时，在 `application.yml` 里设 `lx.module.modules.cms.enabled: false`，**不要从 `lx-boot/pom.xml` 删依赖**。v1.4.0 起关闭开关后能正常启动、接口 404、菜单不下发。
3. **基座 bug 回流 upstream**：下游发现基座问题，先提给基座修（或给基座提 PR），下游不长期背着补丁；否则每次升级都会在这个文件上冲突。

## 3. 下游文件放哪里

| 内容 | 放法 | 升级时是否冲突 |
|---|---|---|
| 业务模块 | 新建 `lx-modules/lx-module-<名>`；`lx-modules/pom.xml` 加一行；`lx-boot/pom.xml` 加一个依赖 | 很少（追加型） |
| 模块配置 | `application.yml` 的 `lx.module.modules.<名>`；或放数据库参数 / 独立 profile | 很少 |
| 菜单与按钮权限 | 自己模块的迁移目录里写 SQL（`sys_menu` / `sys_role_menu`），不改基座迁移 | 无 |
| 数据库迁移 | `lx-modules/<模块>/src/main/resources/db/migration/<模块>/V<14位时间戳>__说明.sql`；PG / DM 放 `db/migration-<vendor>/<模块>/` | 无 |
| 前端页面 | `lx-ui-admin/src/views/<模块>/`、`src/api/<模块>.js` | 无 |
| 前端文案 | `lx-ui-admin/src/i18n/modules/<模块>.zh-CN.js` 与 `.en-US.js`（`src/i18n/index.js` 自动合并） | 无 |
| 品牌名 / 后台名称 | `application.yml` 的 `lx.app.name`、`name-en` | 很少 |

路由不用改：后台菜单由数据库下发，页面按菜单的 `component` 路径加载。

## 4. 版本号与迁移号

- 基座发版打 tag：`v1.4.0`、`v1.5.0`……同步更新 `CHANGELOG.md`。
- 迁移版本号全局唯一（各模块共用一条 Flyway history）：
  - 基座历史顺序号 V1–V56 保留；
  - **v1.4.0 起新迁移一律用 12 位时间戳（yyyyMMddHHmm）** `V202612260930__说明.sql`，基座与下游并行加表不会撞号；
  - 本地 / CI 跑 `node tools/check-migration-versions.mjs` 校验。
- 下游不要修改基座已有迁移脚本；已执行的迁移只前进不回改。

## 5. 自动升级流水线

下游仓库加一个定时工作流（GitHub Actions）或本地脚本，流程相同：

```text
fetch upstream main + tags
  → 新建分支 chore/upgrade-base-<日期>
  → git merge <最新 tag 或 upstream/main>
  → mvn test + 前端构建 + 迁移版本校验
  → 无冲突且测试通过：创建 PR（可自动合并）
    有冲突或测试失败：仍创建 PR 并标注，人工处理
```

GitHub Actions 示例（放在下游仓库 `.github/workflows/upgrade-base.yml`）：

```yaml
name: upgrade-base
on:
  schedule:
    - cron: '0 2 * * 1'
  workflow_dispatch:
jobs:
  upgrade:
    runs-on: ubuntu-latest
    permissions:
      contents: write
      pull-requests: write
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '8'
      - name: Merge upstream
        run: |
          git remote add upstream https://github.com/hunterlr/lingxiao.git
          git fetch upstream --tags
          git checkout -b chore/upgrade-base-$(date +%Y%m%d)
          git merge --no-edit upstream/main || echo "CONFLICT" > /tmp/conflict
          git push origin HEAD
      - name: Test
        run: |
          mvn -B -ntp test
          node tools/check-migration-versions.mjs
      - uses: peter-evans/create-pull-request@v6
        with:
          branch: chore/upgrade-base
          title: 'chore: 升级基座'
          body: 自动合并基座最新代码，请检查冲突与测试结果
```

本地脚本见下游仓库 `tools/upgrade-from-base.ps1`（拉取、合并、可选跑测试，冲突时列出文件）。

## 6. 冲突处理

| 文件 | 为什么会冲突 | 处理 |
|---|---|---|
| `lx-ui-admin/src/i18n/zh-CN.js` / `en-US.js` | 下游改过共享语言包 | 把下游改动挪进 `i18n/modules/<模块>.*.js`，共享文件恢复成基座版 |
| `lx-boot/pom.xml` | 下游删过依赖 | 恢复基座依赖，改用模块开关 |
| `application.yml` | 下游改过库名、品牌、开关 | 保留下游值，只合入基座新增的配置项 |
| 基座源码 | 下游直接改过 | 优先提回基座；临时保留则每次升级重新评估 |

## 7. 两个实测踩到的坑

1. **下游自建模块的 pom 版本要跟着基座走。**
   下游 `lx-modules/lx-module-<名>/pom.xml` 里 `<parent><version>` 写的是基座版本号；基座发版把 1.4.0-SNAPSHOT 改成 1.4.0 后，合并完要同步改这一行，否则 Maven 报 parent POM 找不到。可以升级后全局搜一下 `SNAPSHOT`。

2. **下游如果是从基座整包导入（没有共同祖先），第一次合并需要对齐历史。**
   现象：`git merge v1.4.0` 报 `refusing to merge unrelated histories`。
   做法（只改父提交、不改文件内容，只做一次）：

   ```powershell
   # 下游根提交（git rev-list --max-parents=0 HEAD）挂到当初分叉的基座提交上
   git fetch <基座路径或地址> --tags        # 先把基座历史拉进来
   git replace --graft <下游根提交> <基座分叉提交>
   git merge v1.4.0 --no-edit               # 这次按共同祖先做三方合并
   git replace -d <下游根提交>              # 合并提交生成后即可删掉 replace
   ```

   合并提交本身已把两边历史连起来，之后（在基座远端也能看到的历史上）直接 `git merge` 新 tag 即可，不再需要 replace。

## 8. 新项目接入清单

- [ ] 从基座 clone 或 fork，保留 `upstream` remote
- [ ] 关闭不需要的模块只改 `application.yml`，不删 pom 依赖
- [ ] 业务模块迁到一个独立 `lx-module-<名>` + 自己的迁移目录（时间戳版本）
- [ ] 前端文案放 `i18n/modules/`，页面放 `views/<名>/`
- [ ] 加 `tools/upgrade-from-base.ps1` 或 Actions 工作流
- [ ] 跑一次 `node tools/check-migration-versions.mjs` 与 `mvn test`
