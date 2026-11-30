<template>
  <el-dialog :model-value="visible" title="扫码支付" width="420px"
             @update:model-value="$emit('update:visible', $event)">
    <div class="pay">
      <p class="line">应付金额 <b class="amount">¥{{ Number(amount || 0).toFixed(2) }}</b></p>
      <el-tabs v-model="method">
        <el-tab-pane label="微信支付" name="3" />
        <el-tab-pane label="支付宝" name="4" />
      </el-tabs>
      <img v-if="qr" :src="qr" class="qr" alt="支付二维码" />
      <p class="muted">请使用{{ method === '3' ? '微信' : '支付宝' }}扫描二维码完成支付</p>
      <el-button type="success" :loading="paying" @click="doPay">模拟扫码支付</el-button>
      <p class="muted small">演示环境：仅登记支付流水，不发生真实扣款</p>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import QRCode from 'qrcode'
import { myBillApi } from '../api'

const props = defineProps({
  visible: Boolean,
  billId: [Number, String],
  amount: [Number, String]
})
const emit = defineEmits(['update:visible', 'paid'])

const method = ref('3')
const qr = ref('')
const paying = ref(false)

watch(() => props.visible, async (open) => {
  if (!open) return
  paying.value = false
  const text = `demo://pay/${props.billId}?amount=${props.amount}&method=${method.value}`
  qr.value = await QRCode.toDataURL(text, { width: 220, margin: 1 })
})

async function doPay() {
  paying.value = true
  try {
    await myBillApi.pay(props.billId, Number(method.value))
    ElMessage.success('支付成功')
    emit('paid')
    emit('update:visible', false)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    paying.value = false
  }
}
</script>

<style scoped>
.pay { text-align: center; }
.line { font-size: 15px; }
.amount { color: #f56c6c; font-size: 22px; }
.qr { width: 220px; height: 220px; border: 1px solid #ebeef5; border-radius: 8px; margin: 10px auto; display: block; }
.small { font-size: 12px; }
</style>
