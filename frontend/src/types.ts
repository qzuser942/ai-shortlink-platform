export interface Envelope<T> {
  success: boolean
  code: string
  message: string
  data: T
  traceId: string
  timestamp: string
}

export interface PageData<T> {
  records: T[]
  page: number
  size: number
  total: number
  pages: number
}

export interface Profile {
  userId: number
  username: string
  email: string
  nickname?: string
  avatarUrl?: string
  roles: string[]
  permissions: string[]
}

export interface TokenPair {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
}

export interface LinkSummary {
  linkId: number
  shortCode: string
  shortUrl: string
  originalUrl: string
  title?: string
  status: string
  expireAt?: string
  createdAt?: string
  version: number
}

export interface LinkDetail extends LinkSummary {
  description?: string
  groupName?: string
  tagIds: number[]
  ownerUserId: number
  updatedAt?: string
}

export interface TagItem {
  tagId: number
  tagName: string
}

export interface Overview {
  pv: number
  uv: number
  linkCount: number
}

export interface TrendPoint {
  statDate: string
  pv: number
  uv: number
}

export interface DimensionItem {
  dimension: string
  pv: number
  uv: number
}

export interface Conversation {
  conversationId: string
  title: string
  status: string
  updatedAt: string
}

export interface ChatMessage {
  messageId?: string
  role: 'USER' | 'ASSISTANT' | 'SYSTEM' | 'TOOL'
  content: string
  createdAt?: string
}

export interface ConversationDetail {
  conversation: Conversation
  messages: ChatMessage[]
}

export interface ChatAnswer {
  conversationId: string
  answer: string
  model: string
}

export interface Report {
  reportId: string
  reportType: string
  title: string
  content: string
  status: string
  createdAt: string
}

export interface AdminUser {
  userId: number
  username: string
  email: string
  nickname?: string
  status: string
  roles: string[]
  createdAt?: string
}

export interface RoleItem {
  roleId: number
  roleCode: string
  roleName: string
  description?: string
  permissionIds: number[]
}

export interface PermissionItem {
  permissionId: number
  permissionCode: string
  permissionName: string
}

export interface AuditRecord {
  service: string
  operatorId?: number
  operationType: string
  resourceType?: string
  resourceId?: string
  result: string
  traceId?: string
  createdAt: string
}

export interface AuditPage extends PageData<AuditRecord> {
  partial?: boolean
  failedServices?: string[]
}
