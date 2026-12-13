<template>
  <div class="app-container form-studio">
    <WorkspaceHeading title="表单设计" description="使用 VForm 3 编排字段、调整校验规则并生成前端表单。" />
    <section class="studio-intro">
      <div class="studio-guide">
        <span>VForm 3</span>
        <h2>从第一个字段开始</h2>
        <ol>
          <li>双击添加组件，也可以拖到画布。</li>
          <li>选中字段，设置标签、默认值和必填项。</li>
          <li>预览填写效果，导出 JSON 或组件代码。</li>
        </ol>
        <el-button type="primary" size="large" icon="EditPen" @click="dialogVisible = true">表单构建器</el-button>
      </div>
      <div class="studio-sketch" aria-hidden="true">
        <div class="sketch-tools">
          <el-icon><Edit /></el-icon><el-icon><Calendar /></el-icon>
          <el-icon><Switch /></el-icon><el-icon><List /></el-icon>
        </div>
        <div class="sketch-sheet">
          <b>商品信息</b>
          <span>商品名称</span>
          <i></i>
          <span>所属分类</span>
          <i><el-icon><ArrowDown /></el-icon></i>
          <span>立即展示 <em></em></span>
        </div>
      </div>
    </section>
    <el-dialog v-model="dialogVisible" class="designer-dialog" fullscreen append-to-body
      title="表单构建器" :show-close="false" @open="loadDesigner">
      <template #header>
        <div class="designer-tools">
          <strong>表单构建器</strong>
          <el-button icon="Close" @click="dialogVisible = false">返回</el-button>
        </div>
        <nav v-if="designerComponent && compact" aria-label="设计视图">
          <button v-for="tab in panes" :key="tab.id" type="button" :aria-pressed="pane === tab.id" @click="pane = tab.id">
            {{ tab.name }}
          </button>
        </nav>
      </template>
      <el-skeleton v-if="loadingDesigner" :rows="8" animated />
      <el-alert v-else-if="loadError" type="error" :title="loadError" :closable="false">
        <el-button link type="primary" @click="loadDesigner">重试</el-button>
      </el-alert>
      <div v-else-if="designerComponent" class="designer-host" :data-pane="compact ? pane : 'all'" @dblclick="afterPick">
        <component :is="designerComponent" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup name="Build">
import { getCurrentInstance, ref, shallowRef } from 'vue'
import { useMediaQuery } from '@vueuse/core'
import WorkspaceHeading from '@/components/WorkspaceHeading'

const compact = useMediaQuery('(max-width: 1120px)')
const panes = [{ id: 'widgets', name: '组件' }, { id: 'canvas', name: '画布' }, { id: 'settings', name: '属性' }]
const pane = ref('widgets')
const dialogVisible = ref(false)
const designerComponent = shallowRef(null)
const loadingDesigner = ref(false)
const loadError = ref('')
const app = getCurrentInstance().appContext.app

function afterPick(event) {
  if (compact.value && event.target.closest('.field-widget-item, .container-widget-item')) pane.value = 'canvas'
}

async function loadDesigner() {
  if (designerComponent.value || loadingDesigner.value) return
  loadingDesigner.value = true
  loadError.value = ''
  try {
    // 设计器运行时按名称查找 Element 组件，按需导入的组件只在各自模板内可见。
    const [{ default: VForm3 }, { default: ElementPlus }] = await Promise.all([
      import('vform3-builds'),
      import('element-plus'),
      import('element-plus/dist/index.css'),
      import('vform3-builds/dist/designer.style.css')
    ])
    app.use(ElementPlus)
    app.use(VForm3)
    designerComponent.value = VForm3.VFormDesigner
  } catch {
    loadError.value = '表单设计器加载失败，请重试。'
  } finally {
    loadingDesigner.value = false
  }
}
</script>

<style scoped>
.studio-intro {
  display: grid;
  grid-template-columns: 1fr 1fr;
  align-items: center;
  gap: 32px;
  padding: clamp(22px, 5vw, 70px);
  border-radius: 18px;
  background: linear-gradient(120deg, var(--shop-page) 30%, var(--shop-accent-soft));
  overflow: hidden;
}
.studio-guide > span { font-size: 13px; font-weight: 700; color: var(--shop-accent-strong); }
.studio-guide h2 { margin: 12px 0; color: var(--shop-ink); font-size: clamp(21px, 2.3vw, 32px); }
.studio-guide ol { padding-left: 1.2em; margin: 18px 0 26px; color: var(--shop-muted); font-size: 14px; line-height: 1.75; }
.studio-guide li + li { margin-top: 10px; }
.studio-sketch {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 12px;
  padding: 20px 0;
  background: radial-gradient(#9db5df 1px, transparent 1px) 0 0 / 18px 18px;
  animation: var(--shop-enter);
}
.sketch-tools, .sketch-sheet { display: grid; background: #fff; border-radius: 14px; box-shadow: var(--shop-shadow); }
.sketch-tools { gap: 20px; padding: 14px; color: var(--shop-accent-strong); font-size: 18px; }
.sketch-sheet { flex: 1; max-width: 306px; gap: 10px; padding: clamp(14px, 2vw, 28px); color: var(--shop-ink); }
.sketch-sheet b { margin-bottom: 8px; }
.sketch-sheet span { display: flex; justify-content: space-between; align-items: center; font-size: 13px; color: var(--shop-muted); }
.sketch-sheet > i { display: flex; align-items: center; justify-content: flex-end; padding: 8px; height: 32px; border-radius: 6px; border: 1px solid var(--shop-line); }
.sketch-sheet > i:first-of-type { border-color: var(--shop-accent-strong); box-shadow: 0 0 0 3px var(--shop-accent-soft); }
.sketch-sheet em { width: 34px; height: 18px; background: var(--shop-accent-strong); border-radius: 20px; padding: 3px; }
.sketch-sheet em::after { content: ''; display: block; width: 12px; height: 12px; margin-left: auto; background: white; border-radius: 50%; }
@media (max-width: 850px) {
  .studio-intro { grid-template-columns: 1fr; gap: 12px; }
}
</style>

<style>
html[data-workspace="admin"] .designer-dialog.el-dialog {
  width: 100%;
  max-width: none;
  height: 100dvh;
  max-height: none;
  margin: 0;
  padding: 0;
  border-radius: 0;
  gap: 0;
}
html[data-workspace="admin"] .designer-dialog > .el-dialog__header { padding: 10px 14px; border-bottom: 1px solid var(--shop-line); }
html[data-workspace="admin"] .designer-dialog > .el-dialog__body { padding: 0; flex: 1; overflow: hidden; }
.designer-tools { display: flex; align-items: center; justify-content: space-between; color: var(--shop-ink); font-size: 16px; }
.designer-dialog nav { display: flex; margin-top: 8px; border-radius: 10px; padding: 3px; background: var(--shop-page); }
.designer-dialog nav button { flex: 1; color: var(--shop-muted); border: 0; background: transparent; border-radius: 8px; min-height: 36px; cursor: pointer; }
.designer-dialog nav button[aria-pressed="true"] { color: var(--shop-accent-strong); background: white; font-weight: 600; box-shadow: 0 2px 4px #13274b10; }
.designer-host { height: 100%; }
.designer-host .main-container.full-height {
  margin-left: 0 !important;
  height: 100% !important;
  min-width: 0;
  overflow: hidden;
}
.designer-host .main-container > .el-container { height: 0 !important; flex: 1; min-height: 0; }
.designer-host .main-container > .el-container > .el-aside { height: 100%; padding: 0; margin: 0; background: #fff; }
.designer-host .main-container .center-layout-container { min-width: 0 !important; }
.designer-host .center-layout-container .toolbar-header { overflow: auto hidden; padding-inline: 8px; }
.designer-host .toolbar-header .toolbar-container {
  min-width: max-content;
  display: flex;
  justify-content: space-between;
  height: 42px;
  align-items: center;
  gap: 12px;
}
.designer-host .toolbar-container :is(.left-toolbar, .right-toolbar) { flex: none; position: static; margin: 0; }
.designer-host .toolbar-container .right-toolbar,
.designer-host .toolbar-container .right-toolbar-con {
  display: flex;
  align-items: center;
  width: max-content !important;
  min-width: 0 !important;
  max-width: none !important;
  flex-wrap: nowrap;
  white-space: nowrap;
  overflow: visible;
}
.designer-host .right-toolbar-con .el-button { margin-inline: 4px; min-height: 32px; }
.designer-host .side-scroll-bar { height: 100% !important; }
.designer-host .field-widget-item { touch-action: manipulation; }
.designer-host .field-wrapper:has(> .drag-handler) { padding-top: 24px; }
.el-modal-dialog .drag-dialog.small-padding-dialog .el-dialog__footer .dialog-footer { display: flex; flex-wrap: wrap; justify-content: center; gap: 6px; }
@media (max-width: 1120px) {
  .designer-host .main-header,
  .designer-host:not([data-pane="widgets"]) .main-container > .el-container > .side-panel,
  .designer-host:not([data-pane="canvas"]) .main-container > .el-container > .center-layout-container,
  .designer-host:not([data-pane="settings"]) .main-container > .el-container > .el-aside:last-child { display: none; }
  .designer-host .main-container > .el-container > .el-aside { width: 100% !important; min-width: 0; }
  .designer-host .main-container > .el-container > .center-layout-container { flex: 1; width: 100%; }
  .designer-host .center-layout-container .el-header.toolbar-header { height: 86px !important; flex-shrink: 0; }
  .designer-host .toolbar-header .toolbar-container { flex-direction: column-reverse; align-items: start; gap: 0; height: auto; }
  .designer-host .toolbar-container .left-toolbar { min-height: 40px; }
  .designer-host .toolbar-container .right-toolbar { min-height: 38px; }
  .designer-host .center-layout-container .form-widget-main { min-width: 0; overflow: auto; }
  .designer-host .main-container .el-container.panel-container { max-width: 100%; margin: auto; }
}
</style>
