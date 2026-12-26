package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.service.EcExcelService;
import com.lingxiao.modules.ec.service.EcProductService;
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
import java.util.List;

/** 产品管理（基础信息）。 */
@RestController
@RequestMapping("/api/admin/ec/product")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcProductController {

    private final EcProductService productService;
    private final EcExcelService excelService;

    @RequiresPermission("platform:ec:product:list")
    @GetMapping("/list")
    public R<PageResult<EcProduct>> list(@RequestParam(defaultValue = "1") long pageNum,
                                         @RequestParam(defaultValue = "10") long pageSize,
                                         @RequestParam(required = false) String productCode,
                                         @RequestParam(required = false) String productName,
                                         @RequestParam(required = false) String factory,
                                         @RequestParam(required = false) String status) {
        return R.ok(productService.page(pageNum, pageSize, productCode, productName, factory, status));
    }

    /** 下拉用：全部启用的产品。 */
    @GetMapping("/options")
    public R<List<EcProduct>> options() {
        return R.ok(productService.listEnabled());
    }

    @RequiresPermission("platform:ec:product:list")
    @GetMapping("/{productId}")
    public R<EcProduct> detail(@PathVariable Long productId) {
        return R.ok(productService.detail(productId));
    }

    @RequiresPermission("platform:ec:product:add")
    @Log(title = "电商-产品", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody EcProduct product) {
        return R.ok(productService.create(product));
    }

    @RequiresPermission("platform:ec:product:edit")
    @Log(title = "电商-产品", businessType = BusinessType.UPDATE)
    @PutMapping("/{productId}")
    public R<Void> update(@PathVariable Long productId, @Valid @RequestBody EcProduct product) {
        productService.update(productId, product);
        return R.ok();
    }

    @RequiresPermission("platform:ec:product:edit")
    @Log(title = "电商-产品", businessType = BusinessType.UPDATE)
    @PutMapping("/{productId}/status")
    public R<Void> changeStatus(@PathVariable Long productId, @RequestParam String status) {
        productService.changeStatus(productId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:product:remove")
    @Log(title = "电商-产品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{productId}")
    public R<Void> remove(@PathVariable Long productId) {
        productService.delete(productId);
        return R.ok();
    }

    @RequiresPermission("platform:ec:product:export")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String productCode,
                                         @RequestParam(required = false) String productName,
                                         @RequestParam(required = false) String factory,
                                         @RequestParam(required = false) String status) {
        return excelService.exportProducts(productCode, productName, factory, status);
    }

    @RequiresPermission("platform:ec:product:export")
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return excelService.productTemplate();
    }

    @RequiresPermission("platform:ec:product:import")
    @Log(title = "电商-产品导入", businessType = BusinessType.IMPORT)
    @PostMapping("/import")
    public R<EcExcelService.ImportResult> importExcel(@RequestParam("file") MultipartFile file) {
        return R.ok(excelService.importProducts(file));
    }
}
