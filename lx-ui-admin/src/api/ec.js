import http from './request'

/**
 * 电商管理接口，对应后端 /api/admin/ec。
 *
 * <p>分页统一传 pageNum / pageSize；列表返回 { total, pageNum, pageSize, records }。</p>
 */
const base = '/admin/ec'

/* ==================== 店铺 ==================== */
export function listShops(params) {
  return http.get(`${base}/shop/list`, { params })
}
export function shopOptions() {
  return http.get(`${base}/shop/options`)
}
export function getShop(shopId) {
  return http.get(`${base}/shop/${shopId}`)
}
export function addShop(data) {
  return http.post(`${base}/shop`, data)
}
export function updateShop(shopId, data) {
  return http.put(`${base}/shop/${shopId}`, data)
}
export function deleteShop(shopId) {
  return http.delete(`${base}/shop/${shopId}`)
}
export function changeShopStatus(shopId, status) {
  return http.put(`${base}/shop/${shopId}/status`, null, { params: { status } })
}

/* ==================== 公司 ==================== */
export function listCompanies(params) {
  return http.get(`${base}/company/list`, { params })
}
export function companyOptions(includeDisabled) {
  return http.get(`${base}/company/options`, { params: { includeDisabled: includeDisabled || undefined } })
}
export function getCompany(companyId) {
  return http.get(`${base}/company/${companyId}`)
}
export function addCompany(data) {
  return http.post(`${base}/company`, data)
}
export function updateCompany(companyId, data) {
  return http.put(`${base}/company/${companyId}`, data)
}
export function deleteCompany(companyId) {
  return http.delete(`${base}/company/${companyId}`)
}
export function changeCompanyStatus(companyId, status) {
  return http.put(`${base}/company/${companyId}/status`, null, { params: { status } })
}

/* ==================== 个人 / 个体户 ==================== */
export function listPersonals(params) {
  return http.get(`${base}/personal/list`, { params })
}
export function personalOptions(subjectType, includeDisabled) {
  return http.get(`${base}/personal/options`, {
    params: { subjectType: subjectType || undefined, includeDisabled: includeDisabled || undefined }
  })
}
export function getPersonal(personalId) {
  return http.get(`${base}/personal/${personalId}`)
}
export function addPersonal(data) {
  return http.post(`${base}/personal`, data)
}
export function updatePersonal(personalId, data) {
  return http.put(`${base}/personal/${personalId}`, data)
}
export function deletePersonal(personalId) {
  return http.delete(`${base}/personal/${personalId}`)
}
export function changePersonalStatus(personalId, status) {
  return http.put(`${base}/personal/${personalId}/status`, null, { params: { status } })
}

/* ==================== 任务类型 ==================== */
export function listTaskTypes(params) {
  return http.get(`${base}/tasktype/list`, { params })
}
export function taskTypeOptions() {
  return http.get(`${base}/tasktype/options`)
}
export function getTaskType(typeId) {
  return http.get(`${base}/tasktype/${typeId}`)
}
export function addTaskType(data) {
  return http.post(`${base}/tasktype`, data)
}
export function updateTaskType(typeId, data) {
  return http.put(`${base}/tasktype/${typeId}`, data)
}
export function deleteTaskType(typeId) {
  return http.delete(`${base}/tasktype/${typeId}`)
}
export function changeTaskTypeStatus(typeId, status) {
  return http.put(`${base}/tasktype/${typeId}/status`, null, { params: { status } })
}

/* ==================== 产品 ==================== */
export function listProducts(params) {
  return http.get(`${base}/product/list`, { params })
}
export function productOptions() {
  return http.get(`${base}/product/options`)
}
export function getProduct(productId) {
  return http.get(`${base}/product/${productId}`)
}
export function addProduct(data) {
  return http.post(`${base}/product`, data)
}
export function updateProduct(productId, data) {
  return http.put(`${base}/product/${productId}`, data)
}
export function deleteProduct(productId) {
  return http.delete(`${base}/product/${productId}`)
}
export function changeProductStatus(productId, status) {
  return http.put(`${base}/product/${productId}/status`, null, { params: { status } })
}

/* ==================== 销售信息 ==================== */
export function listSales(params) {
  return http.get(`${base}/sales/list`, { params })
}
/** 新增销售信息时可选的产品：启用且还没有销售信息。 */
export function salesAvailableProducts(currentId) {
  return http.get(`${base}/sales/available-products`, { params: { currentId: currentId || undefined } })
}
/** 按产品查询；没有销售信息时返回 null。 */
export function getSalesByProduct(productId) {
  return http.get(`${base}/sales/by-product`, { params: { productId } })
}
export function getSales(salesId) {
  return http.get(`${base}/sales/${salesId}`)
}
export function addSales(data) {
  return http.post(`${base}/sales`, data)
}
export function updateSales(salesId, data) {
  return http.put(`${base}/sales/${salesId}`, data)
}
export function deleteSales(salesId) {
  return http.delete(`${base}/sales/${salesId}`)
}

/* ==================== 客户 ==================== */
export function listCustomers(params) {
  return http.get(`${base}/customer/list`, { params })
}
export function getCustomer(customerId) {
  return http.get(`${base}/customer/${customerId}`)
}
export function addCustomer(data) {
  return http.post(`${base}/customer`, data)
}
export function updateCustomer(customerId, data) {
  return http.put(`${base}/customer/${customerId}`, data)
}
export function deleteCustomer(customerId) {
  return http.delete(`${base}/customer/${customerId}`)
}

/* ==================== 工单 ==================== */
export function listWorkOrders(params) {
  return http.get(`${base}/workorder/list`, { params })
}
export function workOrderOverview() {
  return http.get(`${base}/workorder/overview`)
}
export function getWorkOrder(orderId) {
  return http.get(`${base}/workorder/${orderId}`)
}
export function addWorkOrder(data) {
  return http.post(`${base}/workorder`, data)
}
export function updateWorkOrder(orderId, data) {
  return http.put(`${base}/workorder/${orderId}`, data)
}
export function deleteWorkOrder(orderId) {
  return http.delete(`${base}/workorder/${orderId}`)
}
export function changeWorkOrderStatus(orderId, status) {
  return http.put(`${base}/workorder/${orderId}/status`, null, { params: { status } })
}
export function batchChangeWorkOrderStatus(ids, status) {
  return http.put(`${base}/workorder/batch/status`, null, { params: { ids: ids.join(','), status } })
}
export function batchAssignWorkOrders(ids, assigneeId) {
  return http.put(`${base}/workorder/batch/assign`, null, {
    params: { ids: ids.join(','), assigneeId: assigneeId || undefined }
  })
}
export function batchDeleteWorkOrders(ids) {
  return http.delete(`${base}/workorder/batch`, { params: { ids: ids.join(',') } })
}

/* ==================== 公共 ==================== */
/** 责任人候选：所有启用的后台用户，[{ id, label, sub }]。 */
export function userOptions() {
  return http.get(`${base}/common/users`)
}

/* ==================== Excel ==================== */
/** 后端出错时返回的是 JSON，这里读出来交给调用方提示，避免存成损坏的文件。 */
async function ensureFile(blob) {
  if (blob && blob.type && blob.type.includes('json')) {
    let message = '导出失败'
    try {
      const body = JSON.parse(await blob.text())
      message = body.msg || message
    } catch (e) {
      // 保留下面的默认提示
    }
    throw new Error(message)
  }
  return blob
}

function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

function today() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}`
}

/** 导出当前筛选条件下的全部数据。 */
export async function exportExcel(path, params, name) {
  const blob = await ensureFile(
    await http.get(path, { params, responseType: 'blob', timeout: 120000 })
  )
  saveBlob(blob, `${name}_${today()}.xlsx`)
}

/** 下载导入模板（带一行示例）。 */
export async function exportTemplate(path, name) {
  const blob = await ensureFile(await http.get(path, { responseType: 'blob', timeout: 60000 }))
  saveBlob(blob, `${name}导入模板.xlsx`)
}

/** 导入：后端先整批校验，返回 { total, success, errors }。 */
export function importExcel(path, file) {
  const form = new FormData()
  form.append('file', file)
  return http.post(path, form, { timeout: 120000 })
}
