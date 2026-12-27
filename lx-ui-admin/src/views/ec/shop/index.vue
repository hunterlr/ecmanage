<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.common.shopName')">
          <el-input
            v-model="query.shopName"
            :placeholder="t('page.ec.shop.namePlaceholder')"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.subjectType')">
          <DictSelect
            v-model="query.subjectType"
            dict-type="ec_subject_type"
            :placeholder="t('page.ec.common.subjectTypePlaceholder')"
            width="130px"
          />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.subject')">
          <el-select
            v-model="query.subjectId"
            clearable
            filterable
            :placeholder="t('page.ec.common.subjectPlaceholder')"
            style="width: 180px"
            @change="handleSearch"
          >
            <el-option v-for="item in filterSubjectOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.common.platform')">
          <DictSelect v-model="query.platform" dict-type="ec_platform" width="140px" />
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
          <span class="text-secondary">{{ t('page.ec.shop.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:shop:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="shopId">
        <el-table-column prop="shopName" :label="t('page.ec.common.shopName')" min-width="160" show-overflow-tooltip />
        <el-table-column :label="t('page.ec.common.subjectType')" width="100" align="center">
          <template #default="{ row }">
            <DictTag :value="row.subjectType" dict-type="ec_subject_type" />
          </template>
        </el-table-column>
        <el-table-column prop="subjectName" :label="t('page.ec.common.subject')" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.subjectName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="platform" :label="t('page.ec.common.platform')" width="110" align="center">
          <template #default="{ row }">
            <DictTag :value="row.platform" dict-type="ec_platform" />
          </template>
        </el-table-column>
        <el-table-column prop="url" :label="t('page.ec.common.url')" width="100" align="center">
          <template #default="{ row }">
            <el-button v-if="row.url" link type="primary" @click="openUrl(row.url)">
              {{ t('page.ec.common.open') }}
            </el-button>
            <span v-else class="text-secondary">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="owner" :label="t('page.ec.common.owner')" min-width="110">
          <template #default="{ row }">{{ row.owner || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.useEnabled')" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === '0'"
              :loading="statusLoadingId === row.shopId"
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
              <el-button v-hasPerm="'platform:ec:shop:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:shop:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.shop.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.shop.title') })"
      width="540px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="110px">
        <el-form-item :label="t('page.ec.common.shopName')" prop="shopName">
          <el-input v-model="form.shopName" maxlength="100" show-word-limit :placeholder="t('page.ec.shop.namePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.subjectType')" prop="subjectType">
          <el-radio-group v-model="form.subjectType" @change="handleSubjectTypeChange">
            <el-radio-button value="1">{{ t('dict.ec_subject_type.1') }}</el-radio-button>
            <el-radio-button value="2">{{ t('dict.ec_subject_type.2') }}</el-radio-button>
            <el-radio-button value="3">{{ t('dict.ec_subject_type.3') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('page.ec.common.subject')" prop="subjectId">
          <el-select
            v-model="form.subjectId"
            filterable
            :loading="subjectOptionsLoading"
            :disabled="!form.subjectType"
            :placeholder="form.subjectType ? t('page.ec.common.subjectPlaceholder') : t('page.ec.shop.subjectTypePlaceholder')"
            style="width: 100%"
          >
            <el-option v-for="item in subjectOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.common.platform')" prop="platform">
          <DictSelect v-model="form.platform" dict-type="ec_platform" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.url')" prop="url">
          <el-input v-model="form.url" maxlength="255" :placeholder="t('page.ec.shop.urlPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.owner')" prop="owner">
          <el-input v-model="form.owner" maxlength="64" :placeholder="t('page.ec.shop.ownerPlaceholder')" />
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
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '@/store/auth'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import { useQueryState } from '@/composables/useQueryState'
import {
  addShop,
  changeShopStatus,
  companyOptions,
  deleteShop,
  getShop,
  listShops,
  personalOptions,
  updateShop
} from '@/api/ec'

/** 店铺管理：新建必须选择启用中的主体；停用主体会联动停用其下店铺。 */
const { t } = useI18n()
const auth = useAuthStore()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:shop:edit'))

const query = useQueryState('ec:shop', {
  pageNum: 1,
  pageSize: 10,
  shopName: '',
  subjectType: '',
  subjectId: '',
  platform: '',
  status: ''
})

const loading = ref(false)
const rows = ref([])
const total = ref(0)

/* 筛选用的主体候选 */
const companyFilterList = ref([])
const personalFilterList = ref([])
const filterSubjectOptions = computed(() => {
  const companies = companyFilterList.value.map((item) => ({
    id: String(item.companyId),
    name: item.companyName,
    type: '3'
  }))
  const personals = personalFilterList.value.map((item) => ({
    id: String(item.personalId),
    name: item.name,
    type: item.subjectType
  }))
  const all = [...companies, ...personals]
  return query.subjectType ? all.filter((item) => item.type === query.subjectType) : all
})

watch(
  () => query.subjectType,
  () => {
    query.subjectId = ''
  }
)

async function loadList() {
  loading.value = true
  try {
    const data = await listShops({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      shopName: query.shopName || undefined,
      subjectType: query.subjectType || undefined,
      subjectId: query.subjectId || undefined,
      platform: query.platform || undefined,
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
  Object.assign(query, { pageNum: 1, shopName: '', subjectType: '', subjectId: '', platform: '', status: '' })
  loadList()
}

onMounted(() => {
  loadList()
  companyOptions(true).then((data) => (companyFilterList.value = data || []))
  personalOptions(undefined, true).then((data) => (personalFilterList.value = data || []))
})

function openUrl(url) {
  window.open(url, '_blank', 'noopener')
}

/* ==================== 启用 / 停用 ==================== */
const statusLoadingId = ref('')

async function handleStatusChange(row, checked) {
  statusLoadingId.value = row.shopId
  try {
    await changeShopStatus(row.shopId, checked ? '0' : '1')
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
  shopName: '',
  subjectType: '',
  subjectId: '',
  platform: '',
  url: '',
  owner: '',
  enabled: true,
  remark: ''
})
const form = reactive(emptyForm())

const subjectOptions = ref([])
const subjectOptionsLoading = ref(false)
let subjectRequestId = 0

async function loadSubjectOptions(subjectType, keep) {
  const requestId = ++subjectRequestId
  subjectOptions.value = []
  if (!subjectType) return
  subjectOptionsLoading.value = true
  try {
    let list = []
    if (subjectType === '3') {
      const data = await companyOptions()
      list = (data || []).map((item) => ({ id: String(item.companyId), name: item.companyName }))
    } else {
      const data = await personalOptions(subjectType)
      list = (data || []).map((item) => ({ id: String(item.personalId), name: item.name }))
    }
    if (requestId !== subjectRequestId) return
    subjectOptions.value = list
    if (keep && keep.id && !subjectOptions.value.some((item) => item.id === keep.id)) {
      subjectOptions.value.unshift(keep)
    }
  } finally {
    if (requestId === subjectRequestId) {
      subjectOptionsLoading.value = false
    }
  }
}

function handleSubjectTypeChange() {
  form.subjectId = ''
  loadSubjectOptions(form.subjectType)
}

const rules = computed(() => ({
  shopName: [{ required: true, message: t('page.ec.shop.nameRequired'), trigger: 'blur' }],
  subjectType: [{ required: true, message: t('page.ec.common.subjectTypeRequired'), trigger: 'change' }],
  subjectId: [{ required: true, message: t('page.ec.common.subjectRequired'), trigger: 'change' }],
  platform: [{ required: true, message: t('page.ec.common.platformRequired'), trigger: 'change' }],
  url: [
    {
      validator: (rule, value, callback) => {
        if (!value || /^https?:\/\//.test(value)) {
          callback()
        } else {
          callback(new Error(t('page.ec.shop.urlInvalid')))
        }
      },
      trigger: 'blur'
    }
  ]
}))

function resetForm() {
  subjectRequestId++
  subjectOptions.value = []
  subjectOptionsLoading.value = false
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
  editingId.value = row.shopId
  const initialType = row.subjectType || '1'
  Object.assign(form, {
    shopName: row.shopName,
    subjectType: initialType,
    subjectId: row.subjectId ? String(row.subjectId) : '',
    platform: row.platform,
    url: row.url || '',
    owner: row.owner || '',
    enabled: row.status === '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    const detail = await getShop(row.shopId)
    const detailType = detail.subjectType || '1'
    Object.assign(form, {
      shopName: detail.shopName,
      subjectType: detailType,
      subjectId: detail.subjectId ? String(detail.subjectId) : '',
      platform: detail.platform,
      url: detail.url || '',
      owner: detail.owner || '',
      enabled: detail.status === '0',
      remark: detail.remark || ''
    })
    const keep = detail.subjectId
      ? { id: String(detail.subjectId), name: detail.subjectName || `#${detail.subjectId}` }
      : null
    await loadSubjectOptions(detailType, keep)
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
        shopName: form.shopName.trim(),
        subjectType: form.subjectType,
        subjectId: form.subjectId,
        platform: form.platform,
        url: form.url.trim() || null,
        owner: form.owner.trim() || null,
        status: form.enabled ? '0' : '1',
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addShop(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateShop(editingId.value, payload)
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
      t('page.ec.common.deleteConfirm', { name: row.shopName }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteShop(row.shopId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}
</script>
