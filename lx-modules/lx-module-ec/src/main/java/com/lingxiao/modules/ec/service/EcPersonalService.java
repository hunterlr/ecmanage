package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcPersonal;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcPersonalMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/** 个人 / 个体户主体管理。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcPersonalService {

    private final EcPersonalMapper personalMapper;
    private final EcShopMapper shopMapper;

    public PageResult<EcPersonal> page(long pageNum, long pageSize, String subjectType, String name, String status) {
        Page<EcPersonal> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcPersonal> wrapper = new LambdaQueryWrapper<EcPersonal>()
                .eq(StringUtils.hasText(subjectType), EcPersonal::getSubjectType, subjectType)
                .like(StringUtils.hasText(name), EcPersonal::getName, name)
                .eq(StringUtils.hasText(status), EcPersonal::getStatus, status)
                .orderByAsc(EcPersonal::getSubjectType)
                .orderByAsc(EcPersonal::getName);
        Page<EcPersonal> result = personalMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 下拉用：默认只返回启用的个人 / 个体户；includeDisabled=true 时包含停用主体（店铺筛选用）。 */
    public List<EcPersonal> listEnabled(String subjectType, boolean includeDisabled) {
        return personalMapper.selectList(new LambdaQueryWrapper<EcPersonal>()
                .eq(!includeDisabled, EcPersonal::getStatus, EcLookupService.STATUS_ENABLED)
                .eq(StringUtils.hasText(subjectType), EcPersonal::getSubjectType, subjectType)
                .orderByAsc(EcPersonal::getSubjectType)
                .orderByAsc(EcPersonal::getName));
    }

    public EcPersonal detail(Long personalId) {
        return mustGet(personalId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcPersonal personal) {
        personal.setPersonalId(null);
        personal.setSubjectType(normalizeSubjectType(personal.getSubjectType()));
        personal.setName(personal.getName().trim());
        personal.setContact(EcShopService.trimToNull(personal.getContact()));
        personal.setPhone(EcShopService.trimToNull(personal.getPhone()));
        personal.setCreditCode(EcShopService.trimToNull(personal.getCreditCode()));
        personal.setStatus(EcShopService.defaultStatus(personal.getStatus()));
        personal.setCreateBy(EcShopService.currentUserId());
        personalMapper.insert(personal);
        return personal.getPersonalId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long personalId, EcPersonal personal) {
        EcPersonal existing = mustGet(personalId);
        String previousType = existing.getSubjectType();
        String previousStatus = existing.getStatus();
        String subjectType = normalizeSubjectType(personal.getSubjectType());
        String targetStatus = EcShopService.defaultStatus(personal.getStatus());
        existing.setSubjectType(subjectType);
        existing.setName(personal.getName().trim());
        existing.setContact(EcShopService.trimToNull(personal.getContact()));
        existing.setPhone(EcShopService.trimToNull(personal.getPhone()));
        existing.setCreditCode(EcShopService.trimToNull(personal.getCreditCode()));
        existing.setStatus(targetStatus);
        existing.setRemark(personal.getRemark());
        existing.setUpdateBy(EcShopService.currentUserId());
        if (personalMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "主体已被他人修改，请刷新后重试");
        }
        if (!subjectType.equals(previousType)) {
            moveShopsType(personalId, subjectType);
        }
        if (!"1".equals(previousStatus) && "1".equals(targetStatus)) {
            disableShops(personalId);
        }
    }

    /** 停用个人 / 个体户时联动停用其下店铺；重新启用不自动恢复店铺，需要手动启用。 */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long personalId, String status) {
        EcPersonal existing = mustGet(personalId);
        String target = "0".equals(status) ? "0" : "1";
        existing.setStatus(target);
        existing.setUpdateBy(EcShopService.currentUserId());
        personalMapper.updateById(existing);
        if ("1".equals(target)) {
            disableShops(personalId);
        }
    }

    /** 主体下还有店铺时不能删除。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long personalId) {
        mustGet(personalId);
        long shops = shopMapper.selectCount(new LambdaQueryWrapper<EcShop>()
                .eq(EcShop::getSubjectId, personalId)
                .in(EcShop::getSubjectType, EcPersonal.TYPE_PERSONAL, EcPersonal.TYPE_SOLE));
        if (shops > 0) {
            throw new ServiceException(ErrorCode.FAIL,
                    "该主体下还有 " + shops + " 个店铺，不能删除；可以改为停用或先调整店铺归属");
        }
        personalMapper.deleteById(personalId);
    }

    public EcPersonal mustGet(Long personalId) {
        EcPersonal personal = personalId == null ? null : personalMapper.selectById(personalId);
        if (personal == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "个人/个体户主体不存在");
        }
        return personal;
    }

    public EcPersonal mustGetEnabled(Long personalId) {
        EcPersonal personal = mustGet(personalId);
        if (!EcLookupService.STATUS_ENABLED.equals(personal.getStatus())) {
            throw new ServiceException(ErrorCode.FAIL, "主体「" + personal.getName() + "」已停用，不能选择");
        }
        return personal;
    }

    static String normalizeSubjectType(String subjectType) {
        if (!EcPersonal.TYPE_PERSONAL.equals(subjectType) && !EcPersonal.TYPE_SOLE.equals(subjectType)) {
            throw new ServiceException(ErrorCode.FAIL, "主体类型只能为个人或个体户");
        }
        return subjectType;
    }

    /** 个人改个体户或个体户改个人时，同步其下店铺的主体类型，避免关联断裂。 */
    private void moveShopsType(Long personalId, String subjectType) {
        shopMapper.update(null, new LambdaUpdateWrapper<EcShop>()
                .eq(EcShop::getSubjectId, personalId)
                .in(EcShop::getSubjectType, EcPersonal.TYPE_PERSONAL, EcPersonal.TYPE_SOLE)
                .set(EcShop::getSubjectType, subjectType)
                .set(EcShop::getUpdateBy, EcShopService.currentUserId())
                .set(EcShop::getUpdateTime, LocalDateTime.now()));
    }

    private void disableShops(Long personalId) {
        shopMapper.update(null, new LambdaUpdateWrapper<EcShop>()
                .eq(EcShop::getSubjectId, personalId)
                .in(EcShop::getSubjectType, EcPersonal.TYPE_PERSONAL, EcPersonal.TYPE_SOLE)
                .set(EcShop::getStatus, "1")
                .set(EcShop::getUpdateBy, EcShopService.currentUserId())
                .set(EcShop::getUpdateTime, LocalDateTime.now()));
    }
}
