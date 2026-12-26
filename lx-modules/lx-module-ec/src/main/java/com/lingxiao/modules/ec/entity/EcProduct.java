package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/** 电商-产品（基础信息）。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_product")
public class EcProduct extends BaseEntity {

    @TableId(value = "product_id", type = IdType.ASSIGN_ID)
    private Long productId;

    @NotBlank(message = "产品编码不能为空")
    @Size(max = 64, message = "产品编码不能超过 64 个字符")
    private String productCode;

    @NotBlank(message = "产品名称不能为空")
    @Size(max = 128, message = "产品名称不能超过 128 个字符")
    private String productName;

    @Size(max = 128, message = "规格不能超过 128 个字符")
    private String spec;

    @Size(max = 64, message = "文号不能超过 64 个字符")
    private String articleNo;

    @Size(max = 128, message = "厂家不能超过 128 个字符")
    private String factory;

    @DecimalMin(value = "0", message = "零售价不能为负数")
    private BigDecimal retailPrice;

    @DecimalMin(value = "0", message = "销售最低价不能为负数")
    private BigDecimal minPrice;

    @DecimalMin(value = "0", message = "销售最高价不能为负数")
    private BigDecimal maxPrice;

    /** 0 启用 / 1 停用 */
    private String status;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    /** 列表用：该产品是否已填销售信息。 */
    @TableField(exist = false)
    private Boolean hasSales;
}
