package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** 电商-客户档案。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_customer")
public class EcCustomer extends BaseEntity {

    @TableId(value = "customer_id", type = IdType.ASSIGN_ID)
    private Long customerId;

    @NotNull(message = "请选择店铺")
    private Long shopId;

    @Size(max = 64, message = "旺旺号不能超过 64 个字符")
    private String wangwang;

    @Size(max = 128, message = "联系方式不能超过 128 个字符")
    private String contact;

    @Size(max = 64, message = "区域不能超过 64 个字符")
    private String region;

    /** JSON 数组：产品 ID */
    private String productIds;

    @Min(value = 0, message = "复购次数不能为负数")
    private Integer repurchaseCount;

    private LocalDate payDate;

    @Size(max = 128, message = "真实联系方式不能超过 128 个字符")
    private String realContact;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    @TableField(exist = false)
    private String shopName;

    @TableField(exist = false)
    private List<String> productNames;
}
