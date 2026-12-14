import { useQuery } from '@tanstack/react-query'
import { Alert, Spin, Timeline } from 'antd'
import { Link } from 'react-router'
import { api } from '../api/client'
import type { JourneyStep } from '../api/work'
import type { StageKey } from '../guide/content'
import { useSession } from '../session'
import { won } from './common'
import { GuidePdfLink, stageOf } from './StageGuide'

const STAGE: Record<string, StageKey> = {
  APPLICATION: 'screening', ORDER: 'order', ADVANCE: 'order', DELIVERY: 'order', DISBURSE: 'execution', BILL: 'billing', RECEIPT: 'billing',
  COST: 'overdue', NOTE: 'overdue', ASSET: 'asset', TERMINATION: 'closeout', MATURITY: 'closeout', DISPOSAL: 'disposal',
}
const CONTRACT_STAGE: Record<string, StageKey> = { SIGNED: 'contract', OVERDUE: 'overdue', TERMINATED: 'closeout', MATURED: 'closeout' }

function stageFor(s: JourneyStep): StageKey {
  if (s.kind !== 'CONTRACT') return STAGE[s.kind]
  if (CONTRACT_STAGE[s.title]) return CONTRACT_STAGE[s.title]
  return s.detail?.includes('연체') ? 'overdue' : s.detail?.includes('재리스') ? 'closeout' : 'execution'
}

/** 이 계약이 어떤 업무를 거쳐 왔는지 시간 순서로 보여 준다. */
export default function Journey({ id, lease }: { id: string; lease: boolean }) {
  const { label } = useSession()
  const { data, error } = useQuery({ queryKey: ['journey', id], queryFn: () => api.get<JourneyStep[]>(`/work/contracts/${id}/journey`) })
  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const groups: { key: StageKey; steps: JourneyStep[] }[] = []
  for (const s of data) {
    const key = stageFor(s)
    const last = groups[groups.length - 1]
    if (last?.key === key) last.steps.push(s)
    else groups.push({ key, steps: [s] })
  }
  const title = (s: JourneyStep) => (s.kind === 'APPLICATION' || s.kind === 'CONTRACT'
    ? `${label(`${s.kind}_STATUS`, s.title)}${s.detail ? `: ${s.detail}` : ''}`
    : `${s.title}${s.detail ? ` (${s.detail})` : ''}`)
  return (
    <>
      <p className="flow-intro">
        신청부터 지금까지 거쳐 온 업무입니다. 금액은 그날 회사 통장에 들어오거나 나간 돈을 합친 것입니다.{lease && ' 매달 하는 감가상각은 전표 탭에서 봅니다.'} 전체 그림은 <GuidePdfLink />를 참고하세요.
      </p>
      <Timeline items={groups.map((g, i) => ({
        key: i,
        content: (
          <div className="journey">
            <strong><Link to={`/${g.key}`}>{stageOf(g.key).title}</Link></strong>
            <p>{stageOf(g.key).oneLine}</p>
            <ul>{g.steps.map((s, n) => <li key={n}><span className="num">{s.baseDate}</span> {title(s)}{s.cash ? <strong className="num"> {s.cash > 0 ? '입금' : '출금'} {won(Math.abs(s.cash))}</strong> : null} <small>{s.actor}</small></li>)}</ul>
          </div>
        ),
      }))} />
    </>
  )
}
