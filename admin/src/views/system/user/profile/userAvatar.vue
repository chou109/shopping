<template>
  <div class="user-info-head">
    <button type="button" class="avatar-edit-button" aria-label="修改头像" @click="open = true">
      <img :src="userStore.avatar" alt="当前头像" />
      <span>修改头像</span>
    </button>
    <el-dialog title="修改头像" v-model="open" width="690px" align-center append-to-body destroy-on-close
      :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving" @opened="visible = true" @closed="reset">
      <div class="crop-layout">
        <div class="crop-board">
          <VueCropper v-if="visible" ref="cropper" :img="image" :info="true" auto-crop :auto-crop-width="200"
            :auto-crop-height="200" fixed-box output-type="png" @real-time="data => preview = data" />
        </div>
        <div class="crop-preview">
          <div v-if="preview.url" :style="preview.div">
            <img :src="preview.url" :style="preview.img" alt="裁剪后的头像预览" />
          </div>
        </div>
      </div>
      <div class="crop-tools">
        <label class="choose-image">选择图片<input type="file" accept="image/*" aria-label="选择头像图片" @change="selectFile" /></label>
        <el-button icon="Plus" aria-label="放大头像" @click="cropper?.changeScale(1)" />
        <el-button icon="Minus" aria-label="缩小头像" @click="cropper?.changeScale(-1)" />
        <el-button icon="RefreshLeft" aria-label="向左旋转头像" @click="cropper?.rotateLeft()" />
        <el-button icon="RefreshRight" aria-label="向右旋转头像" @click="cropper?.rotateRight()" />
      </div>
      <template #footer>
        <el-button :disabled="saving" @click="open = false">取消</el-button>
        <el-button type="primary" :disabled="!visible || !preview.url" :loading="saving" @click="uploadImg">保存头像</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import 'vue-cropper/dist/index.css'
import { VueCropper } from 'vue-cropper'
import { uploadAvatar } from '@/api/system/user'
import useUserStore from '@/store/modules/user'

const userStore = useUserStore()
const { proxy } = getCurrentInstance()
const open = ref(false)
const visible = ref(false)
const saving = ref(false)
const cropper = ref()
const image = ref(userStore.avatar)
const preview = ref({})

function reset() {
  visible.value = false
  preview.value = {}
  image.value = userStore.avatar
}

function selectFile(event) {
  const file = event.target.files[0]
  if (!file) return
  event.target.value = ''
  if (!file.type.startsWith('image/')) return proxy.$modal.msgError('请选择图片文件')
  const reader = new FileReader()
  reader.onload = () => {
    if (!open.value) return
    preview.value = {}
    image.value = reader.result
  }
  reader.readAsDataURL(file)
}

function uploadImg() {
  if (saving.value || !cropper.value) return
  saving.value = true
  cropper.value.getCropBlob(async blob => {
    try {
      if (!blob) return proxy.$modal.msgError('头像裁剪失败，请重新选择图片')
      const body = new FormData()
      body.append('avatarfile', blob, 'avatar.png')
      const response = await uploadAvatar(body)
      userStore.avatar = import.meta.env.VITE_APP_BASE_API + response.imgUrl
      open.value = false
      proxy.$modal.msgSuccess('头像已更新')
    } catch {
      // 上传失败后保留裁剪位置。
    } finally {
      saving.value = false
    }
  })
}
</script>

<style scoped>
.user-info-head { flex: none; }
.avatar-edit-button { display: grid; gap: 6px; padding: 0; border: none; background: transparent; cursor: pointer; color: var(--shop-accent-strong); font-size: 13px; }
.avatar-edit-button img { width: 78px; height: 78px; border-radius: 50%; object-fit: cover; border: 3px solid white; box-shadow: var(--shop-shadow); }
.crop-layout { display: grid; grid-template-columns: 1fr 210px; gap: 12px; align-items: center; }
.crop-board { height: min(340px, 48dvh); overflow: hidden; border-radius: 12px; }
.crop-preview { display: grid; place-content: center; width: 200px; height: 200px; border-radius: 50%; overflow: hidden; background: var(--shop-page); }
.crop-preview img { max-width: none; }
.crop-tools { display: flex; flex-wrap: wrap; align-items: center; justify-content: center; gap: 8px; margin: 14px 0 4px; }
.crop-tools .el-button { margin: 0; padding: 10px; min-height: 38px; }
.choose-image { display: grid; place-items: center; min-height: 38px; position: relative; overflow: hidden; background: var(--shop-accent-soft); color: var(--shop-accent-strong); padding: 6px 12px; border-radius: 9px; }
.choose-image:focus-within { outline: 2px solid var(--shop-accent); }
.choose-image input { position: absolute; inset: 0; width: 100%; opacity: 0; cursor: pointer; }
@media (max-width: 650px) {
  .crop-layout { grid-template-columns: 1fr; gap: 0; }
  .crop-preview { justify-self: center; transform: scale(.48); margin: -44px auto; }
  .crop-tools { gap: 5px; }
}
</style>
