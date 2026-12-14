import { createContext, useContext, useEffect, useState } from 'react'
import type { MyInfo, PublicInfo } from './types'

export const PortalContext = createContext<{ me?: MyInfo; info: PublicInfo } | null>(null)

export function usePortal() {
  const value = useContext(PortalContext)
  if (!value) throw new Error('고객 화면 정보가 없습니다.')
  return value
}

/** 로그인하고 돌아와도 입력한 조건이 남도록 탭이 열려 있는 동안 보관한다. */
export function useDraft<T extends object>(key: string, initial: T) {
  const [draft, setDraft] = useState<T>(() => {
    try {
      return { ...initial, ...JSON.parse(sessionStorage.getItem(key) ?? '{}') }
    } catch {
      return initial
    }
  })
  useEffect(() => sessionStorage.setItem(key, JSON.stringify(draft)), [key, draft])
  return [draft, (change: Partial<T>) => setDraft((d) => ({ ...d, ...change }))] as const
}

/** 입력이 잠시 멈춘 뒤의 값. 조작할 때마다 서버를 부르지 않게 한다. */
export function useDebounced<T>(value: T, delay = 500) {
  const [settled, setSettled] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setSettled(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])
  return settled
}
