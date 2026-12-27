package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 电商-店铺。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_shop")
public class EcShop extends BaseEntity {

    public static final String SUBJECT_PERSONAL = "1";
    public static final String SUBJECT_SOLE = "2";
    public static final String SUBJECT_COMPANY = "3";

    @TableId(value = "shop_id", type = IdType.ASSIGN_ID)
    private Long shopId;

    @NotBlank(message = "店铺名称不能为空")
    @Size(max = 100, message = "店铺名称不能超过 100 个字符")
    private String shopName;

    /** 主体类型：1 个人 / 2 个体户 / 3 公司 */
    @NotBlank(message = "请选择主体类型")
    private String subjectType;

    /** 主体ID：个人/个体户指向 ec_personal，公司指向 ec_company */
    @NotNull(message = "请选择所属主体")
    private Long subjectId;

    /** 主体名称，列表展示用；不落库 */
    @TableField(exist = false)
    private String subjectName;

    @NotBlank(message = "请选择平台")
    @Size(max = 50, message = "平台取值过长")
    private String platform;

    @Size(max = 255, message = "店铺链接不能超过 255 个字符")
    private String url;

    @Size(max = 64, message = "负责人不能超过 64 个字符")
    private String owner;

    /** 0 启用 / 1 停用 */
    private String status;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
