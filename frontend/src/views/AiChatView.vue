<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { aiApi } from '@/api'
import { formatDateTime } from '@/utils/date'
import type { ChatMessage, Conversation } from '@/types'

const conversations = ref<Conversation[]>([])
const activeId = ref('')
const messages = ref<ChatMessage[]>([])
const input = ref('')
const loading = ref(false)
const sending = ref(false)
const error = ref('')
const scroller = ref<HTMLElement | null>(null)

async function loadConversations() {
  try {
    const data = await aiApi.conversations(1, 50)
    conversations.value = data.records
    if (!activeId.value && data.records.length) {
      await selectConversation(data.records[0].conversationId)
    }
  } catch (err) {
    error.value = (err as Error).message
  }
}

async function selectConversation(conversationId: string) {
  activeId.value = conversationId
  loading.value = true
  error.value = ''
  try {
    const detail = await aiApi.conversation(conversationId)
    messages.value = [...detail.messages].reverse()
    await scrollToBottom()
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    loading.value = false
  }
}

async function createConversation() {
  try {
    const conversation = await aiApi.createConversation(`会话 ${new Date().toLocaleTimeString('zh-CN', { hour12: false })}`)
    conversations.value.unshift(conversation)
    activeId.value = conversation.conversationId
    messages.value = []
  } catch (err) {
    error.value = (err as Error).message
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
  error.value = ''
  messages.value.push({ role: 'USER', content })
  input.value = ''
  await scrollToBottom()
  try {
    const answer = await aiApi.chat({ conversationId: activeId.value, content })
    messages.value.push({ role: 'ASSISTANT', content: answer.answer })
    await scrollToBottom()
    await loadConversations()
    await selectConversation(activeId.value)
  } catch (err) {
    const message = (err as Error).message
    error.value = `${message}（如未配置 AI_API_KEY，模型调用会返回 503）`
  } finally {
    sending.value = false
  }
}

async function removeConversation(conversation: Conversation, event: Event) {
  event.stopPropagation()
  if (!confirm(`删除会话「${conversation.title}」？`)) {
    return
  }
  try {
    await aiApi.removeConversation(conversation.conversationId)
    conversations.value = conversations.value.filter((item) => item.conversationId !== conversation.conversationId)
    if (activeId.value === conversation.conversationId) {
      activeId.value = ''
      messages.value = []
      if (conversations.value.length) {
        await selectConversation(conversations.value[0].conversationId)
      }
    }
  } catch (err) {
    error.value = (err as Error).message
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
  <section class="chat-layout">
    <aside class="card conv-list">
      <div class="card-title">
        <h2>会话</h2>
        <button class="btn btn-sm" type="button" @click="createConversation">新建</button>
      </div>
      <div class="conv-scroll">
        <div v-if="!conversations.length" class="empty">暂无会话</div>
        <button
          v-for="item in conversations"
          :key="item.conversationId"
          class="conv-item"
          :class="{ active: item.conversationId === activeId }"
          type="button"
          @click="selectConversation(item.conversationId)"
        >
          <span class="conv-title">{{ item.title }}</span>
          <span class="muted conv-time">{{ formatDateTime(item.updatedAt) }}</span>
          <span class="conv-del" @click="removeConversation(item, $event)">×</span>
        </button>
      </div>
    </aside>

    <div class="card chat-main">
      <div class="card-title">
        <h2>AI 助手</h2>
        <span class="muted">基于统计事实回答，不会编造数据</span>
      </div>

      <div ref="scroller" class="messages">
        <div v-if="loading" class="empty">加载中…</div>
        <div v-else-if="!messages.length" class="empty">
          试试问：「我最近 7 天的访问趋势怎么样？」或「帮我写一条推广短链接的标题」
        </div>
        <div v-for="(message, index) in messages" :key="index" class="bubble-row" :class="message.role.toLowerCase()">
          <div class="bubble">
            <div class="bubble-role">{{ message.role === 'USER' ? '我' : 'AI' }}</div>
            <div class="bubble-text">{{ message.content }}</div>
          </div>
        </div>
        <div v-if="sending" class="bubble-row assistant">
          <div class="bubble"><div class="bubble-role">AI</div><div class="bubble-text muted">思考中…</div></div>
        </div>
      </div>

      <div class="composer">
        <div v-if="error" class="alert alert-error">{{ error }}</div>
        <div class="row">
          <input
            v-model="input"
            placeholder="输入问题，Enter 发送"
            :disabled="sending"
            @keyup.enter="send"
          />
          <button class="btn" type="button" :disabled="sending || !input.trim()" @click="send">发送</button>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.chat-layout {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 16px;
  min-height: calc(100vh - 140px);
}

.conv-list {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.conv-scroll {
  overflow: auto;
  padding: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.conv-item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 2px;
  text-align: left;
  padding: 10px 12px;
  border: 1px solid transparent;
  border-radius: 9px;
  background: transparent;
}

.conv-item:hover {
  background: var(--surface-2);
}

.conv-item.active {
  background: var(--primary-weak);
  border-color: #cfd9ff;
}

.conv-title {
  font-size: 13.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding-right: 18px;
}

.conv-time {
  font-size: 11.5px;
}

.conv-del {
  position: absolute;
  right: 8px;
  top: 8px;
  width: 18px;
  height: 18px;
  line-height: 16px;
  text-align: center;
  border-radius: 50%;
  color: var(--text-muted);
}

.conv-del:hover {
  background: #fdecec;
  color: var(--danger);
}

.chat-main {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.messages {
  flex: 1;
  overflow: auto;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: calc(100vh - 300px);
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
  background: var(--surface-2);
  white-space: pre-wrap;
  word-break: break-word;
}

.bubble-row.user .bubble {
  background: var(--primary);
  color: #fff;
}

.bubble-role {
  font-size: 11px;
  opacity: 0.7;
  margin-bottom: 3px;
}

.composer {
  padding: 14px 16px;
  border-top: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 10px;
}
</style>
