# lx-module-ec 电商管理模块

可选业务模块，模块开关是 `lx.module.modules.ec.enabled`，默认开启。

## 范围

| 页面 | 表 | 说明 |
|---|---|---|
| 公司管理 | `ec_company` | 公司主体 |
| 个人 / 个体户 | `ec_personal` | 个人与个体户共用一页，按 `subject_type` 区分 |
| 店铺管理 | `ec_shop` | 平台取字典 `ec_platform`；所属主体用 `subject_type` + `subject_id` |
| 任务类型 | `ec_task_type` | 工单的项目内容，带默认截止天数 |
| 产品管理 | `ec_product` | 基础信息 |
| 销售信息 | `ec_product_sales` | 一个产品最多一条，多值字段存 JSON 文本 |
| 客户档案 | `ec_customer` | 关联我方店铺和多个产品 |
| 产品工单 | `ec_work_order` | 行内改状态、逾期标记、批量指派 |

## 结构

```
src/main/java/com/lingxiao/modules/ec
├── controller   接口，前缀 /api/admin/ec
├── service      业务规则；EcExcelService 负责 Excel 导入导出
├── mapper       MyBatis-Plus Mapper；EcLookupMapper 只读查询 sys_user、字典、主体表
├── entity       实体
├── dto          请求与返回结构
└── util         JSON 读写
src/main/resources/db/migration/ec             V57 建表与字典，V58 菜单与权限，V202612271200 主体
src/main/resources/db/migration-postgresql/ec  PostgreSQL 平行脚本
src/main/resources/db/migration-dm/ec          达梦平行脚本
src/test/java                                  单元测试，不启动 Spring、不连数据库
```

## 约定

- 所有 Bean 都带模块开关条件，关闭后不加载。
- 不引用 system 模块的实体、Service 或 Mapper。责任人候选通过本模块的 Mapper 按表名查询 `sys_user`。
- 权限码是 `platform:ec:<对象>:<动作>`，对象有 `company`、`personal`、`shop`、`tasktype`、`product`、`sales`、`customer`、`workorder`。
- 菜单 ID 使用 7000~7083（公司 7070~7073、个人/个体户 7080~7083），迁移版本从 V57 开始，之后使用 12 位时间戳（主体迁移为 `V202612271200`）。
- Excel 读写使用 Apache POI，只处理 `.xlsx` 和 `.xls`。
- 主体规则：新建店铺主体必选且必须启用；编辑可保留原主体（即使已停用）；停用主体联动停用其下店铺，重新启用不自动恢复；主体下有店铺时不可删除；店铺名、公司名、个人名暂不做唯一性校验。
- 客户 / 工单 Excel 模板与导出在「店铺」后包含「平台」列，按店铺名 + 平台匹配。

详细的使用说明见 `docs/33-ecommerce-usage.md`。
