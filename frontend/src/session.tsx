import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { App } from 'antd'
import { createContext, useContext, type ReactNode } from 'react'
import { api } from './api/client'
import type { Me, Reference, Role } from './api/types'

interface Session {
  me: Me
  reference: Reference
  label: (group: string, code?: string) => string
  options: (group: string) => { value: string; label: string }[]
  can: (...roles: Role[]) => boolean
}

const SessionContext = createContext<Session | null>(null)

export function useSession() {
  const session = useContext(SessionContext)
  if (!session) throw new Error('로그인 정보가 없습니다.')
  return session
}

export function SessionProvider({ me, children, fallback }: { me: Me; children: ReactNode; fallback: ReactNode }) {
  const { data: reference } = useQuery({ queryKey: ['reference'], queryFn: () => api.get<Reference>('/reference') })
  if (!reference) return fallback
  const codes = (group: string) => reference.codes.filter((c) => c.groupCode === group)
  const session: Session = {
    me,
    reference,
    label: (group, code) => (code ? (codes(group).find((c) => c.code === code)?.codeName ?? code) : '-'),
    options: (group) => codes(group).map((c) => ({ value: c.code, label: c.codeName })),
    can: (...roles) => roles.includes(me.role),
  }
  return <SessionContext.Provider value={session}>{children}</SessionContext.Provider>
}

/** 업무 처리 공통: 성공하면 안내하고 모든 조회를 새로고침하며, 실패하면 서버 메시지를 보여 준다. */
export function useAction<V, R>(run: (input: V) => Promise<R>, success: string, onDone?: (result: R) => void) {
  const client = useQueryClient()
  const { message } = App.useApp()
  return useMutation({
    mutationFn: run,
    onSuccess: async (result) => {
      message.success(success)
      onDone?.(result)
      await client.invalidateQueries()
    },
    onError: (e: Error) => message.error(e.message, 5),
  })
}
