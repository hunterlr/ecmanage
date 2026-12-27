package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcCompany;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcCompanyMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 公司主体规则测试：保存清洗、停用联动、删除保护、启用校验。 */
@DisplayName("EcCompanyService 公司管理")
class EcCompanyServiceTest {

    private EcCompanyMapper companyMapper;
    private EcShopMapper shopMapper;
    private EcCompanyService service;

    /** Lambda 构造器依赖 MyBatis-Plus 表元数据缓存，纯单测需手动初始化。 */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, EcCompany.class);
        TableInfoHelper.initTableInfo(assistant, EcShop.class);
    }

    @BeforeEach
    void setUp() {
        companyMapper = mock(EcCompanyMapper.class);
        shopMapper = mock(EcShopMapper.class);
        service = new EcCompanyService(companyMapper, shopMapper);
    }

    @Test
    @DisplayName("新增时去掉名称首尾空格，空白联系人转空，状态默认启用")
    void createsWithTrimmedFields() {
        EcCompany input = new EcCompany();
        input.setCompanyName("  凌霄科技  ");
        input.setContact("   ");
        input.setPhone(" 13800000000 ");
        input.setCreditCode(" 91310000X ");

        service.create(input);

        ArgumentCaptor<EcCompany> captor = ArgumentCaptor.forClass(EcCompany.class);
        verify(companyMapper).insert(captor.capture());
        EcCompany saved = captor.getValue();
        assertThat(saved.getCompanyName()).isEqualTo("凌霄科技");
        assertThat(saved.getContact()).isNull();
        assertThat(saved.getPhone()).isEqualTo("13800000000");
        assertThat(saved.getCreditCode()).isEqualTo("91310000X");
        assertThat(saved.getStatus()).isEqualTo("0");
        assertThat(saved.getCompanyId()).isNull();
    }

    @Test
    @DisplayName("编辑时把公司从启用改为停用会联动停用其下店铺")
    void updateDisablingCascadesShops() {
        EcCompany existing = company(1L, "凌霄科技", "0");
        when(companyMapper.selectById(1L)).thenReturn(existing);
        when(companyMapper.updateById(any(EcCompany.class))).thenReturn(1);
        EcCompany input = new EcCompany();
        input.setCompanyName("凌霄科技2");
        input.setStatus("1");

        service.update(1L, input);

        verify(shopMapper).update(isNull(), any());
        assertThat(existing.getStatus()).isEqualTo("1");
        assertThat(existing.getCompanyName()).isEqualTo("凌霄科技2");
    }

    @Test
    @DisplayName("重新启用公司不自动恢复店铺")
    void updateEnablingDoesNotRestoreShops() {
        EcCompany existing = company(1L, "凌霄科技", "1");
        when(companyMapper.selectById(1L)).thenReturn(existing);
        when(companyMapper.updateById(any(EcCompany.class))).thenReturn(1);
        EcCompany input = new EcCompany();
        input.setCompanyName("凌霄科技");
        input.setStatus("0");

        service.update(1L, input);

        verify(shopMapper, never()).update(any(), any());
        assertThat(existing.getStatus()).isEqualTo("0");
    }

    @Test
    @DisplayName("停用公司接口会联动停用其下店铺")
    void changeStatusDisablesShops() {
        when(companyMapper.selectById(1L)).thenReturn(company(1L, "凌霄科技", "0"));

        service.changeStatus(1L, "1");

        verify(shopMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("公司下还有店铺时不能删除")
    void rejectsDeleteWhenShopsExist() {
        when(companyMapper.selectById(1L)).thenReturn(company(1L, "凌霄科技", "0"));
        when(shopMapper.selectCount(any())).thenReturn(2L);

        ServiceException e = catchThrowableOfType(() -> service.delete(1L), ServiceException.class);

        assertThat(e.getMessage()).contains("2").contains("不能删除");
        verify(companyMapper, never()).deleteById(1L);
    }

    @Test
    @DisplayName("没有店铺时可以删除")
    void deletesWhenNoShop() {
        when(companyMapper.selectById(1L)).thenReturn(company(1L, "凌霄科技", "0"));
        when(shopMapper.selectCount(any())).thenReturn(0L);

        service.delete(1L);

        verify(companyMapper).deleteById(1L);
    }

    @Test
    @DisplayName("停用的公司不能用于新建店铺")
    void rejectsDisabledCompanyAsSubject() {
        when(companyMapper.selectById(1L)).thenReturn(company(1L, "凌霄科技", "1"));

        ServiceException e = catchThrowableOfType(() -> service.mustGetEnabled(1L), ServiceException.class);

        assertThat(e.getMessage()).contains("已停用");
    }

    private static EcCompany company(Long id, String name, String status) {
        EcCompany company = new EcCompany();
        company.setCompanyId(id);
        company.setCompanyName(name);
        company.setStatus(status);
        return company;
    }
}
