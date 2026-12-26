import http from './request'

/**
 * 文件中心接口，对应 /api/admin/file。
 *
 * <p>上传走 multipart，仍复用同一个 axios 实例：
 * 拦截器会自动带 Token，也会统一处理业务错误。</p>
 */

export function uploadFile(file, { bizType = 'common', remark = '', folderId, onProgress } = {}) {
  const form = new FormData()
  form.append('file', file)
  form.append('bizType', bizType)
  if (remark) {
    form.append('remark', remark)
  }
  if (folderId !== undefined && folderId !== null && folderId !== '') {
    form.append('folderId', String(folderId))
  }
  return http.post('/admin/file/upload', form, {
    timeout: 60000,
    onUploadProgress: (event) => {
      if (onProgress && event.total) {
        onProgress(Math.round((event.loaded / event.total) * 100))
      }
    }
  })
}

/**
 * 上传个人头像（个人中心自助，不要求文件中心权限）。
 * 成功返回 FileVO，写回 avatar 的是 fileId，不是 URL。
 */
export function uploadAvatar(file) {
  const form = new FormData()
  form.append('file', file)
  return http.post('/admin/file/avatar', form, { timeout: 60000 })
}

/**
 * 文件库分页。
 * @param {{ pageNum, pageSize, keyword, bizType, imageOnly, folderId, fileType }} params
 *   folderId：不传=全部；0=未分类；>0=指定目录
 *   fileType：image / video / audio / doc / other，不传=全部
 */
export function listFiles(params) {
  return http.get('/admin/file/list', { params })
}

export function getFile(fileId) {
  return http.get(`/admin/file/${fileId}`)
}

export function renameFile(fileId, displayName) {
  return http.put(`/admin/file/${fileId}/rename`, { displayName })
}

export function listFileNameHistory(fileId) {
  return http.get(`/admin/file/${fileId}/name-history`)
}

/** 移动文件到目录；folderId 为 0 表示移到未分类。 */
export function moveFile(fileId, folderId) {
  return http.put(`/admin/file/${fileId}/move`, { folderId: folderId || 0 })
}

/**
 * 裁剪图片：按原图像素坐标裁剪，生成一份新文件并返回 FileVO。
 * @param {{ x: number, y: number, width: number, height: number }} region
 */
export function cropFile(fileId, region) {
  return http.post(`/admin/file/${fileId}/crop`, region)
}

/**
 * 裁剪头像（个人中心自助，不要求文件中心权限）：生成新文件，写回头像用其 fileId。
 * @param {{ x: number, y: number, width: number, height: number }} region
 */
export function cropAvatar(fileId, region) {
  return http.post(`/admin/file/${fileId}/avatar-crop`, region)
}

/* ==================== 文件目录 ==================== */

export function listFileFolders() {
  return http.get('/admin/file/folder/list')
}

export function createFileFolder(name) {
  return http.post('/admin/file/folder', { name })
}

export function renameFileFolder(folderId, name) {
  return http.put(`/admin/file/folder/${folderId}`, { name })
}

export function deleteFileFolder(folderId) {
  return http.delete(`/admin/file/folder/${folderId}`)
}
