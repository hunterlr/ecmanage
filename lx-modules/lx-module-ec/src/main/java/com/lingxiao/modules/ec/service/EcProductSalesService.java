package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.CompetitorPriceRow;
import com.lingxiao.modules.ec.dto.PurchasePriceRow;
import com.lingxiao.modules.ec.dto.SalesRequest;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcProductSales;
import com.lingxiao.modules.ec.mapper.EcProductMapper;
import com.lingxiao.modules.ec.mapper.EcProductSalesMapper;
import com.lingxiao.modules.ec.util.EcJson;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 产品销售信息。一个产品最多一条；多值字段在接口层是数组，落库是 JSON 文本。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcProductSalesService {

    private final EcProductSalesMapper salesMapper;
    private final EcProductMapper productMapper;
    private final EcProductService productService;

    public PageResult<SalesRequest> page(long pageNum, long pageSize, String productCode, String productName) {
        Page<EcProductSales> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcProductSales> wrapper = new LambdaQueryWrapper<>();
        List<Long> ids = matchProductIds(productCode, productName);
        boolean filtered = StringUtils.hasText(productCode) || StringUtils.hasText(productName);
        if (filtered) {
            if (ids.isEmpty()) {
                return PageResult.empty(pageNum, pageSize);
            }
            wrapper.in(EcProductSales::getProductId, ids);
        }
        wrapper.orderByDesc(EcProductSales::getUpdateTime).orderByDesc(EcProductSales::getSalesId);
        Page<EcProductSales> result = salesMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), toRequests(result.getRecords()));
    }

    /** 按产品查询；没有返回 null。产品管理页的「销售信息」按钮用。 */
    public SalesRequest findByProduct(Long productId) {
        List<EcProductSales> rows = salesMapper.selectList(new LambdaQueryWrapper<EcProductSales>()
                .eq(EcProductSales::getProductId, productId));
        List<SalesRequest> list = toRequests(rows);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 还没有销售信息的启用产品，新增销售信息时可选；currentId 是正在编辑的产品，要保留在候选里。 */
    public List<EcProduct> availableProducts(Long currentId) {
        Set<Long> taken = new HashSet<>();
        for (EcProductSales sales : salesMapper.selectList(null)) {
            if (!sales.getProductId().equals(currentId)) {
                taken.add(sales.getProductId());
            }
        }
        List<EcProduct> result = new ArrayList<>();
        for (EcProduct product : productMapper.selectList(new LambdaQueryWrapper<EcProduct>()
                .eq(EcProduct::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcProduct::getProductCode))) {
            if (!taken.contains(product.getProductId())) {
                result.add(product);
            }
        }
        return result;
    }

    public SalesRequest detail(Long salesId) {
        return toRequest(mustGet(salesId), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SalesRequest request) {
        productService.mustGet(request.getProductId());
        long count = salesMapper.selectCount(new LambdaQueryWrapper<EcProductSales>()
                .eq(EcProductSales::getProductId, request.getProductId()));
        if (count > 0) {
            throw new ServiceException(ErrorCode.FAIL, "该产品已经有销售信息，请直接编辑");
        }
        EcProductSales sales = new EcProductSales();
        apply(sales, request);
        sales.setSalesId(null);
        sales.setCreateBy(EcShopService.currentUserId());
        salesMapper.insert(sales);
        return sales.getSalesId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long salesId, SalesRequest request) {
        EcProductSales existing = mustGet(salesId);
        if (!existing.getProductId().equals(request.getProductId())) {
            throw new ServiceException(ErrorCode.FAIL, "销售信息不能更换产品；如需调整请删除后重新新增");
        }
        apply(existing, request);
        existing.setUpdateBy(EcShopService.currentUserId());
        if (salesMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "销售信息已被他人修改，请刷新后重试");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long salesId) {
        mustGet(salesId);
        salesMapper.deleteById(salesId);
    }

    public EcProductSales mustGet(Long salesId) {
        EcProductSales sales = salesId == null ? null : salesMapper.selectById(salesId);
        if (sales == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "销售信息不存在");
        }
        return sales;
    }

    private void apply(EcProductSales sales, SalesRequest request) {
        sales.setProductId(request.getProductId());
        sales.setPurchasePrices(EcJson.writeList(cleanPurchase(request.getPurchasePrices())));
        sales.setSalePrice(request.getSalePrice());
        sales.setCompetitorPrices(EcJson.writeList(cleanCompetitor(request.getCompetitorPrices())));
        sales.setSellingPoints(EcShopService.trimToNull(request.getSellingPoints()));
        sales.setMaterialStatus(EcShopService.trimToNull(request.getMaterialStatus()));
        sales.setImages(EcJson.writeList(cleanStrings(request.getImages())));
        sales.setRemark(request.getRemark());
    }

    /** 整行都是空的采购价不保存。 */
    private List<PurchasePriceRow> cleanPurchase(List<PurchasePriceRow> rows) {
        List<PurchasePriceRow> result = new ArrayList<>();
        for (PurchasePriceRow row : EcJson.<PurchasePriceRow>orEmpty(rows)) {
            if (StringUtils.hasText(row.getSupplier()) || row.getPrice() != null) {
                row.setSupplier(EcShopService.trimToNull(row.getSupplier()));
                row.setRemark(EcShopService.trimToNull(row.getRemark()));
                result.add(row);
            }
        }
        return result;
    }

    /** 整行都是空的同行价不保存。 */
    private List<CompetitorPriceRow> cleanCompetitor(List<CompetitorPriceRow> rows) {
        List<CompetitorPriceRow> result = new ArrayList<>();
        for (CompetitorPriceRow row : EcJson.<CompetitorPriceRow>orEmpty(rows)) {
            if (row.getPrice() != null || row.getSales() != null || StringUtils.hasText(row.getRecordDate())) {
                row.setRecordDate(EcShopService.trimToNull(row.getRecordDate()));
                row.setRemark(EcShopService.trimToNull(row.getRemark()));
                result.add(row);
            }
        }
        return result;
    }

    private List<String> cleanStrings(List<String> values) {
        List<String> result = new ArrayList<>();
        for (String value : EcJson.<String>orEmpty(values)) {
            if (StringUtils.hasText(value) && !result.contains(value)) {
                result.add(value);
            }
        }
        return result;
    }

    private List<SalesRequest> toRequests(List<EcProductSales> rows) {
        List<SalesRequest> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        List<Long> ids = new ArrayList<>();
        for (EcProductSales row : rows) {
            ids.add(row.getProductId());
        }
        Map<Long, EcProduct> productMap = new HashMap<>();
        for (EcProduct product : productMapper.selectBatchIds(ids)) {
            productMap.put(product.getProductId(), product);
        }
        for (EcProductSales row : rows) {
            result.add(toRequest(row, productMap.get(row.getProductId())));
        }
        return result;
    }

    private SalesRequest toRequest(EcProductSales row, EcProduct product) {
        SalesRequest vo = new SalesRequest();
        vo.setSalesId(row.getSalesId());
        vo.setProductId(row.getProductId());
        vo.setPurchasePrices(EcJson.readList(row.getPurchasePrices(), PurchasePriceRow.class));
        vo.setSalePrice(row.getSalePrice());
        vo.setCompetitorPrices(EcJson.readList(row.getCompetitorPrices(), CompetitorPriceRow.class));
        vo.setSellingPoints(row.getSellingPoints());
        vo.setMaterialStatus(row.getMaterialStatus());
        vo.setImages(EcJson.readStrings(row.getImages()));
        vo.setRemark(row.getRemark());
        vo.setPurchaseCount(vo.getPurchasePrices().size());
        vo.setCompetitorCount(vo.getCompetitorPrices().size());
        if (product != null) {
            vo.setProductCode(product.getProductCode());
            vo.setProductName(product.getProductName());
            vo.setSpec(product.getSpec());
        }
        return vo;
    }

    /** 按编码 / 名称模糊匹配产品 ID。 */
    private List<Long> matchProductIds(String productCode, String productName) {
        if (!StringUtils.hasText(productCode) && !StringUtils.hasText(productName)) {
            return new ArrayList<>();
        }
        List<Long> ids = new ArrayList<>();
        for (EcProduct product : productMapper.selectList(new LambdaQueryWrapper<EcProduct>()
                .like(StringUtils.hasText(productCode), EcProduct::getProductCode, productCode)
                .like(StringUtils.hasText(productName), EcProduct::getProductName, productName))) {
            ids.add(product.getProductId());
        }
        return ids;
    }
}
