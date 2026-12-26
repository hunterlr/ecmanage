package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.dto.SalesRequest;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.service.EcProductSalesService;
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

/** 产品销售信息。 */
@RestController
@RequestMapping("/api/admin/ec/sales")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcProductSalesController {

    private final EcProductSalesService salesService;

    @RequiresPermission("platform:ec:sales:list")
    @GetMapping("/list")
    public R<PageResult<SalesRequest>> list(@RequestParam(defaultValue = "1") long pageNum,
                                            @RequestParam(defaultValue = "10") long pageSize,
                                            @RequestParam(required = false) String productCode,
                                            @RequestParam(required = false) String productName) {
        return R.ok(salesService.page(pageNum, pageSize, productCode, productName));
    }

    /** 按产品查询；该产品没有销售信息时 data 为 null。 */
    @RequiresPermission("platform:ec:sales:list")
    @GetMapping("/by-product")
    public R<SalesRequest> byProduct(@RequestParam Long productId) {
        return R.ok(salesService.findByProduct(productId));
    }

    /** 新增销售信息时可选的产品：启用且还没有销售信息。 */
    @RequiresPermission("platform:ec:sales:list")
    @GetMapping("/available-products")
    public R<List<EcProduct>> availableProducts(
            @RequestParam(required = false) Long currentId) {
        return R.ok(salesService.availableProducts(currentId));
    }

    @RequiresPermission("platform:ec:sales:list")
    @GetMapping("/{salesId}")
    public R<SalesRequest> detail(@PathVariable Long salesId) {
        return R.ok(salesService.detail(salesId));
    }

    @RequiresPermission("platform:ec:sales:add")
    @Log(title = "电商-销售信息", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody SalesRequest request) {
        return R.ok(salesService.create(request));
    }

    @RequiresPermission("platform:ec:sales:edit")
    @Log(title = "电商-销售信息", businessType = BusinessType.UPDATE)
    @PutMapping("/{salesId}")
    public R<Void> update(@PathVariable Long salesId, @Valid @RequestBody SalesRequest request) {
        salesService.update(salesId, request);
        return R.ok();
    }

    @RequiresPermission("platform:ec:sales:remove")
    @Log(title = "电商-销售信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{salesId}")
    public R<Void> remove(@PathVariable Long salesId) {
        salesService.delete(salesId);
        return R.ok();
    }
}
