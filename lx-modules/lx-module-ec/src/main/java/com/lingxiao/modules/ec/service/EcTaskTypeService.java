package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.entity.EcWorkOrder;
import com.lingxiao.modules.ec.mapper.EcTaskTypeMapper;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 任务类型（工单的「项目内容」）。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcTaskTypeService {

    private final EcTaskTypeMapper taskTypeMapper;
    private final EcWorkOrderMapper workOrderMapper;

    public PageResult<EcTaskType> page(long pageNum, long pageSize, String typeName, String status) {
        Page<EcTaskType> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcTaskType> wrapper = new LambdaQueryWrapper<EcTaskType>()
                .like(StringUtils.hasText(typeName), EcTaskType::getTypeName, typeName)
                .eq(StringUtils.hasText(status), EcTaskType::getStatus, status)
                .orderByAsc(EcTaskType::getSortOrder)
                .orderByAsc(EcTaskType::getTypeId);
        Page<EcTaskType> result = taskTypeMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 下拉用：全部启用的任务类型，按排序。 */
    public List<EcTaskType> listEnabled() {
        return taskTypeMapper.selectList(new LambdaQueryWrapper<EcTaskType>()
                .eq(EcTaskType::getStatus, EcLookupService.STATUS_ENABLED)
                .orderByAsc(EcTaskType::getSortOrder)
                .orderByAsc(EcTaskType::getTypeId));
    }

    public EcTaskType detail(Long typeId) {
        return mustGet(typeId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EcTaskType type) {
        checkUnique(type.getTypeName(), null);
        type.setTypeId(null);
        type.setTypeName(type.getTypeName().trim());
        type.setSortOrder(type.getSortOrder() == null ? 0 : type.getSortOrder());
        type.setStatus(EcShopService.defaultStatus(type.getStatus()));
        type.setCreateBy(EcShopService.currentUserId());
        taskTypeMapper.insert(type);
        return type.getTypeId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long typeId, EcTaskType type) {
        EcTaskType existing = mustGet(typeId);
        checkUnique(type.getTypeName(), typeId);
        existing.setTypeName(type.getTypeName().trim());
        existing.setSortOrder(type.getSortOrder() == null ? existing.getSortOrder() : type.getSortOrder());
        existing.setDefaultDueDays(type.getDefaultDueDays());
        existing.setStatus(EcShopService.defaultStatus(type.getStatus()));
        existing.setRemark(type.getRemark());
        existing.setUpdateBy(EcShopService.currentUserId());
        if (taskTypeMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "任务类型已被他人修改，请刷新后重试");
        }
    }

    /** 有工单引用的任务类型不能删除；停用后只是不能用于新工单。 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long typeId) {
        mustGet(typeId);
        long orders = workOrderMapper.selectCount(new LambdaQueryWrapper<EcWorkOrder>()
                .eq(EcWorkOrder::getTypeId, typeId));
        if (orders > 0) {
            throw new ServiceException(ErrorCode.FAIL,
                    "已有 " + orders + " 张工单使用该任务类型，不能删除；可以改为停用");
        }
        taskTypeMapper.deleteById(typeId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long typeId, String status) {
        EcTaskType existing = mustGet(typeId);
        existing.setStatus("0".equals(status) ? "0" : "1");
        existing.setUpdateBy(EcShopService.currentUserId());
        taskTypeMapper.updateById(existing);
    }

    /** 类型名称 → 任务类型，Excel 导入用。 */
    public Map<String, EcTaskType> mapByName() {
        Map<String, EcTaskType> map = new HashMap<>();
        for (EcTaskType type : taskTypeMapper.selectList(null)) {
            map.put(type.getTypeName(), type);
        }
        return map;
    }

    public EcTaskType mustGet(Long typeId) {
        EcTaskType type = typeId == null ? null : taskTypeMapper.selectById(typeId);
        if (type == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "任务类型不存在");
        }
        return type;
    }

    /** 新建工单时，任务类型必须是启用的。 */
    public EcTaskType mustGetEnabled(Long typeId) {
        EcTaskType type = mustGet(typeId);
        if (!EcLookupService.STATUS_ENABLED.equals(type.getStatus())) {
            throw new ServiceException(ErrorCode.FAIL, "任务类型「" + type.getTypeName() + "」已停用，不能选择");
        }
        return type;
    }

    private void checkUnique(String typeName, Long excludeId) {
        long count = taskTypeMapper.selectCount(new LambdaQueryWrapper<EcTaskType>()
                .eq(EcTaskType::getTypeName, typeName.trim())
                .ne(excludeId != null, EcTaskType::getTypeId, excludeId));
        if (count > 0) {
            throw new ServiceException(ErrorCode.FAIL, "任务类型「" + typeName.trim() + "」已存在");
        }
    }
}
