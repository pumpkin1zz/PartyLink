<script setup lang="ts">
import { useData } from 'vitepress'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const DEFAULT_WIDTH = 272
const MIN_WIDTH = 180
const MAX_WIDTH = 420
const WIDTH_KEY = 'partylink-docs-sidebar-width'
const COLLAPSE_KEY = 'partylink-docs-sidebar-collapsed'

const { frontmatter, lang } = useData()

const hasSidebar = computed(
  () => frontmatter.value.layout !== 'home' && frontmatter.value.sidebar !== false
)
const isZh = computed(() => lang.value.toLowerCase().startsWith('zh'))
const toggleTitle = computed(() => {
  if (collapsed.value) return isZh.value ? '展开侧边栏' : 'Expand sidebar'
  return isZh.value ? '收起侧边栏' : 'Collapse sidebar'
})
const resizeTitle = computed(() =>
  isZh.value ? '拖动调整宽度（双击还原默认）' : 'Drag to resize (double-click to reset)'
)

const width = ref(DEFAULT_WIDTH)
const collapsed = ref(false)
const dragging = ref(false)

let startX = 0
let startWidth = DEFAULT_WIDTH

function applyDomState() {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  if (hasSidebar.value) {
    root.style.setProperty('--vp-sidebar-width', `${width.value}px`)
    root.classList.toggle('pl-sidebar-collapsed', collapsed.value)
  } else {
    root.classList.remove('pl-sidebar-collapsed')
  }
}

function toggleCollapsed() {
  collapsed.value = !collapsed.value
  try {
    localStorage.setItem(COLLAPSE_KEY, collapsed.value ? '1' : '0')
  } catch {}
  applyDomState()
}

function resetWidth() {
  width.value = DEFAULT_WIDTH
  try {
    localStorage.setItem(WIDTH_KEY, String(DEFAULT_WIDTH))
  } catch {}
  applyDomState()
}

function onPointerDown(e: PointerEvent) {
  if (e.button !== 0 || collapsed.value) return
  dragging.value = true
  startX = e.clientX
  startWidth = width.value
  document.documentElement.classList.add('pl-sidebar-resizing')
  window.addEventListener('pointermove', onPointerMove)
  window.addEventListener('pointerup', onPointerUp)
  window.addEventListener('pointercancel', onPointerUp)
  e.preventDefault()
}

function onPointerMove(e: PointerEvent) {
  if (!dragging.value) return
  const next = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, Math.round(startWidth + (e.clientX - startX))))
  width.value = next
  document.documentElement.style.setProperty('--vp-sidebar-width', `${next}px`)
}

function onPointerUp() {
  if (!dragging.value) return
  dragging.value = false
  document.documentElement.classList.remove('pl-sidebar-resizing')
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', onPointerUp)
  window.removeEventListener('pointercancel', onPointerUp)
  try {
    localStorage.setItem(WIDTH_KEY, String(width.value))
  } catch {}
}

onMounted(() => {
  try {
    const savedWidth = Number(localStorage.getItem(WIDTH_KEY))
    if (Number.isFinite(savedWidth) && savedWidth >= MIN_WIDTH && savedWidth <= MAX_WIDTH) {
      width.value = Math.round(savedWidth)
    }
    collapsed.value = localStorage.getItem(COLLAPSE_KEY) === '1'
  } catch {}
  applyDomState()
})

watch(hasSidebar, () => {
  applyDomState()
})

onBeforeUnmount(() => {
  onPointerUp()
  if (typeof document !== 'undefined') {
    document.documentElement.classList.remove('pl-sidebar-collapsed')
  }
})
</script>

<template>
  <template v-if="hasSidebar">
    <button
      type="button"
      class="pl-sidebar-toggle"
      :class="{ 'is-collapsed': collapsed }"
      :title="toggleTitle"
      :aria-label="toggleTitle"
      :aria-expanded="!collapsed"
      @click="toggleCollapsed"
    >
      <svg v-if="!collapsed" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <rect x="3" y="4" width="18" height="16" rx="2" />
        <line x1="9" y1="4" x2="9" y2="20" />
        <polyline points="15 9 12 12 15 15" />
      </svg>
      <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <rect x="3" y="4" width="18" height="16" rx="2" />
        <line x1="9" y1="4" x2="9" y2="20" />
        <polyline points="13 9 16 12 13 15" />
      </svg>
    </button>

    <div
      v-show="!collapsed"
      class="pl-sidebar-resizer"
      :class="{ 'is-dragging': dragging }"
      role="separator"
      aria-orientation="vertical"
      :title="resizeTitle"
      @pointerdown="onPointerDown"
      @dblclick="resetWidth"
    />
  </template>
</template>
