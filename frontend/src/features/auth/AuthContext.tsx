import { useEffect, useMemo, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchSession, loginRequest, logoutRequest } from '@/features/auth/authApi'
import { AuthContext, type AuthContextValue } from '@/features/auth/auth-context'

const ME_QUERY_KEY = ['auth', 'me'] as const

function isMeQuery(queryKey: readonly unknown[]): boolean {
  return queryKey[0] === 'auth' && queryKey[1] === 'me'
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()

  const { data, error, isPending, refetch } = useQuery({
    queryKey: ME_QUERY_KEY,
    queryFn: fetchSession,
    retry: false,
    staleTime: 15_000,
  })

  useEffect(() => {
    function handleUnauthorized() {
      queryClient.removeQueries({ predicate: (query) => !isMeQuery(query.queryKey) })
      queryClient.setQueryData(ME_QUERY_KEY, null)
    }
    window.addEventListener('ccmms:unauthorized', handleUnauthorized)
    return () => window.removeEventListener('ccmms:unauthorized', handleUnauthorized)
  }, [queryClient])

  const value = useMemo<AuthContextValue>(() => {
    return {
      user: data ?? null,
      isLoading: isPending,
      error: error instanceof Error ? error : null,
      refetch,
      login: async (username: string, password: string) => {
        const session = await loginRequest(username, password)
        queryClient.removeQueries({ predicate: (query) => !isMeQuery(query.queryKey) })
        queryClient.setQueryData(ME_QUERY_KEY, session)
        return session
      },
      logout: async () => {
        try {
          await logoutRequest()
        } finally {
          queryClient.removeQueries({ predicate: (query) => !isMeQuery(query.queryKey) })
          queryClient.setQueryData(ME_QUERY_KEY, null)
        }
      },
    }
  }, [data, error, isPending, refetch, queryClient])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
