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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 电商-产品工单。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_work_order")
public class EcWorkOrder extends BaseEntity {

    public static final String STATUS_PENDING = "0";
    public static final String STATUS_DOING = "1";
    public static final String STATUS_DONE = "2";

    @TableId(value = "order_id", type = IdType.ASSIGN_ID)
    private Long orderId;

    @NotNull(message = "请选择店铺")
    private Long shopId;

    @NotNull(message = "请选择产品")
    private Long productId;

    @Size(max = 500, message = "链接不能超过 500 个字符")
    private String link;

    @NotNull(message = "请选择项目内容")
    private Long typeId;

    private String content;

    /** 0 待处理 / 1 正在处理 / 2 处理完成 */
    @NotBlank(message = "请选择执行状态")
    private String status;

    /** 1 低 / 2 中 / 3 高 / 4 紧急 */
    @NotBlank(message = "请选择优先级")
    private String priority;

    private LocalDate dueDate;

    /** 责任人：系统用户 ID。 */
    private Long assigneeId;

    /** 状态改为「处理完成」时记录，改回其他状态时清空。 */
    private LocalDateTime finishTime;

    /** JSON 数组：附件文件 ID */
    private String attachments;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    @TableField(exist = false)
    private String shopName;

    @TableField(exist = false)
    private String productCode;

    @TableField(exist = false)
    private String productName;

    @TableField(exist = false)
    private String typeName;

    @TableField(exist = false)
    private String assigneeName;

    @TableField(exist = false)
    private String createByName;

    /** 附件文件 ID 列表，便于前端直接使用。 */
    @TableField(exist = false)
    private List<String> attachmentList;
}
