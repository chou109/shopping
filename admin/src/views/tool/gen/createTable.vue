<template>
  <el-dialog title="创建表" v-model="visible" width="800px" append-to-body align-center
    :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
    <el-alert type="warning" :closable="false" show-icon title="将直接在当前数据库建表，请逐条核对语句后再提交。" />
    <el-input v-model="content" type="textarea" :rows="10" :disabled="saving" spellcheck="false"
      aria-label="创建表语句" placeholder="请输入建表语句，支持多条" />
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!content.trim()" @click="handleCreateTable">确认创建</el-button>
      <el-button :disabled="saving" @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { createTable } from "@/api/tool/gen";
import { modal } from "@/plugins/index";

const emit = defineEmits(["ok"]);
const visible = ref(false);
const content = ref("");
const saving = ref(false);

async function handleCreateTable() {
  if (!content.value.trim() || saving.value) return;
  saving.value = true;
  try {
    const res = await createTable({ sql: content.value });
    modal.msgSuccess(res.msg);
    visible.value = false;
    emit("ok");
  } catch {
    // 请求层提示失败，保留本次草稿。
  } finally {
    saving.value = false;
  }
}

function show() {
  content.value = "";
  visible.value = true;
}
defineExpose({ show });
</script>

<style scoped>
.el-textarea { margin-top: 14px; }
.el-textarea :deep(textarea) { font-family: Consolas, monospace; line-height: 1.6; }
</style>
