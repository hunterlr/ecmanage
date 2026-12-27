<template>
  <div class="page-container">
    <!-- 概览：点卡片即按对应条件筛选 -->
    <div class="stat-row">
      <div
        v-for="card in statCards"
        :key="card.key"
        class="stat-card"
        :class="{ active: activeStat === card.key }"
        @click="toggleStat(card.key)"
      >
        <div class="stat-value" :class="card.key">{{ overview[card.key] ?? 0 }}</div>
        <div class="stat-label">{{ card.label }}</div>
      </div>
    </div>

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
        <el-form-item :label="t('page.ec.common.product')">
          <el-select v-model="query.productId" clearable filterable style="width: 180px" @change="handleSearch">
            <el-option
              v-for="product in products"
              :key="product.productId"
              :label="`${product.productCode}  ${product.productName}`"
              :value="product.productId"
            />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.type')">
          <el-select v-model="query.typeId" clearable filterable style="width: 140px" @change="handleSearch">
            <el-option v-for="type in taskTypes" :key="type.typeId" :label="type.typeName" :value="type.typeId" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.status')">
          <el-select v-model="query.status" clearable style="width: 130px" :disabled="onlyUndone" @change="handleSearch">
            <el-option v-for="item in statusOptions" :key="item.dictValue" :label="item.dictLabel" :value="item.dictValue" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.priority')">
          <el-select v-model="query.priority" clearable style="width: 110px" @change="handleSearch">
            <el-option v-for="item in priorityOptions" :key="item.dictValue" :label="item.dictLabel" :value="item.dictValue" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.assignee')">
          <el-select v-model="query.assigneeId" clearable filterable style="width: 130px" @change="handleSearch">
            <el-option v-for="user in users" :key="user.id" :label="user.label" :value="user.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.dueDate')">
          <el-date-picker
            v-model="dueRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            :start-placeholder="t('common.startTime')"
            :end-placeholder="t('common.endTime')"
            style="width: 240px"
            @change="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="onlyUndone" @change="handleSearch">{{ t('page.ec.workorder.onlyUndone') }}</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <!-- 勾选后出现批量操作 -->
          <template v-if="selectedRows.length">
            <span class="text-secondary">{{ t('page.ec.workorder.selected', { n: selectedRows.length }) }}</span>
            <el-button v-hasPerm="'platform:ec:workorder:assign'" size="small" @click="batchAssignVisible = true">
              {{ t('page.ec.workorder.batchAssign') }}
            </el-button>
            <el-dropdown v-hasPerm="'platform:ec:workorder:assign'" trigger="click" @command="handleBatchStatus">
              <el-button size="small">{{ t('page.ec.workorder.batchStatus') }}<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-for="item in statusOptions" :key="item.dictValue" :command="item.dictValue">
                    {{ item.dictLabel }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button v-hasPerm="'platform:ec:workorder:remove'" size="small" type="danger" plain @click="handleBatchDelete">
              {{ t('page.ec.common.deleteBatch') }}
            </el-button>
            <el-button size="small" link @click="clearSelection">{{ t('page.ec.workorder.clearSelect') }}</el-button>
          </template>
          <span v-else class="text-secondary">{{ t('page.ec.workorder.hint') }}</span>
        </div>
        <div class="toolbar-right">
          <el-button v-hasPerm="'platform:ec:workorder:add'" type="primary" :icon="Plus" @click="openAdd">
            {{ t('common.add') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:workorder:import'" :icon="Upload" @click="importVisible = true">
            {{ t('page.ec.common.importBtn') }}
          </el-button>
          <el-button v-hasPerm="'platform:ec:workorder:export'" :icon="Download" :loading="exporting" @click="handleExport">
            {{ t('page.ec.common.exportBtn') }}
          </el-button>
          <el-button :icon="Refresh" @click="loadAll">{{ t('common.refresh') }}</el-button>
        </div>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="rows"
        border
        stripe
        row-key="orderId"
        class="clickable-rows"
        @selection-change="(val) => (selectedRows = val)"
        @row-click="openDetail"
      >
        <el-table-column type="selection" width="46" />
        <el-table-column prop="shopName" :label="t('page.ec.common.shop')" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ shopLabel(row.shopName, row.shopPlatform, platformOptions) }}</template>
        </el-table-column>
        <el-table-column :label="t('page.ec.common.product')" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="text-mono">{{ row.productCode }}</span>
            <span class="product-name">{{ row.productName }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.workorder.link')" width="70" align="center">
          <template #default="{ row }">
            <el-button v-if="row.link" link type="primary" @click.stop="openUrl(row.link)">
              {{ t('page.ec.common.open') }}
            </el-button>
            <span v-else class="text-secondary">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="typeName" :label="t('page.ec.workorder.type')" width="110" />
        <el-table-column :label="t('page.ec.workorder.content')" min-width="200">
          <template #default="{ row }">
            <span class="clamp-2">{{ row.content || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.workorder.status')" width="120" align="center">
          <template #default="{ row }">
            <!-- 行内改状态 -->
            <el-select
              v-if="canChangeStatus"
              :model-value="row.status"
              size="small"
              :loading="statusLoadingId === row.orderId"
              @click.stop
              @change="(val) => handleStatusChange(row, val)"
            >
              <el-option v-for="item in statusOptions" :key="item.dictValue" :label="item.dictLabel" :value="item.dictValue" />
            </el-select>
            <DictTag v-else :value="row.status" dict-type="ec_order_status" />
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.workorder.priority')" width="80" align="center">
          <template #default="{ row }">
            <DictTag :value="row.priority" dict-type="ec_order_priority" />
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.workorder.dueDate')" width="130" align="center">
          <template #default="{ row }">
            <template v-if="dueInfo(row.dueDate, row.status).kind === 'overdue'">
              <div class="due overdue">{{ row.dueDate }}</div>
              <div class="due-text danger">{{ t('page.ec.workorder.overdue', { n: dueInfo(row.dueDate, row.status).days }) }}</div>
            </template>
            <template v-else-if="dueInfo(row.dueDate, row.status).kind === 'today'">
              <div class="due today">{{ row.dueDate }}</div>
              <div class="due-text warning">{{ t('page.ec.workorder.dueToday') }}</div>
            </template>
            <span v-else>{{ row.dueDate || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('page.ec.workorder.assignee')" width="100">
          <template #default="{ row }">{{ row.assigneeName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createByName" :label="t('page.ec.workorder.creator')" width="100" />
        <el-table-column :label="t('common.operation')" width="140" fixed="right">
          <template #default="{ row }">
            <div class="table-actions" @click.stop>
              <el-button v-hasPerm="'platform:ec:workorder:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
              <el-button v-hasPerm="'platform:ec:workorder:remove'" link type="danger" @click="handleDelete(row)">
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

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" :title="t('page.ec.workorder.detailTitle')" size="480px" append-to-body destroy-on-close>
      <el-descriptions v-loading="detailLoading" :column="1" border>
        <el-descriptions-item :label="t('page.ec.common.shop')">
          {{ shopLabel(detail.shopName, detail.shopPlatform, platformOptions) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.common.product')">
          <span class="text-mono">{{ detail.productCode }}</span> {{ detail.productName }}
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.type')">{{ detail.typeName || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.status')">
          <DictTag :value="detail.status" dict-type="ec_order_status" />
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.priority')">
          <DictTag :value="detail.priority" dict-type="ec_order_priority" />
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.dueDate')">
          {{ detail.dueDate || '-' }}
          <span v-if="detail.dueDate && detail.status !== '2'" class="due-text" :class="dueInfo(detail.dueDate, detail.status).kind === 'overdue' ? 'danger' : 'warning'">
            {{ dueText(detail) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.assignee')">{{ detail.assigneeName || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.link')">
          <el-link v-if="detail.link" type="primary" :href="detail.link" target="_blank">{{ detail.link }}</el-link>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.content')">
          <div class="pre-wrap">{{ detail.content || '-' }}</div>
        </el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.attachments')">
          <EcFileList v-if="detail.attachments && detail.attachments.length" :model-value="detail.attachments" type="file" disabled />
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item :label="t('common.remark')">{{ detail.remark || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.creator')">{{ detail.createByName || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.createTime')">{{ detail.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('page.ec.workorder.finishTime')">{{ detail.finishTime || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="drawer-footer">
        <el-button v-hasPerm="'platform:ec:workorder:edit'" type="primary" @click="openEdit(detail)">{{ t('common.edit') }}</el-button>
        <el-button @click="detailVisible = false">{{ t('common.close') }}</el-button>
      </div>
    </el-drawer>

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? t('page.ec.common.editTitle', { title: t('page.ec.workorder.title') }) : t('page.ec.common.addTitle', { title: t('page.ec.workorder.title') })"
      width="680px"
      append-to-body
      destroy-on-close
      :close-on-click-modal="false"
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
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
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.common.product')" prop="productId">
              <el-select v-model="form.productId" filterable style="width: 100%">
                <el-option
                  v-for="product in enabledProducts"
                  :key="product.productId"
                  :label="`${product.productCode}  ${product.productName}`"
                  :value="product.productId"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.workorder.type')" prop="typeId">
              <el-select v-model="form.typeId" filterable style="width: 100%" @change="handleTypeChange">
                <el-option v-for="type in enabledTypes" :key="type.typeId" :label="type.typeName" :value="type.typeId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.workorder.dueDate')" prop="dueDate">
              <el-date-picker v-model="form.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-tip">{{ t('page.ec.workorder.dueHint') }}</div>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="t('page.ec.workorder.priority')" prop="priority">
              <el-select v-model="form.priority" style="width: 100%">
                <el-option v-for="item in priorityOptions" :key="item.dictValue" :label="item.dictLabel" :value="item.dictValue" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.workorder.status')" prop="status">
              <el-select v-model="form.status" style="width: 100%">
                <el-option v-for="item in statusOptions" :key="item.dictValue" :label="item.dictLabel" :value="item.dictValue" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('page.ec.workorder.assignee')" prop="assigneeId">
              <el-select v-model="form.assigneeId" clearable filterable style="width: 100%">
                <el-option v-for="user in users" :key="user.id" :label="`${user.label}（${user.sub}）`" :value="user.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('page.ec.workorder.link')" prop="link">
          <el-input v-model="form.link" maxlength="500" placeholder="https://" />
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.content')" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="4" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item :label="t('page.ec.workorder.attachments')">
          <EcFileList v-model="form.attachments" type="file" :placeholder="t('page.ec.workorder.addAttachment')" />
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

    <!-- 批量指派 -->
    <el-dialog v-model="batchAssignVisible" :title="t('page.ec.workorder.batchAssign')" width="440px" append-to-body destroy-on-close>
      <div class="text-secondary">{{ t('page.ec.workorder.selected', { n: selectedRows.length }) }}</div>
      <el-select v-model="batchAssigneeId" clearable filterable style="width: 100%; margin-top: 12px" :placeholder="t('page.ec.workorder.unassigned')">
        <el-option v-for="user in users" :key="user.id" :label="`${user.label}（${user.sub}）`" :value="user.id" />
      </el-select>
      <template #footer>
        <el-button @click="batchAssignVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="batching" @click="handleBatchAssign">{{ t('common.confirm') }}</el-button>
      </template>
    </el-dialog>

    <EcImportDialog
      v-model="importVisible"
      :title="t('page.ec.common.importTitle', { title: t('page.ec.workorder.title') })"
      import-url="/admin/ec/workorder/import"
      template-url="/admin/ec/workorder/template"
      :template-name="t('page.ec.workorder.title')"
      :tip="t('page.ec.workorder.importTip')"
      @done="loadAll"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { ArrowDown, Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import { useAuthStore } from '@/store/auth'
import { listDictDataOptions } from '@/api/dict'
import DictTag from '@/components/DictTag.vue'
import EcFileList from '@/components/ec/EcFileList.vue'
import EcImportDialog from '@/components/ec/EcImportDialog.vue'
import { useQueryState } from '@/composables/useQueryState'
import { dueInfo, shopLabel } from '@/utils/ec-format'
import {
  addWorkOrder,
  batchAssignWorkOrders,
  batchChangeWorkOrderStatus,
  batchDeleteWorkOrders,
  changeWorkOrderStatus,
  deleteWorkOrder,
  exportExcel,
  getWorkOrder,
  listProducts,
  listShops,
  listWorkOrders,
  productOptions,
  taskTypeOptions,
  updateWorkOrder,
  userOptions,
  workOrderOverview
} from '@/api/ec'

/**
 * 产品工单。
 *
 * <p>交互重点：行内改状态、逾期标红、详情抽屉、勾选后批量指派 / 改状态 / 删除，
 * 新建时按任务类型的默认截止天数自动带出截止日期。</p>
 */
const { t } = useI18n()
const auth = useAuthStore()
const canChangeStatus = computed(() => auth.hasPermission('platform:ec:workorder:assign'))

/* 默认只看未完成的工单 */
const DEFAULTS = { pageNum: 1, pageSize: 10, shopId: '', productId: '', typeId: '', status: '', priority: '', assigneeId: '', onlyUndone: true }
const query = useQueryState('ec:workorder', { ...DEFAULTS })
const onlyUndone = computed({
  get: () => query.onlyUndone !== false,
  set: (value) => {
    query.onlyUndone = value
  }
})
const dueRange = ref([])

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const overview = ref({})
const activeStat = ref('')

const shops = ref([])
const products = ref([])
const taskTypes = ref([])
const users = ref([])
const statusOptions = ref([])
const priorityOptions = ref([])
const platformOptions = ref([])

const enabledShops = computed(() => shops.value.filter((item) => item.status === '0'))
const enabledProducts = computed(() => products.value.filter((item) => item.status === '0'))
const enabledTypes = computed(() => taskTypes.value.filter((item) => item.status === '0'))

const statCards = computed(() => [
  { key: 'pending', label: t('page.ec.workorder.statPending') },
  { key: 'doing', label: t('page.ec.workorder.statDoing') },
  { key: 'dueToday', label: t('page.ec.workorder.statDueToday') },
  { key: 'overdue', label: t('page.ec.workorder.statOverdue') },
  { key: 'done', label: t('page.ec.workorder.statDone') }
])

function filterParams() {
  return {
    shopId: query.shopId || undefined,
    productId: query.productId || undefined,
    typeId: query.typeId || undefined,
    status: query.status || undefined,
    priority: query.priority || undefined,
    assigneeId: query.assigneeId || undefined,
    dueBegin: dueRange.value && dueRange.value[0] ? dueRange.value[0] : undefined,
    dueEnd: dueRange.value && dueRange.value[1] ? dueRange.value[1] : undefined,
    statusList: onlyUndone.value ? '0,1' : undefined
  }
}

async function loadList() {
  loading.value = true
  try {
    const data = await listWorkOrders({ pageNum: query.pageNum, pageSize: query.pageSize, ...filterParams() })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

async function loadOverview() {
  const data = await workOrderOverview()
  overview.value = {}
  Object.keys(data || {}).forEach((key) => {
    overview.value[key] = Number(data[key] || 0)
  })
}

async function loadAll() {
  await Promise.all([loadList(), loadOverview()])
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  dueRange.value = []
  activeStat.value = ''
  Object.assign(query, { ...DEFAULTS, pageNum: 1 })
  loadList()
}

/** 点概览卡片：按卡片含义设置筛选；再点一次取消。 */
function toggleStat(key) {
  if (activeStat.value === key) {
    activeStat.value = ''
    query.status = ''
    query.onlyUndone = true
  } else {
    activeStat.value = key
    if (key === 'pending' || key === 'doing' || key === 'done') {
      query.status = key === 'pending' ? '0' : key === 'doing' ? '1' : '2'
      query.onlyUndone = false
    } else {
      // 今日到期 / 已逾期：看未完成的全部，按截止日期范围筛
      query.status = ''
      query.onlyUndone = true
      const now = new Date()
      const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
      if (key === 'dueToday') {
        dueRange.value = [today, today]
      } else {
        const past = new Date(now.getTime() - 365 * 86400000)
        dueRange.value = [`${past.getFullYear()}-${String(past.getMonth() + 1).padStart(2, '0')}-${String(past.getDate()).padStart(2, '0')}`, addDays(today, -1)]
      }
    }
  }
  handleSearch()
}

function addDays(date, days) {
  const d = new Date(`${date}T00:00:00`)
  d.setDate(d.getDate() + days)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/* ==================== 行内改状态 ==================== */
const statusLoadingId = ref('')

async function handleStatusChange(row, status) {
  statusLoadingId.value = row.orderId
  try {
    await changeWorkOrderStatus(row.orderId, status)
    ElMessage.success(t('page.ec.workorder.statusChanged'))
    await loadAll()
  } finally {
    statusLoadingId.value = ''
  }
}

/* ==================== 详情 ==================== */
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref({})

async function openDetail(row) {
  detail.value = { ...row }
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await getWorkOrder(row.orderId)
  } finally {
    detailLoading.value = false
  }
}

function dueText(row) {
  const info = dueInfo(row.dueDate, row.status)
  if (info.kind === 'overdue') return t('page.ec.workorder.overdue', { n: info.days })
  if (info.kind === 'today') return t('page.ec.workorder.dueToday')
  return ''
}

function openUrl(url) {
  window.open(url, '_blank', 'noopener')
}

/* ==================== 勾选与批量操作 ==================== */
const selectedRows = ref([])
const tableRef = ref(null)

function clearSelection() {
  tableRef.value && tableRef.value.clearSelection()
  selectedRows.value = []
}

const batchAssignVisible = ref(false)
const batchAssigneeId = ref('')
const batching = ref(false)

async function handleBatchAssign() {
  batching.value = true
  try {
    const count = await batchAssignWorkOrders(selectedRows.value.map((row) => row.orderId), batchAssigneeId.value)
    ElMessage.success(t('page.ec.workorder.batchAssignSuccess', { n: Number(count || 0) }))
    batchAssignVisible.value = false
    await loadAll()
  } finally {
    batching.value = false
  }
}

async function handleBatchStatus(status) {
  try {
    const count = await batchChangeWorkOrderStatus(selectedRows.value.map((row) => row.orderId), status)
    ElMessage.success(t('page.ec.workorder.batchStatusSuccess', { n: Number(count || 0) }))
    await loadAll()
  } catch (e) {
    // 已有错误提示
  }
}

async function handleBatchDelete() {
  try {
    await ElMessageBox.confirm(
      t('page.ec.workorder.deleteBatchConfirm', { n: selectedRows.value.length }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await batchDeleteWorkOrders(selectedRows.value.map((row) => row.orderId))
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadAll()
}

/* ==================== 导出 / 导入 ==================== */
const exporting = ref(false)
const importVisible = ref(false)

async function handleExport() {
  exporting.value = true
  try {
    await exportExcel('/admin/ec/workorder/export', filterParams(), t('page.ec.workorder.title'))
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
  productId: '',
  typeId: '',
  dueDate: '',
  priority: '2',
  status: '0',
  assigneeId: '',
  link: '',
  content: '',
  attachments: [],
  remark: ''
})
const form = reactive(emptyForm())

const rules = computed(() => ({
  shopId: [{ required: true, message: t('page.ec.workorder.shopRequired'), trigger: 'change' }],
  productId: [{ required: true, message: t('page.ec.workorder.productRequired'), trigger: 'change' }],
  typeId: [{ required: true, message: t('page.ec.workorder.typeRequired'), trigger: 'change' }]
}))

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = ''
  isEdit.value = false
}

/** 选了任务类型且截止日期为空时，按默认截止天数自动带出。 */
function handleTypeChange(typeId) {
  const type = taskTypes.value.find((item) => String(item.typeId) === String(typeId))
  if (type && type.defaultDueDays && !form.dueDate) {
    form.dueDate = addDays(today(), Number(type.defaultDueDays))
  }
}

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function applyDetail(detail) {
  Object.assign(form, {
    shopId: String(detail.shopId),
    productId: String(detail.productId),
    typeId: String(detail.typeId),
    dueDate: detail.dueDate || '',
    priority: detail.priority || '2',
    status: detail.status || '0',
    assigneeId: detail.assigneeId ? String(detail.assigneeId) : '',
    link: detail.link || '',
    content: detail.content || '',
    attachments: [...(detail.attachments || [])],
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
  editingId.value = row.orderId
  applyDetail(row)
  dialogVisible.value = true
  dialogLoading.value = true
  try {
    applyDetail(await getWorkOrder(row.orderId))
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
        productId: form.productId,
        typeId: form.typeId,
        dueDate: form.dueDate || null,
        priority: form.priority,
        status: form.status,
        assigneeId: form.assigneeId || null,
        link: form.link.trim() || null,
        content: form.content.trim() || null,
        attachments: form.attachments,
        remark: form.remark || null
      }
      if (!isEdit.value) {
        await addWorkOrder(payload)
        ElMessage.success(t('common.addSuccess'))
      } else {
        await updateWorkOrder(editingId.value, payload)
        ElMessage.success(t('common.saveSuccess'))
      }
      dialogVisible.value = false
      detailVisible.value = false
      await loadAll()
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
      t('page.ec.workorder.deleteConfirm', { name: `${row.shopName} · ${row.productName}` }),
      t('common.deleteTitle'),
      { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') }
    )
  } catch (e) {
    return
  }
  try {
    await deleteWorkOrder(row.orderId)
  } catch (e) {
    return // 已有错误提示
  }
  ElMessage.success(t('common.deleteSuccess'))
  await loadAll()
}

onMounted(async () => {
  await Promise.all([
    loadAll(),
    listShops({ pageNum: 1, pageSize: 100 }).then((data) => (shops.value = data.records || [])),
    // 筛选要能选到已停用的产品（历史工单还会用到），所以取全部产品而不是「只返回启用产品」的接口
    listProducts({ pageNum: 1, pageSize: 100 }).then((data) => (products.value = data.records || [])),
    taskTypeOptions().then((data) => (taskTypes.value = data || [])),
    userOptions().then((data) => (users.value = data || [])),
    listDictDataOptions('ec_order_status').then((data) => (statusOptions.value = data || [])),
    listDictDataOptions('ec_order_priority').then((data) => (priorityOptions.value = data || [])),
    listDictDataOptions('ec_platform').then((data) => (platformOptions.value = data || []))
  ])
})
</script>

<style scoped>
.stat-row {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
  margin-bottom: 12px;
}

.stat-card {
  padding: 14px 18px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  cursor: pointer;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.stat-card:hover,
.stat-card.active {
  border-color: var(--el-color-primary);
}

.stat-value {
  font-size: 24px;
  font-weight: 600;
  line-height: 1.2;
}

.stat-label {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.stat-value.overdue {
  color: var(--el-color-danger);
}

.stat-value.dueToday {
  color: var(--el-color-warning);
}

.clickable-rows :deep(.el-table__row) {
  cursor: pointer;
}

.product-name {
  margin-left: 6px;
}

.clamp-2 {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.due {
  font-weight: 600;
}

.due.overdue {
  color: var(--el-color-danger);
}

.due.today {
  color: var(--el-color-warning);
}

.due-text {
  font-size: 12px;
}

.due-text.danger {
  color: var(--el-color-danger);
}

.due-text.warning {
  color: var(--el-color-warning);
}

.form-tip,
.drawer-footer {
  color: var(--el-text-color-secondary);
}

.form-tip {
  margin: -6px 0 14px 100px;
  font-size: 12px;
}

.drawer-footer {
  margin-top: 20px;
  text-align: right;
}

.pre-wrap {
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
