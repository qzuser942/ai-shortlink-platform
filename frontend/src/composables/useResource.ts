import { computed, ref, shallowRef } from 'vue'
import type { ComputedRef, Ref, ShallowRef } from 'vue'
import { ApiError } from '@/api/http'

export interface ResourceState<T> {
  data: ShallowRef<T | null>
  loading: Ref<boolean>
  error: ShallowRef<ApiError | null>
  degraded: ComputedRef<boolean>
  stale: Ref<boolean>
  updatedAt: Ref<string | null>
  load: (silent?: boolean) => Promise<void>
  retry: () => Promise<void>
}

function toApiError(err: unknown): ApiError {
  if (err instanceof ApiError) {
    return err
  }
  const message = (err as Error)?.message || '网络异常'
  return new ApiError('NETWORK_ERROR', message)
}

/**
 * 统一资源加载：失败时不返回默认值（禁止用 0 / 空对象冒充真实数据）。
 * - degraded：首次加载失败，页面应显示「—」与降级条
 * - stale：刷新失败但保留了上次成功数据，页面应提示「数据可能不是最新」
 */
export function useResource<T>(fetcher: (signal: AbortSignal) => Promise<T>): ResourceState<T> {
  const data = shallowRef<T | null>(null)
  const loading = ref(false)
  const error = shallowRef<ApiError | null>(null)
  const stale = ref(false)
  const updatedAt = ref<string | null>(null)
  let controller: AbortController | null = null

  const degraded = computed(() => error.value !== null && data.value === null)

  async function load(silent = false): Promise<void> {
    controller?.abort()
    controller = new AbortController()
    const current = controller
    if (!silent) {
      loading.value = true
    }
    try {
      const result = await fetcher(current.signal)
      if (current.signal.aborted) {
        return
      }
      data.value = result
      error.value = null
      stale.value = false
      updatedAt.value = new Date().toISOString()
    } catch (err) {
      if (current.signal.aborted) {
        return
      }
      error.value = toApiError(err)
      stale.value = data.value !== null
    } finally {
      if (!current.signal.aborted) {
        loading.value = false
      }
    }
  }

  return {
    data,
    loading,
    error,
    degraded,
    stale,
    updatedAt,
    load,
    retry: () => load(true)
  }
}
