-- =====================================================================
-- 迁移 — 电商管理菜单与权限（V58）
-- =====================================================================
-- 约定
--   - 使用空闲的 7000 段，避开 system(1xxx) / monitor·tool(2xxx) / cms(3xxx) /
--     member(4xxx) / i18n(5xxx) / workflow(6xxx)。
--   - module_code='ec'，模块关闭时 AuthService 按模块过滤，菜单不下发。
--   - 幂等插入用 INSERT ... SELECT ... WHERE NOT EXISTS（多库兼容约定，不用 INSERT IGNORE）。
--   - 只给超级管理员（role_id=1）授权；普通角色由管理员在角色页勾选。
--
-- 菜单 ID
--   7000 电商管理（目录）
--   7010 店铺管理        7011 新增  7012 修改  7013 删除
--   7020 任务类型        7021 新增  7022 修改  7023 删除
--   7030 产品管理        7031 新增  7032 修改  7033 删除  7034 导入  7035 导出
--   7040 销售信息        7041 新增  7042 修改  7043 删除
--   7050 客户档案        7051 新增  7052 修改  7053 删除  7054 导入  7055 导出
--   7060 产品工单        7061 新增  7062 修改  7063 删除  7064 指派与改状态  7065 导入  7066 导出
--
-- 权限码
--   platform:ec:<对象>:list|add|edit|remove|import|export|assign
--   对象：shop / tasktype / product / sales / customer / workorder
-- =====================================================================

INSERT INTO sys_menu
  (menu_id, menu_key, parent_id, menu_name, menu_type, path, component, perms, icon, order_num, visible, status, module_code, create_time)
SELECT t.menu_id, t.menu_key, t.parent_id, t.menu_name, t.menu_type, t.path, t.component, t.perms, t.icon, t.order_num, '0', '0', 'ec', NOW(3)
FROM (
  SELECT 7010 AS menu_id, 'ec:shop' AS menu_key, 7000 AS parent_id, '店铺管理' AS menu_name, 'C' AS menu_type, '/ec/shop' AS path, 'ec/shop/index' AS component, 'platform:ec:shop:list' AS perms, 'shop' AS icon, 1 AS order_num
  UNION ALL SELECT 7020, 'ec:tasktype', 7000, '任务类型', 'C', '/ec/tasktype', 'ec/tasktype/index', 'platform:ec:tasktype:list', 'list', 2
  UNION ALL SELECT 7030, 'ec:product', 7000, '产品管理', 'C', '/ec/product', 'ec/product/index', 'platform:ec:product:list', 'goods', 3
  UNION ALL SELECT 7040, 'ec:sales', 7000, '销售信息', 'C', '/ec/sales', 'ec/sales/index', 'platform:ec:sales:list', 'sales', 4
  UNION ALL SELECT 7050, 'ec:customer', 7000, '客户档案', 'C', '/ec/customer', 'ec/customer/index', 'platform:ec:customer:list', 'peoples', 5
  UNION ALL SELECT 7060, 'ec:workorder', 7000, '产品工单', 'C', '/ec/workorder', 'ec/workorder/index', 'platform:ec:workorder:list', 'tickets', 6
  UNION ALL SELECT 7000, 'ec', 0, '电商管理', 'M', '/ec', NULL, NULL, 'goods', 4
  UNION ALL SELECT 7011, 'ec:shop:add', 7010, '店铺新增', 'F', NULL, NULL, 'platform:ec:shop:add', NULL, 1
  UNION ALL SELECT 7012, 'ec:shop:edit', 7010, '店铺修改', 'F', NULL, NULL, 'platform:ec:shop:edit', NULL, 2
  UNION ALL SELECT 7013, 'ec:shop:remove', 7010, '店铺删除', 'F', NULL, NULL, 'platform:ec:shop:remove', NULL, 3
  UNION ALL SELECT 7021, 'ec:tasktype:add', 7020, '任务类型新增', 'F', NULL, NULL, 'platform:ec:tasktype:add', NULL, 1
  UNION ALL SELECT 7022, 'ec:tasktype:edit', 7020, '任务类型修改', 'F', NULL, NULL, 'platform:ec:tasktype:edit', NULL, 2
  UNION ALL SELECT 7023, 'ec:tasktype:remove', 7020, '任务类型删除', 'F', NULL, NULL, 'platform:ec:tasktype:remove', NULL, 3
  UNION ALL SELECT 7031, 'ec:product:add', 7030, '产品新增', 'F', NULL, NULL, 'platform:ec:product:add', NULL, 1
  UNION ALL SELECT 7032, 'ec:product:edit', 7030, '产品修改', 'F', NULL, NULL, 'platform:ec:product:edit', NULL, 2
  UNION ALL SELECT 7033, 'ec:product:remove', 7030, '产品删除', 'F', NULL, NULL, 'platform:ec:product:remove', NULL, 3
  UNION ALL SELECT 7034, 'ec:product:import', 7030, '产品导入', 'F', NULL, NULL, 'platform:ec:product:import', NULL, 4
  UNION ALL SELECT 7035, 'ec:product:export', 7030, '产品导出', 'F', NULL, NULL, 'platform:ec:product:export', NULL, 5
  UNION ALL SELECT 7041, 'ec:sales:add', 7040, '销售信息新增', 'F', NULL, NULL, 'platform:ec:sales:add', NULL, 1
  UNION ALL SELECT 7042, 'ec:sales:edit', 7040, '销售信息修改', 'F', NULL, NULL, 'platform:ec:sales:edit', NULL, 2
  UNION ALL SELECT 7043, 'ec:sales:remove', 7040, '销售信息删除', 'F', NULL, NULL, 'platform:ec:sales:remove', NULL, 3
  UNION ALL SELECT 7051, 'ec:customer:add', 7050, '客户新增', 'F', NULL, NULL, 'platform:ec:customer:add', NULL, 1
  UNION ALL SELECT 7052, 'ec:customer:edit', 7050, '客户修改', 'F', NULL, NULL, 'platform:ec:customer:edit', NULL, 2
  UNION ALL SELECT 7053, 'ec:customer:remove', 7050, '客户删除', 'F', NULL, NULL, 'platform:ec:customer:remove', NULL, 3
  UNION ALL SELECT 7054, 'ec:customer:import', 7050, '客户导入', 'F', NULL, NULL, 'platform:ec:customer:import', NULL, 4
  UNION ALL SELECT 7055, 'ec:customer:export', 7050, '客户导出', 'F', NULL, NULL, 'platform:ec:customer:export', NULL, 5
  UNION ALL SELECT 7061, 'ec:workorder:add', 7060, '工单新增', 'F', NULL, NULL, 'platform:ec:workorder:add', NULL, 1
  UNION ALL SELECT 7062, 'ec:workorder:edit', 7060, '工单修改', 'F', NULL, NULL, 'platform:ec:workorder:edit', NULL, 2
  UNION ALL SELECT 7063, 'ec:workorder:remove', 7060, '工单删除', 'F', NULL, NULL, 'platform:ec:workorder:remove', NULL, 3
  UNION ALL SELECT 7064, 'ec:workorder:assign', 7060, '工单指派与改状态', 'F', NULL, NULL, 'platform:ec:workorder:assign', NULL, 4
  UNION ALL SELECT 7065, 'ec:workorder:import', 7060, '工单导入', 'F', NULL, NULL, 'platform:ec:workorder:import', NULL, 5
  UNION ALL SELECT 7066, 'ec:workorder:export', 7060, '工单导出', 'F', NULL, NULL, 'platform:ec:workorder:export', NULL, 6
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = t.menu_id);

-- 超级管理员授权
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.module_code = 'ec'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);
