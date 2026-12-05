<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Promotion } from '@element-plus/icons-vue'
import { aiApi } from '@/api'
import { formatDateTime } from '@/utils/date'
import type { ChatMessage, Conversation } from '@/types'

const conversations = ref<Conversation[]>([])
const activeId = ref('')
const messages = ref<ChatMessage[]>([])
const input = ref('')
const loading = ref(false)
const sending = ref(false)
const aiError = ref('')
const scroller = ref<HTMLElement | null>(null)

const activeConversation = () => conversations.value.find((item) => item.conversationId === activeId.value)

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
      `新会话 ${new Date().toLocaleTimeString('zh-CN', { hour12: false })}`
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
    await ElMessageBox.confirm(`删除后该会话记录不可恢复。`, `删除「${conversation.title}」`, {
      type: 'warning',
      confirmButtonText: '删除'
    })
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
    <!-- 会话栏 -->
    <aside class="conv-panel">
      <div class="conv-head">
        <div>
          <h2>会话</h2>
          <p class="muted">{{ conversations.length }} 个</p>
        </div>
        <el-button type="primary" size="small" :icon="Plus" @click="createConversation" />
      </div>

      <div class="conv-list">
        <p v-if="!conversations.length" class="conv-empty muted">还没有会话</p>
        <button
          v-for="item in conversations"
          :key="item.conversationId"
          type="button"
          class="conv-item"
          :class="{ active: item.conversationId === activeId }"
          @click="selectConversation(item.conversationId)"
        >
          <span class="conv-title">{{ item.title }}</span>
          <span class="conv-time">{{ formatDateTime(item.updatedAt) }}</span>
          <span class="conv-del" @click.stop="removeConversation(item)">
            <el-icon><Delete /></el-icon>
          </span>
        </button>
      </div>
    </aside>

    <!-- 对话区 -->
    <section class="chat-panel">
      <header class="chat-head">
        <div>
          <h2>{{ activeConversation()?.title || 'AI 助手' }}</h2>
          <p class="muted">基于真实统计回答 · 建链需人工确认</p>
        </div>
        <span class="model-tag">GPT · 建议模式</span>
      </header>

      <div ref="scroller" class="messages">
        <el-skeleton v-if="loading" :rows="5" animated style="padding: 20px" />

        <div v-else-if="!messages.length" class="welcome">
          <div class="welcome-mark">✳</div>
          <h3>从一个问题开始</h3>
          <p class="muted">我会读取你的真实统计数据，只回答有依据的内容。</p>
          <div class="prompts">
            <button type="button" @click="input = '我最近 7 天的访问趋势怎么样？'">最近 7 天趋势</button>
            <button type="button" @click="input = '帮我总结本周表现最好的链接'">本周最佳链接</button>
            <button type="button" @click="input = '给 example.com 写一个短链接标题'">生成短链标题</button>
          </div>
        </div>

        <template v-else>
          <div
            v-for="(message, index) in messages"
            :key="index"
            class="msg"
            :class="message.role.toLowerCase()"
          >
            <span v-if="message.role === 'ASSISTANT'" class="avatar ai">AI</span>
            <div class="bubble">{{ message.content }}</div>
            <span v-if="message.role === 'USER'" class="avatar me">我</span>
          </div>

          <div v-if="sending" class="msg assistant">
            <span class="avatar ai">AI</span>
            <div class="bubble typing">
              <i /><i /><i />
            </div>
          </div>
        </template>
      </div>

      <footer class="composer">
        <el-alert
          v-if="aiError"
          :title="`${aiError}（未配置 AI_API_KEY 时模型调用会返回 503）`"
          type="error"
          show-icon
          :closable="true"
          @close="aiError = ''"
        />
        <div class="composer-box">
          <el-input
            v-model="input"
            type="textarea"
            :rows="2"
            resize="none"
            maxlength="4000"
            placeholder="描述你想了解的数据，或让 AI 起草一条短链接…"
            @keydown.ctrl.enter="send"
            @keydown.meta.enter="send"
          />
          <div class="composer-foot">
            <span class="muted hint">⌘ / Ctrl + Enter 发送</span>
            <el-button
              type="primary"
              :icon="Promotion"
              :loading="sending"
              :disabled="!input.trim()"
              @click="send"
            >
              发送
            </el-button>
          </div>
        </div>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.chat {
  display: grid;
  grid-template-columns: 288px minmax(0, 1fr);
  gap: 14px;
  min-height: calc(100vh - 150px);
}

.conv-panel {
  display: flex;
  flex-direction: column;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius);
  overflow: hidden;
}

.conv-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 16px 12px;
  border-bottom: 1px solid var(--line);
}

.conv-head h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}

.conv-head p {
  margin: 2px 0 0;
  font-size: 11.5px;
}

.conv-list {
  flex: 1;
  overflow: auto;
  padding: 8px;
}

.conv-empty {
  padding: 24px 8px;
  text-align: center;
  font-size: 13px;
}

.conv-item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 3px;
  width: 100%;
  padding: 10px 30px 10px 12px;
  margin-bottom: 2px;
  border: none;
  border-radius: 9px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background var(--dur-1) var(--ease-out);
}

.conv-item::before {
  content: "";
  position: absolute;
  left: 4px;
  top: 50%;
  width: 3px;
  height: 0;
  border-radius: 2px;
  background: var(--accent);
  transform: translateY(-50%);
  transition: height var(--dur-2) var(--ease-out);
}

.conv-item:hover {
  background: var(--paper);
}

.conv-item.active {
  background: var(--accent-weak);
}

.conv-item.active::before {
  height: 18px;
}

.conv-title {
  font-size: 13px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conv-time {
  font-size: 11px;
  color: var(--muted);
}

.conv-del {
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--muted);
  opacity: 0;
  transition: opacity var(--dur-1) var(--ease-out), color var(--dur-1) var(--ease-out);
}

.conv-item:hover .conv-del {
  opacity: 1;
}

.conv-del:hover {
  color: var(--danger);
}

.chat-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius);
  overflow: hidden;
}

.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 20px;
  border-bottom: 1px solid var(--line);
}

.chat-head h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.chat-head p {
  margin: 2px 0 0;
  font-size: 12px;
}

.model-tag {
  font-size: 11px;
  letter-spacing: 0.04em;
  color: var(--accent-strong);
  background: var(--accent-weak);
  border-radius: 999px;
  padding: 4px 10px;
}

.messages {
  flex: 1;
  overflow: auto;
  padding: 22px 22px 8px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-height: calc(100vh - 400px);
  min-height: 300px;
}

.welcome {
  margin: auto;
  text-align: center;
  max-width: 420px;
  padding: 24px 0;
}

.welcome-mark {
  width: 44px;
  height: 44px;
  margin: 0 auto 12px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: var(--accent-weak);
  color: var(--accent-strong);
  font-size: 18px;
}

.welcome h3 {
  margin: 0 0 6px;
  font-size: 16px;
  letter-spacing: -0.01em;
}

.welcome p {
  margin: 0 0 16px;
  font-size: 12.5px;
}

.prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}

.prompts button {
  padding: 7px 12px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: var(--surface);
  color: var(--ink-2);
  font-size: 12.5px;
  cursor: pointer;
  transition: all var(--dur-1) var(--ease-out);
}

.prompts button:hover {
  border-color: var(--accent);
  color: var(--accent-strong);
  background: var(--accent-weak);
}

.msg {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.msg.user {
  justify-content: flex-end;
}

.avatar {
  flex: 0 0 26px;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  font-size: 10.5px;
  font-weight: 600;
}

.avatar.ai {
  background: var(--ink);
  color: #fff;
}

.avatar.me {
  background: var(--accent-weak);
  color: var(--accent-ink);
}

.bubble {
  max-width: 76%;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--paper);
  border: 1px solid var(--line);
  color: var(--ink-2);
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  animation: page-in var(--dur-2) var(--ease-out) both;
}

.msg.user .bubble {
  background: var(--ink);
  border-color: var(--ink);
  color: #f2f4f7;
}

.typing {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  padding: 14px;
}

.typing i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--muted);
  animation: bounce 1.1s var(--ease-in-out) infinite;
}

.typing i:nth-child(2) {
  animation-delay: 0.14s;
}

.typing i:nth-child(3) {
  animation-delay: 0.28s;
}

@keyframes bounce {
  0%,
  60%,
  100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  30% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

.composer {
  border-top: 1px solid var(--line);
  padding: 12px 18px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.composer-box {
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  padding: 8px 10px 8px;
  transition: border-color var(--dur-1) var(--ease-out), box-shadow var(--dur-1) var(--ease-out);
}

.composer-box:focus-within {
  border-color: var(--accent);
  box-shadow: var(--ring);
}

.composer-box :deep(.el-textarea__inner) {
  box-shadow: none !important;
  padding: 4px 2px;
  background: transparent;
}

.composer-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 2px 2px;
}

.hint {
  font-size: 11.5px;
}

@media (max-width: 960px) {
  .chat {
    grid-template-columns: 1fr;
  }

  .conv-panel {
    max-height: 200px;
  }
}
</style>
