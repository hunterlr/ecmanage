package com.lingxiao.modules.ec.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 客户档案的新增 / 修改 / 列表结构。
 *
 * <p>关联产品在这里是 ID 数组，落库时转成 JSON 文本。</p>
 */
@Data
public class CustomerRequest {

    private Long customerId;

    private Long shopId;

    private String wangwang;

    private String contact;

    private String region;

    private List<Long> productIds;

    private Integer repurchaseCount;

    private LocalDate payDate;

    private String realContact;

    private String remark;

    /** 列表 / 详情返回用 */
    private String shopName;

    /** 店铺所属平台，前后端展示和 Excel 导出用 */
    private String shopPlatform;

    private List<String> productNames;

    private Long createBy;

    private java.time.LocalDateTime createTime;}
