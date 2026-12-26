<template>
  <div class="ec-file-list">
    <!-- 图片：缩略图网格，可预览大图 -->
    <template v-if="type === 'image'">
      <div v-for="(id, index) in modelValue" :key="id" class="ec-file-item">
        <el-image
          :src="resolveAssetUrl(id, { size: 'thumb' })"
          :preview-src-list="previewList"
          :initial-index="index"
          fit="cover"
          preview-teleported
          hide-on-click-modal
        />
        <div v-if="!disabled" class="ec-file-remove" :title="t('common.delete')" @click="remove(index)">
          <el-icon><Delete /></el-icon>
        </div>
      </div>
      <el-upload
        v-if="!disabled"
        :show-file-list="false"
        :http-request="doUpload"
        accept="image/*"
        :disabled="uploading"
      >
        <div v-loading="uploading" class="ec-file-add">
          <el-icon><Plus /></el-icon>
          <span>{{ placeholder }}</span>
        </div>
      </el-upload>
    </template>

    <!-- 附件：链接列表 -->
    <template v-else>
      <div v-for="(id, index) in modelValue" :key="id" class="ec-file-link">
        <el-icon><Document /></el-icon>
        <a :href="`/api/file/${id}`" target="_blank" rel="noopener">{{ names[id] || `附件 ${index + 1}` }}</a>
        <el-button v-if="!disabled" link type="danger" :icon="Delete" @click="remove(index)" />
      </div>
      <el-upload
        v-if="!disabled"
        :show-file-list="false"
        :http-request="doUpload"
        :disabled="uploading"
      >
        <el-button :icon="Upload" :loading="uploading">{{ placeholder }}</el-button>
      </el-upload>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { Delete, Document, Plus, Upload } from '@element-plus/icons-vue'
import { getFile, uploadFile } from '@/api/file'
import { resolveAssetUrl } from '@/utils/asset'

/**
 * 多文件选择：v-model 是文件 ID 数组。
 *
 * <p>type="image" 显示缩略图并可预览大图；type="file" 显示附件链接。
 * 上传走文件中心，需要 platform:file:upload 权限。</p>
 */
const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  type: { type: String, default: 'image' },
  placeholder: { type: String, default: '' },
  disabled: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)

const previewList = computed(() => props.modelValue.map((id) => resolveAssetUrl(id, { size: 'medium' })))

async function doUpload({ file }) {
  uploading.value = true
  try {
    const data = await uploadFile(file, { bizType: 'ec' })
    emit('update:modelValue', [...props.modelValue, String(data.fileId)])
  } finally {
    uploading.value = false
  }
}

function remove(index) {
  const next = [...props.modelValue]
  next.splice(index, 1)
  emit('update:modelValue', next)
}

/* 附件名称：按需向文件中心查询并缓存 */
const names = ref({})

async function loadNames() {
  for (const id of props.modelValue) {
    if (names.value[id]) continue
    try {
      const file = await getFile(id)
      names.value[id] = file.displayName || file.originalName || ''
    } catch (e) {
      names.value[id] = ''
    }
  }
}

watch(() => props.modelValue, loadNames, { immediate: true })
</script>

<style scoped>
.ec-file-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.ec-file-item {
  position: relative;
  width: 80px;
  height: 80px;
  border-radius: 6px;
  overflow: hidden;
  border: 1px solid var(--el-border-color);
}

.ec-file-item :deep(.el-image) {
  width: 100%;
  height: 100%;
}

.ec-file-remove {
  position: absolute;
  top: 0;
  right: 0;
  width: 22px;
  height: 22px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  cursor: pointer;
}

.ec-file-add {
  width: 80px;
  height: 80px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s;
}

.ec-file-add:hover {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.ec-file-link {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
}

.ec-file-link a {
  color: var(--el-color-primary);
  text-decoration: none;
}
</style>
