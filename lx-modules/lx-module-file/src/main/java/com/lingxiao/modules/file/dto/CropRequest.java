package com.lingxiao.modules.file.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 图片裁剪请求：按原图像素坐标裁剪一块区域，生成一份新文件（不改原图）。
 */
@Data
public class CropRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "裁剪起点 x 不能为空")
    @Min(value = 0, message = "裁剪起点 x 不能小于 0")
    private Integer x;

    @NotNull(message = "裁剪起点 y 不能为空")
    @Min(value = 0, message = "裁剪起点 y 不能小于 0")
    private Integer y;

    @NotNull(message = "裁剪宽度不能为空")
    @Min(value = 1, message = "裁剪宽度必须大于 0")
    private Integer width;

    @NotNull(message = "裁剪高度不能为空")
    @Min(value = 1, message = "裁剪高度必须大于 0")
    private Integer height;
}
