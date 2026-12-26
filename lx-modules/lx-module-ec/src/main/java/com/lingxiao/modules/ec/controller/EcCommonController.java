package com.lingxiao.modules.ec.controller;

import com.lingxiao.common.core.domain.R;
import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.service.EcLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 电商模块公共接口：下拉候选。只读且不含敏感信息，登录即可访问。 */
@RestController
@RequestMapping("/api/admin/ec/common")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcCommonController {

    private final EcLookupService lookupService;

    /** 责任人候选：所有启用的后台用户。 */
    @GetMapping("/users")
    public R<List<EcOption>> users() {
        return R.ok(lookupService.userOptions());
    }
}
