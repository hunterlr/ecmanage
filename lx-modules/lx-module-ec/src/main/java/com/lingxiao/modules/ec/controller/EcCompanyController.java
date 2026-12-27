package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.service.EcCompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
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

/** 公司管理。 */
@RestController
@RequestMapping("/api/admin/ec/company")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcCompanyController {

    private final EcCompanyService companyService;

    @RequiresPermission("platform:ec:company:list")
    @GetMapping("/list")
    public R<PageResult<EcCompany>> list(@RequestParam(defaultValue = "1") long pageNum,
                                         @RequestParam(defaultValue = "10") long pageSize,
                                         @RequestParam(required = false) String companyName,
                                         @RequestParam(required = false) String status) {
        return R.ok(companyService.page(pageNum, pageSize, companyName, status));
    }

    /** 下拉用：默认只返回启用的公司；includeDisabled=true 时包含停用主体（店铺筛选用）。 */
    @GetMapping("/options")
    public R<List<EcCompany>> options(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        return R.ok(companyService.listEnabled(includeDisabled));
    }

    @RequiresPermission("platform:ec:company:list")
    @GetMapping("/{companyId}")
    public R<EcCompany> detail(@PathVariable Long companyId) {
        return R.ok(companyService.detail(companyId));
    }

    @RequiresPermission("platform:ec:company:add")
    @Log(title = "电商-公司", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody EcCompany company) {
        return R.ok(companyService.create(company));
    }

    @RequiresPermission("platform:ec:company:edit")
    @Log(title = "电商-公司", businessType = BusinessType.UPDATE)
    @PutMapping("/{companyId}")
    public R<Void> update(@PathVariable Long companyId, @Valid @RequestBody EcCompany company) {
        companyService.update(companyId, company);
        return R.ok();
    }

    @RequiresPermission("platform:ec:company:edit")
    @Log(title = "电商-公司", businessType = BusinessType.UPDATE)
    @PutMapping("/{companyId}/status")
    public R<Void> changeStatus(@PathVariable Long companyId, @RequestParam String status) {
        companyService.changeStatus(companyId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:company:remove")
    @Log(title = "电商-公司", businessType = BusinessType.DELETE)
    @DeleteMapping("/{companyId}")
    public R<Void> remove(@PathVariable Long companyId) {
        companyService.delete(companyId);
        return R.ok();
    }
}
