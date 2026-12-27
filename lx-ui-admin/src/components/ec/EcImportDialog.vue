<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="620px"
    append-to-body
    destroy-on-close
    :close-on-click-modal="false"
    @closed="handleClosed"
  >
    <el-alert :title="displayTip" type="info" :closable="false" show-icon class="import-tip" />

    <el-upload
      v-if="!result"
      ref="uploadRef"
      drag
      :auto-upload="false"
      :limit="1"
      accept=".xlsx,.xls"
      :on-change="handleFileChange"
      :on-remove="handleFileRemove"
      :on-exceed="handleExceed"
    >
      <el-icon class="upload-icon"><UploadFilled /></el-icon>
      <div class="el-upload__text">{{ t('page.ec.common.importDrop') }}</div>
      <div class="el-upload__tip">{{ file ? file.name : t('page.ec.common.importBadType') }}</div>
    </el-upload>

    <!-- 导入结果 -->
    <div v-else>
      <el-result
        :icon="result.success > 0 ? 'success' : 'error'"
        :title="t('page.ec.common.importResult', { total: result.total, success: result.success })"
      >
        <template v-if="result.errors && result.errors.length" #sub-title>
          <div class="import-errors">
            <div v-for="(error, index) in result.errors" :key="index" class="import-error">{{ error }}</div>
          </div>
        </template>
      </el-result>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button link type="primary" :loading="templating" @click="handleTemplate">
          {{ t('page.ec.common.templateBtn') }}
        </el-button>
        <el-button @click="visible = false">{{ result ? t('common.close') : t('common.cancel') }}</el-button>
        <el-button v-if="!result" type="primary" :loading="importing" :disabled="!file" @click="handleImport">
          {{ t('page.ec.common.importStart') }}
        </el-button>
        <el-button v-else type="primary" @click="handleReset">{{ t('page.ec.common.importAgain') }}</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { exportTemplate, importExcel } from '@/api/ec'

/**
 * Excel 导入弹窗。
 *
 * <p>选文件 → 下载模板 / 开始导入 → 显示结果。有错误行时整批不入库，
 * 错误逐行列出，关闭后可以换文件重新导入。</p>
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  /** 后端导入接口，例如 '/admin/ec/product/import' */
  importUrl: { type: String, required: true },
  /** 后端模板接口，例如 '/admin/ec/product/template' */
  templateUrl: { type: String, required: true },
  /** 模板文件名，例如 '产品' */
  templateName: { type: String, default: '' },
  /** 覆盖默认的导入提示文案 */
  tip: { type: String, default: '' }
})
const emit = defineEmits(['update:modelValue', 'done'])
const { t } = useI18n()
const displayTip = computed(() => props.tip || t('page.ec.common.importTip'))

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})
const file = ref(null)
const result = ref(null)
const importing = ref(false)
const templating = ref(false)
const uploadRef = ref(null)

function handleFileChange(uploadFile) {
  const raw = uploadFile.raw
  if (!raw || !/\.(xlsx|xls)$/i.test(raw.name)) {
    // 类型不对：清掉已选文件，避免占着「只能选一个」的名额
    file.value = null
    uploadRef.value && uploadRef.value.clearFiles()
    ElMessage.warning(t('page.ec.common.importBadType'))
    return
  }
  file.value = raw
  result.value = null
}

function handleFileRemove() {
  file.value = null
}

function handleExceed() {
  ElMessage.warning(t('page.ec.common.importOnlyOne'))
}

/** 下载模板失败时拦截器已弹出提示，这里只需结束加载状态。 */
async function handleTemplate() {
  templating.value = true
  try {
    await exportTemplate(props.templateUrl, props.templateName)
  } catch (e) {
    // 已有全局提示
  } finally {
    templating.value = false
  }
}

/**
 * 开始导入。
 *
 * <p>后端校验不通过时返回业务错误（例如文件里没有数据），拦截器会弹出提示；
 * 这里接住异常，避免变成未处理的错误，同时保留已选的文件方便换一个再试。</p>
 */
async function handleImport() {
  if (!file.value) return
  importing.value = true
  try {
    const data = await importExcel(props.importUrl, file.value)
    result.value = { total: Number(data.total || 0), success: Number(data.success || 0), errors: data.errors || [] }
    if (result.value.success > 0) {
      emit('done')
    }
  } catch (e) {
    // 已有全局提示
  } finally {
    importing.value = false
  }
}

/** 关闭弹窗：清空已选文件和结果，下次打开是干净状态。 */
function handleClosed() {
  handleReset()
}

/** 导入完成后换一个文件重新导入。 */
function handleReset() {
  file.value = null
  result.value = null
}
</script>

<style scoped>
.import-tip {
  margin-bottom: 16px;
}

.upload-icon {
  font-size: 40px;
  color: var(--el-text-color-secondary);
}

.import-errors {
  max-height: 240px;
  overflow: auto;
  text-align: left;
}

.import-error {
  color: var(--el-color-danger);
  line-height: 1.8;
}
</style>
