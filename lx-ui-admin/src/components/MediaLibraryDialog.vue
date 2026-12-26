<template>
  <el-dialog
    :model-value="modelValue"
    :title="title || t('mediaPicker.dialogTitle')"
    width="920px"
    append-to-body
    destroy-on-close
    @update:model-value="(v) => emit('update:modelValue', v)"
    @open="onOpen"
  >
    <div class="media-toolbar">
      <el-select
        v-model="folderFilter"
        class="media-folder-select"
        @change="handleSearch"
      >
        <el-option :label="t('mediaPicker.folderAll')" value="" />
        <el-option :label="t('mediaPicker.folderUncategorized')" :value="0" />
        <el-option v-for="f in folders" :key="f.folderId" :label="f.name" :value="f.folderId" />
      </el-select>
      <el-input
        v-model="query.keyword"
        :placeholder="t('mediaPicker.searchPlaceholder')"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-button type="primary" :icon="Search" @click="handleSearch">
        {{ t('common.search') }}
      </el-button>
      <el-button :icon="Refresh" @click="handleReset">
        {{ t('common.reset') }}
      </el-button>

      <div class="media-toolbar__right">
        <el-upload
          v-hasPerm="'platform:file:upload'"
          :show-file-list="false"
          :accept="accept"
          :before-upload="beforeUpload"
          :http-request="doUpload"
          :disabled="uploading"
        >
          <el-button type="primary" :icon="UploadFilled" :loading="uploading">
            {{ t('mediaPicker.upload') }}
          </el-button>
        </el-upload>
        <el-button :icon="Refresh" circle :title="t('common.refresh')" @click="loadList" />
      </div>
    </div>

    <div v-loading="loading" class="media-grid-wrapper">
      <el-empty v-if="!loading && !images.length" :description="t('mediaPicker.empty')" />
      <div v-else class="media-grid">
        <div
          v-for="file in images"
          :key="file.fileId"
          class="media-card"
          role="button"
          tabindex="0"
          @click="choose(file)"
          @keyup.enter="choose(file)"
        >
          <div class="media-card__thumb">
            <el-image :src="file.thumbUrl || file.url" fit="cover" lazy class="media-card__image">
              <template #error>
                <div class="media-card__fallback">{{ (file.ext || 'IMG').toUpperCase() }}</div>
              </template>
            </el-image>
          </div>
          <div class="media-card__meta">
            <span class="media-card__name" :title="file.displayName || file.originalName">
              {{ file.displayName || file.originalName }}
            </span>
            <span class="media-card__sub">
              {{ file.width && file.height ? `${file.width}×${file.height}` : formatFileSize(file.size) }}
            </span>
          </div>
        </div>
      </div>
    </div>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[12, 24, 48]"
        layout="total, sizes, prev, pager, next"
        background
        @size-change="handleSizeChange"
        @current-change="loadList"
      />
    </div>

    <template #footer>
      <div class="dialog-footer media-dialog-footer">
        <span class="form-tip">{{ t('mediaPicker.hint') }}</span>
        <el-button @click="emit('update:modelValue', false)">{{ t('common.close') }}</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { Refresh, Search, UploadFilled } from '@element-plus/icons-vue'
import { listFileFolders, listFiles, uploadFile } from '@/api/file'
import { formatFileSize } from '@/utils'

/**
 * 素材库选择弹窗（只选图片）：按目录筛选、搜索、上传并选中。
 * 被 MediaPicker 与个人中心头像等“需要从库中选图片”的地方复用。
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  /** 上传时写入的 bizType */
  bizType: { type: String, default: 'cms' }
})
const emit = defineEmits(['update:modelValue', 'select'])
const { t } = useI18n()

const loading = ref(false)
const uploading = ref(false)
const files = ref([])
const total = ref(0)
const folders = ref([])
/** ''=全部目录，0=未分类，>0=指定目录 */
const folderFilter = ref('')
const query = reactive({ pageNum: 1, pageSize: 12, keyword: '' })
const accept = 'image/jpeg,image/png,image/gif,image/webp,image/bmp'

const imageExts = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg']
const images = computed(() =>
  files.value.filter((file) => {
    const ext = (file.ext || '').toLowerCase()
    return imageExts.includes(ext) || (file.mime || '').startsWith('image/')
  })
)

function onOpen() {
  query.pageNum = 1
  query.keyword = ''
  folderFilter.value = ''
  loadFolders()
  loadList()
}

async function loadFolders() {
  try {
    folders.value = (await listFileFolders()) || []
  } catch (e) {
    folders.value = []
  }
}

async function loadList() {
  loading.value = true
  try {
    const data = await listFiles({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      imageOnly: true,
      folderId: folderFilter.value === '' ? undefined : folderFilter.value
    })
    files.value = data.records || []
    total.value = Number(data.total || 0)
  } catch (e) {
    files.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  query.keyword = ''
  folderFilter.value = ''
  query.pageNum = 1
  loadList()
}

function handleSizeChange() {
  query.pageNum = 1
  loadList()
}

function choose(file) {
  emit('select', file)
  emit('update:modelValue', false)
}

function beforeUpload(file) {
  if (!file.type || !file.type.startsWith('image/')) {
    ElMessage.warning(t('mediaPicker.imageOnly'))
    return false
  }
  return true
}

async function doUpload(options) {
  uploading.value = true
  try {
    const data = await uploadFile(options.file, {
      bizType: props.bizType || 'cms',
      folderId: typeof folderFilter.value === 'number' ? folderFilter.value : 0
    })
    ElMessage.success(t('mediaPicker.uploadSuccess', { name: data.displayName || data.originalName }))
    emit('select', data)
    emit('update:modelValue', false)
  } catch (e) {
    // 错误提示由 axios 拦截器统一处理
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.media-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.media-folder-select {
  width: 150px;
}

.media-toolbar__right {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.media-grid-wrapper {
  min-height: 260px;
}

.media-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
}

.media-card {
  border: 1px solid var(--lx-border);
  border-radius: var(--lx-radius);
  overflow: hidden;
  background: var(--lx-card-bg);
  cursor: pointer;
  transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;
}

.media-card:hover,
.media-card:focus-visible {
  border-color: var(--el-color-primary);
  box-shadow: var(--lx-shadow);
  transform: translateY(-2px);
  outline: none;
}

.media-card__thumb {
  height: 110px;
  background: var(--lx-fill-bg);
  overflow: hidden;
}

.media-card__image {
  width: 100%;
  height: 100%;
}

.media-card__fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9aa7bd;
  font-size: 18px;
  font-weight: 700;
}

.media-card__meta {
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.media-card__name {
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.media-card__sub {
  font-size: 12px;
  color: var(--lx-text-secondary);
}

.media-dialog-footer {
  justify-content: space-between;
}
</style>
