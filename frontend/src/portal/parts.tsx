import { Button, Checkbox } from 'antd'
import { useState, type ReactNode } from 'react'
import { Link, useLocation } from 'react-router'
import { usePortal } from './context'

export const Badge = ({ text, tone }: { text: string; tone: string }) => <span className={`my-badge ${tone}`}>{text}</span>

export function Rows({ items }: { items: [string, ReactNode][] }) {
  return <dl className="my-rows">{items.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>
}

/** 견적 아래의 신청 영역. 로그인 전이면 로그인으로 안내한다. */
export function ApplyBox({ ready, busy, onApply, blocked }: { ready: boolean; busy: boolean; onApply: () => void; blocked?: string }) {
  const { me } = usePortal()
  const { pathname } = useLocation()
  const [agreed, setAgreed] = useState(false)
  if (!me) return <Link to="/my/login" state={{ from: pathname }}><Button size="large" block>로그인하고 신청하기</Button></Link>
  if (blocked) return <p>{blocked}</p>
  return (
    <div style={{ display: 'grid', gap: 14 }}>
      <Checkbox checked={agreed} onChange={(e) => setAgreed(e.target.checked)}>심사를 위한 신용정보 조회에 동의합니다 (필수)</Checkbox>
      <Button size="large" block disabled={!agreed || !ready} loading={busy} onClick={onApply}
        style={agreed && ready ? undefined : { background: 'rgb(255 255 255 / 14%)', color: '#d5e5de', borderColor: 'transparent' }}>신청하기</Button>
    </div>
  )
}
