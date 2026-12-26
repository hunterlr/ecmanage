<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.tasktype.name')">
          <el-input
            v-model="query.typeName"
            :placeholder="t('page.ec.tasktype.namePlaceholder')"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.useEnabled')">
          <DictSelect v-model="query.status" dict-type="sys_common_status" width="120px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">{{ t('page.ec.tasktype.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:tasktype:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="typeId">
        <el-table-column prop="typeName" :label="t('page.ec.tasktype.name')" min-width="160" />
        <el-table-column prop="sortOrder" :label="t('page.ec.tasktype.sort')" width="90" align="center" />
        <el-table-column :label="t('page.ec.tasktype.dueDays')" width="140" align="center">
          <template #default="{ row }">
            <span v-if="row.defaultDueDays">{{ t('page.ec.tasktype.days', { n: row.defaultDueDays }) }}</span>
            <span v-else class="text-secondary">{{ t('page.ec.tasktype.noDueDays') }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.useEnabled')" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === '0'"
              :loading="statusLoadingId === row.typeId"
              :disabled="!canChangeStatus"
              inline-prompt
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="remark" :label="t('common.remark')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-hasPerm="'platform:ec:tasktype:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:tasktype:remove'" link type="danger" @click="handleDelete(row)">
                {{ t('common.delete') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="loadList"
          @current-change="loadList"
        />
      </div>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.tasktype.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.tasktype.title') })"
      width="520px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="110px">
        <el-form-item :label="t('page.ec.tasktype.name')" prop="typeName">
          <el-input v-model="form.typeName" maxlength="64" show-word-limit :placeholder="t('page.ec.tasktype.namePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.tasktype.sort')" prop="sortOrder">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" style="width: 160px" />
          <span class="form-hint">{{ t('page.ec.tasktype.sortHint') }}</span>
        </el-form-item>
        <el-form-item :label="t('page.ec.tasktype.dueDays')" prop="defaultDueDays">
          <el-input-number v-model="form.defaultDueDays" :min="1" :max="365" style="width: 160px" />
          <span class="form-hint">{{ t('page.ec.tasktype.dueDaysHint') }}</span>
        </el-form-item>
        <el-form-item :label="t('page.ec.common.useEnabled')">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item :label="t('common.remark')">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="saving" @click="submitForm">{{ t('common.save') }}</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '@/store/auth'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import DictSelect from '@/components/DictSelect.vue'
import { useQueryState } from '@/composables/useQueryState'
import {
  addTaskType,
  changeTaskTypeStatus,
  deleteTaskType,
  getTaskType,
  listTaskTypes,
  updateTaskType
} from '@/api/ec'

/** 任务类型：工单的「项目内容」，停用后不能用于新工单。 */
const { t } = useI18n()
const auth = useAuthStore()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:tasktype:edit'))

const query = useQueryState('ec:tasktype', { pageNum: 1, pageSize: 10, typeName: '', status: '' })

const loading = ref(false)
const rows = ref([])
const total = ref(0)

async function loadList() {
  loading.value = true
  try {
    const data = await listTaskTypes({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      typeName: query.typeName || undefined,
      status: query.status || undefined
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  Object.assign(query, { pageNum: 1, typeName: '', status: '' })
  loadList()
}

onMounted(loadList)

const statusLoadingId = ref('')

async function handleStatusChange(row, checked) {
  statusLoadingId.value = row.typeId
  try {
    await changeTaskTypeStatus(row.typeId, checked ? '0' : '1')
    ElMessage.success(checked ? t('page.ec.common.enabledDone') : t('page.ec.common.disabledDone'))
    await loadList()
  } finally {
    statusLoadingId.value = ''
  }
}

/* ==================== 新增 / 编辑 ==================== */
const dialogVisible = ref(false)
const dialogLoading = ref(false)
const saving = ref(false)
const isEdit = ref(false)
const editingId = ref('')
const formRef = ref(null)

const emptyForm = () => ({ typeName: '', sortOrder: 0, defaultDueDays: undefined, enabled: true, remark: '' })
const form = reactive(emptyForm())

const rules = computed(() => ({
  typeName: [{ required: true, message: t('page.ec.tasktype.nameRequired'), trigger: 'blur' }]
}))

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = ''
  isEdit.value = false
}

function openAdd() {
  resetForm()
  dialogVisible.value = true
}

async function openEdit(row) {
  resetForm()
  isEdit.value = true
  editingId.value = row.typeId
  Object.assign(form, {
    typeName: row.typeName,
    sortOrder: row.sortOrder ?? 0,
    defaultDueDays: row.defaultDueDays ?? undefined,
    enabled: row.status === '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    const detail = await getTaskType(row.typeId)
    Object.assign(form, {
      typeName: detail.typeName,
      sortOrder: detail.sortOrder ?? 0,
      defaultDueDays: detail.defaultDueDays ?? undefined,
      enabled: detail.status === '0',
      remark: detail.remark || ''
    })
  } finally {
    dialogLoading.value = false
  }
}

function handleDialogClosed() {
  formRef.value && formRef.value.clearValidate()
}

async function submitForm() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        typeName: form.typeName.trim(),
        sortOrder: form.sortOrder,
        defaultDueDays: form.defaultDueDays || null,
        status: form.enabled ? '0' : '1',
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addTaskType(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateTaskType(editingId.value, payload)
        ElMessage.success(t('common.saveSuccess'))
      }
      dialogVisible.value = false
      await loadList()
    } catch (e) {
      // 后端校验不通过时拦截器已弹出提示；这里接住异常，保留弹窗和已填内容
    } finally {
      saving.value = false
    }
  })
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      t('page.ec.common.deleteConfirm', { name: row.typeName }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteTaskType(row.typeId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}
</script>

<style scoped>
.form-hint {
  margin-left: 10px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
