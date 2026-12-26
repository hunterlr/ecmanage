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
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">{{ t('page.ec.sales.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:sales:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        border
        stripe
        row-key="salesId"
        class="clickable-rows"
        @row-click="openEdit"
      >
        <el-table-column prop="productCode" :label="t('page.ec.common.productCode')" min-width="130">
          <template #default="{ row }"><span class="text-mono">{{ row.productCode }}</span></template>
        </el-table-column>
        <el-table-column prop="productName" :label="t('page.ec.common.productName')" min-width="160" />
        <el-table-column :label="t('page.ec.sales.purchase')" width="110" align="center">
          <template #default="{ row }">
            <span v-if="row.purchaseCount">{{ t('page.ec.sales.count', { n: row.purchaseCount }) }}</span>
            <span v-else class="text-secondary">-</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.salePrice')" width="100" align="right">
          <template #default="{ row }">{{ formatPrice(row.salePrice) }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.sales.competitor')" width="110" align="center">
          <template #default="{ row }">
            <span v-if="row.competitorCount">{{ t('page.ec.sales.groups', { n: row.competitorCount }) }}</span>
            <span v-else class="text-secondary">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="sellingPoints" :label="t('page.ec.sales.sellingPoints')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.sellingPoints || '-' }}</template>
        </el-table-column>
        <el-table-column prop="materialStatus" :label="t('page.ec.sales.materialStatus')" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.materialStatus || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.sales.images')" width="90" align="center">
          <template #default="{ row }">{{ row.images && row.images.length ? t('page.ec.sales.pieces', { n: row.images.length }) : '-' }}</template>
        </el-table-column>
        <el-table-column prop="updateTime" :label="t('common.updateTime')" width="160" />
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions" @click.stop>
              <el-button v-hasPerm="'platform:ec:sales:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:sales:remove'" link type="danger" @click="handleDelete(row)">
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
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.sales.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.sales.title') })"
      width="860px"
      append-to-body
      destroy-on-close
      :close-on-click-modal="false"
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.common.product')" prop="productId">
              <el-select
                v-model="form.productId"
                filterable
                :disabled="isEdit"
                :placeholder="t('page.ec.sales.productPlaceholder')"
                style="width: 100%"
                @change="handleProductChange"
              >
                <el-option
                  v-for="item in productChoices"
                  :key="item.productId"
                  :label="`${item.productCode}  ${item.productName}`"
                  :value="item.productId"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.common.salePrice')" prop="salePrice">
              <el-input-number v-model="form.salePrice" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <div v-if="currentProduct" class="product-brief">
          <span>{{ t('page.ec.common.productCode') }}：{{ currentProduct.productCode }}</span>
          <span>{{ t('page.ec.common.productName') }}：{{ currentProduct.productName }}</span>
          <span>{{ t('page.ec.common.spec') }}：{{ currentProduct.spec || '-' }}</span>
        </div>

        <el-form-item :label="t('page.ec.sales.purchase')">
          <div class="row-editor">
            <el-table :data="form.purchasePrices" border size="small">
              <el-table-column :label="t('page.ec.sales.supplier')" min-width="200">
                <template #default="{ row }">
                  <el-input v-model="row.supplier" maxlength="64" :placeholder="t('page.ec.sales.supplierPlaceholder')" />
                </template>
              </el-table-column>
              <el-table-column :label="t('page.ec.sales.price')" width="160">
                <template #default="{ row }">
                  <el-input-number v-model="row.price" :min="0" :precision="2" :controls="false" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column :label="t('common.remark')" min-width="180">
                <template #default="{ row }">
                  <el-input v-model="row.remark" maxlength="100" />
                </template>
              </el-table-column>
              <el-table-column :label="t('common.operation')" width="70" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" :icon="Delete" @click="form.purchasePrices.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <el-button class="row-add" link type="primary" :icon="Plus" @click="form.purchasePrices.push({ supplier: '', price: undefined, remark: '' })">
              {{ t('page.ec.sales.addRow') }}
            </el-button>
          </div>
        </el-form-item>

        <el-form-item :label="t('page.ec.sales.competitor')">
          <div class="row-editor">
            <el-table :data="form.competitorPrices" border size="small">
              <el-table-column :label="t('page.ec.sales.price')" width="130">
                <template #default="{ row }">
                  <el-input-number v-model="row.price" :min="0" :precision="2" :controls="false" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column :label="t('page.ec.sales.salesVolume')" width="130">
                <template #default="{ row }">
                  <el-input-number v-model="row.sales" :min="0" :precision="0" :controls="false" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column :label="t('page.ec.sales.recordDate')" width="160">
                <template #default="{ row }">
                  <el-date-picker v-model="row.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column :label="t('common.remark')" min-width="150">
                <template #default="{ row }">
                  <el-input v-model="row.remark" maxlength="100" />
                </template>
              </el-table-column>
              <el-table-column :label="t('common.operation')" width="70" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" :icon="Delete" @click="form.competitorPrices.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <el-button class="row-add" link type="primary" :icon="Plus" @click="form.competitorPrices.push({ price: undefined, sales: undefined, recordDate: '', remark: '' })">
              {{ t('page.ec.sales.addRow') }}
            </el-button>
          </div>
        </el-form-item>

        <el-form-item :label="t('page.ec.sales.sellingPoints')" prop="sellingPoints">
          <el-input v-model="form.sellingPoints" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item :label="t('page.ec.sales.materialStatus')" prop="materialStatus">
          <el-input v-model="form.materialStatus" maxlength="1000" show-word-limit :placeholder="t('page.ec.sales.materialStatusPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('page.ec.sales.images')">
          <EcFileList v-model="form.images" type="image" :placeholder="t('page.ec.sales.addImage')" />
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
import { useRoute, useRouter } from 'vue-router'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import EcFileList from '@/components/ec/EcFileList.vue'
import { useQueryState } from '@/composables/useQueryState'
import { formatPrice } from '@/utils/ec-format'
import {
  addSales,
  deleteSales,
  getSales,
  listSales,
  salesAvailableProducts,
  updateSales
} from '@/api/ec'

/** 销售信息：一个产品最多一条；采购价、同行价可以加行删行。 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()

const query = useQueryState('ec:sales', { pageNum: 1, pageSize: 10, productCode: '', productName: '' })

const loading = ref(false)
const rows = ref([])
const total = ref(0)

async function loadList() {
  loading.value = true
  try {
    const data = await listSales({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      productCode: query.productCode || undefined,
      productName: query.productName || undefined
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
  Object.assign(query, { pageNum: 1, productCode: '', productName: '' })
  loadList()
}

/* ==================== 新增 / 编辑 ==================== */
const dialogVisible = ref(false)
const dialogLoading = ref(false)
const saving = ref(false)
const isEdit = ref(false)
const editingId = ref('')
const formRef = ref(null)
const productChoices = ref([])

const emptyForm = () => ({
  productId: '',
  purchasePrices: [],
  salePrice: undefined,
  competitorPrices: [],
  sellingPoints: '',
  materialStatus: '',
  images: [],
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  productId: [{ required: true, message: t('page.ec.sales.productRequired'), trigger: 'change' }]
}))

const currentProduct = computed(() => productChoices.value.find((item) => item.productId === form.productId))

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = ''
  isEdit.value = false
}

function handleProductChange() {
  formRef.value && formRef.value.validateField('productId')
}

async function openAdd(presetProductId) {
  resetForm()
  productChoices.value = await salesAvailableProducts()
  if (presetProductId && productChoices.value.some((item) => item.productId === String(presetProductId))) {
    form.productId = String(presetProductId)
  }
  dialogVisible.value = true
}

async function openEdit(row) {
  resetForm()
  isEdit.value = true
  editingId.value = row.salesId
  // 编辑时候选里要保留当前产品
  productChoices.value = await salesAvailableProducts(row.productId)
  if (!productChoices.value.some((item) => item.productId === String(row.productId))) {
    const detail = await getSales(row.salesId)
    productChoices.value.push({
      productId: detail.productId,
      productCode: detail.productCode,
      productName: detail.productName,
      spec: detail.spec
    })
  }
  form.productId = String(row.productId)
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    const detail = await getSales(row.salesId)
    Object.assign(form, {
      productId: String(detail.productId),
      purchasePrices: (detail.purchasePrices || []).map((item) => ({ ...item })),
      salePrice: detail.salePrice ?? undefined,
      competitorPrices: (detail.competitorPrices || []).map((item) => ({ ...item })),
      sellingPoints: detail.sellingPoints || '',
      materialStatus: detail.materialStatus || '',
      images: [...(detail.images || [])],
      remark: detail.remark || ''
    })
  } finally {
    dialogLoading.value = false
  }
}

function handleDialogClosed() {
  formRef.value && formRef.value.clearValidate()
  // 从产品管理页带参数跳过来时，关闭弹窗后清掉地址栏参数
  if (route.query.salesId || route.query.productId) {
    router.replace({ path: '/ec/sales' })
  }
}

async function submitForm() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        productId: form.productId,
        purchasePrices: form.purchasePrices,
        salePrice: form.salePrice ?? null,
        competitorPrices: form.competitorPrices,
        sellingPoints: form.sellingPoints || null,
        materialStatus: form.materialStatus || null,
        images: form.images,
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addSales(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateSales(editingId.value, payload)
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
      t('page.ec.sales.deleteConfirm', { name: row.productName }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteSales(row.salesId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadList()
}

onMounted(async () => {
  await loadList()
  // 产品管理页「销售信息」按钮：带 salesId 打开编辑，带 productId 打开新增
  if (route.query.salesId) {
    const row = rows.value.find((item) => String(item.salesId) === String(route.query.salesId))
    const target = row || { salesId: route.query.salesId, productId: '' }
    openEdit(target)
  } else if (route.query.productId) {
    openAdd(route.query.productId)
  }
})
</script>

<style scoped>
.clickable-rows :deep(.el-table__row) {
  cursor: pointer;
}

.row-editor {
  width: 100%;
}

.row-add {
  margin-top: 6px;
}

.product-brief {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin: -8px 0 16px 100px;
  padding: 8px 12px;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
</style>
