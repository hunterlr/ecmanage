package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.entity.EcPersonal;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcCustomerMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import com.lingxiao.modules.ec.mapper.EcWorkOrderMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 店铺主体规则测试：新建必选启用主体、编辑保留原主体、切换主体校验、启用前置。 */
@DisplayName("EcShopService 店铺主体规则")
class EcShopServiceTest {

    private EcShopMapper shopMapper;
    private EcCustomerMapper customerMapper;
    private EcWorkOrderMapper workOrderMapper;
    private EcCompanyService companyService;
    private EcPersonalService personalService;
    private EcLookupService lookupService;
    private EcShopService service;

    /** Lambda 构造器依赖 MyBatis-Plus 表元数据缓存，纯单测需手动初始化。 */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, EcShop.class);
        TableInfoHelper.initTableInfo(assistant, EcCompany.class);
        TableInfoHelper.initTableInfo(assistant, EcPersonal.class);
    }

    @BeforeEach
    void setUp() {
        shopMapper = mock(EcShopMapper.class);
        customerMapper = mock(EcCustomerMapper.class);
        workOrderMapper = mock(EcWorkOrderMapper.class);
        companyService = mock(EcCompanyService.class);
        personalService = mock(EcPersonalService.class);
        lookupService = mock(EcLookupService.class);
        service = new EcShopService(shopMapper, customerMapper, workOrderMapper, companyService, personalService,
                lookupService);
        when(lookupService.companyNames(any())).thenReturn(Collections.emptyMap());
        when(lookupService.personalNames(any())).thenReturn(Collections.emptyMap());
    }

    @Test
    @DisplayName("新建店铺必须选择启用中的公司，保存主体类型与主体 ID")
    void createsShopWithEnabledCompany() {
        when(companyService.mustGetEnabled(100L)).thenReturn(company(100L, "凌霄科技", "0"));
        EcShop input = shop("  测试店铺  ", " taobao ", "3", 100L, null);

        service.create(input);

        ArgumentCaptor<EcShop> captor = ArgumentCaptor.forClass(EcShop.class);
        verify(shopMapper).insert(captor.capture());
        EcShop saved = captor.getValue();
        assertThat(saved.getShopName()).isEqualTo("测试店铺");
        assertThat(saved.getPlatform()).isEqualTo("taobao");
        assertThat(saved.getSubjectType()).isEqualTo("3");
        assertThat(saved.getSubjectId()).isEqualTo(100L);
        assertThat(saved.getStatus()).isEqualTo("0");
    }

    @Test
    @DisplayName("新建店铺未选择主体时拒绝保存")
    void rejectsMissingSubject() {
        EcShop input = shop("测试店铺", "taobao", "3", null, null);

        ServiceException e = catchThrowableOfType(() -> service.create(input), ServiceException.class);

        assertThat(e.getMessage()).contains("请选择所属主体");
        verify(shopMapper, never()).insert(any());
    }

    @Test
    @DisplayName("新建店铺选择的主体类型与个人/个体户记录不一致时拒绝")
    void rejectsSubjectTypeMismatch() {
        EcPersonal personal = new EcPersonal();
        personal.setPersonalId(200L);
        personal.setSubjectType("2");
        personal.setName("张三个体");
        personal.setStatus("0");
        when(personalService.mustGetEnabled(200L)).thenReturn(personal);
        EcShop input = shop("测试店铺", "taobao", "1", 200L, null);

        ServiceException e = catchThrowableOfType(() -> service.create(input), ServiceException.class);

        assertThat(e.getMessage()).contains("不一致");
        verify(shopMapper, never()).insert(any());
    }

    @Test
    @DisplayName("编辑店铺可保留已停用的原主体，但不能把店铺改为启用")
    void keepsDisabledSubjectWhenUnchanged() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "1");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(shopMapper.updateById(any(EcShop.class))).thenReturn(1);
        when(companyService.mustGet(100L)).thenReturn(company(100L, "凌霄科技", "1"));
        EcShop input = shop("测试店铺2", "tmall", "3", 100L, "0");

        ServiceException e = catchThrowableOfType(() -> service.update(11L, input), ServiceException.class);

        assertThat(e.getMessage()).contains("所属主体已停用");
        verify(shopMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("编辑店铺保留停用原主体且保持停用时可以保存")
    void updatesWithUnchangedDisabledSubject() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "1");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(shopMapper.updateById(any(EcShop.class))).thenReturn(1);
        when(companyService.mustGet(100L)).thenReturn(company(100L, "凌霄科技", "1"));
        EcShop input = shop("测试店铺2", "tmall", "3", 100L, "1");

        service.update(11L, input);

        verify(companyService).mustGet(100L);
        verify(companyService, never()).mustGetEnabled(100L);
        verify(shopMapper).updateById(existing);
        assertThat(existing.getShopName()).isEqualTo("测试店铺2");
        assertThat(existing.getStatus()).isEqualTo("1");
    }

    @Test
    @DisplayName("编辑店铺切换到停用的目标主体时拒绝")
    void rejectsSwitchingToDisabledSubject() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "0");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(companyService.mustGetEnabled(101L))
                .thenThrow(new ServiceException(com.lingxiao.common.core.enums.ErrorCode.FAIL, "公司已停用"));
        EcShop input = shop("测试店铺", "taobao", "3", 101L, "0");

        ServiceException e = catchThrowableOfType(() -> service.update(11L, input), ServiceException.class);

        assertThat(e.getMessage()).contains("公司已停用");
        verify(shopMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("历史店铺未补选主体时不能启用")
    void rejectsEnablingHistoricalShopWithoutSubject() {
        EcShop existing = shop("历史店铺", "taobao", "1", null, "1");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);

        ServiceException e = catchThrowableOfType(() -> service.changeStatus(11L, "0"), ServiceException.class);

        assertThat(e.getMessage()).contains("请先在编辑中");
        verify(shopMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("店铺启用时所属主体必须处于启用状态")
    void rejectsEnablingWhenSubjectDisabled() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "1");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(companyService.mustGetEnabled(100L))
                .thenThrow(new ServiceException(com.lingxiao.common.core.enums.ErrorCode.FAIL, "公司已停用"));

        ServiceException e = catchThrowableOfType(() -> service.changeStatus(11L, "0"), ServiceException.class);

        assertThat(e.getMessage()).contains("公司已停用");
        verify(shopMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("停用的店铺可以继续停用，不校验主体")
    void allowsDisablingShop() {
        EcShop existing = shop("历史店铺", "taobao", "1", null, "0");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);

        service.changeStatus(11L, "1");

        verify(shopMapper).updateById(existing);
        assertThat(existing.getStatus()).isEqualTo("1");
    }

    @Test
    @DisplayName("详情回填所属主体名称")
    void fillsSubjectName() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "0");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(lookupService.companyNames(any())).thenReturn(Collections.singletonMap(100L, "凌霄科技"));

        EcShop detail = service.detail(11L);

        assertThat(detail.getSubjectName()).isEqualTo("凌霄科技");
    }

    @Test
    @DisplayName("有客户或工单的店铺不能删除")
    void rejectsDeleteWhenReferenced() {
        EcShop existing = shop("测试店铺", "taobao", "3", 100L, "0");
        existing.setShopId(11L);
        when(shopMapper.selectById(11L)).thenReturn(existing);
        when(customerMapper.selectCount(any())).thenReturn(1L);
        when(workOrderMapper.selectCount(any())).thenReturn(0L);

        ServiceException e = catchThrowableOfType(() -> service.delete(11L), ServiceException.class);

        assertThat(e.getMessage()).contains("不能删除");
        verify(shopMapper, never()).deleteById(11L);
    }

    private static EcCompany company(Long id, String name, String status) {
        EcCompany company = new EcCompany();
        company.setCompanyId(id);
        company.setCompanyName(name);
        company.setStatus(status);
        return company;
    }

    private static EcShop shop(String name, String platform, String subjectType, Long subjectId, String status) {
        EcShop shop = new EcShop();
        shop.setShopName(name);
        shop.setPlatform(platform);
        shop.setSubjectType(subjectType);
        shop.setSubjectId(subjectId);
        shop.setStatus(status);
        return shop;
    }
}
