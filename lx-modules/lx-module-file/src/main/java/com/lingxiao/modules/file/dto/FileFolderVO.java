package com.lingxiao.modules.file.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文件目录（列表返回）。
 */
@Data
public class FileFolderVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long folderId;
    private String name;
    private Integer sort;
    /** 目录下的文件数 */
    private Long fileCount;
    private LocalDateTime createTime;
}
