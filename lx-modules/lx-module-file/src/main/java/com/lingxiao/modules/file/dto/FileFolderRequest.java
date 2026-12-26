package com.lingxiao.modules.file.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 目录新建 / 重命名请求。
 */
@Data
public class FileFolderRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "目录名称不能为空")
    @Size(max = 100, message = "目录名称不能超过 100 个字符")
    private String name;

    /** 排序值，可为空 */
    private Integer sort;
}
