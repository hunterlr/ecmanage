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
  shop_id      bigint        NOT NULL COMMENT '店铺ID',
  shop_name    varchar(100)  NOT NULL COMMENT '店铺名称',
  platform     varchar(50)   NOT NULL COMMENT '平台，字典 ec_platform',
  url          varchar(255)  DEFAULT NULL COMMENT '店铺链接',
  owner        varchar(64)   DEFAULT NULL COMMENT '负责人',
  status       char(1)       NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  create_by    bigint        DEFAULT NULL,
  create_time  datetime(3)   NOT NULL,
  update_by    bigint        DEFAULT NULL,
  update_time  datetime(3)   DEFAULT NULL,
  del_flag     char(1)       NOT NULL DEFAULT '0',
  version      int           NOT NULL DEFAULT 0,
  remark       varchar(500)  DEFAULT NULL,
  PRIMARY KEY (shop_id),
  KEY idx_ec_shop_name (shop_name),
  KEY idx_ec_shop_platform (platform)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-店铺';

CREATE TABLE ec_task_type (
  type_id           bigint        NOT NULL COMMENT '类型ID',
  type_name         varchar(64)   NOT NULL COMMENT '类型名称',
  sort_order        int           NOT NULL DEFAULT 0 COMMENT '排序，小的在前',
  default_due_days  int           DEFAULT NULL COMMENT '默认截止天数，空则不自动填',
  status            char(1)       NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  create_by         bigint        DEFAULT NULL,
  create_time       datetime(3)   NOT NULL,
  update_by         bigint        DEFAULT NULL,
  update_time       datetime(3)   DEFAULT NULL,
  del_flag          char(1)       NOT NULL DEFAULT '0',
  version           int           NOT NULL DEFAULT 0,
  remark            varchar(500)  DEFAULT NULL,
  PRIMARY KEY (type_id),
  KEY idx_ec_task_type_name (type_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-任务类型';

CREATE TABLE ec_product (
  product_id   bigint        NOT NULL COMMENT '产品ID',
  product_code varchar(64)   NOT NULL COMMENT '产品编码',
  product_name varchar(128)  NOT NULL COMMENT '产品名称',
  spec         varchar(128)  DEFAULT NULL COMMENT '规格',
  article_no   varchar(64)   DEFAULT NULL COMMENT '文号',
  factory      varchar(128)  DEFAULT NULL COMMENT '厂家',
  retail_price decimal(12,2) DEFAULT NULL COMMENT '零售价',
  min_price    decimal(12,2) DEFAULT NULL COMMENT '销售最低价',
  max_price    decimal(12,2) DEFAULT NULL COMMENT '销售最高价',
  status       char(1)       NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  create_by    bigint        DEFAULT NULL,
  create_time  datetime(3)   NOT NULL,
  update_by    bigint        DEFAULT NULL,
  update_time  datetime(3)   DEFAULT NULL,
  del_flag     char(1)       NOT NULL DEFAULT '0',
  version      int           NOT NULL DEFAULT 0,
  remark       varchar(500)  DEFAULT NULL,
  PRIMARY KEY (product_id),
  KEY idx_ec_product_code (product_code),
  KEY idx_ec_product_name (product_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-产品';

CREATE TABLE ec_product_sales (
  sales_id          bigint        NOT NULL COMMENT '主键',
  product_id        bigint        NOT NULL COMMENT '产品ID，未删除记录内唯一',
  purchase_prices   text          COMMENT '采购价格 JSON 数组：[{supplier,price,remark}]',
  sale_price        decimal(12,2) DEFAULT NULL COMMENT '销售价格',
  competitor_prices text          COMMENT '同行价格销量 JSON 数组：[{price,sales,recordDate,remark}]',
  selling_points    text          COMMENT '产品卖点',
  material_status   varchar(1000) DEFAULT NULL COMMENT '基础素材状况',
  images            text          COMMENT '图片素材库 JSON 数组，存文件ID',
  create_by         bigint        DEFAULT NULL,
  create_time       datetime(3)   NOT NULL,
  update_by         bigint        DEFAULT NULL,
  update_time       datetime(3)   DEFAULT NULL,
  del_flag          char(1)       NOT NULL DEFAULT '0',
  version           int           NOT NULL DEFAULT 0,
  remark            varchar(500)  DEFAULT NULL,
  PRIMARY KEY (sales_id),
  KEY idx_ec_sales_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-产品销售信息';

CREATE TABLE ec_customer (
  customer_id       bigint        NOT NULL COMMENT '客户ID',
  shop_id           bigint        NOT NULL COMMENT '我方店铺ID',
  wangwang          varchar(64)   DEFAULT NULL COMMENT '旺旺号',
  contact           varchar(128)  DEFAULT NULL COMMENT '联系方式',
  region            varchar(64)   DEFAULT NULL COMMENT '区域',
  product_ids       text          COMMENT '关联产品 JSON 数组，存产品ID',
  repurchase_count  int           DEFAULT 0 COMMENT '复购次数，手工填写',
  pay_date          date          DEFAULT NULL COMMENT '付款日期',
  real_contact      varchar(128)  DEFAULT NULL COMMENT '真实联系方式',
  create_by         bigint        DEFAULT NULL,
  create_time       datetime(3)   NOT NULL,
  update_by         bigint        DEFAULT NULL,
  update_time       datetime(3)   DEFAULT NULL,
  del_flag          char(1)       NOT NULL DEFAULT '0',
  version           int           NOT NULL DEFAULT 0,
  remark            varchar(500)  DEFAULT NULL,
  PRIMARY KEY (customer_id),
  KEY idx_ec_customer_shop (shop_id),
  KEY idx_ec_customer_wangwang (wangwang)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-客户档案';

CREATE TABLE ec_work_order (
  order_id     bigint        NOT NULL COMMENT '工单ID',
  shop_id      bigint        NOT NULL COMMENT '店铺ID',
  product_id   bigint        NOT NULL COMMENT '产品ID',
  link         varchar(500)  DEFAULT NULL COMMENT '链接',
  type_id      bigint        NOT NULL COMMENT '任务类型ID',
  content      text          COMMENT '执行内容',
  status       char(1)       NOT NULL DEFAULT '0' COMMENT '0待处理 1正在处理 2处理完成',
  priority     char(1)       NOT NULL DEFAULT '2' COMMENT '1低 2中 3高 4紧急',
  due_date     date          DEFAULT NULL COMMENT '截止日期',
  assignee_id  bigint        DEFAULT NULL COMMENT '责任人，系统用户ID',
  finish_time  datetime(3)   DEFAULT NULL COMMENT '完成时间',
  attachments  text          COMMENT '附件 JSON 数组，存文件ID',
  create_by    bigint        DEFAULT NULL,
  create_time  datetime(3)   NOT NULL,
  update_by    bigint        DEFAULT NULL,
  update_time  datetime(3)   DEFAULT NULL,
  del_flag     char(1)       NOT NULL DEFAULT '0',
  version      int           NOT NULL DEFAULT 0,
  remark       varchar(500)  DEFAULT NULL,
  PRIMARY KEY (order_id),
  KEY idx_ec_order_shop (shop_id),
  KEY idx_ec_order_product (product_id),
  KEY idx_ec_order_type (type_id),
  KEY idx_ec_order_status (status),
  KEY idx_ec_order_assignee (assignee_id),
  KEY idx_ec_order_due (due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电商-产品工单';

-- ---------------------------------------------------------------------------
-- 字典
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark)
SELECT 101, '店铺平台', 'ec_platform', '0', NOW(3), '0', 0, '电商管理：店铺所属平台，可自行增删'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 101);

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark)
SELECT 102, '工单状态', 'ec_order_status', '0', NOW(3), '0', 0, '电商管理：产品工单执行状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 102);

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, status, create_time, del_flag, version, remark)
SELECT 103, '工单优先级', 'ec_order_priority', '0', NOW(3), '0', 0, '电商管理：产品工单优先级'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_id = 103);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 101, 1, '淘宝', 'taobao', 'ec_platform', NULL, NULL, 'Y', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 101);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 102, 2, '天猫', 'tmall', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 102);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 103, 3, '京东', 'jd', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 103);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 104, 4, '拼多多', 'pinduoduo', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 104);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 105, 5, '抖音', 'douyin', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 105);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 106, 6, '快手', 'kuaishou', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 106);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 107, 7, '其他', 'other', 'ec_platform', NULL, NULL, 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 107);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 121, 1, '待处理', '0', 'ec_order_status', NULL, 'info', 'Y', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 121);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 122, 2, '正在处理', '1', 'ec_order_status', NULL, 'primary', 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 122);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 123, 3, '处理完成', '2', 'ec_order_status', NULL, 'success', 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 123);

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 141, 1, '低', '1', 'ec_order_priority', NULL, 'info', 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 141);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 142, 2, '中', '2', 'ec_order_priority', NULL, 'primary', 'Y', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 142);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 143, 3, '高', '3', 'ec_order_priority', NULL, 'warning', 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 143);
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_time, del_flag, version)
SELECT 144, 4, '紧急', '4', 'ec_order_priority', NULL, 'danger', 'N', '0', NOW(3), '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_code = 144);

-- ---------------------------------------------------------------------------
-- 预置任务类型
-- ---------------------------------------------------------------------------
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7001, '新品上新', 1, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7001);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7002, '图片优化', 2, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7002);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7003, '视频优化', 3, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7003);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7004, '种草', 4, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7004);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7005, '评价', 5, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7005);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7006, '问大家', 6, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7006);
INSERT INTO ec_task_type (type_id, type_name, sort_order, default_due_days, status, create_time, del_flag, version, remark)
SELECT 7007, '补单', 7, NULL, '0', NOW(3), '0', 0, '预置'
WHERE NOT EXISTS (SELECT 1 FROM ec_task_type WHERE type_id = 7007);
