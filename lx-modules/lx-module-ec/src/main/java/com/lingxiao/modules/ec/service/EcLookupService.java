package com.lingxiao.modules.ec.service;

import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.entity.EcPersonal;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.mapper.EcCompanyMapper;
import com.lingxiao.modules.ec.mapper.EcLookupMapper;
import com.lingxiao.modules.ec.mapper.EcPersonalMapper;
import com.lingxiao.modules.ec.mapper.EcProductMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import com.lingxiao.modules.ec.mapper.EcTaskTypeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 电商模块内的名称回填与下拉候选。
 *
 * <p>列表页把 ID 翻译成名称统一走这里，一次批量查询，不在循环里查库。</p>
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcLookupService {

    private final EcLookupMapper lookupMapper;
    private final EcShopMapper shopMapper;
    private final EcTaskTypeMapper taskTypeMapper;
    private final EcProductMapper productMapper;
    private final EcCompanyMapper companyMapper;
    private final EcPersonalMapper personalMapper;

    public static final String STATUS_ENABLED = "0";

    /** 责任人候选：所有启用的后台用户。 */
    public List<EcOption> userOptions() {
        return lookupMapper.selectEnabledUsers();
    }

    public Map<Long, String> userNames() {
        return toNames(lookupMapper.selectAllUsers(), EcOption::getId, EcOption::getLabel);
    }

    public List<EcOption> dict(String dictType) {
        return lookupMapper.selectDict(dictType);
    }

    public Map<Long, String> shopNames(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        return toNames(shopMapper.selectBatchIds(idList), EcShop::getShopId, EcShop::getShopName);
    }

    public Map<Long, EcShop> shops(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        Map<Long, EcShop> map = new HashMap<>();
        for (EcShop shop : shopMapper.selectBatchIds(idList)) {
            map.put(shop.getShopId(), shop);
        }
        return map;
    }

    public Map<Long, String> companyNames(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        return toNames(companyMapper.selectBatchIds(idList), EcCompany::getCompanyId,
                EcCompany::getCompanyName);
    }

    public Map<Long, String> personalNames(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        return toNames(personalMapper.selectBatchIds(idList), EcPersonal::getPersonalId,
                EcPersonal::getName);
    }

    public Map<Long, String> typeNames(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        return toNames(taskTypeMapper.selectBatchIds(idList), EcTaskType::getTypeId, EcTaskType::getTypeName);
    }

    public Map<Long, EcProduct> products(Iterable<Long> ids) {
        List<Long> idList = distinct(ids);
        if (idList.isEmpty()) {
            return new HashMap<>();
        }
        Map<Long, EcProduct> map = new HashMap<>();
        for (EcProduct product : productMapper.selectBatchIds(idList)) {
            map.put(product.getProductId(), product);
        }
        return map;
    }

    public Map<Long, String> productNames(Iterable<Long> ids) {
        Map<Long, String> map = new HashMap<>();
        for (Map.Entry<Long, EcProduct> entry : products(ids).entrySet()) {
            map.put(entry.getKey(), entry.getValue().getProductName());
        }
        return map;
    }

    private <T> Map<Long, String> toNames(List<T> rows, Function<T, Long> idGetter,
                                          Function<T, String> nameGetter) {
        Map<Long, String> map = new HashMap<>();
        for (T row : rows) {
            map.put(idGetter.apply(row), nameGetter.apply(row));
        }
        return map;
    }

    private List<Long> distinct(Iterable<Long> ids) {
        if (ids == null) {
            return Collections.emptyList();
        }
        List<Long> list = new ArrayList<>();
        for (Long id : ids) {
            if (id != null && !list.contains(id)) {
                list.add(id);
            }
        }
        return list;
    }
}
