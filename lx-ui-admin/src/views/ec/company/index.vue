<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.company.name')">
          <el-input
            v-model="query.companyName"
            :placeholder="t('page.ec.company.namePlaceholder')"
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
          <span class="text-secondary">{{ t('page.ec.company.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:company:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="companyId">
        <el-table-column prop="companyName" :label="t('page.ec.company.name')" min-width="180" show-overflow-tooltip />
        <el-table-column prop="contact" :label="t('page.ec.company.contact')" min-width="110">
          <template #default="{ row }">{{ row.contact || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" :label="t('page.ec.company.phone')" min-width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="creditCode" :label="t('page.ec.company.creditCode')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.creditCode || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.useEnabled')" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === '0'"
              :loading="statusLoadingId === row.companyId"
              :disabled="!canChangeStatus"
              inline-prompt
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="remark" :label="t('common.remark')" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" :label="t('common.createTime')" width="160" />
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-hasPerm="'platform:ec:company:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:company:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.company.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.company.title') })"
      width="520px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="130px">
        <el-form-item :label="t('page.ec.company.name')" prop="companyName">
          <el-input v-model="form.companyName" maxlength="100" show-word-limit :placeholder="t('page.ec.company.namePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.company.contact')" prop="contact">
          <el-input v-model="form.contact" maxlength="64" />
        </el-form-item>
        <el-form-item :label="t('page.ec.company.phone')" prop="phone">
          <el-input v-model="form.phone" maxlength="32" />
        </el-form-item>
        <el-form-item :label="t('page.ec.company.creditCode')" prop="creditCode">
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
import { useQueryState } from '@/composables/useQueryState'
import {
  addCompany,
  changeCompanyStatus,
  deleteCompany,
  getCompany,
  listCompanies,
  updateCompany
} from '@/api/ec'

/** 公司管理：停用公司会联动停用其下店铺，重新启用不自动恢复店铺。 */
const { t } = useI18n()
const auth = useAuthStore()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:company:edit'))

const query = useQueryState('ec:company', { pageNum: 1, pageSize: 10, companyName: '', status: '' })

const loading = ref(false)
const rows = ref([])
const total = ref(0)

async function loadList() {
  loading.value = true
  try {
    const data = await listCompanies({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      companyName: query.companyName || undefined,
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
  Object.assign(query, { pageNum: 1, companyName: '', status: '' })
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
        t('page.ec.company.disableConfirm'),
        t('common.confirm'),
        { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
      )
    } catch (e) {
      return
    }
  }
  statusLoadingId.value = row.companyId
  try {
    await changeCompanyStatus(row.companyId, target)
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
  companyName: '',
  contact: '',
  phone: '',
  creditCode: '',
  enabled: true,
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  companyName: [{ required: true, message: t('page.ec.company.nameRequired'), trigger: 'blur' }]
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
  editingId.value = row.companyId
  Object.assign(form, {
    companyName: row.companyName,
    contact: row.contact || '',
    phone: row.phone || '',
    creditCode: row.creditCode || '',
    enabled: row.status === '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    const detail = await getCompany(row.companyId)
    Object.assign(form, {
      companyName: detail.companyName,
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
        companyName: form.companyName.trim(),
        contact: form.contact.trim() || null,
        phone: form.phone.trim() || null,
        creditCode: form.creditCode.trim() || null,
        status: form.enabled ? '0' : '1',
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addCompany(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateCompany(editingId.value, payload)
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
      t('page.ec.common.deleteConfirm', { name: row.companyName }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteCompany(row.companyId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}
</script>
