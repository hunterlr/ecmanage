package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.service.EcTaskTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/** 任务类型（工单的项目内容）。 */
@RestController
@RequestMapping("/api/admin/ec/tasktype")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcTaskTypeController {

    private final EcTaskTypeService taskTypeService;

    @RequiresPermission("platform:ec:tasktype:list")
    @GetMapping("/list")
    public R<PageResult<EcTaskType>> list(@RequestParam(defaultValue = "1") long pageNum,
                                          @RequestParam(defaultValue = "10") long pageSize,
                                          @RequestParam(required = false) String typeName,
                                          @RequestParam(required = false) String status) {
        return R.ok(taskTypeService.page(pageNum, pageSize, typeName, status));
    }

    /** 下拉用：全部启用的任务类型。 */
    @GetMapping("/options")
    public R<List<EcTaskType>> options() {
        return R.ok(taskTypeService.listEnabled());
    }

    @RequiresPermission("platform:ec:tasktype:list")
    @GetMapping("/{typeId}")
    public R<EcTaskType> detail(@PathVariable Long typeId) {
        return R.ok(taskTypeService.detail(typeId));
    }

    @RequiresPermission("platform:ec:tasktype:add")
    @Log(title = "电商-任务类型", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody EcTaskType type) {
        return R.ok(taskTypeService.create(type));
    }

    @RequiresPermission("platform:ec:tasktype:edit")
    @Log(title = "电商-任务类型", businessType = BusinessType.UPDATE)
    @PutMapping("/{typeId}")
    public R<Void> update(@PathVariable Long typeId, @Valid @RequestBody EcTaskType type) {
        taskTypeService.update(typeId, type);
        return R.ok();
    }

    @RequiresPermission("platform:ec:tasktype:edit")
    @Log(title = "电商-任务类型", businessType = BusinessType.UPDATE)
    @PutMapping("/{typeId}/status")
    public R<Void> changeStatus(@PathVariable Long typeId, @RequestParam String status) {
        taskTypeService.changeStatus(typeId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:tasktype:remove")
    @Log(title = "电商-任务类型", businessType = BusinessType.DELETE)
    @DeleteMapping("/{typeId}")
    public R<Void> remove(@PathVariable Long typeId) {
        taskTypeService.delete(typeId);
        return R.ok();
    }
}
