<script setup>
// ==========================================================================
// 地址表单对话框（dev-2 边界内本地共享组件：Checkout 新增地址 / Profile 地址 tab 复用）
// 字段与校验按阶段三契约 v1.0 §1.2/§1.3；API 调用由父组件负责，本组件只 emit submit。
// 不动 dev-3 components/** 边界（布局 §9.3 AddressPicker 的 dev-2 侧落地形态）。
// ==========================================================================
import { reactive, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  // null=新增；对象=编辑回显
  address: { type: Object, default: null },
  loading: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue', 'submit'])

const formRef = ref(null)
const form = reactive({
  receiverName: '',
  receiverPhone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: 0
})

// 契约校验：收货人 1~30；电话 ^1[3-9]\d{9}$；省市区各 1~30；详细 1~200
const rules = {
  receiverName: [
    { required: true, message: '请输入收货人', trigger: 'blur' },
    { max: 30, message: '收货人不超过 30 字', trigger: 'blur' }
  ],
  receiverPhone: [
    { required: true, message: '请输入收货电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  province: [
    { required: true, message: '请输入省份', trigger: 'blur' },
    { max: 30, message: '省份不超过 30 字', trigger: 'blur' }
  ],
  city: [
    { required: true, message: '请输入城市', trigger: 'blur' },
    { max: 30, message: '城市不超过 30 字', trigger: 'blur' }
  ],
  district: [
    { required: true, message: '请输入区/县', trigger: 'blur' },
    { max: 30, message: '区/县不超过 30 字', trigger: 'blur' }
  ],
  detail: [
    { required: true, message: '请输入详细地址', trigger: 'blur' },
    { max: 200, message: '详细地址不超过 200 字', trigger: 'blur' }
  ]
}

// 打开时回显/重置（编辑传 address 对象，新增清空）
watch(
  () => props.modelValue,
  (v) => {
    if (v) {
      const a = props.address
      Object.assign(form, {
        receiverName: a?.receiverName || '',
        receiverPhone: a?.receiverPhone || '',
        province: a?.province || '',
        city: a?.city || '',
        district: a?.district || '',
        detail: a?.detail || '',
        isDefault: a?.isDefault ?? 0
      })
      formRef.value?.clearValidate()
    }
  }
)

async function onSubmit() {
  if (!formRef.value || props.loading) return // loading 守卫：同步双击亦防重复
  try {
    await formRef.value.validate()
  } catch {
    return // 校验失败：内联红字
  }
  emit('submit', {
    ...form,
    receiverName: form.receiverName.trim(),
    province: form.province.trim(),
    city: form.city.trim(),
    district: form.district.trim(),
    detail: form.detail.trim()
  })
}

function close() {
  emit('update:modelValue', false)
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="address ? '编辑地址' : '新增地址'"
    width="480px"
    :close-on-click-modal="false"
    @update:model-value="close"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="onSubmit">
      <el-form-item label="收货人" prop="receiverName">
        <el-input v-model="form.receiverName" placeholder="收货人姓名" maxlength="30" />
      </el-form-item>
      <el-form-item label="收货电话" prop="receiverPhone">
        <el-input v-model="form.receiverPhone" placeholder="11 位手机号" maxlength="11" />
      </el-form-item>
      <!-- 省市区三列 -->
      <div class="region-row">
        <el-form-item label="省份" prop="province">
          <el-input v-model="form.province" placeholder="省" maxlength="30" />
        </el-form-item>
        <el-form-item label="城市" prop="city">
          <el-input v-model="form.city" placeholder="市" maxlength="30" />
        </el-form-item>
        <el-form-item label="区/县" prop="district">
          <el-input v-model="form.district" placeholder="区/县" maxlength="30" />
        </el-form-item>
      </div>
      <el-form-item label="详细地址" prop="detail">
        <el-input
          v-model="form.detail"
          type="textarea"
          :rows="2"
          placeholder="街道、楼牌号等"
          maxlength="200"
          show-word-limit
        />
      </el-form-item>
      <el-form-item>
        <el-checkbox v-model="form.isDefault" :true-value="1" :false-value="0">设为默认地址</el-checkbox>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="close">取 消</el-button>
      <el-button type="primary" :loading="loading" @click="onSubmit">保 存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
/* 省市区三列等宽 */
.region-row {
  display: flex;
  gap: var(--space-3);
}
.region-row .el-form-item {
  flex: 1;
  min-width: 0;
}
</style>