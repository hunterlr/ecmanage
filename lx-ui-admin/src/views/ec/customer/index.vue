<template>
  <div class="page-container">
    <div class="page-card">
      <el-form :inline="true" :model="query" class="search-form" @submit.prevent>
        <el-form-item :label="t('page.ec.common.shop')">
          <el-select v-model="query.shopId" clearable filterable style="width: 220px" @change="handleSearch">
            <el-option
              v-for="shop in shops"
              :key="shop.shopId"
              :label="shopLabel(shop.shopName, shop.platform, platformOptions)"
              :value="shop.shopId"
            />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.customer.wangwang')">
          <el-input v-model="query.wangwang" clearable style="width: 140px" @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('page.ec.customer.region')">
          <el-input v-model="query.region" clearable style="width: 120px" @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">{{ t('page.ec.customer.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:customer:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:customer:import'" :icon="Upload" @click="importVisible = true">
            {{ t('page.ec.common.importBtn') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:customer:export'" :icon="Download" :loading="exporting" @click="handleExport">
            {{ t('page.ec.common.exportBtn') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe row-key="customerId">
        <el-table-column :label="t('page.ec.common.seq')" width="60" align="center" :index="seqIndex" type="index" />
        <el-table-column prop="shopName" :label="t('page.ec.common.shop')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ shopLabel(row.shopName, row.shopPlatform, platformOptions) }}</template>
        </el-table-column>
        <el-table-column prop="wangwang" :label="t('page.ec.customer.wangwang')" min-width="130">
          <template #default="{ row }">{{ row.wangwang || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contact" :label="t('page.ec.customer.contact')" min-width="130">
          <template #default="{ row }">{{ row.contact || '-' }}</template>
        </el-table-column>
        <el-table-column prop="region" :label="t('page.ec.customer.region')" width="100">
          <template #default="{ row }">{{ row.region || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.customer.relateProducts')" min-width="220">
          <template #default="{ row }">
            <template v-if="row.productNames && row.productNames.length">
              <el-tag v-for="name in row.productNames.slice(0, 3)" :key="name" size="small" disable-transitions class="product-tag">
                {{ name }}
              </el-tag>
              <el-tooltip v-if="row.productNames.length > 3" placement="top" :content="row.productNames.join('、')">
                <span class="text-secondary">{{ t('page.ec.customer.moreProducts', { n: row.productNames.length - 3 }) }}</span>
              </el-tooltip>
            </template>
            <span v-else class="text-secondary">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="repurchaseCount" :label="t('page.ec.customer.repurchase')" width="90" align="center" />
        <el-table-column prop="payDate" :label="t('page.ec.customer.payDate')" width="110" align="center">
          <template #default="{ row }">{{ row.payDate || '-' }}</template>
        </el-table-column>
        <el-table-column prop="realContact" :label="t('page.ec.customer.realContact')" min-width="130">
          <template #default="{ row }">{{ row.realContact || '-' }}</template>
        </el-table-column>
        <el-table-column prop="remark" :label="t('common.remark')" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-hasPerm="'platform:ec:customer:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:customer:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.customer.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.customer.title') })"
      width="600px"
      append-to-body
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="100px">
        <el-form-item :label="t('page.ec.common.shop')" prop="shopId">
          <el-select v-model="form.shopId" filterable style="width: 100%">
            <el-option
              v-for="shop in enabledShops"
              :key="shop.shopId"
              :label="shopLabel(shop.shopName, shop.platform, platformOptions)"
              :value="shop.shopId"
            />
          </el-select>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.wangwang')" prop="wangwang">
              <el-input v-model="form.wangwang" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.region')" prop="region">
              <el-input v-model="form.region" maxlength="64" :placeholder="t('page.ec.customer.regionPlaceholder')" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.contact')" prop="contact">
              <el-input v-model="form.contact" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.realContact')" prop="realContact">
              <el-input v-model="form.realContact" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('page.ec.customer.relateProducts')" prop="productIds">
          <el-select v-model="form.productIds" multiple filterable collapse-tags collapse-tags-tooltip style="width: 100%">
            <el-option
              v-for="product in products"
              :key="product.productId"
              :label="`${product.productCode}  ${product.productName}`"
              :value="product.productId"
            />
          </el-select>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.repurchase')" prop="repurchaseCount">
              <el-input-number v-model="form.repurchaseCount" :min="0" :max="99999" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.customer.payDate')" prop="payDate">
              <el-date-picker v-model="form.payDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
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
      :title="t('page.ec.common.importTitle', { title: t('page.ec.customer.title') })"
      import-url="/admin/ec/customer/import"
      template-url="/admin/ec/customer/template"
      :template-name="t('page.ec.customer.title')"
      :tip="t('page.ec.customer.importTip')"
      @done="loadList"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import EcImportDialog from '@/components/ec/EcImportDialog.vue'
import { listDictDataOptions } from '@/api/dict'
import { useQueryState } from '@/composables/useQueryState'
import { shopLabel } from '@/utils/ec-format'
import {
  addCustomer,
  deleteCustomer,
  exportExcel,
  getCustomer,
  listCustomers,
  listShops,
  productOptions,
  updateCustomer
} from '@/api/ec'

/** 客户档案：店铺是我方店铺，关联产品可多选。 */
const { t } = useI18n()

const query = useQueryState('ec:customer', { pageNum: 1, pageSize: 10, shopId: '', wangwang: '', region: '' })

const loading = ref(false)
const rows = ref([])
const total = ref(0)

/* 下拉数据：筛选用全部店铺，表单里只能选启用的 */
const shops = ref([])
const products = ref([])
const platformOptions = ref([])
const enabledShops = computed(() => shops.value.filter((shop) => shop.status === '0'))

function filterParams() {
  return {
    shopId: query.shopId || undefined,
    wangwang: query.wangwang || undefined,
    region: query.region || undefined
  }
}

async function loadList() {
  loading.value = true
  try {
    const data = await listCustomers({ pageNum: query.pageNum, pageSize: query.pageSize, ...filterParams() })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

/** 当前页的行号：跨页连续。 */
function seqIndex(index) {
  return (query.pageNum - 1) * query.pageSize + index + 1
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  Object.assign(query, { pageNum: 1, shopId: '', wangwang: '', region: '' })
  loadList()
}

const exporting = ref(false)
const importVisible = ref(false)

async function handleExport() {
  exporting.value = true
  try {
    await exportExcel('/admin/ec/customer/export', filterParams(), t('page.ec.customer.title'))
  } catch (e) {
    // 导出失败时 exportExcel 已抛出后端提示，这里补一个兜底提示
    ElMessage.error(e.message || t('common.requestFailed'))
  } finally {
    exporting.value = false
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
  shopId: '',
  wangwang: '',
  contact: '',
  region: '',
  productIds: [],
  repurchaseCount: 0,
  payDate: '',
  realContact: '',
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  shopId: [{ required: true, message: t('page.ec.customer.shopRequired'), trigger: 'change' }]
}))

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = ''
  isEdit.value = false
}

function applyDetail(detail) {
  Object.assign(form, {
    shopId: String(detail.shopId),
    wangwang: detail.wangwang || '',
    contact: detail.contact || '',
    region: detail.region || '',
    productIds: (detail.productIds || []).map(String),
    repurchaseCount: detail.repurchaseCount ?? 0,
    payDate: detail.payDate || '',
    realContact: detail.realContact || '',
    remark: detail.remark || ''
  })
}

function openAdd() {
  resetForm()
  dialogVisible.value = true
}

async function openEdit(row) {
  resetForm()
  isEdit.value = true
  editingId.value = row.customerId
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    applyDetail(await getCustomer(row.customerId))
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
        shopId: form.shopId,
        wangwang: form.wangwang.trim() || null,
        contact: form.contact.trim() || null,
        region: form.region.trim() || null,
        productIds: form.productIds,
        repurchaseCount: form.repurchaseCount,
        payDate: form.payDate || null,
        realContact: form.realContact.trim() || null,
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addCustomer(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateCustomer(editingId.value, payload)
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
      t('page.ec.common.deleteConfirm', { name: `${row.shopName} ${row.wangwang || ''}`.trim() }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteCustomer(row.customerId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}

onMounted(async () => {
  // 筛选要能选到已停用的店铺（它们名下可能还有客户），所以取全部店铺而不是下拉接口
  await Promise.all([
    loadList(),
    listShops({ pageNum: 1, pageSize: 100 }).then((data) => (shops.value = data.records || [])),
    productOptions().then((data) => (products.value = data || [])),
    listDictDataOptions('ec_platform').then((data) => (platformOptions.value = data || []))
  ])
})
</script>

<style scoped>
.product-tag {
  margin-right: 6px;
}
</style>
