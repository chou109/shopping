<template>
  <div class="icon-body">
    <el-input v-model="iconName" clearable placeholder="请输入图标名称" prefix-icon="Search" />
    <div class="icon-list">
      <button v-for="item in iconList" :key="item" type="button" :title="item"
        :aria-label="`选择图标：${item}`" @click="emit('selected', item)">
        <svg-icon :icon-class="item" />
        <span>{{ item }}</span>
      </button>
      <el-empty v-if="!iconList.length" description="没有匹配的图标" :image-size="48" />
    </div>
  </div>
</template>

<script setup>
import icons from './requireIcons'

const emit = defineEmits(['selected'])
const iconName = ref('')
const iconList = computed(() => {
  const query = iconName.value.trim().toLowerCase()
  return icons.filter(item => item.toLowerCase().includes(query))
})

defineExpose({ reset: () => { iconName.value = '' } })
</script>

<style scoped>
.icon-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(115px, 1fr));
  align-content: start;
  gap: 4px;
  margin-top: 8px;
  max-height: min(240px, 35dvh);
  overflow-y: auto;
  overscroll-behavior: contain;
}
.icon-list button {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  min-height: 40px;
  padding: 0 8px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: inherit;
  cursor: pointer;
}
.icon-list button:hover, .icon-list button:focus-visible {
  background: var(--shop-accent-soft);
  color: var(--shop-accent-strong);
}
.icon-list .svg-icon { flex-shrink: 0; font-size: 16px; }
.icon-list span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.icon-list .el-empty { grid-column: 1 / -1; padding-block: 8px; }
</style>
