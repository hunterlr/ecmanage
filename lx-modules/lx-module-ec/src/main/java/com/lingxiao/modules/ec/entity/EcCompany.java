package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** 电商-公司。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_company")
public class EcCompany extends BaseEntity {

    @TableId(value = "company_id", type = IdType.ASSIGN_ID)
    private Long companyId;

    @NotBlank(message = "公司名称不能为空")
    @Size(max = 100, message = "公司名称不能超过 100 个字符")
    private String companyName;

    @Size(max = 64, message = "联系人不能超过 64 个字符")
    private String contact;

    @Size(max = 32, message = "电话不能超过 32 个字符")
    private String phone;

    @Size(max = 32, message = "统一社会信用代码不能超过 32 个字符")
    private String creditCode;

    /** 0 启用 / 1 停用 */
    private String status;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
