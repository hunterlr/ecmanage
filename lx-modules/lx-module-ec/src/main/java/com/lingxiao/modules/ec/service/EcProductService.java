package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcProductSales;
import com.lingxiao.modules.ec.entity.EcWorkOrder;
import com.lingxiao.modules.ec.mapper.EcCustomerMapper;
import com.lingxiao.modules.ec.mapper.EcProductMapper;
import com.lingxiao.modules.ec.mapper.EcProductSalesMapper;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import com.lingxiao.modules.ec.util.EcJson;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 产品管理（基础信息）。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcProductService {

    private final EcProductMapper productMapper;
    private final EcProductSalesMapper salesMapper;
    private final EcCustomerMapper customerMapper;
    private final EcWorkOrderMapper workOrderMapper;

    public PageResult<EcProduct> page(long pageNum, long pageSize, String productCode, String productName,
                                      String factory, String status) {
        Page<EcProduct> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcProduct> wrapper = new LambdaQueryWrapper<EcProduct>()
                .like(StringUtils.hasText(productCode), EcProduct::getProductCode, productCode)
                .like(StringUtils.hasText(productName), EcProduct::getProductName, productName)
                .like(StringUtils.hasText(factory), EcProduct::getFactory, factory)
                .eq(StringUtils.hasText(status), EcProduct::getStatus, status)
                .orderByDesc(EcProduct::getCreateTime)
                .orderByDesc(EcProduct::getProductId);
        Page<EcProduct> result = productMapper.selectPage(page, wrapper);
        fillSalesFlag(result.getRecords());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 不分页：当前筛选条件下的全部产品，Excel 导出用。 */
    public List<EcProduct> listAll(String productCode, String productName, String factory, String status) {
        List<EcProduct> rows = productMapper.selectList(new LambdaQueryWrapper<EcProduct>()
                .like(StringUtils.hasText(productCode), EcProduct::getProductCode, productCode)
                .like(StringUtils.hasText(productName), EcProduct::getProductName, productName)
                .like(StringUtils.hasText(factory), EcProduct::getFactory, factory)
                .eq(StringUtils.hasText(status), EcProduct::getStatus, status)
                .orderByDesc(EcProduct::getCreateTime));
        fillSalesFlag(rows);
        return rows;
    }

    /** 下拉用：全部启用的产品。 */
    public List<EcProduct> listEnabled() {
        return productMapper.selectList(new LambdaQueryWrapper<EcProduct>()
                .eq(EcProduct::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcProduct::getProductCode));
    }

    public EcProduct detail(Long productId) {
        return mustGet(productId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcProduct product) {
        checkUnique(product.getProductCode(), null);
        validatePrices(product);
        product.setProductId(null);
        product.setProductCode(product.getProductCode().trim());
        product.setProductName(product.getProductName().trim());
        product.setArticleNo(EcShopService.trimToNull(product.getArticleNo()));
        product.setFactory(EcShopService.trimToNull(product.getFactory()));
        product.setSpec(EcShopService.trimToNull(product.getSpec()));
        product.setStatus(EcShopService.defaultStatus(product.getStatus()));
        product.setCreateBy(EcShopService.currentUserId());
        productMapper.insert(product);
        return product.getProductId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long productId, EcProduct product) {
        EcProduct existing = mustGet(productId);
        checkUnique(product.getProductCode(), productId);
        validatePrices(product);
        existing.setProductCode(product.getProductCode().trim());
        existing.setProductName(product.getProductName().trim());
        existing.setSpec(EcShopService.trimToNull(product.getSpec()));
        existing.setArticleNo(EcShopService.trimToNull(product.getArticleNo()));
        existing.setFactory(EcShopService.trimToNull(product.getFactory()));
        existing.setRetailPrice(product.getRetailPrice());
        existing.setMinPrice(product.getMinPrice());
        existing.setMaxPrice(product.getMaxPrice());
        existing.setStatus(EcShopService.defaultStatus(product.getStatus()));
        existing.setRemark(product.getRemark());
        existing.setUpdateBy(EcShopService.currentUserId());
        if (productMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "产品已被他人修改，请刷新后重试");
        }
    }

    /** 被销售信息、客户或工单引用的产品不能删除；可以改为停用。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long productId) {
        mustGet(productId);
        long sales = salesMapper.selectCount(new LambdaQueryWrapper<EcProductSales>()
                .eq(EcProductSales::getProductId, productId));
        long orders = workOrderMapper.selectCount(new LambdaQueryWrapper<EcWorkOrder>()
                .eq(EcWorkOrder::getProductId, productId));
        if (sales + orders > 0) {
            throw new ServiceException(ErrorCode.FAIL,
                    "该产品已有销售信息或被 " + orders + " 张工单使用，不能删除；可以改为停用");
        }
        for (EcCustomer customer : customerMapper.selectList(new LambdaQueryWrapper<EcCustomer>()
                .isNotNull(EcCustomer::getProductIds).like(EcCustomer::getProductIds, String.valueOf(productId)))) {
            if (EcJson.readLongs(customer.getProductIds()).contains(productId)) {
                throw new ServiceException(ErrorCode.FAIL, "该产品已被客户档案关联，不能删除；可以改为停用");
            }
        }
        productMapper.deleteById(productId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long productId, String status) {
        EcProduct existing = mustGet(productId);
        existing.setStatus("0".equals(status) ? "0" : "1");
        existing.setUpdateBy(EcShopService.currentUserId());
        productMapper.updateById(existing);
    }

    public EcProduct mustGet(Long productId) {
        EcProduct product = productId == null ? null : productMapper.selectById(productId);
        if (product == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "产品不存在");
        }
        return product;
    }

    /** 新建工单时，产品必须是启用的。 */
    public EcProduct mustGetEnabled(Long productId) {
        EcProduct product = mustGet(productId);
        if (!EcLookupService.STATUS_ENABLED.equals(product.getStatus())) {
            throw new ServiceException(ErrorCode.FAIL, "产品「" + product.getProductName() + "」已停用，不能选择");
        }
        return product;
    }

    /** 销售最低价不得高于销售最高价。 */
    private void validatePrices(EcProduct product) {
        if (product.getMinPrice() != null && product.getMaxPrice() != null
                && product.getMinPrice().compareTo(product.getMaxPrice()) > 0) {
            throw new ServiceException(ErrorCode.FAIL, "销售最低价不能高于销售最高价");
        }
    }

    private void fillSalesFlag(List<EcProduct> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (EcProduct row : rows) {
            row.setHasSales(Boolean.FALSE);
            ids.add(row.getProductId());
        }
        List<EcProductSales> sales = salesMapper.selectList(new LambdaQueryWrapper<EcProductSales>()
                .in(EcProductSales::getProductId, ids));
        for (EcProductSales sale : sales) {
            for (EcProduct row : rows) {
                if (sale.getProductId().equals(row.getProductId())) {
                    row.setHasSales(Boolean.TRUE);
                }
            }
        }
    }

    private void checkUnique(String productCode, Long excludeId) {
        long count = productMapper.selectCount(new LambdaQueryWrapper<EcProduct>()
                .eq(EcProduct::getProductCode, productCode.trim())
                .ne(excludeId != null, EcProduct::getProductId, excludeId));
        if (count > 0) {
            throw new ServiceException(ErrorCode.FAIL, "产品编码「" + productCode.trim() + "」已存在");
        }
    }

    /** Excel 导入用：按编码取未删除产品。 */
    public Map<String, EcProduct> mapByCode() {
        Map<String, EcProduct> map = new HashMap<>();
        for (EcProduct product : productMapper.selectList(null)) {
            map.put(product.getProductCode(), product);
        }
        return map;
    }

    public Map<Long, String> nameMap() {
        return productMapper.selectList(null).stream()
                .collect(Collectors.toMap(EcProduct::getProductId, EcProduct::getProductName, (a, b) -> a));
    }

    /** 新增一批产品（Excel 导入，调用方已校验）。 */
    @Transactional(rollbackFor = Exception.class)
    public void insertBatch(List<EcProduct> products) {
        for (EcProduct product : products) {
            productMapper.insert(product);
        }
    }

    public static BigDecimal toPrice(BigDecimal value) {
        return value == null ? null : value.setScale(2, BigDecimal.ROUND_HALF_UP);
    }
}
