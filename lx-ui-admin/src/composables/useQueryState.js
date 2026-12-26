import { reactive, watch } from 'vue'

const PREFIX = 'query:'

function read(key) {
  try {
    const raw = sessionStorage.getItem(PREFIX + key)
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}

/**
 * 列表页的查询条件记忆：刷新或从别的页面回来后，筛选条件和每页条数保持不变。
 *
 * <p>存在 sessionStorage：关掉标签页就清空，不会把旧条件一直带着。</p>
 *
 * @param {string} key 页面唯一的键，例如 'ec:shop'
 * @param {object} defaults 默认查询条件（含 pageNum / pageSize）
 */
export function useQueryState(key, defaults) {
  const saved = read(key)
  const query = reactive({ ...defaults, ...(saved && typeof saved === 'object' ? saved : {}) })
  watch(
    query,
    (value) => {
      try {
        sessionStorage.setItem(PREFIX + key, JSON.stringify(value))
      } catch (e) {
        // 存储不可用时只是不记忆，不影响使用
      }
    },
    { deep: true }
  )
  return query
}
