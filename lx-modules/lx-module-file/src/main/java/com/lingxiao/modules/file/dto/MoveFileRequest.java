package com.lingxiao.modules.file.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 移动文件到目录请求。
 */
@Data
public class MoveFileRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标目录 ID；null 或 0 表示移到「未分类」 */
    private Long folderId;
}
