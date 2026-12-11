<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCaptcha } from '../api'
import { useUserStore } from '../stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const captchaImage = ref('')
const captchaLoading = ref(false)

// captchaId 随表单一起提交；captchaCode 由用户填写
const form = reactive({ username: '', password: '', captchaId: '', captchaCode: '' })

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

/** 拉取新验证码；点击图片也可调用 */
async function refreshCaptcha() {
  captchaLoading.value = true
  try {
    const data = await getCaptcha()
    form.captchaId = data.captchaId
    form.captchaCode = ''
    captchaImage.value = data.image
  } catch {
    // 失败时清空图片，用户可再次点击重试
    captchaImage.value = ''
  } finally {
    captchaLoading.value = false
  }
}

onMounted(refreshCaptcha)

async function handleSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await userStore.login({ ...form })
    ElMessage.success('登录成功')
    // 登录前访问受限页面时，回到原页面；否则回首页
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.push(redirect)
  } catch {
    // 验证码是一次性的：无论失败原因是密码错还是验证码错，都必须换一张，
    // 否则下一次提交必定因「验证码已消费」而继续失败
    refreshCaptcha()
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page login-page">
    <el-card class="login-card">
      <h2 class="page-title">登录</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="72px" @submit.prevent>
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
        </el-form-item>
        <el-form-item label="验证码" prop="captchaCode">
          <div class="captcha-row">
            <el-input
              v-model="form.captchaCode"
              placeholder="右侧字符"
              maxlength="4"
              clearable
              @keyup.enter="handleSubmit"
            />
            <img
              v-if="captchaImage"
              :src="captchaImage"
              class="captcha-img"
              alt="验证码"
              title="看不清？点击换一张"
              @click="refreshCaptcha"
            />
            <el-button v-else link type="primary" :loading="captchaLoading" @click="refreshCaptcha">
              获取验证码
            </el-button>
          </div>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="handleSubmit">登录</el-button>
          <el-button link type="primary" @click="router.push('/register')">没有账号？去注册</el-button>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon>
        演示账号：admin / admin123（管理员），user001 / 123456（普通用户）
      </el-alert>
    </el-card>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  justify-content: center;
  padding-top: 60px;
}

.login-card {
  width: 440px;
}

.captcha-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.captcha-img {
  width: 120px;
  height: 40px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  cursor: pointer;
  flex: none;
}
</style>
