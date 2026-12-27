package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.CustomerRequest;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcCustomerMapper;
import com.lingxiao.modules.ec.util.EcJson;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** 客户档案。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcCustomerService {

    private final EcCustomerMapper customerMapper;
    private final EcShopService shopService;
    private final EcLookupService lookupService;

    public PageResult<CustomerRequest> page(long pageNum, long pageSize, Long shopId, String wangwang, String region) {
        Page<EcCustomer> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcCustomer> wrapper = new LambdaQueryWrapper<EcCustomer>()
                .eq(shopId != null, EcCustomer::getShopId, shopId)
                .like(StringUtils.hasText(wangwang), EcCustomer::getWangwang, wangwang)
                .like(StringUtils.hasText(region), EcCustomer::getRegion, region)
                .orderByDesc(EcCustomer::getCreateTime)
                .orderByDesc(EcCustomer::getCustomerId);
        Page<EcCustomer> result = customerMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                toRequests(result.getRecords()));
    }

    /** 不分页：当前筛选条件下的全部客户，Excel 导出用。 */
    public List<CustomerRequest> listAll(Long shopId, String wangwang, String region) {
        return toRequests(customerMapper.selectList(new LambdaQueryWrapper<EcCustomer>()
                .eq(shopId != null, EcCustomer::getShopId, shopId)
                .like(StringUtils.hasText(wangwang), EcCustomer::getWangwang, wangwang)
                .like(StringUtils.hasText(region), EcCustomer::getRegion, region)
                .orderByDesc(EcCustomer::getCreateTime)));
    }

    public CustomerRequest detail(Long customerId) {
        EcCustomer customer = mustGet(customerId);
        List<CustomerRequest> list = toRequests(Collections.singletonList(customer));
        return list.get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CustomerRequest request) {
        shopService.mustGetEnabled(request.getShopId());
        EcCustomer customer = new EcCustomer();
        apply(customer, request);
        customer.setCustomerId(null);
        customer.setCreateBy(EcShopService.currentUserId());
        customerMapper.insert(customer);
        return customer.getCustomerId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long customerId, CustomerRequest request) {
        EcCustomer existing = mustGet(customerId);
        if (!existing.getShopId().equals(request.getShopId())) {
            shopService.mustGetEnabled(request.getShopId());
        }
        apply(existing, request);
        existing.setUpdateBy(EcShopService.currentUserId());
        if (customerMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "客户已被他人修改，请刷新后重试");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long customerId) {
        mustGet(customerId);
        customerMapper.deleteById(customerId);
    }

    /** 新增一批客户（Excel 导入，调用方已校验）。 */
    @Transactional(rollbackFor = Exception.class)
    public void insertBatch(List<EcCustomer> customers) {
        for (EcCustomer customer : customers) {
            customerMapper.insert(customer);
        }
    }

    public EcCustomer mustGet(Long customerId) {
        EcCustomer customer = customerId == null ? null : customerMapper.selectById(customerId);
        if (customer == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "客户不存在");
        }
        return customer;
    }

    private void apply(EcCustomer customer, CustomerRequest request) {
        customer.setShopId(request.getShopId());
        customer.setWangwang(EcShopService.trimToNull(request.getWangwang()));
        customer.setContact(EcShopService.trimToNull(request.getContact()));
        customer.setRegion(EcShopService.trimToNull(request.getRegion()));
        customer.setProductIds(EcJson.writeList(request.getProductIds()));
        customer.setRepurchaseCount(request.getRepurchaseCount() == null ? 0 : request.getRepurchaseCount());
        customer.setPayDate(request.getPayDate());
        customer.setRealContact(EcShopService.trimToNull(request.getRealContact()));
        customer.setRemark(request.getRemark());
    }

    private List<CustomerRequest> toRequests(List<EcCustomer> rows) {
        List<CustomerRequest> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        List<Long> shopIds = new ArrayList<>();
        List<Long> productIds = new ArrayList<>();
        for (EcCustomer row : rows) {
            shopIds.add(row.getShopId());
            productIds.addAll(EcJson.readLongs(row.getProductIds()));
        }
        Map<Long, EcShop> shops = lookupService.shops(shopIds);
        Map<Long, String> productNames = lookupService.productNames(productIds);
        for (EcCustomer row : rows) {
            CustomerRequest vo = new CustomerRequest();
            vo.setCustomerId(row.getCustomerId());
            vo.setShopId(row.getShopId());
            EcShop shop = shops.get(row.getShopId());
            vo.setShopName(shop == null ? null : shop.getShopName());
            vo.setShopPlatform(shop == null ? null : shop.getPlatform());
            vo.setWangwang(row.getWangwang());
            vo.setContact(row.getContact());
            vo.setRegion(row.getRegion());
            vo.setProductIds(EcJson.readLongs(row.getProductIds()));
            List<String> names = new ArrayList<>();
            for (Long productId : vo.getProductIds()) {
                names.add(productNames.getOrDefault(productId, "已删除产品"));
            }
            vo.setProductNames(names);
            vo.setRepurchaseCount(row.getRepurchaseCount());
            vo.setPayDate(row.getPayDate());
            vo.setRealContact(row.getRealContact());
            vo.setRemark(row.getRemark());
            vo.setCreateBy(row.getCreateBy());
            vo.setCreateTime(row.getCreateTime());
            result.add(vo);
        }
        return result;
    }
}
