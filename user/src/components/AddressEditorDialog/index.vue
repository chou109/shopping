<template>
  <el-dialog :title="isEditAddress ? '编辑地址' : '新增地址'" v-model="addressDialogVisible" class="shop-workflow-dialog"
    width="min(600px, calc(100vw - 24px))" align-center append-to-body
    :close-on-click-modal="!addressLoading" :close-on-press-escape="!addressLoading"
    :show-close="!addressLoading" @close="handleAddressDialogClose">
    <el-form class="address-form" ref="addressFormRef" :model="addressForm" :rules="addressRules" label-position="top" :disabled="addressLoading">
      <h3>收件信息</h3>
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12">
          <el-form-item label="收货人" prop="receiveName">
            <el-input v-model="addressForm.receiveName" placeholder="请输入收货人姓名" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="手机号" prop="receivePhone">
            <el-input v-model="addressForm.receivePhone" placeholder="请输入手机号码" maxlength="11" inputmode="tel" />
          </el-form-item>
        </el-col>
      </el-row>

      <h3>配送地址</h3>
      <el-row :gutter="16">
        <el-col :xs="24" :sm="isMunicipality(addressForm.provinceCode) ? 12 : 8">
          <el-form-item label="省级" prop="provinceCode">
            <el-select v-model="addressForm.provinceCode" placeholder="请选择省级" filterable clearable
              :loading="provinceLoading" @change="handleProvinceChange">
              <el-option v-for="province in provinces" :key="province.code" :label="province.name"
                :value="province.code" />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col v-if="!isMunicipality(addressForm.provinceCode)" :xs="24" :sm="8">
          <el-form-item label="地级" prop="cityCode">
            <el-select v-model="addressForm.cityCode" placeholder="请选择地级" filterable clearable :loading="cityLoading"
              :disabled="!addressForm.provinceCode" @change="handleCityChange">
              <el-option v-for="city in cities" :key="city.code" :label="city.name" :value="city.code" />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :xs="24" :sm="isMunicipality(addressForm.provinceCode) ? 12 : 8">
          <el-form-item label="县级" prop="areaCode">
            <el-select v-model="addressForm.areaCode" placeholder="请选择县级" filterable clearable :loading="areaLoading"
              :disabled="!addressForm.provinceCode || (!isMunicipality(addressForm.provinceCode) && !addressForm.cityCode)"
              @change="handleAreaChange">
              <el-option v-for="area in areas" :key="area.code" :label="area.name" :value="area.code" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-alert v-if="regionLoadError" :title="regionLoadError" type="error" :closable="false" show-icon>
        <el-button link type="primary" :disabled="provinceLoading || cityLoading || areaLoading"
          @click="retryRegionLoad">重试加载地区</el-button>
      </el-alert>

      <el-form-item label="详细地址" prop="street">
        <el-input v-model="addressForm.street" type="textarea" :rows="3" placeholder="请输入详细地址（街道、门牌号等）"
          maxlength="100" show-word-limit />
      </el-form-item>

      <el-row :gutter="16">
        <el-col :xs="24" :sm="12">
          <el-form-item label="地址标签">
            <el-select v-model="addressForm.addressLabel" placeholder="请选择标签">
              <el-option v-for="option in addressLabelOptions" :key="option.value" :label="option.label"
                :value="option.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="邮编">
            <el-input v-model="addressForm.postalCode" placeholder="请输入邮编" maxlength="6" inputmode="numeric" />
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item class="default-choice">
        <el-checkbox v-model="addressForm.defaultFlag" :true-value="1" :false-value="0">
          设为默认收货地址
        </el-checkbox>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :disabled="addressLoading" @click="addressDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="handleAddressSubmit" :loading="addressLoading"
        :disabled="addressLoading || isLoadingEditData || cityLoading || areaLoading">
        {{ isEditAddress ? '更新' : '添加' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { useAddressEditor } from '@/composables/useProfileAddresses.mjs'
import { isMunicipality } from '@/utils/profile.mjs'

const emit = defineEmits(['saved'])
const {
  addressDialogVisible,
  addressLoading,
  isEditAddress,
  isLoadingEditData,
  addressForm,
  addressRules,
  addressLabelOptions,
  addressFormRef,
  provinceLoading,
  cityLoading,
  areaLoading,
  regionLoadError,
  provinces,
  cities,
  areas,
  openAddAddressDialog,
  openEditAddressDialog,
  handleProvinceChange,
  handleCityChange,
  handleAreaChange,
  retryRegionLoad,
  handleAddressSubmit,
  handleAddressDialogClose
} = useAddressEditor(addressId => emit('saved', addressId))

defineExpose({ openAddAddressDialog, openEditAddressDialog })
</script>

<style scoped>
.address-form h3 { font-size: 15px; margin: 0 0 12px; color: var(--shop-ink); }
.address-form h3:not(:first-child) { padding-top: 12px; border-top: 1px solid var(--shop-line); }
.address-form :deep(.el-select__wrapper), .address-form :deep(.el-input__wrapper) { min-height: 38px; }
.address-form :deep(.el-form-item__label) { margin-bottom: 5px; }
.default-choice { margin-bottom: 0; }
</style>
