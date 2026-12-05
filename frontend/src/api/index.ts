import { request } from './http'
import type {
  AdminUser,
  AuditPage,
  ChatAnswer,
  Conversation,
  ConversationDetail,
  DimensionItem,
  LinkDetail,
  LinkSummary,
  Overview,
  PageData,
  PermissionItem,
  Profile,
  Report,
  RoleItem,
  TagItem,
  TokenPair,
  TrendPoint
} from '@/types'

export const authApi = {
  register: (body: { username: string; email: string; password: string }) =>
    request<Profile>({ url: '/auth/register', method: 'POST', data: body }),

  login: (body: { account: string; password: string }) =>
    request<TokenPair>({ url: '/auth/login', method: 'POST', data: body }),

  logout: (refreshToken: string) =>
    request<{ revoked: boolean }>({ url: '/auth/logout', method: 'POST', data: { refreshToken } }),

  me: () => request<Profile>({ url: '/auth/me' }),

  updateProfile: (body: Partial<{ username: string; email: string; nickname: string; avatarUrl: string }>) =>
    request<Profile>({ url: '/users/me', method: 'PUT', data: body }),

  changePassword: (body: { oldPassword: string; newPassword: string }) =>
    request<{ changed: boolean }>({ url: '/users/me/password', method: 'PUT', data: body })
}

export const linkApi = {
  list: (params: { page?: number; size?: number; status?: string; keyword?: string }) =>
    request<PageData<LinkSummary>>({ url: '/links', params }),

  detail: (linkId: number) => request<LinkDetail>({ url: `/links/${linkId}` }),

  create: (body: Record<string, unknown>, idempotencyKey: string) =>
    request<LinkDetail>({
      url: '/links',
      method: 'POST',
      data: body,
      headers: { 'Idempotency-Key': idempotencyKey }
    }),

  update: (linkId: number, body: Record<string, unknown>) =>
    request<LinkDetail>({ url: `/links/${linkId}`, method: 'PUT', data: body }),

  remove: (linkId: number) => request<{ deleted: boolean }>({ url: `/links/${linkId}`, method: 'DELETE' }),

  enable: (linkId: number) => request<{ enabled: boolean }>({ url: `/links/${linkId}/enable`, method: 'PUT' }),

  disable: (linkId: number) => request<{ disabled: boolean }>({ url: `/links/${linkId}/disable`, method: 'PUT' }),

  attachTags: (linkId: number, tagIds: number[]) =>
    request<{ attached: boolean }>({ url: `/links/${linkId}/tags`, method: 'PUT', data: { tagIds } })
}

export const tagApi = {
  list: () => request<TagItem[]>({ url: '/tags' }),
  create: (tagName: string) => request<TagItem>({ url: '/tags', method: 'POST', data: { tagName } }),
  rename: (tagId: number, tagName: string) =>
    request<TagItem>({ url: `/tags/${tagId}`, method: 'PUT', data: { tagName } }),
  remove: (tagId: number) => request<{ deleted: boolean }>({ url: `/tags/${tagId}`, method: 'DELETE' })
}

export const analyticsApi = {
  overview: (startDate: string, endDate: string) =>
    request<Overview>({ url: '/analytics/overview', params: { startDate, endDate } }),

  trend: (startDate: string, endDate: string) =>
    request<TrendPoint[]>({ url: '/analytics/trend', params: { startDate, endDate } }),

  source: (startDate: string, endDate: string) =>
    request<DimensionItem[]>({ url: '/analytics/source', params: { startDate, endDate } }),

  device: (startDate: string, endDate: string) =>
    request<DimensionItem[]>({ url: '/analytics/device', params: { startDate, endDate } })
}

export const aiApi = {
  conversations: (page = 1, size = 20) =>
    request<PageData<Conversation>>({ url: '/ai/conversations', params: { page, size } }),

  conversation: (conversationId: string) =>
    request<ConversationDetail>({ url: `/ai/conversations/${conversationId}` }),

  createConversation: (title: string) =>
    request<Conversation>({ url: '/ai/conversations', method: 'POST', data: { title } }),

  removeConversation: (conversationId: string) =>
    request<{ deleted: boolean }>({ url: `/ai/conversations/${conversationId}`, method: 'DELETE' }),

  chat: (body: { conversationId?: string; content: string }) =>
    request<ChatAnswer>({ url: '/ai/chat', method: 'POST', data: body }),

  reports: (page = 1, size = 20) =>
    request<PageData<Report>>({ url: '/ai/reports', params: { page, size } }),

  createReport: (body: { reportType: string; startDate: string; endDate: string }) =>
    request<Report>({ url: '/ai/reports', method: 'POST', data: body }),

  report: (reportId: string) => request<Report>({ url: `/ai/reports/${reportId}` })
}

export const adminApi = {
  users: (params: { page?: number; size?: number; status?: string; keyword?: string }) =>
    request<PageData<AdminUser>>({ url: '/admin/users', params }),

  updateStatus: (userId: number, status: string) =>
    request<AdminUser>({ url: `/admin/users/${userId}/status`, method: 'PUT', data: { status } }),

  assignRoles: (userId: number, roleIds: number[]) =>
    request<AdminUser>({ url: `/admin/users/${userId}/roles`, method: 'PUT', data: { roleIds } }),

  roles: () => request<RoleItem[]>({ url: '/roles' }),

  permissions: () => request<PermissionItem[]>({ url: '/permissions' }),

  assignPermissions: (roleId: number, permissionIds: number[]) =>
    request<RoleItem>({ url: `/roles/${roleId}/permissions`, method: 'POST', data: { permissionIds } }),

  auditLogs: (params: {
    service?: string
    operationType?: string
    operatorId?: number
    startTime: string
    endTime: string
    page?: number
    size?: number
  }) => request<AuditPage>({ url: '/admin/audit-logs', params })
}
