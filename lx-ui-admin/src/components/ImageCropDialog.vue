<template>
  <el-dialog
    :model-value="modelValue"
    :title="t('crop.title')"
    width="760px"
    append-to-body
    destroy-on-close
    @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <div class="crop-toolbar">
      <el-radio-group v-if="!lockRatio" v-model="ratioKey" size="small" @change="applyRatio">
        <el-radio-button v-for="item in ratioOptions" :key="item.key" :value="item.key">
          {{ item.label }}
        </el-radio-button>
      </el-radio-group>
      <span class="crop-dims">
        {{ t('crop.original', { w: natural.w, h: natural.h }) }}
        <template v-if="ready"> · {{ t('crop.selection', { w: sel.w, h: sel.h }) }}</template>
      </span>
      <el-button size="small" link type="primary" :disabled="!ready" @click="resetRect">
        {{ t('crop.reset') }}
      </el-button>
    </div>

    <div v-loading="!ready" class="crop-stage-wrap">
      <div
        v-if="ready"
        ref="stageRef"
        class="crop-stage"
        :style="{ width: display.w + 'px', height: display.h + 'px' }"
        @mousedown.prevent="startNew"
      >
        <img :src="src" class="crop-img" alt="" draggable="false" @load="onImgLoad" />
        <div class="crop-box" :style="boxStyle" @mousedown.stop.prevent="startMove">
          <span class="crop-handle" @mousedown.stop.prevent="startResize" />
        </div>
      </div>
      <img v-else :src="src" class="crop-preload" alt="" @load="onImgLoad" />
    </div>

    <div class="form-tip crop-tip">{{ t('crop.tip') }}</div>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="loading" :disabled="!ready" @click="confirm">
        {{ t('crop.confirm') }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'

/**
 * 图片裁剪对话框。
 *
 * <p>只负责“选区域 + 换算成原图像素坐标”，真正的裁剪在后端做（生成一份新文件）。
 * 交互：在图上拖动重新框选；拖动选框移动；拖右下角手柄调整大小；可选固定比例。</p>
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  /** 原图地址（不带 size 参数，保证坐标与原图像素一致） */
  src: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  /** 打开时默认比例：free / 1:1 / 4:3 / 16:9 / 3:4 */
  initialRatio: { type: String, default: 'free' },
  /** 锁定比例：隐藏比例按钮，始终按 initialRatio 框选（头像传 1:1） */
  lockRatio: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue', 'confirm'])
const { t } = useI18n()

const MAX_W = 680
const MAX_H = 420
const MIN_SIZE = 16

const stageRef = ref(null)
const scale = ref(1)
const ready = ref(false)
const ratioKey = ref('free')
const natural = reactive({ w: 0, h: 0 })
const display = reactive({ w: 0, h: 0 })
const rect = reactive({ x: 0, y: 0, w: 0, h: 0 })

const ratioOptions = computed(() => [
  { key: 'free', label: t('crop.free'), value: null },
  { key: '1:1', label: '1:1', value: 1 },
  { key: '4:3', label: '4:3', value: 4 / 3 },
  { key: '16:9', label: '16:9', value: 16 / 9 },
  { key: '3:4', label: '3:4', value: 3 / 4 }
])
const currentRatio = computed(() => {
  const key = props.lockRatio ? props.initialRatio : ratioKey.value
  return ratioOptions.value.find((item) => item.key === key)?.value ?? null
})
const sel = computed(() => ({
  w: Math.max(1, Math.round(rect.w / scale.value)),
  h: Math.max(1, Math.round(rect.h / scale.value))
}))
const boxStyle = computed(() => ({
  left: rect.x + 'px',
  top: rect.y + 'px',
  width: rect.w + 'px',
  height: rect.h + 'px'
}))

function clamp(value, min, max) {
  return Math.min(Math.max(value, min), max)
}

// 每次打开都重新加载图片，重置选择
watch(
  () => props.modelValue,
  (visible) => {
    if (!visible) return
    ready.value = false
    natural.w = 0
    natural.h = 0
    ratioKey.value = props.initialRatio || 'free'
  }
)

function onImgLoad(event) {
  const img = event.target
  if (!img.naturalWidth || !img.naturalHeight) return
  natural.w = img.naturalWidth
  natural.h = img.naturalHeight
  scale.value = Math.min(MAX_W / natural.w, MAX_H / natural.h)
  display.w = Math.round(natural.w * scale.value)
  display.h = Math.round(natural.h * scale.value)
  ready.value = true
  resetRect()
}

function resetRect() {
  const ratio = currentRatio.value
  const maxW = display.w * 0.9
  const maxH = display.h * 0.9
  let w = maxW
  let h = maxH
  if (ratio) {
    if (w / h > ratio) w = h * ratio
    else h = w / ratio
  }
  rect.w = w
  rect.h = h
  rect.x = (display.w - w) / 2
  rect.y = (display.h - h) / 2
}

function applyRatio() {
  if (!ready.value) return
  const ratio = currentRatio.value
  if (!ratio) return
  const cx = rect.x + rect.w / 2
  const cy = rect.y + rect.h / 2
  let w = rect.w
  let h = w / ratio
  if (h > display.h) {
    h = display.h
    w = h * ratio
  }
  if (w > display.w) {
    w = display.w
    h = w / ratio
  }
  rect.w = Math.max(MIN_SIZE, w)
  rect.h = Math.max(MIN_SIZE, h)
  rect.x = clamp(cx - rect.w / 2, 0, display.w - rect.w)
  rect.y = clamp(cy - rect.h / 2, 0, display.h - rect.h)
}

/* ==================== 拖动 ==================== */

let drag = null

function stagePoint(event) {
  const bounds = stageRef.value.getBoundingClientRect()
  return {
    x: clamp(event.clientX - bounds.left, 0, display.w),
    y: clamp(event.clientY - bounds.top, 0, display.h)
  }
}

function bindDrag() {
  window.addEventListener('mousemove', onDragMove)
  window.addEventListener('mouseup', endDrag)
}

function unbindDrag() {
  window.removeEventListener('mousemove', onDragMove)
  window.removeEventListener('mouseup', endDrag)
}

function startNew(event) {
  if (!ready.value) return
  const p = stagePoint(event)
  drag = { type: 'new', ox: p.x, oy: p.y, clientX: event.clientX, clientY: event.clientY }
  bindDrag()
}

function startMove(event) {
  drag = { type: 'move', clientX: event.clientX, clientY: event.clientY, sx: rect.x, sy: rect.y }
  bindDrag()
}

function startResize(event) {
  drag = { type: 'resize', clientX: event.clientX, clientY: event.clientY }
  bindDrag()
}

function onDragMove(event) {
  if (!drag) return
  if (drag.type === 'move') {
    rect.x = clamp(drag.sx + event.clientX - drag.clientX, 0, display.w - rect.w)
    rect.y = clamp(drag.sy + event.clientY - drag.clientY, 0, display.h - rect.h)
    return
  }
  const p = stagePoint(event)
  const ratio = currentRatio.value
  if (drag.type === 'resize') {
    let w = clamp(p.x - rect.x, MIN_SIZE, display.w - rect.x)
    let h = clamp(p.y - rect.y, MIN_SIZE, display.h - rect.y)
    if (ratio) {
      w = Math.min(w, (display.h - rect.y) * ratio)
      h = w / ratio
    }
    rect.w = Math.max(MIN_SIZE, w)
    rect.h = Math.max(MIN_SIZE, h)
    return
  }
  // new：从起点拉出选区
  const anchorX = drag.ox
  const anchorY = drag.oy
  const dirX = p.x >= anchorX ? 1 : -1
  const dirY = p.y >= anchorY ? 1 : -1
  const roomX = dirX > 0 ? display.w - anchorX : anchorX
  const roomY = dirY > 0 ? display.h - anchorY : anchorY
  let w = Math.min(Math.max(Math.abs(p.x - anchorX), MIN_SIZE), roomX)
  let h = Math.min(Math.max(Math.abs(p.y - anchorY), MIN_SIZE), roomY)
  if (ratio) {
    w = Math.min(Math.max(w, h * ratio), roomX, roomY * ratio)
    h = w / ratio
  }
  rect.w = w
  rect.h = h
  rect.x = dirX > 0 ? anchorX : anchorX - w
  rect.y = dirY > 0 ? anchorY : anchorY - h
}

function endDrag() {
  drag = null
  unbindDrag()
}

onBeforeUnmount(unbindDrag)

function confirm() {
  const x = clamp(Math.round(rect.x / scale.value), 0, natural.w - 1)
  const y = clamp(Math.round(rect.y / scale.value), 0, natural.h - 1)
  const width = clamp(Math.round(rect.w / scale.value), 1, natural.w - x)
  const height = clamp(Math.round(rect.h / scale.value), 1, natural.h - y)
  emit('confirm', { x, y, width, height })
}
</script>

<style scoped>
.crop-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.crop-dims {
  font-size: 12px;
  color: var(--lx-text-secondary);
  flex: 1;
  min-width: 180px;
}

.crop-stage-wrap {
  min-height: 240px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--lx-fill-bg);
  border-radius: var(--lx-radius);
  padding: 12px;
  overflow: auto;
}

.crop-preload {
  max-width: 100%;
  max-height: 240px;
  opacity: 0;
  position: absolute;
  pointer-events: none;
}

.crop-stage {
  position: relative;
  user-select: none;
  cursor: crosshair;
  line-height: 0;
}

.crop-img {
  width: 100%;
  height: 100%;
  display: block;
  pointer-events: none;
}

.crop-box {
  position: absolute;
  border: 2px solid var(--el-color-primary);
  box-shadow: 0 0 0 9999px rgba(0, 0, 0, 0.45);
  cursor: move;
  box-sizing: border-box;
}

.crop-handle {
  position: absolute;
  right: -7px;
  bottom: -7px;
  width: 14px;
  height: 14px;
  background: var(--el-color-primary);
  border: 2px solid #fff;
  border-radius: 2px;
  cursor: nwse-resize;
}

.crop-tip {
  margin-top: 10px;
}
</style>
