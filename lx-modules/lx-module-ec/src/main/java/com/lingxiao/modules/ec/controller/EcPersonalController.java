package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.entity.EcPersonal;
import com.lingxiao.modules.ec.service.EcPersonalService;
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

/** 个人 / 个体户主体管理。 */
@RestController
@RequestMapping("/api/admin/ec/personal")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcPersonalController {

    private final EcPersonalService personalService;

    @RequiresPermission("platform:ec:personal:list")
    @GetMapping("/list")
    public R<PageResult<EcPersonal>> list(@RequestParam(defaultValue = "1") long pageNum,
                                          @RequestParam(defaultValue = "10") long pageSize,
                                          @RequestParam(required = false) String subjectType,
                                          @RequestParam(required = false) String name,
                                          @RequestParam(required = false) String status) {
        return R.ok(personalService.page(pageNum, pageSize, subjectType, name, status));
    }

    /** 下拉用：默认只返回启用的个人 / 个体户；includeDisabled=true 时包含停用主体（店铺筛选用）。 */
    @GetMapping("/options")
    public R<List<EcPersonal>> options(@RequestParam(required = false) String subjectType,
                                       @RequestParam(defaultValue = "false") boolean includeDisabled) {
        return R.ok(personalService.listEnabled(subjectType, includeDisabled));
    }

    @RequiresPermission("platform:ec:personal:list")
    @GetMapping("/{personalId}")
    public R<EcPersonal> detail(@PathVariable Long personalId) {
        return R.ok(personalService.detail(personalId));
    }

    @RequiresPermission("platform:ec:personal:add")
    @Log(title = "电商-个人/个体户", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody EcPersonal personal) {
        return R.ok(personalService.create(personal));
    }

    @RequiresPermission("platform:ec:personal:edit")
    @Log(title = "电商-个人/个体户", businessType = BusinessType.UPDATE)
    @PutMapping("/{personalId}")
    public R<Void> update(@PathVariable Long personalId, @Valid @RequestBody EcPersonal personal) {
        personalService.update(personalId, personal);
        return R.ok();
    }

    @RequiresPermission("platform:ec:personal:edit")
    @Log(title = "电商-个人/个体户", businessType = BusinessType.UPDATE)
    @PutMapping("/{personalId}/status")
    public R<Void> changeStatus(@PathVariable Long personalId, @RequestParam String status) {
        personalService.changeStatus(personalId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:personal:remove")
    @Log(title = "电商-个人/个体户", businessType = BusinessType.DELETE)
    @DeleteMapping("/{personalId}")
    public R<Void> remove(@PathVariable Long personalId) {
        personalService.delete(personalId);
        return R.ok();
    }
}
