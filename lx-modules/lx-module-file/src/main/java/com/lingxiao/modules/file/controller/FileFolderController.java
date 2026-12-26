package com.lingxiao.modules.file.controller;

import com.lingxiao.common.core.domain.R;
import com.lingxiao.common.log.annotation.Log;
import com.lingxiao.common.log.enums.BusinessType;
import com.lingxiao.common.security.annotation.RequiresPermission;
import com.lingxiao.modules.file.dto.FileFolderRequest;
import com.lingxiao.modules.file.dto.FileFolderVO;
import com.lingxiao.modules.file.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 文件目录（文件库）接口：{@code /api/admin/file/folder}。
 *
 * <p>目录只做一级归类，文件归属由 {@code sys_file.folder_id} 记录（0 表示未分类）。
 * 浏览目录列表需要 {@code platform:file:list}；新建 / 重命名 / 删除分别校验
 * {@code platform:file:folder:add|edit|delete}。</p>
 */
@RestController
@RequestMapping("/api/admin/file/folder")
@RequiredArgsConstructor
public class FileFolderController {

    private final FileService fileService;

    @RequiresPermission("platform:file:list")
    @GetMapping("/list")
    public R<List<FileFolderVO>> list() {
        return R.ok(fileService.folders());
    }

    @RequiresPermission("platform:file:folder:add")
    @Log(title = "新建文件目录", businessType = BusinessType.INSERT)
    @PostMapping
    public R<FileFolderVO> create(@Valid @RequestBody FileFolderRequest request) {
        return R.ok(fileService.createFolder(request.getName(), request.getSort()));
    }

    @RequiresPermission("platform:file:folder:edit")
    @Log(title = "重命名文件目录", businessType = BusinessType.UPDATE)
    @PutMapping("/{folderId}")
    public R<FileFolderVO> rename(@PathVariable Long folderId, @Valid @RequestBody FileFolderRequest request) {
        return R.ok(fileService.renameFolder(folderId, request.getName(), request.getSort()));
    }

    @RequiresPermission("platform:file:folder:delete")
    @Log(title = "删除文件目录", businessType = BusinessType.DELETE)
    @DeleteMapping("/{folderId}")
    public R<Void> delete(@PathVariable Long folderId) {
        fileService.deleteFolder(folderId);
        return R.ok();
    }
}
