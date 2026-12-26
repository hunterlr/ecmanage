package com.lingxiao.modules.ec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** 电商-任务类型（工单的「项目内容」）。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_task_type")
public class EcTaskType extends BaseEntity {

    @TableId(value = "type_id", type = IdType.ASSIGN_ID)
    private Long typeId;

    @NotBlank(message = "任务类型名称不能为空")
    @Size(max = 64, message = "任务类型名称不能超过 64 个字符")
    private String typeName;

    @Min(value = 0, message = "排序不能小于 0")
    private Integer sortOrder;

    /** 默认截止天数；空表示新建工单时不自动填截止日期。 */
    @Min(value = 1, message = "默认截止天数至少为 1")
    private Integer defaultDueDays;

    /** 0 启用 / 1 停用 */
    private String status;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
