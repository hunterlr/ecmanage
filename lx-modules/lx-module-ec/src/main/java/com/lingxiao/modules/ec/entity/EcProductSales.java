package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/** 电商-产品销售信息（一个产品最多一条）。多值字段以 JSON 文本存库。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_product_sales")
public class EcProductSales extends BaseEntity {

    @TableId(value = "sales_id", type = IdType.ASSIGN_ID)
    private Long salesId;

    @NotNull(message = "请选择产品")
    private Long productId;

    /** JSON 数组：[{supplier, price, remark}] */
    private String purchasePrices;

    @DecimalMin(value = "0", message = "销售价格不能为负数")
    private BigDecimal salePrice;

    /** JSON 数组：[{price, sales, recordDate, remark}] */
    private String competitorPrices;

    private String sellingPoints;

    @Size(max = 1000, message = "基础素材状况不能超过 1000 个字符")
    private String materialStatus;

    /** JSON 数组：文件 ID */
    private String images;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    @TableField(exist = false)
    private String productCode;

    @TableField(exist = false)
    private String productName;

    @TableField(exist = false)
    private String spec;
}
