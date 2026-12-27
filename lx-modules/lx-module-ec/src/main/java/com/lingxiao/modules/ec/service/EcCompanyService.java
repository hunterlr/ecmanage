package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcCompanyMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/** 公司管理。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcCompanyService {

    private final EcCompanyMapper companyMapper;
    private final EcShopMapper shopMapper;

    public PageResult<EcCompany> page(long pageNum, long pageSize, String companyName, String status) {
        Page<EcCompany> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcCompany> wrapper = new LambdaQueryWrapper<EcCompany>()
                .like(StringUtils.hasText(companyName), EcCompany::getCompanyName, companyName)
                .eq(StringUtils.hasText(status), EcCompany::getStatus, status)
                .orderByAsc(EcCompany::getCompanyName);
        Page<EcCompany> result = companyMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 下拉用：默认只返回启用的公司；店铺筛选需要包含停用主体。 */
    public List<EcCompany> listEnabled(boolean includeDisabled) {
        return companyMapper.selectList(new LambdaQueryWrapper<EcCompany>()
                .eq(!includeDisabled, EcCompany::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcCompany::getCompanyName));
    }

    public EcCompany detail(Long companyId) {
        return mustGet(companyId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcCompany company) {
        company.setCompanyId(null);
        company.setCompanyName(company.getCompanyName().trim());
        company.setContact(EcShopService.trimToNull(company.getContact()));
        company.setPhone(EcShopService.trimToNull(company.getPhone()));
        company.setCreditCode(EcShopService.trimToNull(company.getCreditCode()));
        company.setStatus(EcShopService.defaultStatus(company.getStatus()));
        company.setCreateBy(EcShopService.currentUserId());
        companyMapper.insert(company);
        return company.getCompanyId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long companyId, EcCompany company) {
        EcCompany existing = mustGet(companyId);
        String previousStatus = existing.getStatus();
        String targetStatus = EcShopService.defaultStatus(company.getStatus());
        existing.setCompanyName(company.getCompanyName().trim());
        existing.setContact(EcShopService.trimToNull(company.getContact()));
        existing.setPhone(EcShopService.trimToNull(company.getPhone()));
        existing.setCreditCode(EcShopService.trimToNull(company.getCreditCode()));
        existing.setStatus(targetStatus);
        existing.setRemark(company.getRemark());
        existing.setUpdateBy(EcShopService.currentUserId());
        if (companyMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "公司已被他人修改，请刷新后重试");
        }
        if (!"1".equals(previousStatus) && "1".equals(targetStatus)) {
            disableShops(companyId);
        }
    }

    /** 停用公司时联动停用其下店铺；重新启用不自动恢复店铺，需要手动启用。 */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long companyId, String status) {
        EcCompany existing = mustGet(companyId);
        String target = "0".equals(status) ? "0" : "1";
        existing.setStatus(target);
        existing.setUpdateBy(EcShopService.currentUserId());
        companyMapper.updateById(existing);
        if ("1".equals(target)) {
            disableShops(companyId);
        }
    }

    /** 公司下还有店铺时不能删除。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long companyId) {
        mustGet(companyId);
        long shops = shopMapper.selectCount(new LambdaQueryWrapper<EcShop>()
                .eq(EcShop::getSubjectType, EcShop.SUBJECT_COMPANY)
                .eq(EcShop::getSubjectId, companyId));
        if (shops > 0) {
            throw new ServiceException(ErrorCode.FAIL,
                    "该公司下还有 " + shops + " 个店铺，不能删除；可以改为停用或先调整店铺归属");
        }
        companyMapper.deleteById(companyId);
    }

    public EcCompany mustGet(Long companyId) {
        EcCompany company = companyId == null ? null : companyMapper.selectById(companyId);
        if (company == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "公司不存在");
        }
        return company;
    }

    public EcCompany mustGetEnabled(Long companyId) {
        EcCompany company = mustGet(companyId);
        if (!EcLookupService.STATUS_ENABLED.equals(company.getStatus())) {
            throw new ServiceException(ErrorCode.FAIL, "公司「" + company.getCompanyName() + "」已停用，不能选择");
        }
        return company;
    }

    private void disableShops(Long companyId) {
        shopMapper.update(null, new LambdaUpdateWrapper<EcShop>()
                .eq(EcShop::getSubjectType, EcShop.SUBJECT_COMPANY)
                .eq(EcShop::getSubjectId, companyId)
                .set(EcShop::getStatus, "1")
                .set(EcShop::getUpdateBy, EcShopService.currentUserId())
                .set(EcShop::getUpdateTime, LocalDateTime.now()));
    }
}
