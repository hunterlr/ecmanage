<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.common.productCode')">
          <el-input v-model="query.productCode" clearable style="width: 140px" @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.productName')">
          <el-input v-model="query.productName" clearable style="width: 160px" @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.factory')">
          <el-input v-model="query.factory" clearable style="width: 140px" @keyup.enter="handleSearch" @clear="handleSearch" />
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
          <span class="text-secondary">{{ t('page.ec.product.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:product:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:product:import'" :icon="Upload" @click="importVisible = true">
            {{ t('page.ec.common.importBtn') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:product:export'" :icon="Download" :loading="exporting" @click="handleExport">
            {{ t('page.ec.common.exportBtn') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="productId">
        <el-table-column prop="productCode" :label="t('page.ec.common.productCode')" min-width="130">
          <template #default="{ row }"><span class="text-mono">{{ row.productCode }}</span></template>
        </el-table-column>
        <el-table-column prop="productName" :label="t('page.ec.common.productName')" min-width="160" />
        <el-table-column prop="spec" :label="t('page.ec.common.spec')" min-width="110">
          <template #default="{ row }">{{ row.spec || '-' }}</template>
        </el-table-column>
        <el-table-column prop="articleNo" :label="t('page.ec.common.articleNo')" width="110">
          <template #default="{ row }">{{ row.articleNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="factory" :label="t('page.ec.common.factory')" min-width="120">
          <template #default="{ row }">{{ row.factory || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.retailPrice')" width="100" align="right">
          <template #default="{ row }">{{ formatPrice(row.retailPrice) }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.minPrice')" width="110" align="right">
          <template #default="{ row }">{{ formatPrice(row.minPrice) }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.maxPrice')" width="110" align="right">
          <template #default="{ row }">{{ formatPrice(row.maxPrice) }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.sales.title')" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.hasSales ? 'success' : 'info'" size="small" disable-transitions>
              {{ row.hasSales ? t('page.ec.common.filled') : t('page.ec.common.unsaved') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.useEnabled')" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === '0'"
              :loading="statusLoadingId === row.productId"
              :disabled="!canChangeStatus"
              inline-prompt
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column :label="t('common.operation')" width="200" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-hasPerm="['platform:ec:sales:add', 'platform:ec:sales:edit']" link type="primary" @click="openSales(row)">
                {{ t('page.ec.sales.title') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:product:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:product:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.common.product') }) : t('page.ec.common.addTitle', { title: t('page.ec.common.product') })"
      width="560px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="100px">
        <el-form-item :label="t('page.ec.common.productCode')" prop="productCode">
          <el-input v-model="form.productCode" maxlength="64" :placeholder="t('page.ec.product.codePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.productName')" prop="productName">
          <el-input v-model="form.productName" maxlength="128" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.spec')" prop="spec">
          <el-input v-model="form.spec" maxlength="128" :placeholder="t('page.ec.product.specPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.articleNo')" prop="articleNo">
          <el-input v-model="form.articleNo" maxlength="64" :placeholder="t('page.ec.product.articleNoPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.factory')" prop="factory">
          <el-input v-model="form.factory" maxlength="128" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.retailPrice')" prop="retailPrice">
          <el-input-number v-model="form.retailPrice" :min="0" :precision="2" :step="1" :controls="false" style="width: 180px" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.minPrice')" prop="minPrice">
          <el-input-number v-model="form.minPrice" :min="0" :precision="2" :step="1" :controls="false" style="width: 180px" />
        </el-form-item>
        <el-form-item :label="t('page.ec.common.maxPrice')" prop="maxPrice">
          <el-input-number v-model="form.maxPrice" :min="0" :precision="2" :step="1" :controls="false" style="width: 180px" />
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

    <EcImportDialog
      v-model="importVisible"
      :title="t('page.ec.common.importTitle', { title: t('page.ec.common.product') })"
      import-url="/admin/ec/product/import"
      template-url="/admin/ec/product/template"
      :template-name="t('page.ec.common.product')"
      @done="loadList"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/store/auth'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import DictSelect from '@/components/DictSelect.vue'
import EcImportDialog from '@/components/ec/EcImportDialog.vue'
import { useQueryState } from '@/composables/useQueryState'
import { formatPrice } from '@/utils/ec-format'
import {
  addProduct,
  changeProductStatus,
  deleteProduct,
  exportExcel,
  getSalesByProduct,
  getProduct,
  listProducts,
  updateProduct
} from '@/api/ec'

/** 产品管理：基础信息；销售信息按产品单独维护。 */
const { t } = useI18n()
const auth = useAuthStore()
const router = useRouter()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:product:edit'))

const query = useQueryState('ec:product', {
  pageNum: 1,
  pageSize: 10,
  productCode: '',
  productName: '',
  factory: '',
  status: ''
})

const loading = ref(false)
const rows = ref([])
const total = ref(0)

function filterParams() {
  return {
    productCode: query.productCode || undefined,
    productName: query.productName || undefined,
    factory: query.factory || undefined,
    status: query.status || undefined
  }
}

async function loadList() {
  loading.value = true
  try {
    const data = await listProducts({ pageNum: query.pageNum, pageSize: query.pageSize, ...filterParams() })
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
  Object.assign(query, { pageNum: 1, productCode: '', productName: '', factory: '', status: '' })
  loadList()
}

onMounted(loadList)

/* ==================== 导出 / 导入 ==================== */
const exporting = ref(false)
const importVisible = ref(false)

async function handleExport() {
  exporting.value = true
  try {
    await exportExcel('/admin/ec/product/export', filterParams(), t('page.ec.common.product'))
  } catch (e) {
    // 导出失败时 exportExcel 已抛出后端提示，这里补一个兜底提示
    ElMessage.error(e.message || t('common.requestFailed'))
  } finally {
    exporting.value = false
  }
}

/* ==================== 销售信息入口 ==================== */
/** 跳到销售信息页：已填则打开编辑，未填则打开新增并带上这个产品。 */
async function openSales(row) {
  const existing = await getSalesByProduct(row.productId)
  router.push({
    path: '/ec/sales',
    query: existing && existing.salesId ? { salesId: existing.salesId } : { productId: row.productId }
  })
}

/* ==================== 启用 / 停用 ==================== */
const statusLoadingId = ref('')

async function handleStatusChange(row, checked) {
  statusLoadingId.value = row.productId
  try {
    await changeProductStatus(row.productId, checked ? '0' : '1')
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
  productCode: '',
  productName: '',
  spec: '',
  articleNo: '',
  factory: '',
  retailPrice: undefined,
  minPrice: undefined,
  maxPrice: undefined,
  enabled: true,
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  productCode: [{ required: true, message: t('page.ec.product.codeRequired'), trigger: 'blur' }],
  productName: [{ required: true, message: t('page.ec.product.nameRequired'), trigger: 'blur' }],
  maxPrice: [
    {
      validator: (rule, value, callback) => {
        if (value !== undefined && value !== null && form.minPrice !== undefined && form.minPrice !== null
          && Number(form.minPrice) > Number(value)) {
          callback(new Error(t('page.ec.product.minGtMax')))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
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

function applyDetail(detail) {
  Object.assign(form, {
    productCode: detail.productCode,
    productName: detail.productName,
    spec: detail.spec || '',
    articleNo: detail.articleNo || '',
    factory: detail.factory || '',
    retailPrice: detail.retailPrice ?? undefined,
    minPrice: detail.minPrice ?? undefined,
    maxPrice: detail.maxPrice ?? undefined,
    enabled: detail.status === '0',
    remark: detail.remark || ''
  })
}

async function openEdit(row) {
  resetForm()
  isEdit.value = true
  editingId.value = row.productId
  applyDetail(row)
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    applyDetail(await getProduct(row.productId))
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
        productCode: form.productCode.trim(),
        productName: form.productName.trim(),
        spec: form.spec.trim() || null,
        articleNo: form.articleNo.trim() || null,
        factory: form.factory.trim() || null,
        retailPrice: form.retailPrice ?? null,
        minPrice: form.minPrice ?? null,
        maxPrice: form.maxPrice ?? null,
        status: form.enabled ? '0' : '1',
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addProduct(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateProduct(editingId.value, payload)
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
      t('page.ec.common.deleteConfirm', { name: row.productName }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteProduct(row.productId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}
</script>
