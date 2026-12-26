package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.dto.CustomerRequest;
import com.lingxiao.modules.ec.service.EcCustomerService;
import com.lingxiao.modules.ec.service.EcExcelService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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

/** 客户档案。 */
@RestController
@RequestMapping("/api/admin/ec/customer")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcCustomerController {

    private final EcCustomerService customerService;
    private final EcExcelService excelService;

    @RequiresPermission("platform:ec:customer:list")
    @GetMapping("/list")
    public R<PageResult<CustomerRequest>> list(@RequestParam(defaultValue = "1") long pageNum,
                                               @RequestParam(defaultValue = "10") long pageSize,
                                               @RequestParam(required = false) Long shopId,
                                               @RequestParam(required = false) String wangwang,
                                               @RequestParam(required = false) String region) {
        return R.ok(customerService.page(pageNum, pageSize, shopId, wangwang, region));
    }

    @RequiresPermission("platform:ec:customer:list")
    @GetMapping("/{customerId}")
    public R<CustomerRequest> detail(@PathVariable Long customerId) {
        return R.ok(customerService.detail(customerId));
    }

    @RequiresPermission("platform:ec:customer:add")
    @Log(title = "电商-客户档案", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody CustomerRequest customer) {
        return R.ok(customerService.create(customer));
    }

    @RequiresPermission("platform:ec:customer:edit")
    @Log(title = "电商-客户档案", businessType = BusinessType.UPDATE)
    @PutMapping("/{customerId}")
    public R<Void> update(@PathVariable Long customerId, @Valid @RequestBody CustomerRequest customer) {
        customerService.update(customerId, customer);
        return R.ok();
    }

    @RequiresPermission("platform:ec:customer:remove")
    @Log(title = "电商-客户档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{customerId}")
    public R<Void> remove(@PathVariable Long customerId) {
        customerService.delete(customerId);
        return R.ok();
    }

    @RequiresPermission("platform:ec:customer:export")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long shopId,
                                         @RequestParam(required = false) String wangwang,
                                         @RequestParam(required = false) String region) {
        return excelService.exportCustomers(shopId, wangwang, region);
    }

    @RequiresPermission("platform:ec:customer:export")
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return excelService.customerTemplate();
    }

    @RequiresPermission("platform:ec:customer:import")
    @Log(title = "电商-客户导入", businessType = BusinessType.IMPORT)
    @PostMapping("/import")
    public R<EcExcelService.ImportResult> importExcel(@RequestParam("file") MultipartFile file) {
        return R.ok(excelService.importCustomers(file));
    }
}
