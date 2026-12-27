<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.common.subjectType')">
          <DictSelect
            v-model="query.subjectType"
            dict-type="ec_subject_type"
            :placeholder="t('page.ec.common.subjectTypePlaceholder')"
            width="140px"
          />
        </el-form-item>
        <el-form-item :label="t('page.ec.personal.name')">
          <el-input
            v-model="query.name"
            :placeholder="t('page.ec.personal.namePlaceholder')"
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
          <span class="text-secondary">{{ t('page.ec.personal.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:personal:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="personalId">
        <el-table-column :label="t('page.ec.common.subjectType')" width="110" align="center">
          <template #default="{ row }">
            <DictTag :value="row.subjectType" dict-type="ec_subject_type" />
          </template>
        </el-table-column>
        <el-table-column prop="name" :label="t('page.ec.personal.name')" min-width="160" show-overflow-tooltip />
        <el-table-column prop="contact" :label="t('page.ec.personal.contact')" min-width="120">
          <template #default="{ row }">{{ row.contact || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" :label="t('page.ec.personal.phone')" min-width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="creditCode" :label="t('page.ec.personal.creditCode')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.creditCode || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.useEnabled')" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === '0'"
              :loading="statusLoadingId === row.personalId"
              :disabled="!canChangeStatus"
              inline-prompt
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="remark" :label="t('common.remark')" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" :label="t('common.createTime')" width="160" />
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-hasPerm="'platform:ec:personal:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:personal:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.personal.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.personal.title') })"
      width="540px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="130px">
        <el-form-item :label="t('page.ec.common.subjectType')" prop="subjectType">
          <el-radio-group v-model="form.subjectType">
            <el-radio-button value="1">{{ t('dict.ec_subject_type.1') }}</el-radio-button>
            <el-radio-button value="2">{{ t('dict.ec_subject_type.2') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('page.ec.personal.name')" prop="name">
          <el-input v-model="form.name" maxlength="100" show-word-limit :placeholder="t('page.ec.personal.namePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.personal.contact')" prop="contact">
          <el-input v-model="form.contact" maxlength="64" />
        </el-form-item>
        <el-form-item :label="t('page.ec.personal.phone')" prop="phone">
          <el-input v-model="form.phone" maxlength="32" />
        </el-form-item>
        <el-form-item :label="t('page.ec.personal.creditCode')" prop="creditCode">
          <el-input v-model="form.creditCode" maxlength="32" />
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
import DictTag from '@/components/DictTag.vue'
import { useQueryState } from '@/composables/useQueryState'
import {
  addPersonal,
  changePersonalStatus,
  deletePersonal,
  getPersonal,
  listPersonals,
  updatePersonal
} from '@/api/ec'

/** 个人 / 个体户主体管理：两类主体共用一页，可按类型筛选。 */
const { t } = useI18n()
const auth = useAuthStore()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:personal:edit'))

const query = useQueryState('ec:personal', { pageNum: 1, pageSize: 10, subjectType: '', name: '', status: '' })

const loading = ref(false)
const rows = ref([])
const total = ref(0)

async function loadList() {
  loading.value = true
  try {
    const data = await listPersonals({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      subjectType: query.subjectType || undefined,
      name: query.name || undefined,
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
  Object.assign(query, { pageNum: 1, subjectType: '', name: '', status: '' })
  loadList()
}

onMounted(loadList)

/* ==================== 启用 / 停用 ==================== */
const statusLoadingId = ref('')

async function handleStatusChange(row, checked) {
  const target = checked ? '0' : '1'
  if (target === '1') {
    try {
      await ElMessageBox.confirm(
        t('page.ec.personal.disableConfirm'),
        t('common.confirm'),
        { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
      )
    } catch (e) {
      return
    }
  }
  statusLoadingId.value = row.personalId
  try {
    await changePersonalStatus(row.personalId, target)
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

const emptyForm = () => ({
  subjectType: '1',
  name: '',
  contact: '',
  phone: '',
  creditCode: '',
  enabled: true,
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  subjectType: [{ required: true, message: t('page.ec.common.subjectTypeRequired'), trigger: 'change' }],
  name: [{ required: true, message: t('page.ec.personal.nameRequired'), trigger: 'blur' }]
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
  editingId.value = row.personalId
  Object.assign(form, {
    subjectType: row.subjectType || '1',
    name: row.name,
    contact: row.contact || '',
    phone: row.phone || '',
    creditCode: row.creditCode || '',
    enabled: row.status === '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    const detail = await getPersonal(row.personalId)
    Object.assign(form, {
      subjectType: detail.subjectType || '1',
      name: detail.name,
      contact: detail.contact || '',
      phone: detail.phone || '',
      creditCode: detail.creditCode || '',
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
        subjectType: form.subjectType,
        name: form.name.trim(),
        contact: form.contact.trim() || null,
        phone: form.phone.trim() || null,
        creditCode: form.creditCode.trim() || null,
        status: form.enabled ? '0' : '1',
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addPersonal(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updatePersonal(editingId.value, payload)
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
      t('page.ec.common.deleteConfirm', { name: row.name }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deletePersonal(row.personalId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}
</script>
