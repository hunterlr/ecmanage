package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.common.security.util.LoginHelper;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcPersonal;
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

import java.util.ArrayList;
import java.util.Collections;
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
    private final EcCompanyService companyService;
    private final EcPersonalService personalService;
    private final EcLookupService lookupService;

    public PageResult<EcShop> page(long pageNum, long pageSize, String shopName, String platform, String status,
                                   String subjectType, Long subjectId) {
        Page<EcShop> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcShop> wrapper = new LambdaQueryWrapper<EcShop>()
                .like(StringUtils.hasText(shopName), EcShop::getShopName, shopName)
                .eq(StringUtils.hasText(platform), EcShop::getPlatform, platform)
                .eq(StringUtils.hasText(status), EcShop::getStatus, status)
                .eq(StringUtils.hasText(subjectType), EcShop::getSubjectType, subjectType)
                .eq(subjectId != null, EcShop::getSubjectId, subjectId)
                .orderByAsc(EcShop::getShopName);
        Page<EcShop> result = shopMapper.selectPage(page, wrapper);
        fillSubjectNames(result.getRecords());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 下拉用：全部启用的店铺。 */
    public List<EcShop> listEnabled() {
        List<EcShop> list = shopMapper.selectList(new LambdaQueryWrapper<EcShop>()
                .eq(EcShop::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcShop::getShopName));
        fillSubjectNames(list);
        return list;
    }

    public EcShop detail(Long shopId) {
        EcShop shop = mustGet(shopId);
        fillSubjectNames(Collections.singletonList(shop));
        return shop;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcShop shop) {
        String subjectType = normalizeSubjectType(shop.getSubjectType());
        validateSubject(subjectType, shop.getSubjectId(), true);
        shop.setShopId(null);
        shop.setSubjectType(subjectType);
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
        String subjectType = normalizeSubjectType(shop.getSubjectType());
        Long subjectId = shop.getSubjectId();
        boolean sameSubject = subjectType.equals(existing.getSubjectType())
                && subjectId != null && subjectId.equals(existing.getSubjectId());
        boolean subjectEnabled = validateSubject(subjectType, subjectId, !sameSubject);
        String targetStatus = defaultStatus(shop.getStatus());
        if (EcLookupService.STATUS_ENABLED.equals(targetStatus) && !subjectEnabled) {
            throw new ServiceException(ErrorCode.FAIL, "所属主体已停用，不能启用店铺，请先启用主体或更换主体");
        }
        existing.setSubjectType(subjectType);
        existing.setSubjectId(subjectId);
        existing.setShopName(shop.getShopName().trim());
        existing.setPlatform(shop.getPlatform().trim());
        existing.setUrl(trimToNull(shop.getUrl()));
        existing.setOwner(trimToNull(shop.getOwner()));
        existing.setStatus(targetStatus);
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
        String target = "0".equals(status) ? "0" : "1";
        if (EcLookupService.STATUS_ENABLED.equals(target)) {
            if (existing.getSubjectId() == null || !StringUtils.hasText(existing.getSubjectType())) {
                throw new ServiceException(ErrorCode.FAIL, "请先在编辑中为店铺选择所属主体，再启用");
            }
            if (!validateSubject(existing.getSubjectType(), existing.getSubjectId(), true)) {
                throw new ServiceException(ErrorCode.FAIL, "所属主体已停用，不能启用店铺，请先启用主体");
            }
        }
        existing.setStatus(target);
        existing.setUpdateBy(currentUserId());
        shopMapper.updateById(existing);
    }

    /** 全部店铺；Excel 导入导出用来按店铺名与平台匹配。 */
    public List<EcShop> listAll() {
        return shopMapper.selectList(new LambdaQueryWrapper<EcShop>()
                .orderByAsc(EcShop::getShopName));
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

    /** 校验主体存在、类型匹配；requireEnabled 为真时还要求主体启用。返回主体是否启用。 */
    private boolean validateSubject(String subjectType, Long subjectId, boolean requireEnabled) {
        if (subjectId == null) {
            throw new ServiceException(ErrorCode.FAIL, "请选择所属主体");
        }
        if (EcShop.SUBJECT_COMPANY.equals(subjectType)) {
            EcCompany company = requireEnabled ? companyService.mustGetEnabled(subjectId)
                    : companyService.mustGet(subjectId);
            boolean enabled = EcLookupService.STATUS_ENABLED.equals(company.getStatus());
            if (requireEnabled && !enabled) {
                throw new ServiceException(ErrorCode.FAIL,
                        "公司「" + company.getCompanyName() + "」已停用，不能选择");
            }
            return enabled;
        }
        EcPersonal personal = requireEnabled ? personalService.mustGetEnabled(subjectId)
                : personalService.mustGet(subjectId);
        if (!subjectType.equals(personal.getSubjectType())) {
            throw new ServiceException(ErrorCode.FAIL, "所选主体与主体类型不一致");
        }
        boolean enabled = EcLookupService.STATUS_ENABLED.equals(personal.getStatus());
        if (requireEnabled && !enabled) {
            throw new ServiceException(ErrorCode.FAIL,
                    "主体「" + personal.getName() + "」已停用，不能选择");
        }
        return enabled;
    }

    private String normalizeSubjectType(String subjectType) {
        if (EcShop.SUBJECT_PERSONAL.equals(subjectType) || EcShop.SUBJECT_SOLE.equals(subjectType)
                || EcShop.SUBJECT_COMPANY.equals(subjectType)) {
            return subjectType;
        }
        throw new ServiceException(ErrorCode.FAIL, "请选择主体类型");
    }

    /** 批量回填列表的所属主体名称。 */
    private void fillSubjectNames(List<EcShop> shops) {
        if (shops == null || shops.isEmpty()) {
            return;
        }
        List<Long> companyIds = new ArrayList<>();
        List<Long> personalIds = new ArrayList<>();
        for (EcShop shop : shops) {
            if (shop.getSubjectId() == null) {
                continue;
            }
            if (EcShop.SUBJECT_COMPANY.equals(shop.getSubjectType())) {
                companyIds.add(shop.getSubjectId());
            } else if (EcShop.SUBJECT_PERSONAL.equals(shop.getSubjectType())
                    || EcShop.SUBJECT_SOLE.equals(shop.getSubjectType())) {
                personalIds.add(shop.getSubjectId());
            }
        }
        Map<Long, String> companyNames = lookupService.companyNames(companyIds);
        Map<Long, String> personalNames = lookupService.personalNames(personalIds);
        for (EcShop shop : shops) {
            if (shop.getSubjectId() == null) {
                continue;
            }
            if (EcShop.SUBJECT_COMPANY.equals(shop.getSubjectType())) {
                shop.setSubjectName(companyNames.get(shop.getSubjectId()));
            } else {
                shop.setSubjectName(personalNames.get(shop.getSubjectId()));
            }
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
