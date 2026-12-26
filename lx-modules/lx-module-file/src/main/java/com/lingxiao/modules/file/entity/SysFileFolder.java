package com.lingxiao.modules.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.lingxiao.common.mybatis.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文件目录（sys_file_folder）。
 *
 * <p>文件库用一级目录做归类；{@code parentId} 先保留，后续要做多级目录时不用改表。
 * 文件通过 {@code sys_file.folder_id} 归属目录，0 表示未分类。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_file_folder")
public class SysFileFolder extends BaseEntity {

    @TableId(value = "folder_id", type = IdType.ASSIGN_ID)
    private Long folderId;

    /** 父目录 ID，0 表示一级目录 */
    private Long parentId;

    /** 目录名称，同一父目录下不重复 */
    private String name;

    /** 排序值，越小越靠前 */
    private Integer sort;
}
