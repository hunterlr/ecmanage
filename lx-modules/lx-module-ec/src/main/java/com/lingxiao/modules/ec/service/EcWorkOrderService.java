package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.dto.WorkOrderRequest;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.entity.EcWorkOrder;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import com.lingxiao.modules.ec.util.EcJson;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 产品工单。 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcWorkOrderService {

    private final EcWorkOrderMapper orderMapper;
    private final EcShopService shopService;
    private final EcProductService productService;
    private final EcTaskTypeService taskTypeService;
    private final EcLookupService lookupService;

    public PageResult<WorkOrderRequest> page(long pageNum, long pageSize, Long shopId, Long productId, Long typeId,
                                             String status, List<String> statusList, String priority, Long assigneeId,
                                             LocalDate dueBegin, LocalDate dueEnd) {
        Page<EcWorkOrder> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<EcWorkOrder> wrapper = filter(shopId, productId, typeId, status, statusList, priority,
                assigneeId, dueBegin, dueEnd);
        Page<EcWorkOrder> result = orderMapper.selectPage(page, wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), toRequests(result.getRecords()));
    }

    /** 不分页：当前筛选条件下的全部工单，Excel 导出用。 */
    public List<WorkOrderRequest> listAll(Long shopId, Long productId, Long typeId, String status,
                                          List<String> statusList, String priority, Long assigneeId,
                                          LocalDate dueBegin, LocalDate dueEnd) {
        return toRequests(orderMapper.selectList(
                filter(shopId, productId, typeId, status, statusList, priority, assigneeId, dueBegin, dueEnd)));
    }

    /** 概览：待处理、处理中、今日到期、已逾期。 */
    public Map<String, Long> overview() {
        LocalDate today = LocalDate.now();
        Map<String, Long> data = new LinkedHashMap<>();
        data.put("pending", countByStatus(EcWorkOrder.STATUS_PENDING, null, null));
        data.put("doing", countByStatus(EcWorkOrder.STATUS_DOING, null, null));
        data.put("dueToday", countUnfinished(today, today));
        data.put("overdue", countUnfinished(null, today.minusDays(1)));
        data.put("done", countByStatus(EcWorkOrder.STATUS_DONE, null, null));
        return data;
    }

    public WorkOrderRequest detail(Long orderId) {
        List<WorkOrderRequest> list = toRequests(Collections.singletonList(mustGet(orderId)));
        return list.get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(WorkOrderRequest request) {
        validateRefs(request, null);
        EcWorkOrder order = new EcWorkOrder();
        apply(order, request);
        order.setOrderId(null);
        if (!StringUtils.hasText(order.getStatus())) {
            order.setStatus(EcWorkOrder.STATUS_PENDING);
        }
        if (!StringUtils.hasText(order.getPriority())) {
            order.setPriority("2");
        }
        if (order.getDueDate() == null) {
            EcTaskType type = taskTypeService.mustGet(order.getTypeId());
            if (type.getDefaultDueDays() != null) {
                order.setDueDate(LocalDate.now().plusDays(type.getDefaultDueDays()));
            }
        }
        normalizeStatus(order);
        order.setCreateBy(EcShopService.currentUserId());
        orderMapper.insert(order);
        return order.getOrderId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long orderId, WorkOrderRequest request) {
        EcWorkOrder existing = mustGet(orderId);
        validateRefs(request, existing);
        apply(existing, request);
        normalizeStatus(existing);
        existing.setUpdateBy(EcShopService.currentUserId());
        if (orderMapper.updateById(existing) == 0) {
            throw new ServiceException(ErrorCode.FAIL, "工单已被他人修改，请刷新后重试");
        }
    }

    /** 行内改状态：完成时记录完成时间，改回其他状态时清空。 */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long orderId, String status) {
        List<String> errors = new ArrayList<>();
        updateStatus(mustGet(orderId), status, errors);
        if (!errors.isEmpty()) {
            throw new ServiceException(ErrorCode.FAIL, errors.get(0));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchChangeStatus(List<Long> orderIds, String status) {
        checkBatch(orderIds);
        int changed = 0;
        for (EcWorkOrder order : orderMapper.selectBatchIds(orderIds)) {
            updateStatus(order, status, new ArrayList<String>());
            changed++;
        }
        return changed;
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchAssign(List<Long> orderIds, Long assigneeId) {
        checkBatch(orderIds);
        if (assigneeId != null && !userIds().contains(assigneeId)) {
            throw new ServiceException(ErrorCode.FAIL, "责任人必须是启用的后台用户");
        }
        int changed = 0;
        for (EcWorkOrder order : orderMapper.selectBatchIds(orderIds)) {
            order.setAssigneeId(assigneeId);
            order.setUpdateBy(EcShopService.currentUserId());
            orderMapper.updateById(order);
            changed++;
        }
        return changed;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long orderId) {
        mustGet(orderId);
        orderMapper.deleteById(orderId);
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<Long> orderIds) {
        checkBatch(orderIds);
        int deleted = 0;
        for (EcWorkOrder order : orderMapper.selectBatchIds(orderIds)) {
            orderMapper.deleteById(order.getOrderId());
            deleted++;
        }
        return deleted;
    }

    public EcWorkOrder mustGet(Long orderId) {
        EcWorkOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null) {
            throw new ServiceException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        return order;
    }

    /** 批量操作至少要选一条。 */
    private void checkBatch(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "请先勾选要操作的工单");
        }
    }

    private LambdaQueryWrapper<EcWorkOrder> filter(Long shopId, Long productId, Long typeId, String status,
                                                   List<String> statusList, String priority, Long assigneeId,
                                                   LocalDate dueBegin, LocalDate dueEnd) {
        List<String> statuses = statusList;
        if ((statuses == null || statuses.isEmpty()) && StringUtils.hasText(status)) {
            statuses = Collections.singletonList(status);
        }
        return new LambdaQueryWrapper<EcWorkOrder>()
                .eq(shopId != null, EcWorkOrder::getShopId, shopId)
                .eq(productId != null, EcWorkOrder::getProductId, productId)
                .eq(typeId != null, EcWorkOrder::getTypeId, typeId)
                .in(statuses != null && !statuses.isEmpty(), EcWorkOrder::getStatus, statuses)
                .eq(StringUtils.hasText(priority), EcWorkOrder::getPriority, priority)
                .eq(assigneeId != null, EcWorkOrder::getAssigneeId, assigneeId)
                .ge(dueBegin != null, EcWorkOrder::getDueDate, dueBegin)
                .le(dueEnd != null, EcWorkOrder::getDueDate, dueEnd)
                .orderByAsc(EcWorkOrder::getStatus)
                .orderByAsc(EcWorkOrder::getDueDate)
                .orderByDesc(EcWorkOrder::getCreateTime);
    }

    private long countByStatus(String status, LocalDate from, LocalDate to) {
        return orderMapper.selectCount(new LambdaQueryWrapper<EcWorkOrder>()
                .eq(EcWorkOrder::getStatus, status)
                .ge(from != null, EcWorkOrder::getDueDate, from)
                .le(to != null, EcWorkOrder::getDueDate, to));
    }

    /** 未完成（待处理 + 处理中）且截止日期在区间内的工单数。 */
    private long countUnfinished(LocalDate from, LocalDate to) {
        return orderMapper.selectCount(new LambdaQueryWrapper<EcWorkOrder>()
                .in(EcWorkOrder::getStatus, EcWorkOrder.STATUS_PENDING, EcWorkOrder.STATUS_DOING)
                .isNotNull(EcWorkOrder::getDueDate)
                .ge(from != null, EcWorkOrder::getDueDate, from)
                .le(to != null, EcWorkOrder::getDueDate, to));
    }

    private void updateStatus(EcWorkOrder order, String status, List<String> errors) {
        if (!EcWorkOrder.STATUS_PENDING.equals(status) && !EcWorkOrder.STATUS_DOING.equals(status)
                && !EcWorkOrder.STATUS_DONE.equals(status)) {
            errors.add("未知的执行状态：" + status);
            return;
        }
        order.setStatus(status);
        order.setFinishTime(EcWorkOrder.STATUS_DONE.equals(status) ? LocalDateTime.now() : null);
        order.setUpdateBy(EcShopService.currentUserId());
        orderMapper.updateById(order);
    }

    /** 店铺、产品、任务类型必须存在；换成了别的且已停用的，不允许。 */
    private void validateRefs(WorkOrderRequest request, EcWorkOrder existing) {
        if (existing == null || !existing.getShopId().equals(request.getShopId())) {
            shopService.mustGetEnabled(request.getShopId());
        } else {
            shopService.mustGet(request.getShopId());
        }
        if (existing == null || !existing.getProductId().equals(request.getProductId())) {
            productService.mustGetEnabled(request.getProductId());
        } else {
            productService.mustGet(request.getProductId());
        }
        if (existing == null || !existing.getTypeId().equals(request.getTypeId())) {
            taskTypeService.mustGetEnabled(request.getTypeId());
        } else {
            taskTypeService.mustGet(request.getTypeId());
        }
        if (request.getAssigneeId() != null && !userIds().contains(request.getAssigneeId())) {
            throw new ServiceException(ErrorCode.FAIL, "责任人必须是启用的后台用户");
        }
    }

    /** 状态为空默认待处理；取值不在三种状态内按待处理。 */
    private void normalizeStatus(EcWorkOrder order) {
        if (!EcWorkOrder.STATUS_DOING.equals(order.getStatus()) && !EcWorkOrder.STATUS_DONE.equals(order.getStatus())) {
            order.setStatus(EcWorkOrder.STATUS_PENDING);
        }
        if (EcWorkOrder.STATUS_DONE.equals(order.getStatus())) {
            order.setFinishTime(order.getFinishTime() == null ? LocalDateTime.now() : order.getFinishTime());
        } else {
            order.setFinishTime(null);
        }
    }

    private void apply(EcWorkOrder order, WorkOrderRequest request) {
        order.setShopId(request.getShopId());
        order.setProductId(request.getProductId());
        order.setTypeId(request.getTypeId());
        order.setLink(EcShopService.trimToNull(request.getLink()));
        order.setContent(EcShopService.trimToNull(request.getContent()));
        order.setStatus(request.getStatus());
        order.setPriority(StringUtils.hasText(request.getPriority()) ? request.getPriority() : "2");
        order.setDueDate(request.getDueDate());
        order.setAssigneeId(request.getAssigneeId());
        order.setAttachments(EcJson.writeList(request.getAttachments()));
        order.setRemark(request.getRemark());
    }

    private List<Long> userIds() {
        List<Long> ids = new ArrayList<>();
        for (EcOption option : lookupService.userOptions()) {
            ids.add(option.getId());
        }
        return ids;
    }

    private List<WorkOrderRequest> toRequests(List<EcWorkOrder> rows) {
        List<WorkOrderRequest> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        List<Long> shopIds = new ArrayList<>();
        List<Long> productIds = new ArrayList<>();
        List<Long> typeIds = new ArrayList<>();
        List<Long> userIds = new ArrayList<>();
        for (EcWorkOrder row : rows) {
            shopIds.add(row.getShopId());
            productIds.add(row.getProductId());
            typeIds.add(row.getTypeId());
            if (row.getAssigneeId() != null) {
                userIds.add(row.getAssigneeId());
            }
            if (row.getCreateBy() != null) {
                userIds.add(row.getCreateBy());
            }
        }
        Map<Long, EcShop> shops = lookupService.shops(shopIds);
        Map<Long, EcProduct> products = lookupService.products(productIds);
        Map<Long, String> typeNames = lookupService.typeNames(typeIds);
        Map<Long, String> userNames = lookupService.userNames();
        for (EcWorkOrder row : rows) {
            WorkOrderRequest vo = new WorkOrderRequest();
            vo.setOrderId(row.getOrderId());
            vo.setShopId(row.getShopId());
            EcShop shop = shops.get(row.getShopId());
            vo.setShopName(shop == null ? null : shop.getShopName());
            vo.setShopPlatform(shop == null ? null : shop.getPlatform());
            vo.setProductId(row.getProductId());
            EcProduct product = products.get(row.getProductId());
            if (product != null) {
                vo.setProductCode(product.getProductCode());
                vo.setProductName(product.getProductName());
            }
            vo.setTypeId(row.getTypeId());
            vo.setTypeName(typeNames.get(row.getTypeId()));
            vo.setLink(row.getLink());
            vo.setContent(row.getContent());
            vo.setStatus(row.getStatus());
            vo.setPriority(row.getPriority());
            vo.setDueDate(row.getDueDate());
            vo.setAssigneeId(row.getAssigneeId());
            vo.setAssigneeName(row.getAssigneeId() == null ? null : userNames.get(row.getAssigneeId()));
            vo.setCreateBy(row.getCreateBy());
            vo.setCreateByName(row.getCreateBy() == null ? null : userNames.get(row.getCreateBy()));
            vo.setCreateTime(row.getCreateTime());
            vo.setFinishTime(row.getFinishTime());
            vo.setAttachments(EcJson.readStrings(row.getAttachments()));
            vo.setRemark(row.getRemark());
            result.add(vo);
        }
        return result;
    }
}
