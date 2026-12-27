package com.lingxiao.modules.ec.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单的新增 / 修改 / 列表结构。
 *
 * <p>附件在这里是文件 ID 数组，落库时转成 JSON 文本。</p>
 */
@Data
public class WorkOrderRequest {

    private Long orderId;

    private Long shopId;

    private Long productId;

    private String link;

    private Long typeId;

    private String content;

    /** 0 待处理 / 1 正在处理 / 2 处理完成 */
    private String status;

    /** 1 低 / 2 中 / 3 高 / 4 紧急 */
    private String priority;

    private LocalDate dueDate;

    private Long assigneeId;

    private List<String> attachments;

    private String remark;

    /** 列表 / 详情返回用 */
    private String shopName;

    /** 店铺所属平台，前后端展示和 Excel 导出用 */
    private String shopPlatform;

    private String productCode;

    private String productName;

    private String typeName;

    private String assigneeName;

    private Long createBy;

    private String createByName;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;
}
