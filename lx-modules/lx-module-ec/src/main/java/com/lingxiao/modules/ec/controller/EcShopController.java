package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.service.EcShopService;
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

/** 店铺管理。 */
@RestController
@RequestMapping("/api/admin/ec/shop")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcShopController {

    private final EcShopService shopService;

    @RequiresPermission("platform:ec:shop:list")
    @GetMapping("/list")
    public R<PageResult<EcShop>> list(@RequestParam(defaultValue = "1") long pageNum,
                                      @RequestParam(defaultValue = "10") long pageSize,
                                      @RequestParam(required = false) String shopName,
                                      @RequestParam(required = false) String platform,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String subjectType,
                                      @RequestParam(required = false) Long subjectId) {
        return R.ok(shopService.page(pageNum, pageSize, shopName, platform, status, subjectType, subjectId));
    }

    /** 下拉用：全部启用的店铺。 */
    @GetMapping("/options")
    public R<List<EcShop>> options() {
        return R.ok(shopService.listEnabled());
    }

    @RequiresPermission("platform:ec:shop:list")
    @GetMapping("/{shopId}")
    public R<EcShop> detail(@PathVariable Long shopId) {
        return R.ok(shopService.detail(shopId));
    }

    @RequiresPermission("platform:ec:shop:add")
    @Log(title = "电商-店铺", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Long> add(@Valid @RequestBody EcShop shop) {
        return R.ok(shopService.create(shop));
    }

    @RequiresPermission("platform:ec:shop:edit")
    @Log(title = "电商-店铺", businessType = BusinessType.UPDATE)
    @PutMapping("/{shopId}")
    public R<Void> update(@PathVariable Long shopId, @Valid @RequestBody EcShop shop) {
        shopService.update(shopId, shop);
        return R.ok();
    }

    @RequiresPermission("platform:ec:shop:edit")
    @Log(title = "电商-店铺", businessType = BusinessType.UPDATE)
    @PutMapping("/{shopId}/status")
    public R<Void> changeStatus(@PathVariable Long shopId, @RequestParam String status) {
        shopService.changeStatus(shopId, status);
        return R.ok();
    }

    @RequiresPermission("platform:ec:shop:remove")
    @Log(title = "电商-店铺", businessType = BusinessType.DELETE)
    @DeleteMapping("/{shopId}")
    public R<Void> remove(@PathVariable Long shopId) {
        shopService.delete(shopId);
        return R.ok();
    }
}
