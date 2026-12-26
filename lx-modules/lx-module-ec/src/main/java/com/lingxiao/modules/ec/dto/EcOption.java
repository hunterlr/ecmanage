package com.lingxiao.modules.ec.dto;

import lombok.Data;

/** 下拉候选项：责任人（系统用户）、产品等。 */
@Data
public class EcOption {

    private Long id;

    private String label;

    /** 辅助信息：用户的用户名、产品的规格等。 */
    private String sub;

    private String code;
}
