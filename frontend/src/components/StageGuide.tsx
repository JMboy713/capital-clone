import { BookOutlined, RightOutlined } from '@ant-design/icons'
import { Button, Drawer } from 'antd'
import { useState } from 'react'
import { Link } from 'react-router'
import guidePdf from '../../../docs/캐피탈-업무-이해하기.pdf?url'
import { STAGES, type StageKey } from '../guide/content'

export const stageOf = (key: StageKey) => STAGES.find((s) => s.key === key)!

export const GuidePdfLink = () => <a href={guidePdf} target="_blank" rel="noreferrer">입문 안내서(PDF)</a>

/** 업무 화면 맨 위에서 이 업무가 무엇이고 흐름의 어디쯤인지 알려 준다. */
export default function StageGuide({ stage }: { stage: StageKey }) {
  const [open, setOpen] = useState(false)
  const g = stageOf(stage)
  return (
    <section className="stage-guide" aria-label={`${g.title} 안내`}>
      <p className="stage-line">{g.oneLine}</p>
      <dl className="stage-facts">
        <div><dt>담당</dt><dd>{g.who}</dd></div>
        <div><dt>받는 것</dt><dd>{g.before}</dd></div>
        <div><dt>넘기는 것</dt><dd>{g.after}</dd></div>
      </dl>
      <Button icon={<BookOutlined />} onClick={() => setOpen(true)}>이 업무 이해하기</Button>
      <Drawer title={`${g.title} 이해하기`} size={560} open={open} onClose={() => setOpen(false)}>
        <article className="stage-article">
          <h3>왜 필요한가요</h3><p>{g.why}</p>
          <h3>이 시스템에서 하는 순서</h3><ol>{g.steps.map((s) => <li key={s}>{s}</li>)}</ol>
          <h3>이리스 씨의 사례</h3><p className="stage-example">{g.example}</p>
          {g.loanNote && <><h3>기업금융에서는</h3><p>{g.loanNote}</p></>}
          <h3>헷갈리기 쉬운 점</h3><p>{g.watchOut}</p>
          <h3>남는 것</h3><p>{g.outputs.join(', ')}</p>
          <h3>용어</h3><dl>{g.terms.map((t) => <div key={t.term}><dt>{t.term}</dt><dd>{t.meaning}</dd></div>)}</dl>
          <p>전체 흐름은 <GuidePdfLink />에 사례로 정리해 두었습니다.</p>
        </article>
      </Drawer>
    </section>
  )
}

/** 업무 처리가 끝난 뒤 다음으로 갈 업무를 알려 준다. */
export function NextStep({ stage, to, children }: { stage: StageKey; to?: string; children: string }) {
  return <p className="next-step">{children} <Link to={to ?? `/${stage}`}>{stageOf(stage).title} <RightOutlined style={{ fontSize: 12 }} /></Link></p>
}
