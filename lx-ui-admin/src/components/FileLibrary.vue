<template>
  <div class="file-library">
    <div class="file-layout">
      <!-- 左侧目录 -->
      <aside class="folder-panel">
        <div class="folder-head">
          <span class="folder-head__title">{{ t('fileLib.folders') }}</span>
          <el-button
            v-hasPerm="'platform:file:folder:add'"
            link
            type="primary"
            :icon="Plus"
            @click="openCreateFolder"
          >
            {{ t('fileLib.newFolder') }}
          </el-button>
        </div>

        <div class="folder-item" :class="{ 'is-active': query.folderId === null }" @click="selectFolder(null)">
          <span class="folder-name">
            <el-icon><Files /></el-icon>
            {{ t('fileLib.allFiles') }}
          </span>
        </div>
        <div class="folder-item" :class="{ 'is-active': query.folderId === 0 }" @click="selectFolder(0)">
          <span class="folder-name">
            <el-icon><FolderOpened /></el-icon>
            {{ t('fileLib.uncategorized') }}
          </span>
        </div>
        <div
          v-for="folder in folders"
          :key="folder.folderId"
          class="folder-item"
          :class="{ 'is-active': query.folderId === folder.folderId }"
          @click="selectFolder(folder.folderId)"
        >
          <span class="folder-name" :title="folder.name">
            <el-icon><Folder /></el-icon>
            {{ folder.name }}
          </span>
          <span class="folder-count">{{ folder.fileCount }}</span>
          <span class="folder-ops">
            <el-button
              v-hasPerm="'platform:file:folder:edit'"
              link
              :icon="Edit"
              :title="t('fileLib.renameFolder')"
              @click.stop="openRenameFolder(folder)"
            />
            <el-button
              v-hasPerm="'platform:file:folder:delete'"
              link
              :icon="Delete"
              :title="t('fileLib.deleteFolder')"
              @click.stop="removeFolder(folder)"
            />
          </span>
        </div>
        <div v-if="!folders.length" class="folder-empty">{{ t('fileLib.noFolder') }}</div>
      </aside>

      <!-- 右侧文件区 -->
      <section class="file-main">
        <div class="table-toolbar">
          <div class="toolbar-left">
            <el-input
              v-model="query.keyword"
              :placeholder="t('fileLib.searchPlaceholder')"
              clearable
              style="width: 240px"
              @keyup.enter="handleSearch"
              @clear="handleSearch"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
            </el-input>
            <el-input
              v-if="!fixedBizType"
              v-model="query.bizType"
              :placeholder="t('fileLib.bizTypePlaceholder')"
              clearable
              style="width: 160px"
              @keyup.enter="handleSearch"
              @clear="handleSearch"
            />
            <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
            <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
          </div>
          <div class="toolbar-right">
            <el-button v-if="showUpload" v-hasPerm="'platform:file:upload'" type="primary" :icon="UploadFilled" @click="openUpload">
              {{ t('fileLib.upload') }}
            </el-button>
            <el-button :icon="Refresh" circle :title="t('common.refresh')" @click="refreshAll" />
          </div>
        </div>

        <div class="type-tabs">
          <el-radio-group v-model="query.fileType" size="small" @change="handleSearch">
            <el-radio-button v-for="item in typeOptions" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </div>

        <div v-loading="loading" class="file-grid-wrapper">
          <el-empty v-if="!loading && !files.length" :description="t('fileLib.empty')" />

          <div v-else class="file-grid">
            <div v-for="file in files" :key="file.fileId" class="file-card">
              <div class="file-thumb" @click="openDetail(file)">
                <el-image
                  v-if="isImage(file)"
                  :src="file.thumbUrl || file.url"
                  fit="cover"
                  class="file-image"
                >
                  <template #error>
                    <div class="file-ext">{{ (file.ext || 'file').toUpperCase() }}</div>
                  </template>
                </el-image>
                <div v-else class="file-ext">{{ (file.ext || 'file').toUpperCase() }}</div>
              </div>

              <div class="file-meta">
                <el-tooltip :content="file.displayName || file.originalName" placement="top">
                  <div class="file-name">{{ file.displayName || file.originalName }}</div>
                </el-tooltip>
                <div v-if="isRenamed(file)" class="file-origin">
                  {{ t('fileLib.originalName', { name: file.originalName }) }}
                </div>
                <div class="file-sub">
                  <span>{{ formatFileSize(file.size) }}</span>
                  <span v-if="file.width && file.height">{{ file.width }}×{{ file.height }}</span>
                  <span v-if="folderLabel(file)">{{ folderLabel(file) }}</span>
                  <span v-else>{{ file.bizType || 'common' }}</span>
                </div>
                <div class="file-remark" v-if="file.remark">{{ file.remark }}</div>
              </div>

              <div class="file-actions">
                <el-button link type="primary" @click="openDetail(file)">{{ t('common.detail') }}</el-button>
                <el-button v-hasPerm="'platform:file:rename'" link type="primary" @click="openRename(file)">{{ t('fileLib.rename') }}</el-button>
                <el-button v-hasPerm="'platform:file:move'" link type="primary" @click="openMove(file)">{{ t('fileLib.move') }}</el-button>
                <el-button link type="primary" @click="copyUrl(file)">{{ t('fileLib.copyLink') }}</el-button>
              </div>
            </div>
          </div>
        </div>

        <div class="pagination-bar">
          <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :total="total"
            :page-sizes="[12, 24, 48, 96]"
            layout="total, sizes, prev, pager, next, jumper"
            background
            @size-change="loadList"
            @current-change="loadList"
          />
        </div>
      </section>
    </div>

    <!-- 上传 -->
    <el-dialog v-model="uploadVisible" :title="t('fileLib.uploadTitle')" width="520px" append-to-body>
      <el-form label-width="100px">
        <el-form-item :label="t('fileLib.uploadFolder')">
          <el-select v-model="uploadForm.folderId" style="width: 100%">
            <el-option :label="t('fileLib.uncategorized')" :value="0" />
            <el-option v-for="f in folders" :key="f.folderId" :label="f.name" :value="f.folderId" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('fileLib.bizType')">
          <el-input v-model="uploadForm.bizType" placeholder="common / notice / cms ..." />
        </el-form-item>
        <el-form-item :label="t('common.remark')">
          <el-input
            v-model="uploadForm.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            show-word-limit
            :placeholder="t('fileLib.remarkPlaceholder')"
          />
        </el-form-item>
        <el-form-item :label="t('fileLib.selectFile')">
          <el-upload
            drag
            :show-file-list="false"
            :http-request="doUpload"
            :disabled="uploading"
            class="upload-area"
          >
            <el-icon class="upload-icon"><UploadFilled /></el-icon>
            <div class="el-upload__text">
              {{ t('fileLib.dropHint') }}<em>{{ t('fileLib.clickSelect') }}</em>
            </div>
            <template #tip>
              <div class="form-tip">{{ t('fileLib.uploadTip') }}</div>
            </template>
          </el-upload>
          <el-progress
            v-if="uploading"
            :percentage="uploadPercent"
            :stroke-width="12"
            style="width: 100%; margin-top: 8px"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="uploadVisible = false">{{ t('common.close') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 改名 -->
    <el-dialog v-model="renameVisible" :title="t('fileLib.renameTitle')" width="480px" append-to-body>
      <el-form label-width="90px">
        <el-form-item :label="t('fileLib.originalFileName')">
          <span class="text-secondary">{{ renameTarget.originalName }}</span>
        </el-form-item>
        <el-form-item :label="t('fileLib.currentName')">
          <el-input v-model="renameTarget.displayName" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item>
          <div class="form-tip">
            {{ t('fileLib.renameTip') }}
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="renameVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="renaming" @click="submitRename">{{ t('common.save') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 新建 / 重命名目录 -->
    <el-dialog
      v-model="folderVisible"
      :title="folderMode === 'create' ? t('fileLib.newFolder') : t('fileLib.renameFolder')"
      width="420px"
      append-to-body
    >
      <el-form label-width="90px" @submit.prevent>
        <el-form-item :label="t('fileLib.folderName')">
          <el-input
            v-model="folderForm.name"
            maxlength="100"
            show-word-limit
            :placeholder="t('fileLib.folderNamePlaceholder')"
            @keyup.enter="submitFolder"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="folderVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="folderSaving" @click="submitFolder">{{ t('common.save') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 移动文件 -->
    <el-dialog v-model="moveVisible" :title="t('fileLib.moveTitle')" width="440px" append-to-body>
      <el-form label-width="90px">
        <el-form-item :label="t('fileLib.currentName')">
          <span class="text-secondary">{{ moveTarget.name }}</span>
        </el-form-item>
        <el-form-item :label="t('fileLib.folderLabel')">
          <el-select v-model="moveTarget.folderId" style="width: 100%">
            <el-option :label="t('fileLib.uncategorized')" :value="0" />
            <el-option v-for="f in folders" :key="f.folderId" :label="f.name" :value="f.folderId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="moveVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="moving" @click="submitMove">{{ t('common.save') }}</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" :title="t('fileLib.detailTitle')" size="480px" append-to-body>
      <div v-if="detail" class="file-detail">
        <el-image
          v-if="isImage(detail) && detail.url"
          :src="detail.mediumUrl || detail.url"
          fit="contain"
          class="detail-image"
          :preview-src-list="[detail.url]"
          preview-teleported
        />
        <el-descriptions :column="1" border>
          <el-descriptions-item :label="t('fileLib.fileId')">
            <span class="text-mono">{{ detail.fileId }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.displayName')">{{ detail.displayName || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.originalNameLabel')">{{ detail.originalName || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.mimeType')">{{ detail.mime || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.size')">{{ formatFileSize(detail.size) }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.dimension')">
            {{ detail.width && detail.height ? `${detail.width} × ${detail.height}` : '-' }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.variants')">
            <span v-if="detail.thumbUrl" class="text-mono">
              {{ t('fileLib.variantsReady') }}
            </span>
            <span v-else class="text-secondary">{{ t('fileLib.variantsMissing') }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.folderLabel')">{{ folderName(detail.folderId) }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.bizType')">{{ detail.bizType || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('common.remark')">{{ detail.remark || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.uploadedAt')">{{ detail.createTime || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="t('fileLib.url')">
            <span class="text-mono">{{ detail.url }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <h4 class="section-title" style="margin-top: 20px">{{ t('fileLib.renameHistory') }}</h4>
        <el-empty v-if="!history.length" :description="t('fileLib.noHistory')" :image-size="60" />
        <el-timeline v-else>
          <el-timeline-item
            v-for="item in history"
            :key="item.logId || item.id || item.createTime"
            :timestamp="item.createTime"
          >
            {{ item.oldName || t('fileLib.originalBadge') }} → {{ item.newName || item.displayName }}
          </el-timeline-item>
        </el-timeline>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Delete, Edit, Files, Folder, FolderOpened, Plus, Refresh, Search, UploadFilled } from '@element-plus/icons-vue'
import {
  createFileFolder,
  deleteFileFolder,
  getFile,
  listFileNameHistory,
  listFileFolders,
  listFiles,
  moveFile,
  renameFile,
  renameFileFolder,
  uploadFile
} from '@/api/file'
import { formatFileSize } from '@/utils'

/**
 * 文件浏览器（文件库 / 素材库共用）。
 *
 * <p>左侧一级目录（新建 / 重命名 / 删除），右侧按类型（图片 / 视频 / 音频 / 文档 / 其他）
 * 与关键词筛选文件；支持上传到指定目录、改名、移动到目录、复制链接与详情。</p>
 */
const props = defineProps({
  showUpload: { type: Boolean, default: true },
  fixedBizType: { type: String, default: '' }
})

const loading = ref(false)
const { t } = useI18n()
const files = ref([])
const folders = ref([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 12,
  keyword: '',
  bizType: props.fixedBizType,
  /** null=全部目录，0=未分类，>0=指定目录 */
  folderId: null,
  /** ''=全部类型 */
  fileType: ''
})

const typeOptions = computed(() => [
  { value: '', label: t('fileLib.typeAll') },
  { value: 'image', label: t('fileLib.typeImage') },
  { value: 'video', label: t('fileLib.typeVideo') },
  { value: 'audio', label: t('fileLib.typeAudio') },
  { value: 'doc', label: t('fileLib.typeDoc') },
  { value: 'other', label: t('fileLib.typeOther') }
])

const imageExts = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg']

function isImage(file) {
  const ext = (file.ext || '').toLowerCase()
  return imageExts.includes(ext) || (file.mime || '').startsWith('image/')
}

function isRenamed(file) {
  return file.originalName && file.displayName && file.originalName !== file.displayName
}

function folderName(folderId) {
  if (!folderId) return t('fileLib.uncategorized')
  const found = folders.value.find((item) => String(item.folderId) === String(folderId))
  return found ? found.name : t('fileLib.uncategorized')
}

function folderLabel(file) {
  return file.folderId ? folderName(file.folderId) : ''
}

async function loadList() {
  loading.value = true
  try {
    const params = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      bizType: query.bizType || undefined,
      folderId: query.folderId === null ? undefined : query.folderId,
      fileType: query.fileType || undefined
    }
    const data = await listFiles(params)
    files.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

async function loadFolders() {
  try {
    folders.value = (await listFileFolders()) || []
  } catch (e) {
    folders.value = []
  }
}

function refreshAll() {
  loadFolders()
  loadList()
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  query.keyword = ''
  query.bizType = props.fixedBizType
  query.fileType = ''
  query.folderId = null
  query.pageNum = 1
  loadList()
}

function selectFolder(folderId) {
  query.folderId = folderId
  query.pageNum = 1
  loadList()
}

onMounted(refreshAll)

/* ==================== 目录 ==================== */
const folderVisible = ref(false)
const folderMode = ref('create')
const folderSaving = ref(false)
const folderForm = reactive({ folderId: '', name: '' })

function openCreateFolder() {
  folderMode.value = 'create'
  folderForm.folderId = ''
  folderForm.name = ''
  folderVisible.value = true
}

function openRenameFolder(folder) {
  folderMode.value = 'rename'
  folderForm.folderId = folder.folderId
  folderForm.name = folder.name
  folderVisible.value = true
}

async function submitFolder() {
  const name = (folderForm.name || '').trim()
  if (!name) {
    ElMessage.warning(t('fileLib.folderNameRequired'))
    return
  }
  folderSaving.value = true
  try {
    if (folderMode.value === 'create') {
      await createFileFolder(name)
      ElMessage.success(t('fileLib.folderCreated'))
    } else {
      await renameFileFolder(folderForm.folderId, name)
      ElMessage.success(t('fileLib.folderRenamed'))
    }
    folderVisible.value = false
    await loadFolders()
  } catch (e) {
    // 错误提示已由 axios 拦截器统一弹出
  } finally {
    folderSaving.value = false
  }
}

async function removeFolder(folder) {
  try {
    await ElMessageBox.confirm(
      t('fileLib.deleteFolderConfirm', { name: folder.name }),
      t('fileLib.deleteFolder'),
      { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteFileFolder(folder.folderId)
    ElMessage.success(t('fileLib.folderDeleted'))
    if (query.folderId === folder.folderId) {
      query.folderId = null
      await loadList()
    }
    await loadFolders()
  } catch (e) {
    // 错误提示已由 axios 拦截器统一弹出（例如目录下还有文件）
  }
}

/* ==================== 上传 ==================== */
const uploadVisible = ref(false)
const uploading = ref(false)
const uploadPercent = ref(0)
const uploadForm = reactive({ bizType: 'common', remark: '', folderId: 0 })

function openUpload() {
  uploadForm.bizType = props.fixedBizType || 'common'
  uploadForm.remark = ''
  uploadForm.folderId = typeof query.folderId === 'number' ? query.folderId : 0
  uploadPercent.value = 0
  uploadVisible.value = true
}

async function doUpload(options) {
  uploading.value = true
  uploadPercent.value = 0
  try {
    const data = await uploadFile(options.file, {
      bizType: uploadForm.bizType || 'common',
      remark: uploadForm.remark,
      folderId: uploadForm.folderId || 0,
      onProgress: (value) => {
        uploadPercent.value = value
      }
    })
    ElMessage.success(t('fileLib.uploadSuccess', { name: data.displayName || data.originalName }))
    uploadVisible.value = false
    query.pageNum = 1
    await refreshAll()
  } catch (e) {
    // 错误提示已由 axios 拦截器统一弹出
  } finally {
    uploading.value = false
  }
}

/* ==================== 改名 ==================== */
const renameVisible = ref(false)
const renaming = ref(false)
const renameTarget = reactive({ fileId: '', displayName: '', originalName: '' })
const renameHistory = ref([])

function openRename(file) {
  renameTarget.fileId = file.fileId
  renameTarget.displayName = file.displayName || file.originalName
  renameTarget.originalName = file.originalName
  renameHistory.value = []
  renameVisible.value = true
}

async function submitRename() {
  if (!renameTarget.displayName || !renameTarget.displayName.trim()) {
    ElMessage.warning(t('fileLib.nameRequired'))
    return
  }
  renaming.value = true
  try {
    await renameFile(renameTarget.fileId, renameTarget.displayName.trim())
    ElMessage.success(t('fileLib.renamed'))
    renameVisible.value = false
    await loadList()
    if (detailVisible.value && detail.value && String(detail.value.fileId) === String(renameTarget.fileId)) {
      await openDetail({ fileId: renameTarget.fileId })
    }
  } finally {
    renaming.value = false
  }
}

/* ==================== 移动 ==================== */
const moveVisible = ref(false)
const moving = ref(false)
const moveTarget = reactive({ fileId: '', name: '', folderId: 0 })

function openMove(file) {
  moveTarget.fileId = file.fileId
  moveTarget.name = file.displayName || file.originalName
  moveTarget.folderId = file.folderId || 0
  moveVisible.value = true
}

async function submitMove() {
  moving.value = true
  try {
    await moveFile(moveTarget.fileId, moveTarget.folderId || 0)
    ElMessage.success(t('fileLib.moved'))
    moveVisible.value = false
    await refreshAll()
  } catch (e) {
    // 错误提示已由 axios 拦截器统一弹出
  } finally {
    moving.value = false
  }
}

/* ==================== 详情 ==================== */
const detailVisible = ref(false)
const detail = ref(null)
const history = ref([])

async function openDetail(file) {
  detail.value = null
  history.value = []
  detailVisible.value = true
  const [info, logs] = await Promise.all([
    getFile(file.fileId).catch(() => null),
    listFileNameHistory(file.fileId).catch(() => [])
  ])
  detail.value = info || file
  history.value = logs || []
}

/* ==================== 其他 ==================== */
async function copyUrl(file) {
  const url = `${window.location.origin}${file.url || ''}`
  try {
    await navigator.clipboard.writeText(url)
    ElMessage.success(t('fileLib.linkCopied'))
  } catch (e) {
    ElMessage.warning(t('fileLib.copyFailedManual', { url }))
  }
}
</script>

<style scoped>
.file-layout {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.folder-panel {
  flex: 0 0 210px;
  border: 1px solid var(--lx-border);
  border-radius: var(--lx-radius);
  padding: 10px 8px;
  background: var(--lx-card-bg);
}

.folder-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 6px 8px;
  border-bottom: 1px solid var(--lx-border);
  margin-bottom: 6px;
}

.folder-head__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lx-text-secondary);
}

.folder-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 8px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
  color: var(--lx-text-regular, inherit);
  transition: background 0.15s;
}

.folder-item:hover {
  background: var(--lx-fill-bg);
}

.folder-item.is-active {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-weight: 600;
}

.folder-name {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.folder-count {
  font-size: 12px;
  color: var(--lx-text-secondary);
  flex: 0 0 auto;
}

.folder-ops {
  display: none;
  flex: 0 0 auto;
  align-items: center;
  gap: 0;
}

.folder-item:hover .folder-ops {
  display: inline-flex;
}

.folder-empty {
  padding: 14px 8px;
  font-size: 12px;
  color: var(--lx-text-secondary);
  text-align: center;
}

.file-main {
  flex: 1;
  min-width: 0;
}

.type-tabs {
  margin-bottom: 12px;
}

.file-grid-wrapper {
  min-height: 220px;
}

.file-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 14px;
}

.file-card {
  border: 1px solid var(--lx-border);
  border-radius: var(--lx-radius);
  overflow: hidden;
  background: var(--lx-card-bg);
  transition: box-shadow 0.2s, transform 0.2s;
}

.file-card:hover {
  box-shadow: var(--lx-shadow);
  transform: translateY(-2px);
}

.file-thumb {
  height: 140px;
  background: var(--lx-fill-bg);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  overflow: hidden;
}

.file-image {
  width: 100%;
  height: 100%;
}

.file-ext {
  font-size: 26px;
  font-weight: 700;
  color: #9aa7bd;
  letter-spacing: 1px;
}

.file-meta {
  padding: 10px 12px 4px;
}

.file-name {
  font-weight: 600;
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-origin {
  margin-top: 2px;
  font-size: 12px;
  color: #98a4b8;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-sub {
  display: flex;
  gap: 10px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--lx-text-secondary);
  flex-wrap: wrap;
}

.file-remark {
  margin-top: 4px;
  font-size: 12px;
  color: var(--lx-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-actions {
  display: flex;
  gap: 2px;
  padding: 0 8px 8px;
  flex-wrap: wrap;
}

.upload-area {
  width: 100%;
}

.upload-icon {
  font-size: 42px;
  color: #a8b3c7;
  margin-top: 12px;
}

.detail-image {
  width: 100%;
  max-height: 260px;
  margin-bottom: 16px;
  border-radius: var(--lx-radius);
  background: var(--lx-fill-bg);
}
</style>
