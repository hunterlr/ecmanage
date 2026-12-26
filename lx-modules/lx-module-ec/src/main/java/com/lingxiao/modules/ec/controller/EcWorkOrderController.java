package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.dto.WorkOrderRequest;
import com.lingxiao.modules.ec.service.EcExcelService;
import com.lingxiao.modules.ec.service.EcWorkOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 产品工单。 */
@RestController
@RequestMapping("/api/admin/ec/workorder")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcWorkOrderController {

    private final EcWorkOrderService orderService;
    private final EcExcelService excelService;

    @RequiresPermission("platform:ec:workorder:list")
    @GetMapping("/list")
    public R<PageResult<WorkOrderRequest>> list(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) Long shopId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long typeId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) List<String> statusList,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dueBegin,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dueEnd) {
        return R.ok(orderService.page(pageNum, pageSize, shopId, productId, typeId, status, statusList, priority,
                assigneeId, dueBegin, dueEnd));
    }

    /** 概览：待处理、处理中、今日到期、已逾期、已完成。 */
    @RequiresPermission("platform:ec:workorder:list")
    @GetMapping("/overview")
    public R<Map<String, Long>> overview() {
        return R.ok(orderService.overview());
    }

    @RequiresPermission("platform:ec:workorder:list")
    @GetMapping("/{orderId}")
    public R<WorkOrderRequest> detail(@PathVariable Long orderId) {
        return R.ok(orderService.detail(orderId));
    }

    @RequiresPermission("platform:ec:workorder:add")
    @Log(title = "电商-工单", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody WorkOrderRequest order) {
        return R.ok(orderService.create(order));
    }

    @RequiresPermission("platform:ec:workorder:edit")
    @Log(title = "电商-工单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderId}")
    public R<Void> update(@PathVariable Long orderId, @Valid @RequestBody WorkOrderRequest order) {
        orderService.update(orderId, order);
        return R.ok();
    }

    /** 行内改状态。 */
    @RequiresPermission("platform:ec:workorder:assign")
    @Log(title = "电商-工单改状态", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderId}/status")
    public R<Void> changeStatus(@PathVariable Long orderId, @RequestParam String status) {
        orderService.changeStatus(orderId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:workorder:assign")
    @Log(title = "电商-工单批量改状态", businessType = BusinessType.UPDATE)
    @PutMapping("/batch/status")
    public R<Integer> batchStatus(@RequestParam List<Long> ids, @RequestParam String status) {
        return R.ok(orderService.batchChangeStatus(ids, status));
    }

    @RequiresPermission("platform:ec:workorder:assign")
    @Log(title = "电商-工单批量指派", businessType = BusinessType.UPDATE)
    @PutMapping("/batch/assign")
    public R<Integer> batchAssign(@RequestParam List<Long> ids,
                                  @RequestParam(required = false) Long assigneeId) {
        return R.ok(orderService.batchAssign(ids, assigneeId));
    }

    @RequiresPermission("platform:ec:workorder:remove")
    @Log(title = "电商-工单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{orderId}")
    public R<Void> remove(@PathVariable Long orderId) {
        orderService.delete(orderId);
        return R.ok();
    }

    @RequiresPermission("platform:ec:workorder:remove")
    @Log(title = "电商-工单批量删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/batch")
    public R<Integer> batchRemove(@RequestParam List<Long> ids) {
        return R.ok(orderService.batchDelete(ids));
    }

    @RequiresPermission("platform:ec:workorder:export")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) Long shopId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long typeId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) List<String> statusList,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dueBegin,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate dueEnd) {
        return excelService.exportWorkOrders(shopId, productId, typeId, status, statusList, priority, assigneeId,
                dueBegin, dueEnd);
    }

    @RequiresPermission("platform:ec:workorder:export")
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return excelService.workOrderTemplate();
    }

    @RequiresPermission("platform:ec:workorder:import")
    @Log(title = "电商-工单导入", businessType = BusinessType.IMPORT)
    @PostMapping("/import")
    public R<EcExcelService.ImportResult> importExcel(@RequestParam("file") MultipartFile file) {
        return R.ok(excelService.importWorkOrders(file));
    }
}
