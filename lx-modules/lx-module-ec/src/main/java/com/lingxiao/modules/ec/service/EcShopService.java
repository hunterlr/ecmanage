package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.common.security.util.LoginHelper;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcWorkOrder;
import com.lingxiao.modules.ec.mapper.EcCustomerMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 店铺管理。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcShopService {

    private final EcShopMapper shopMapper;
    private final EcCustomerMapper customerMapper;
    private final EcWorkOrderMapper workOrderMapper;

    public PageResult<EcShop> page(long pageNum, long pageSize, String shopName, String platform, String status) {
        Page<EcShop> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcShop> wrapper = new LambdaQueryWrapper<EcShop>()
                .like(StringUtils.hasText(shopName), EcShop::getShopName, shopName)
                .eq(StringUtils.hasText(platform), EcShop::getPlatform, platform)
                .eq(StringUtils.hasText(status), EcShop::getStatus, status)
                .orderByAsc(EcShop::getShopName);
        Page<EcShop> result = shopMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 下拉用：全部启用的店铺。 */
    public List<EcShop> listEnabled() {
        return shopMapper.selectList(new LambdaQueryWrapper<EcShop>()
                .eq(EcShop::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcShop::getShopName));
    }

    public EcShop detail(Long shopId) {
        return mustGet(shopId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcShop shop) {
        checkUnique(shop.getShopName(), null);
        shop.setShopId(null);
        shop.setShopName(shop.getShopName().trim());
        shop.setPlatform(shop.getPlatform().trim());
        shop.setUrl(trimToNull(shop.getUrl()));
        shop.setOwner(trimToNull(shop.getOwner()));
        shop.setStatus(defaultStatus(shop.getStatus()));
        shop.setCreateBy(currentUserId());
        shopMapper.insert(shop);
        return shop.getShopId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long shopId, EcShop shop) {
        EcShop existing = mustGet(shopId);
        checkUnique(shop.getShopName(), shopId);
        existing.setShopName(shop.getShopName().trim());
        existing.setPlatform(shop.getPlatform().trim());
        existing.setUrl(trimToNull(shop.getUrl()));
        existing.setOwner(trimToNull(shop.getOwner()));
        existing.setStatus(defaultStatus(shop.getStatus()));
        existing.setRemark(shop.getRemark());
        existing.setUpdateBy(currentUserId());
        if (shopMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "店铺已被他人修改，请刷新后重试");
        }
    }

    /** 有客户或工单引用的店铺不能删除，避免历史数据找不到归属。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long shopId) {
        mustGet(shopId);
        long customers = customerMapper.selectCount(new LambdaQueryWrapper<EcCustomer>()
                .eq(EcCustomer::getShopId, shopId));
        long orders = workOrderMapper.selectCount(new LambdaQueryWrapper<EcWorkOrder>()
                .eq(EcWorkOrder::getShopId, shopId));
        if (customers + orders > 0) {
            throw new ServiceException(ErrorCode.FAIL,
                    "该店铺下还有 " + (customers + orders) + " 条客户或工单，不能删除；可以改为停用");
        }
        shopMapper.deleteById(shopId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long shopId, String status) {
        EcShop existing = mustGet(shopId);
        existing.setStatus("0".equals(status) ? "0" : "1");
        existing.setUpdateBy(currentUserId());
        shopMapper.updateById(existing);
    }

    /** 店铺名称 → 店铺，Excel 导入用。 */
    public Map<String, EcShop> mapByName() {
        Map<String, EcShop> map = new HashMap<>();
        for (EcShop shop : shopMapper.selectList(null)) {
            map.put(shop.getShopName(), shop);
        }
        return map;
    }

    public EcShop mustGet(Long shopId) {
        EcShop shop = shopId == null ? null : shopMapper.selectById(shopId);
        if (shop == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }

    /** 新建工单 / 客户时，店铺必须是启用的。 */
    public EcShop mustGetEnabled(Long shopId) {
        EcShop shop = mustGet(shopId);
        if (!EcLookupService.STATUS_ENABLED.equals(shop.getStatus())) {
            throw new ServiceException(ErrorCode.FAIL, "店铺「" + shop.getShopName() + "」已停用，不能选择");
        }
        return shop;
    }

    private void checkUnique(String shopName, Long excludeId) {
        long count = shopMapper.selectCount(new LambdaQueryWrapper<EcShop>()
                .eq(EcShop::getShopName, shopName.trim())
                .ne(excludeId != null, EcShop::getShopId, excludeId));
        if (count > 0) {
            throw new ServiceException(ErrorCode.FAIL, "店铺名称「" + shopName.trim() + "」已存在");
        }
    }

    static String defaultStatus(String status) {
        return "1".equals(status) ? "1" : EcLookupService.STATUS_ENABLED;
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
