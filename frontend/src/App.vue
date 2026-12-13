<script setup>
// 根组件仅承载路由出口；外壳由 FrontLayout / AdminLayout 提供
// O-01 方案 A：按需引入后无 app.use(ElementPlus)，中文 locale 由 el-config-provider 提供（组件自动按需注册）
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>

<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>