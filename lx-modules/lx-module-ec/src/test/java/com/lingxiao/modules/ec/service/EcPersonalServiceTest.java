package com.lingxiao.modules.ec.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.entity.EcPersonal;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.mapper.EcPersonalMapper;
import com.lingxiao.modules.ec.mapper.EcShopMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 个人 / 个体户主体规则测试：类型校验、类型变更同步店铺、停用联动、删除保护。 */
@DisplayName("EcPersonalService 个人/个体户管理")
class EcPersonalServiceTest {

    private EcPersonalMapper personalMapper;
    private EcShopMapper shopMapper;
    private EcPersonalService service;

    /** Lambda 构造器依赖 MyBatis-Plus 表元数据缓存，纯单测需手动初始化。 */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, EcPersonal.class);
        TableInfoHelper.initTableInfo(assistant, EcShop.class);
    }

    @BeforeEach
    void setUp() {
        personalMapper = mock(EcPersonalMapper.class);
        shopMapper = mock(EcShopMapper.class);
        service = new EcPersonalService(personalMapper, shopMapper);
    }

    @Test
    @DisplayName("新增时类型只能是个人或个体户，名称去空格，状态默认启用")
    void createsPersonalSubject() {
        EcPersonal input = new EcPersonal();
        input.setSubjectType("1");
        input.setName("  张三  ");
        input.setContact(" ");

        service.create(input);

        assertThat(input.getPersonalId()).isNull();
        assertThat(input.getName()).isEqualTo("张三");
        assertThat(input.getContact()).isNull();
        assertThat(input.getStatus()).isEqualTo("0");
        verify(personalMapper).insert(input);
    }

    @Test
    @DisplayName("新增时非法主体类型被拒绝")
    void rejectsInvalidSubjectType() {
        EcPersonal input = new EcPersonal();
        input.setSubjectType("3");
        input.setName("张三");

        ServiceException e = catchThrowableOfType(() -> service.create(input), ServiceException.class);

        assertThat(e.getMessage()).contains("个人或个体户");
        verify(personalMapper, never()).insert(any());
    }

    @Test
    @DisplayName("个人改为个体户时同步其下店铺的主体类型")
    void updateTypeMovesShops() {
        EcPersonal existing = personal(1L, "1", "张三", "0");
        when(personalMapper.selectById(1L)).thenReturn(existing);
        when(personalMapper.updateById(any(EcPersonal.class))).thenReturn(1);
        EcPersonal input = new EcPersonal();
        input.setSubjectType("2");
        input.setName("张三个体");
        input.setStatus("0");

        service.update(1L, input);

        verify(shopMapper, times(1)).update(isNull(), any());
        assertThat(existing.getSubjectType()).isEqualTo("2");
    }

    @Test
    @DisplayName("停用个人 / 个体户时联动停用其下店铺")
    void disablingCascadesShops() {
        EcPersonal existing = personal(1L, "1", "张三", "0");
        when(personalMapper.selectById(1L)).thenReturn(existing);
        when(personalMapper.updateById(any(EcPersonal.class))).thenReturn(1);
        EcPersonal input = new EcPersonal();
        input.setSubjectType("1");
        input.setName("张三");
        input.setStatus("1");

        service.update(1L, input);

        verify(shopMapper).update(isNull(), any());
        assertThat(existing.getStatus()).isEqualTo("1");
    }

    @Test
    @DisplayName("停用接口联动停用店铺；重新启用不自动恢复店铺")
    void changeStatusDisablesButDoesNotRestore() {
        EcPersonal existing = personal(1L, "1", "张三", "0");
        when(personalMapper.selectById(1L)).thenReturn(existing);

        service.changeStatus(1L, "1");
        verify(shopMapper).update(isNull(), any());

        when(personalMapper.selectById(1L)).thenReturn(personal(1L, "1", "张三", "1"));
        service.changeStatus(1L, "0");
        verify(shopMapper, times(1)).update(isNull(), any());
    }

    @Test
    @DisplayName("主体下还有店铺时不能删除")
    void rejectsDeleteWhenShopsExist() {
        when(personalMapper.selectById(1L)).thenReturn(personal(1L, "1", "张三", "0"));
        when(shopMapper.selectCount(any())).thenReturn(1L);

        ServiceException e = catchThrowableOfType(() -> service.delete(1L), ServiceException.class);

        assertThat(e.getMessage()).contains("不能删除");
        verify(personalMapper, never()).deleteById(1L);
    }

    @Test
    @DisplayName("没有店铺时可以删除")
    void deletesWhenNoShop() {
        when(personalMapper.selectById(1L)).thenReturn(personal(1L, "2", "张三个体", "0"));
        when(shopMapper.selectCount(any())).thenReturn(0L);

        service.delete(1L);

        verify(personalMapper).deleteById(1L);
    }

    @Test
    @DisplayName("停用的个人 / 个体户不能用于新建店铺")
    void rejectsDisabledPersonalAsSubject() {
        when(personalMapper.selectById(1L)).thenReturn(personal(1L, "1", "张三", "1"));

        ServiceException e = catchThrowableOfType(() -> service.mustGetEnabled(1L), ServiceException.class);

        assertThat(e.getMessage()).contains("已停用");
    }

    private static EcPersonal personal(Long id, String type, String name, String status) {
        EcPersonal personal = new EcPersonal();
        personal.setPersonalId(id);
        personal.setSubjectType(type);
        personal.setName(name);
        personal.setStatus(status);
        return personal;
    }
}
