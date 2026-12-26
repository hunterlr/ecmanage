<template>
  <div class="media-picker">
    <el-avatar
      :size="size"
      :shape="shape"
      :src="previewUrl"
      class="media-picker__preview"
    >
      {{ fallbackChar }}
    </el-avatar>

    <el-input
      v-model="inner"
      class="media-picker__input"
      maxlength="255"
      clearable
      :placeholder="placeholder"
      @blur="handleBlur"
    />

    <el-button
      v-hasPerm="'platform:file:list'"
      :icon="Picture"
      @click="openDialog"
    >
      {{ t('mediaPicker.select') }}
    </el-button>
    <el-button
      v-if="canCrop"
      v-hasPerm="'platform:file:upload'"
      :icon="Scissor"
      @click="openCrop"
    >
      {{ t('mediaPicker.crop') }}
    </el-button>
    <el-button v-if="inner" :icon="Delete" @click="clear">
      {{ t('mediaPicker.clear') }}
    </el-button>
  </div>

  <MediaLibraryDialog
    v-model="dialogVisible"
    :title="t('mediaPicker.dialogTitle')"
    :biz-type="uploadBizType"
    @select="onSelect"
  />

  <ImageCropDialog
    v-model="cropVisible"
    :src="cropSrc"
    :loading="cropping"
    @confirm="doCrop"
  />
</template>

<script setup>
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { Delete, Picture, Scissor } from '@element-plus/icons-vue'
import { cropFile } from '@/api/file'
import { resolveAssetUrl } from '@/utils/asset'
import MediaLibraryDialog from '@/components/MediaLibraryDialog.vue'
import ImageCropDialog from '@/components/ImageCropDialog.vue'

/**
 * 图片素材选择器。
 *
 * <p>用于 CMS 站点 Logo、栏目封面、文章封面这类“一个图片地址”的字段。
 * 字段值仍兼容两种存量格式：文件中心 fileId 与 http(s) 外链；通过选择器
 * 选中的一律写 fileId，避免把当前环境域名写进业务数据。</p>
 *
 * <p>能力：从素材库选择（按目录筛选 / 搜索）、直接上传到库、对库内图片裁剪
 * （后端生成一份新文件，不改原图）。浏览素材需要 {@code platform:file:list}，
 * 上传与裁剪需要 {@code platform:file:upload}；没有权限时对应按钮不渲染，
 * 输入框仍可手工粘贴外链，保证编辑流程不被文件权限卡死。</p>
 */

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '' },
  /** 上传时写入的 bizType，默认 cms */
  uploadBizType: { type: String, default: 'cms' },
  /** circle / square，与 el-avatar 的 shape 一致 */
  shape: { type: String, default: 'square' },
  size: { type: Number, default: 48 },
  /** 预览为空时的占位文字，通常传名称 */
  fallback: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue'])
const { t } = useI18n()

const inner = computed({
  get: () => props.modelValue || '',
  set: (value) => emit('update:modelValue', value)
})

const previewUrl = computed(() => resolveAssetUrl(props.modelValue, { size: 'thumb' }))
const fallbackChar = computed(() => (props.fallback || '?').slice(0, 1))
/** 只有库内图片（纯数字 fileId）能裁剪；外链不支持 */
const canCrop = computed(() => /^\d+$/.test(inner.value.trim()))

function clear() {
  emit('update:modelValue', '')
}

/** 把页面内 /api/file/{id} 地址归一成 fileId，避免存成绑定域名的绝对地址。 */
function handleBlur() {
  const text = (props.modelValue || '').trim()
  if (!text) return
  const match = text.match(/\/api\/file\/(\d+)(?:[?#].*)?$/)
  const next = match ? match[1] : text
  if (next !== props.modelValue) {
    emit('update:modelValue', next)
  }
}

/* ==================== 从库中选择 / 上传 ==================== */

const dialogVisible = ref(false)

function openDialog() {
  dialogVisible.value = true
}

function onSelect(file) {
  emit('update:modelValue', String(file.fileId))
}

/* ==================== 裁剪 ==================== */

const cropVisible = ref(false)
const cropping = ref(false)
const cropSrc = computed(() => resolveAssetUrl(inner.value))

function openCrop() {
  if (!canCrop.value) return
  cropVisible.value = true
}

async function doCrop(region) {
  cropping.value = true
  try {
    const data = await cropFile(inner.value.trim(), region)
    ElMessage.success(t('mediaPicker.cropSuccess'))
    emit('update:modelValue', String(data.fileId))
    cropVisible.value = false
  } catch (e) {
    // 错误提示由 axios 拦截器统一处理
  } finally {
    cropping.value = false
  }
}
</script>

<style scoped>
.media-picker {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  flex-wrap: wrap;
}

.media-picker__preview {
  flex: 0 0 auto;
  background: var(--lx-fill-bg);
  color: var(--lx-text-secondary);
  font-size: 16px;
  font-weight: 600;
}

.media-picker__input {
  flex: 1;
  min-width: 160px;
}
</style>
