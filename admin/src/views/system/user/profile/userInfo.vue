<template>
   <el-form ref="userRef" :model="user" :rules="rules" label-position="top" :disabled="saving" @submit.prevent="submit">
      <el-form-item label="用户昵称" prop="nickName">
         <el-input v-model.trim="user.nickName" maxlength="30" />
      </el-form-item>
      <el-form-item label="手机号码" prop="phonenumber">
         <el-input v-model.trim="user.phonenumber" inputmode="tel" maxlength="11" />
      </el-form-item>
      <el-form-item label="邮箱" prop="email">
         <el-input v-model.trim="user.email" inputmode="email" maxlength="50" />
      </el-form-item>
      <el-form-item label="性别">
         <el-radio-group v-model="user.sex">
            <el-radio value="0">男</el-radio>
            <el-radio value="1">女</el-radio>
         </el-radio-group>
      </el-form-item>
      <el-form-item>
      <el-button type="primary" native-type="submit" :loading="saving">保存</el-button>
      <el-button @click="close">关闭</el-button>
      </el-form-item>
   </el-form>
</template>

<script setup>
import { updateUserProfile } from "@/api/system/user";

const props = defineProps({ user: { type: Object, required: true } })
const emit = defineEmits(['saved'])
const { nickName, phonenumber, email, sex } = props.user
const user = reactive({ nickName, phonenumber, email, sex })
const { proxy } = getCurrentInstance();

const rules = ref({
  nickName: [{ required: true, message: "用户昵称不能为空", trigger: "blur" }],
  email: [{ required: true, message: "邮箱地址不能为空", trigger: "blur" }, { type: "email", message: "请输入正确的邮箱地址", trigger: ["blur", "change"] }],
  phonenumber: [{ required: true, message: "手机号码不能为空", trigger: "blur" }, { pattern: /^1[3-9]\d{9}$/, message: "请输入正确的手机号码", trigger: "blur" }],
});

/** 提交按钮 */
const saving = ref(false)
async function submit() {
  if (saving.value) return
  saving.value = true
  try {
    if (!await proxy.$refs.userRef.validate().catch(() => false)) return
    await updateUserProfile(user)
    emit('saved', { ...user })
    proxy.$modal.msgSuccess('修改成功')
  } catch {
    // 服务端未确认保存时保持表单内容。
  } finally {
    saving.value = false
  }
}
/** 关闭按钮 */
function close() {
  proxy.$tab.closePage();
};
</script>
