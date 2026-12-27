-- ============================================================================
-- V202612271200：电商主体（公司 / 个人 / 个体户）
-- ============================================================================
-- 1. 新增 ec_company（公司）、ec_personal（个人 / 个体户）
-- 2. ec_shop 增加 subject_type / subject_id；历史店铺默认 subject_type='1'（个人），subject_id 为空
-- 3. 字典 ec_subject_type（104 / 151~153）
-- 4. 菜单 7070~7073 公司管理、7080~7083 个人/个体户；原 7010~7060 排序后移 2 位
-- ============================================================================

CREATE TABLE ec_company (
  company_id bigint NOT NULL,
  company_name varchar(100) NOT NULL,
  contact varchar(64) DEFAULT NULL,
  phone varchar(32) DEFAULT NULL,
  credit_code varchar(32) DEFAULT NULL,
  status char(1) NOT NULL DEFAULT '0',
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (company_id)
);
COMMENT ON TABLE ec_company IS '电商-公司';
COMMENT ON COLUMN ec_company.company_id IS '公司ID';
COMMENT ON COLUMN ec_company.company_name IS '公司名称';
COMMENT ON COLUMN ec_company.contact IS '联系人';
COMMENT ON COLUMN ec_company.phone IS '电话';
COMMENT ON COLUMN ec_company.credit_code IS '统一社会信用代码';
COMMENT ON COLUMN ec_company.status IS '0启用 1停用';

CREATE TABLE ec_personal (
  personal_id bigint NOT NULL,
  subject_type char(1) NOT NULL DEFAULT '1',
  name varchar(100) NOT NULL,
  contact varchar(64) DEFAULT NULL,
  phone varchar(32) DEFAULT NULL,
  credit_code varchar(32) DEFAULT NULL,
  status char(1) NOT NULL DEFAULT '0',
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (personal_id)
);
COMMENT ON TABLE ec_personal IS '电商-个人/个体户主体';
COMMENT ON COLUMN ec_personal.personal_id IS '主体ID';
COMMENT ON COLUMN ec_personal.subject_type IS '1个人 2个体户';
COMMENT ON COLUMN ec_personal.name IS '姓名或字号名称';
COMMENT ON COLUMN ec_personal.contact IS '联系人/经营者';
COMMENT ON COLUMN ec_personal.phone IS '电话';
COMMENT ON COLUMN ec_personal.credit_code IS '统一社会信用代码';
COMMENT ON COLUMN ec_personal.status IS '0启用 1停用';

ALTER TABLE ec_shop ADD (subject_type char(1) NOT NULL DEFAULT '1');
COMMENT ON COLUMN ec_shop.subject_type IS '主体类型 1个人 2个体户 3公司';
ALTER TABLE ec_shop ADD (subject_id bigint DEFAULT NULL);
COMMENT ON COLUMN ec_shop.subject_id IS '主体ID：个人/个体户指向ec_personal，公司指向ec_company';
CREATE INDEX idx_ec_shop_subject ON ec_shop (subject_type, subject_id);

-- ---------------------------------------------------------------------------
-- 字典：主体类型
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark) SELECT 104, '主体类型', 'ec_subject_type', '0', CURRENT_TIMESTAMP, '0', 0, '电商管理：店铺所属主体类型' WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 104);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 151, 1, '个人', '1', 'ec_subject_type', NULL, NULL, 'Y', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 151);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 152, 2, '个体户', '2', 'ec_subject_type', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 152);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 153, 3, '公司', '3', 'ec_subject_type', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 153);

-- ---------------------------------------------------------------------------
-- 菜单：7070 公司管理、7080 个人/个体户（原 7010~7060 排序后移 2 位）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_key, parent_id, menu_name, menu_type, path, component, perms, icon, order_num, visible, status, module_code, create_time) SELECT t.menu_id, t.menu_key, t.parent_id, t.menu_name, t.menu_type, t.path, t.component, t.perms, t.icon, t.order_num, '0', '0', 'ec', CURRENT_TIMESTAMP FROM ( SELECT 7070 AS menu_id, 'ec:company' AS menu_key, 7000 AS parent_id, '公司管理' AS menu_name, 'C' AS menu_type, '/ec/company' AS path, 'ec/company/index' AS component, 'platform:ec:company:list' AS perms, 'company' AS icon, 1 AS order_num UNION ALL SELECT 7080, 'ec:personal', 7000, '个人/个体户', 'C', '/ec/personal', 'ec/personal/index', 'platform:ec:personal:list', 'peoples', 2 UNION ALL SELECT 7071, 'ec:company:add', 7070, '公司新增', 'F', NULL, NULL, 'platform:ec:company:add', NULL, 1 UNION ALL SELECT 7072, 'ec:company:edit', 7070, '公司修改', 'F', NULL, NULL, 'platform:ec:company:edit', NULL, 2 UNION ALL SELECT 7073, 'ec:company:remove', 7070, '公司删除', 'F', NULL, NULL, 'platform:ec:company:remove', NULL, 3 UNION ALL SELECT 7081, 'ec:personal:add', 7080, '个人/个体户新增', 'F', NULL, NULL, 'platform:ec:personal:add', NULL, 1 UNION ALL SELECT 7082, 'ec:personal:edit', 7080, '个人/个体户修改', 'F', NULL, NULL, 'platform:ec:personal:edit', NULL, 2 UNION ALL SELECT 7083, 'ec:personal:remove', 7080, '个人/个体户删除', 'F', NULL, NULL, 'platform:ec:personal:remove', NULL, 3 ) t WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = t.menu_id);

UPDATE sys_menu SET order_num = order_num + 2 WHERE menu_id IN (7010, 7020, 7030, 7040, 7050, 7060);

-- 超级管理员授权
INSERT INTO sys_role_menu (role_id, menu_id) SELECT 1, m.menu_id FROM sys_menu m WHERE m.module_code = 'ec' AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

CREATE INDEX idx_ec_company_name ON ec_company (company_name);
CREATE INDEX idx_ec_personal_name ON ec_personal (name);
CREATE INDEX idx_ec_personal_type ON ec_personal (subject_type);
