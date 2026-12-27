-- ============================================================================
-- V57：电商管理模块表结构与字典
-- ============================================================================
-- 范围
--   ec_shop            店铺
--   ec_task_type       任务类型
--   ec_product         产品（基础信息）
--   ec_product_sales   产品销售信息（一个产品最多一条）
--   ec_customer        客户档案
--   ec_work_order      产品工单
--   字典：ec_platform / ec_order_status / ec_order_priority
--
-- 约定
--   - 主键雪花 ID，不建数据库外键，关联关系在服务端校验；
--   - 多值字段（采购价、同行价、关联产品、图片、附件）存 JSON 文本，不用 JSON 类型；
--   - 删除为逻辑删除（del_flag），名称唯一性在服务端按未删除记录校验；
--   - 幂等：字典用 INSERT … SELECT … WHERE NOT EXISTS。
-- ============================================================================

CREATE TABLE ec_shop (
  shop_id bigint NOT NULL,
  shop_name varchar(100) NOT NULL,
  platform varchar(50) NOT NULL,
  url varchar(255) DEFAULT NULL,
  owner varchar(64) DEFAULT NULL,
  status char(1) NOT NULL DEFAULT '0',
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (shop_id)
);
COMMENT ON TABLE ec_shop IS '电商-店铺';
COMMENT ON COLUMN ec_shop.shop_id IS '店铺ID';
COMMENT ON COLUMN ec_shop.shop_name IS '店铺名称';
COMMENT ON COLUMN ec_shop.platform IS '平台，字典 ec_platform';
COMMENT ON COLUMN ec_shop.url IS '店铺链接';
COMMENT ON COLUMN ec_shop.owner IS '负责人';
COMMENT ON COLUMN ec_shop.status IS '0启用 1停用';

CREATE TABLE ec_task_type (
  type_id bigint NOT NULL,
  type_name varchar(64) NOT NULL,
  sort_order int NOT NULL DEFAULT 0,
  default_due_days int DEFAULT NULL,
  status char(1) NOT NULL DEFAULT '0',
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (type_id)
);
COMMENT ON TABLE ec_task_type IS '电商-任务类型';
COMMENT ON COLUMN ec_task_type.type_id IS '类型ID';
COMMENT ON COLUMN ec_task_type.type_name IS '类型名称';
COMMENT ON COLUMN ec_task_type.sort_order IS '排序，小的在前';
COMMENT ON COLUMN ec_task_type.default_due_days IS '默认截止天数，空则不自动填';
COMMENT ON COLUMN ec_task_type.status IS '0启用 1停用';

CREATE TABLE ec_product (
  product_id bigint NOT NULL,
  product_code varchar(64) NOT NULL,
  product_name varchar(128) NOT NULL,
  spec varchar(128) DEFAULT NULL,
  article_no varchar(64) DEFAULT NULL,
  factory varchar(128) DEFAULT NULL,
  retail_price decimal(12,2) DEFAULT NULL,
  min_price decimal(12,2) DEFAULT NULL,
  max_price decimal(12,2) DEFAULT NULL,
  status char(1) NOT NULL DEFAULT '0',
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (product_id)
);
COMMENT ON TABLE ec_product IS '电商-产品';
COMMENT ON COLUMN ec_product.product_id IS '产品ID';
COMMENT ON COLUMN ec_product.product_code IS '产品编码';
COMMENT ON COLUMN ec_product.product_name IS '产品名称';
COMMENT ON COLUMN ec_product.spec IS '规格';
COMMENT ON COLUMN ec_product.article_no IS '文号';
COMMENT ON COLUMN ec_product.factory IS '厂家';
COMMENT ON COLUMN ec_product.retail_price IS '零售价';
COMMENT ON COLUMN ec_product.min_price IS '销售最低价';
COMMENT ON COLUMN ec_product.max_price IS '销售最高价';
COMMENT ON COLUMN ec_product.status IS '0启用 1停用';

CREATE TABLE ec_product_sales (
  sales_id bigint NOT NULL,
  product_id bigint NOT NULL,
  purchase_prices CLOB,
  sale_price decimal(12,2) DEFAULT NULL,
  competitor_prices CLOB,
  selling_points CLOB,
  material_status varchar(1000) DEFAULT NULL,
  images CLOB,
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (sales_id)
);
COMMENT ON TABLE ec_product_sales IS '电商-产品销售信息';
COMMENT ON COLUMN ec_product_sales.sales_id IS '主键';
COMMENT ON COLUMN ec_product_sales.product_id IS '产品ID，未删除记录内唯一';
COMMENT ON COLUMN ec_product_sales.purchase_prices IS '采购价格 JSON 数组：[{supplier,price,remark}]';
COMMENT ON COLUMN ec_product_sales.sale_price IS '销售价格';
COMMENT ON COLUMN ec_product_sales.competitor_prices IS '同行价格销量 JSON 数组：[{price,sales,recordDate,remark}]';
COMMENT ON COLUMN ec_product_sales.selling_points IS '产品卖点';
COMMENT ON COLUMN ec_product_sales.material_status IS '基础素材状况';
COMMENT ON COLUMN ec_product_sales.images IS '图片素材库 JSON 数组，存文件ID';

CREATE TABLE ec_customer (
  customer_id bigint NOT NULL,
  shop_id bigint NOT NULL,
  wangwang varchar(64) DEFAULT NULL,
  contact varchar(128) DEFAULT NULL,
  region varchar(64) DEFAULT NULL,
  product_ids CLOB,
  repurchase_count int DEFAULT 0,
  pay_date date DEFAULT NULL,
  real_contact varchar(128) DEFAULT NULL,
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (customer_id)
);
COMMENT ON TABLE ec_customer IS '电商-客户档案';
COMMENT ON COLUMN ec_customer.customer_id IS '客户ID';
COMMENT ON COLUMN ec_customer.shop_id IS '我方店铺ID';
COMMENT ON COLUMN ec_customer.wangwang IS '旺旺号';
COMMENT ON COLUMN ec_customer.contact IS '联系方式';
COMMENT ON COLUMN ec_customer.region IS '区域';
COMMENT ON COLUMN ec_customer.product_ids IS '关联产品 JSON 数组，存产品ID';
COMMENT ON COLUMN ec_customer.repurchase_count IS '复购次数，手工填写';
COMMENT ON COLUMN ec_customer.pay_date IS '付款日期';
COMMENT ON COLUMN ec_customer.real_contact IS '真实联系方式';

CREATE TABLE ec_work_order (
  order_id bigint NOT NULL,
  shop_id bigint NOT NULL,
  product_id bigint NOT NULL,
  link varchar(500) DEFAULT NULL,
  type_id bigint NOT NULL,
  content CLOB,
  status char(1) NOT NULL DEFAULT '0',
  priority char(1) NOT NULL DEFAULT '2',
  due_date date DEFAULT NULL,
  assignee_id bigint DEFAULT NULL,
  finish_time TIMESTAMP(3) DEFAULT NULL,
  attachments CLOB,
  create_by bigint DEFAULT NULL,
  create_time TIMESTAMP(3) NOT NULL,
  update_by bigint DEFAULT NULL,
  update_time TIMESTAMP(3) DEFAULT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 0,
  remark varchar(500) DEFAULT NULL,
  PRIMARY KEY (order_id)
);
COMMENT ON TABLE ec_work_order IS '电商-产品工单';
COMMENT ON COLUMN ec_work_order.order_id IS '工单ID';
COMMENT ON COLUMN ec_work_order.shop_id IS '店铺ID';
COMMENT ON COLUMN ec_work_order.product_id IS '产品ID';
COMMENT ON COLUMN ec_work_order.link IS '链接';
COMMENT ON COLUMN ec_work_order.type_id IS '任务类型ID';
COMMENT ON COLUMN ec_work_order.content IS '执行内容';
COMMENT ON COLUMN ec_work_order.status IS '0待处理 1正在处理 2处理完成';
COMMENT ON COLUMN ec_work_order.priority IS '1低 2中 3高 4紧急';
COMMENT ON COLUMN ec_work_order.due_date IS '截止日期';
COMMENT ON COLUMN ec_work_order.assignee_id IS '责任人，系统用户ID';
COMMENT ON COLUMN ec_work_order.finish_time IS '完成时间';
COMMENT ON COLUMN ec_work_order.attachments IS '附件 JSON 数组，存文件ID';

-- ---------------------------------------------------------------------------
-- 字典
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark) SELECT 101, '店铺平台', 'ec_platform', '0', CURRENT_TIMESTAMP, '0', 0, '电商管理：店铺所属平台，可自行增删' WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 101);

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark) SELECT 102, '工单状态', 'ec_order_status', '0', CURRENT_TIMESTAMP, '0', 0, '电商管理：产品工单执行状态' WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 102);

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark) SELECT 103, '工单优先级', 'ec_order_priority', '0', CURRENT_TIMESTAMP, '0', 0, '电商管理：产品工单优先级' WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 103);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 101, 1, '淘宝', 'taobao', 'ec_platform', NULL, NULL, 'Y', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 101);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 102, 2, '天猫', 'tmall', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 102);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 103, 3, '京东', 'jd', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 103);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 104, 4, '拼多多', 'pinduoduo', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 104);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 105, 5, '抖音', 'douyin', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 105);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 106, 6, '快手', 'kuaishou', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 106);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 107, 7, '其他', 'other', 'ec_platform', NULL, NULL, 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 107);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 121, 1, '待处理', '0', 'ec_order_status', NULL, 'info', 'Y', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 121);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 122, 2, '正在处理', '1', 'ec_order_status', NULL, 'primary', 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 122);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 123, 3, '处理完成', '2', 'ec_order_status', NULL, 'success', 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 123);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 141, 1, '低', '1', 'ec_order_priority', NULL, 'info', 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 141);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 142, 2, '中', '2', 'ec_order_priority', NULL, 'primary', 'Y', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 142);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 143, 3, '高', '3', 'ec_order_priority', NULL, 'warning', 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 143);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version) SELECT 144, 4, '紧急', '4', 'ec_order_priority', NULL, 'danger', 'N', '0', CURRENT_TIMESTAMP, '0', 0 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 144);

-- ---------------------------------------------------------------------------
-- 预置任务类型
-- ---------------------------------------------------------------------------
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7001, '新品上新', 1, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7001);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7002, '图片优化', 2, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7002);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7003, '视频优化', 3, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7003);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7004, '种草', 4, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7004);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7005, '评价', 5, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7005);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7006, '问大家', 6, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7006);

INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark) SELECT 7007, '补单', 7, NULL, '0', CURRENT_TIMESTAMP, '0', 0, '预置' WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7007);

CREATE INDEX idx_ec_shop_name ON ec_shop (shop_name);
CREATE INDEX idx_ec_shop_platform ON ec_shop (platform);
CREATE INDEX idx_ec_task_type_name ON ec_task_type (type_name);
CREATE INDEX idx_ec_product_code ON ec_product (product_code);
CREATE INDEX idx_ec_product_name ON ec_product (product_name);
CREATE INDEX idx_ec_sales_product ON ec_product_sales (product_id);
CREATE INDEX idx_ec_customer_shop ON ec_customer (shop_id);
CREATE INDEX idx_ec_customer_wangwang ON ec_customer (wangwang);
CREATE INDEX idx_ec_order_shop ON ec_work_order (shop_id);
CREATE INDEX idx_ec_order_product ON ec_work_order (product_id);
CREATE INDEX idx_ec_order_type ON ec_work_order (type_id);
CREATE INDEX idx_ec_order_status ON ec_work_order (status);
CREATE INDEX idx_ec_order_assignee ON ec_work_order (assignee_id);
CREATE INDEX idx_ec_order_due ON ec_work_order (due_date);
