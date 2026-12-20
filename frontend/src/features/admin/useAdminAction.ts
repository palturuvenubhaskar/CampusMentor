import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { invalidateAdmin } from '@/features/admin/adminApi'
import { errorMessage } from '@/lib/api/client'

export interface ActionBanner {
  tone: 'success' | 'error'
  title: string
  message: string
}

export function useAdminAction() {
  const queryClient = useQueryClient()
  const [busyKey, setBusyKey] = useState<string | null>(null)
  const [banner, setBanner] = useState<ActionBanner | null>(null)

  async function runAction(
    key: string,
    action: () => Promise<unknown>,
    success: { title: string; message: string },
    errorTitle = 'Action failed',
  ): Promise<boolean> {
    setBusyKey(key)
    setBanner(null)
    try {
      await action()
      await invalidateAdmin(queryClient)
      setBanner({ tone: 'success', title: success.title, message: success.message })
      return true
    } catch (caught) {
      setBanner({ tone: 'error', title: errorTitle, message: errorMessage(caught) })
      return false
    } finally {
      setBusyKey(null)
    }
  }

  return {
    busyKey,
    banner,
    setBanner,
    clearBanner: () => setBanner(null),
    runAction,
  }
}
