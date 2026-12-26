package com.lingxiao.modules.ec.service;

import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.dto.WorkOrderRequest;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.entity.EcWorkOrder;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 产品工单的业务规则测试：自动截止日期、状态与完成时间、批量操作参数校验。
 *
 * <p>用 Mockito 隔离 Mapper 和关联服务，不启动 Spring、不连数据库。</p>
 */
@DisplayName("EcWorkOrderService 工单规则")
class EcWorkOrderServiceTest {

    private static final long SHOP_ID = 11L;
    private static final long PRODUCT_ID = 12L;
    private static final long TYPE_ID = 13L;

    private EcWorkOrderMapper orderMapper;
    private EcShopService shopService;
    private EcProductService productService;
    private EcTaskTypeService taskTypeService;
    private EcLookupService lookupService;
    private EcWorkOrderService service;

    @BeforeEach
    void setUp() {
        orderMapper = mock(EcWorkOrderMapper.class);
        shopService = mock(EcShopService.class);
        productService = mock(EcProductService.class);
        taskTypeService = mock(EcTaskTypeService.class);
        lookupService = mock(EcLookupService.class);
        service = new EcWorkOrderService(orderMapper, shopService, productService, taskTypeService, lookupService);

        when(shopService.mustGetEnabled(SHOP_ID)).thenReturn(new EcShop());
        when(shopService.mustGet(SHOP_ID)).thenReturn(new EcShop());
        when(productService.mustGetEnabled(PRODUCT_ID)).thenReturn(new EcProduct());
        when(productService.mustGet(PRODUCT_ID)).thenReturn(new EcProduct());
        EcOption user = new EcOption();
        user.setId(1L);
        user.setLabel("管理员");
        when(lookupService.userOptions()).thenReturn(Collections.singletonList(user));
        when(lookupService.userNames()).thenReturn(Collections.emptyMap());
    }

    @Test
    @DisplayName("没填截止日期时，按任务类型的默认截止天数从今天起算")
    void createsDueDateFromTaskType() {
        EcTaskType type = new EcTaskType();
        type.setDefaultDueDays(3);
        when(taskTypeService.mustGetEnabled(TYPE_ID)).thenReturn(type);
        when(taskTypeService.mustGet(TYPE_ID)).thenReturn(type);

        service.create(request(null, null));

        EcWorkOrder saved = savedOrder();
        assertThat(saved.getDueDate()).isEqualTo(LocalDate.now().plusDays(3));
        assertThat(saved.getStatus()).isEqualTo(EcWorkOrder.STATUS_PENDING);
        assertThat(saved.getPriority()).isEqualTo("2");
    }

    @Test
    @DisplayName("填了截止日期就按填写的保存，不被默认天数覆盖")
    void keepsManualDueDate() {
        EcTaskType type = new EcTaskType();
        type.setDefaultDueDays(3);
        when(taskTypeService.mustGetEnabled(TYPE_ID)).thenReturn(type);
        when(taskTypeService.mustGet(TYPE_ID)).thenReturn(type);
        LocalDate manual = LocalDate.now().plusDays(30);

        service.create(request(manual, null));

        assertThat(savedOrder().getDueDate()).isEqualTo(manual);
    }

    @Test
    @DisplayName("任务类型没有默认天数且没填截止日期时，截止日期为空")
    void leavesDueDateEmptyWhenNoDefault() {
        EcTaskType type = new EcTaskType();
        when(taskTypeService.mustGetEnabled(TYPE_ID)).thenReturn(type);
        when(taskTypeService.mustGet(TYPE_ID)).thenReturn(type);

        service.create(request(null, null));

        assertThat(savedOrder().getDueDate()).isNull();
    }

    @Test
    @DisplayName("改为处理完成时记录完成时间，改回正在处理时清空")
    void recordsAndClearsFinishTime() {
        EcWorkOrder order = new EcWorkOrder();
        order.setOrderId(99L);
        when(orderMapper.selectById(99L)).thenReturn(order);

        service.changeStatus(99L, EcWorkOrder.STATUS_DONE);
        assertThat(order.getFinishTime()).isNotNull();
        assertThat(order.getStatus()).isEqualTo(EcWorkOrder.STATUS_DONE);

        LocalDateTime finishedAt = order.getFinishTime();
        service.changeStatus(99L, EcWorkOrder.STATUS_DOING);
        assertThat(order.getFinishTime()).isNull();
        assertThat(finishedAt).isNotNull();
    }

    @Test
    @DisplayName("未知的执行状态被拒绝，不改数据")
    void rejectsUnknownStatus() {
        EcWorkOrder order = new EcWorkOrder();
        when(orderMapper.selectById(99L)).thenReturn(order);

        ServiceException e = catchThrowableOfType(
                () -> service.changeStatus(99L, "9"), ServiceException.class);

        assertThat(e.getCode()).isEqualTo(1000);
        assertThat(order.getStatus()).isNull();
        verify(orderMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("批量操作没有勾选任何工单时提示先勾选")
    void rejectsEmptyBatch() {
        ServiceException e = catchThrowableOfType(
                () -> service.batchAssign(Collections.<Long>emptyList(), 1L), ServiceException.class);

        assertThat(e.getCode()).isEqualTo(1001);
        assertThat(e.getMessage()).contains("请先勾选");
        verify(orderMapper, never()).selectBatchIds(anyList());
    }

    @Test
    @DisplayName("责任人不是启用的后台用户时拒绝保存")
    void rejectsDisabledAssignee() {
        EcTaskType type = new EcTaskType();
        when(taskTypeService.mustGetEnabled(TYPE_ID)).thenReturn(type);
        when(taskTypeService.mustGet(TYPE_ID)).thenReturn(type);

        ServiceException e = catchThrowableOfType(
                () -> service.create(request(null, 999L)), ServiceException.class);

        assertThat(e.getMessage()).contains("责任人");
        verify(orderMapper, never()).insert(any());
    }

    private WorkOrderRequest request(LocalDate dueDate, Long assigneeId) {
        WorkOrderRequest request = new WorkOrderRequest();
        request.setShopId(SHOP_ID);
        request.setProductId(PRODUCT_ID);
        request.setTypeId(TYPE_ID);
        request.setDueDate(dueDate);
        request.setAssigneeId(assigneeId);
        return request;
    }

    private EcWorkOrder savedOrder() {
        ArgumentCaptor<EcWorkOrder> captor = ArgumentCaptor.forClass(EcWorkOrder.class);
        verify(orderMapper).insert(captor.capture());
        return captor.getValue();
    }
}
