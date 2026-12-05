<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatDotRound, Delete, Plus, Promotion } from '@element-plus/icons-vue'
import { aiApi } from '@/api'
import { formatDateTime } from '@/utils/date'
import type { ChatMessage, Conversation } from '@/types'

const conversations = ref<Conversation[]>([])
const activeId = ref('')
const messages = ref<ChatMessage[]>([])
const input = ref('')
const loading = ref(false)
const sending = ref(false)
const scroller = ref<HTMLElement | null>(null)
const aiError = ref('')

async function loadConversations() {
  try {
    const data = await aiApi.conversations(1, 50)
    conversations.value = data.records
    if (!activeId.value && data.records.length) {
      await selectConversation(data.records[0].conversationId)
    }
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function selectConversation(conversationId: string) {
  activeId.value = conversationId
  loading.value = true
  aiError.value = ''
  try {
    const detail = await aiApi.conversation(conversationId)
    messages.value = [...detail.messages].reverse()
    await scrollToBottom()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    loading.value = false
  }
}

async function createConversation() {
  try {
    const conversation = await aiApi.createConversation(
      `会话 ${new Date().toLocaleTimeString('zh-CN', { hour12: false })}`
    )
    conversations.value.unshift(conversation)
    activeId.value = conversation.conversationId
    messages.value = []
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function removeConversation(conversation: Conversation) {
  try {
    await ElMessageBox.confirm(`删除会话「${conversation.title}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await aiApi.removeConversation(conversation.conversationId)
    conversations.value = conversations.value.filter((i) => i.conversationId !== conversation.conversationId)
    if (activeId.value === conversation.conversationId) {
      activeId.value = ''
      messages.value = []
      if (conversations.value.length) {
        await selectConversation(conversations.value[0].conversationId)
      }
    }
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function send() {
  const content = input.value.trim()
  if (!content || sending.value) {
    return
  }
  if (!activeId.value) {
    await createConversation()
  }
  if (!activeId.value) {
    return
  }
  sending.value = true
  aiError.value = ''
  messages.value.push({ role: 'USER', content })
  input.value = ''
  await scrollToBottom()
  try {
    const answer = await aiApi.chat({ conversationId: activeId.value, content })
    messages.value.push({ role: 'ASSISTANT', content: answer.answer })
    await scrollToBottom()
  } catch (err) {
    aiError.value = (err as Error).message
    ElMessage.error(aiError.value)
  } finally {
    sending.value = false
  }
}

async function scrollToBottom() {
  await nextTick()
  if (scroller.value) {
    scroller.value.scrollTop = scroller.value.scrollHeight
  }
}

onMounted(loadConversations)
</script>

<template>
  <div class="chat">
    <el-card class="conv" shadow="never" body-style="padding: 0">
      <template #header>
        <div class="conv-head">
          <span>会话</span>
          <el-button type="primary" size="small" :icon="Plus" @click="createConversation">新建</el-button>
        </div>
      </template>
      <el-scrollbar height="calc(100vh - 190px)">
        <el-empty v-if="!conversations.length" description="暂无会话" :image-size="70" />
        <div
          v-for="item in conversations"
          :key="item.conversationId"
          class="conv-item"
          :class="{ active: item.conversationId === activeId }"
          @click="selectConversation(item.conversationId)"
        >
          <el-icon class="conv-icon"><ChatDotRound /></el-icon>
          <div class="conv-body">
            <div class="conv-title ellipsis">{{ item.title }}</div>
            <div class="conv-time muted">{{ formatDateTime(item.updatedAt) }}</div>
          </div>
          <el-button
            class="conv-del"
            link
            type="danger"
            :icon="Delete"
            size="small"
            @click.stop="removeConversation(item)"
          />
        </div>
      </el-scrollbar>
    </el-card>

    <el-card class="chat-main" shadow="never" body-style="padding: 0">
      <template #header>
        <div class="chat-head">
          <span>AI 助手</span>
          <span class="muted">基于统计事实回答，不会编造数据</span>
        </div>
      </template>

      <div ref="scroller" class="messages">
        <el-skeleton v-if="loading" :rows="5" animated style="padding: 16px" />
        <el-empty
          v-else-if="!messages.length"
          description="试试问：「我最近 7 天的访问趋势怎么样？」"
          :image-size="90"
        />
        <template v-else>
          <div v-for="(message, index) in messages" :key="index" class="bubble-row" :class="message.role.toLowerCase()">
            <div class="bubble">
              <div class="bubble-role">{{ message.role === 'USER' ? '我' : 'AI' }}</div>
              <div class="bubble-text">{{ message.content }}</div>
            </div>
          </div>
          <div v-if="sending" class="bubble-row assistant">
            <div class="bubble">
              <div class="bubble-role">AI</div>
              <div class="bubble-text muted">思考中…</div>
            </div>
          </div>
        </template>
      </div>

      <div class="composer">
        <el-alert v-if="aiError" :title="aiError" type="error" :closable="true" show-icon @close="aiError = ''" />
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          maxlength="4000"
          show-word-limit
          placeholder="输入问题，Ctrl/⌘ + Enter 发送"
          @keydown.ctrl.enter="send"
          @keydown.meta.enter="send"
        />
        <div class="composer-actions">
          <el-button type="primary" :icon="Promotion" :loading="sending" :disabled="!input.trim()" @click="send">
            发送
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.chat {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 16px;
}

.conv-head,
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 6px 8px;
  padding: 10px 12px;
  border-radius: 9px;
  cursor: pointer;
  border: 1px solid transparent;
}

.conv-item:hover {
  background: var(--el-fill-color-light);
}

.conv-item.active {
  background: var(--el-color-primary-light-9);
  border-color: var(--el-color-primary-light-7);
}

.conv-icon {
  color: var(--el-color-primary);
}

.conv-body {
  flex: 1;
  min-width: 0;
}

.conv-title {
  font-size: 13.5px;
}

.conv-time {
  font-size: 11.5px;
}

.conv-del {
  opacity: 0;
}

.conv-item:hover .conv-del {
  opacity: 1;
}

.chat-main {
  display: flex;
  flex-direction: column;
}

.messages {
  flex: 1;
  overflow: auto;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: calc(100vh - 320px);
  min-height: 320px;
}

.bubble-row {
  display: flex;
}

.bubble-row.user {
  justify-content: flex-end;
}

.bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--el-fill-color-light);
  white-space: pre-wrap;
  word-break: break-word;
}

.bubble-row.user .bubble {
  background: var(--el-color-primary);
  color: #fff;
}

.bubble-role {
  font-size: 11px;
  opacity: 0.7;
  margin-bottom: 3px;
}

.composer {
  border-top: 1px solid var(--el-border-color-lighter);
  padding: 12px 16px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.composer-actions {
  display: flex;
  justify-content: flex-end;
}
</style>
