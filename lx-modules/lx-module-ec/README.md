# lx-module-ec 电商管理模块

可选业务模块，模块开关是 `lx.module.modules.ec.enabled`，默认开启。

## 范围

| 页面 | 表 | 说明 |
|---|---|---|
| 店铺管理 | `ec_shop` | 平台取字典 `ec_platform` |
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
├── mapper       MyBatis-Plus Mapper；EcLookupMapper 只读查询 sys_user 与字典表
├── entity       实体
├── dto          请求与返回结构
└── util         JSON 读写
src/main/resources/db/migration/ec   V57 建表与字典，V58 菜单与权限
src/test/java                        单元测试，不启动 Spring、不连数据库
```

## 约定

- 所有 Bean 都带模块开关条件，关闭后不加载。
- 不引用 system 模块的实体、Service 和 Mapper。责任人候选通过本模块的 Mapper 按表名查询 `sys_user`。
- 权限码是 `platform:ec:<对象>:<动作>`，对象有 `shop`、`tasktype`、`product`、`sales`、`customer`、`workorder`。
- 菜单 ID 使用 7000~7066，迁移版本从 V57 开始。
- Excel 读写使用 Apache POI，只处理 `.xlsx` 和 `.xls`。

详细的使用说明见 `docs/33-ecommerce-usage.md`。
