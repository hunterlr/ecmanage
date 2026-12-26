package com.lingxiao.modules.system.service;

import com.lingxiao.common.core.config.ConfigProvider;
import com.lingxiao.common.core.module.ModuleProvider;
import com.lingxiao.modules.system.entity.SysMenu;
import com.lingxiao.modules.system.mapper.SysLoginLogMapper;
import com.lingxiao.modules.system.mapper.SysMenuMapper;
import com.lingxiao.modules.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 当前用户菜单过滤的测试：模块开关和接口文档开关。
 *
 * <p>接口文档关闭（lx.api-doc.enabled=false）时，「接口文档」菜单不应该下发，
 * 否则点进去只能看到 404；模块关闭时该模块的菜单同样不下发。</p>
 */
@DisplayName("AuthService 菜单过滤")
class AuthServiceMenusTest {

    private ModuleProvider moduleProvider;
    private AuthService authService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<ModuleProvider> providerHolder = mock(ObjectProvider.class);
        moduleProvider = mock(ModuleProvider.class);
        when(providerHolder.getIfAvailable()).thenReturn(moduleProvider);
        when(moduleProvider.isEnabled(anyString())).thenReturn(true);

        ConfigProvider configProvider = mock(ConfigProvider.class);
        when(configProvider.getBooleanValue(anyString(), anyBoolean())).thenReturn(true);

        authService = new AuthService(
                mock(SysUserMapper.class),
                mock(SysMenuMapper.class),
                mock(SysLoginLogMapper.class),
                mock(CaptchaService.class),
                mock(PasswordEncoder.class),
                mock(PasswordPolicy.class),
                mock(SessionPolicy.class),
                configProvider,
                providerHolder);
    }

    @Test
    @DisplayName("接口文档关闭时过滤掉「接口文档」菜单，其余菜单保留")
    void hidesApiDocMenuWhenDisabled() {
        ReflectionTestUtils.setField(authService, "apiDocEnabled", false);

        List<SysMenu> visible = authService.filterMenus(sampleMenus());

        assertThat(visible).extracting(SysMenu::getMenuKey).containsExactly("tool", "tool:job");
    }

    @Test
    @DisplayName("接口文档开启时「接口文档」菜单正常下发")
    void keepsApiDocMenuWhenEnabled() {
        ReflectionTestUtils.setField(authService, "apiDocEnabled", true);

        List<SysMenu> visible = authService.filterMenus(sampleMenus());

        assertThat(visible).extracting(SysMenu::getMenuKey).containsExactly("tool", "tool:job", "tool:api-doc");
    }

    @Test
    @DisplayName("模块关闭时该模块的菜单不下发")
    void hidesMenusOfDisabledModule() {
        when(moduleProvider.isEnabled("cms")).thenReturn(false);
        SysMenu cmsMenu = menu("cms:article", "cms");
        List<SysMenu> menus = sampleMenus();
        menus.add(cmsMenu);

        List<SysMenu> visible = authService.filterMenus(menus);

        assertThat(visible).extracting(SysMenu::getMenuKey).doesNotContain("cms:article");
    }

    /** 系统工具目录 + 定时任务菜单 + 接口文档菜单。 */
    private List<SysMenu> sampleMenus() {
        return new java.util.ArrayList<>(Arrays.asList(
                menu("tool", "system"),
                menu("tool:job", "system"),
                menu("tool:api-doc", "system")));
    }

    private SysMenu menu(String menuKey, String moduleCode) {
        SysMenu menu = new SysMenu();
        menu.setMenuKey(menuKey);
        menu.setModuleCode(moduleCode);
        menu.setMenuType("C");
        return menu;
    }
}
