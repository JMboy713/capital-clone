import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Checkbox, Form, Input, Spin } from 'antd'
import type { ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import { won } from '../components/common'
import { useAction } from '../session'
import { Badge, Rows } from './parts'
import { METHOD, PROGRESS, type MyApplication, type MyContractDetail, type Progress } from './types'

const STEP: Record<Progress, number> = { RECEIVED: 1, REVIEW: 2, APPROVED: 3, CONDITIONAL: 3, REJECTED: 3, CONTRACTED: 4 }

export default function ApplicationPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { data: a, error } = useQuery({ queryKey: ['my', 'application', id], queryFn: () => api.get<MyApplication>(`/my/applications/${id}`) })
  const sign = useAction((v: object) => api.post<MyContractDetail>(`/my/applications/${id}/contract`, v), '계약을 체결했습니다',
    (d) => navigate(`/my/contracts/${d.contract.contractId}`))
  if (error) return <Alert type="error" title={error.message} />
  if (!a) return <Spin />
  const progress = PROGRESS[a.progress]
  const items: [string, ReactNode][] = [
    ['상품', a.productName], ['신청번호', a.applicationNo],
    [a.approvedAmount ? '승인 금액' : '신청 금액', won(a.approvedAmount ?? a.requestAmount)], ['기간', `${a.termMonths}개월`],
  ]
  if (a.lease) items.push(['선납금', won(a.lease.prepayment)], ['보증금', won(a.lease.deposit)], ['잔존가치', won(a.lease.residualValue)])
  else items.push(['갚는 방식', METHOD[a.repaymentMethod]])
  if (a.approvedRate) items.push(['확정 금리', `연 ${a.approvedRate}%`], [a.lease ? '월 리스료' : '첫 달 납입액', <strong key="p">{won(a.firstPayment)}</strong>])
  else if (a.lease) items.push(['예상 월 리스료', won(a.lease.quotePayment)])
  return (
    <>
      <div>
        <h1>{a.lease?.vehicleName ?? a.productName} <Badge {...progress} /></h1>
        <p className="sub">{progress.help}</p>
      </div>
      <ol className="my-track" style={{ margin: 0, padding: 0 }}>
        {['접수', '심사', '결과', '계약'].map((text, i) => <li key={text} className={i < STEP[a.progress] ? 'done' : ''}>{text}</li>)}
      </ol>
      {a.contractId && <Link to={`/my/contracts/${a.contractId}`}><Button type="primary">계약 보기</Button></Link>}
      <div className={a.progress === 'APPROVED' ? 'my-split' : undefined}>
        <section className="my-panel"><h2>{a.approvedAmount ? '승인 조건' : '신청 내용'}</h2><Rows items={items} /></section>
        {a.progress === 'APPROVED' && (
          <section className="my-panel">
            <h2>약정하기</h2>
            <Form layout="vertical" requiredMark={false} onFinish={sign.mutate} initialValues={{ bankName: '가상은행' }}>
              <Form.Item name="bankName" label="은행" rules={[{ required: true, message: '은행을 입력하세요' }]}><Input maxLength={50} /></Form.Item>
              <Form.Item name="accountNo" label="계좌번호 (가상번호)" extra={a.lease ? '매달 리스료가 출금되는 계좌입니다.' : '대출금을 받고 매달 납입액이 출금되는 계좌입니다.'}
                rules={[{ required: true, pattern: /^[0-9-]{6,30}$/, message: '숫자와 - 로 6자리 이상 입력하세요' }]}><Input maxLength={30} placeholder="000-000-000000" /></Form.Item>
              <Form.Item name="agreed" valuePropName="checked" rules={[{ validator: (_, v) => (v ? Promise.resolve() : Promise.reject(new Error('계약 조건에 동의해 주세요'))) }]}>
                <Checkbox>승인 조건과 중도해지 수수료, 연체이자 부과에 동의합니다</Checkbox>
              </Form.Item>
              <Button type="primary" htmlType="submit" block loading={sign.isPending}>약정하고 계약 체결</Button>
            </Form>
          </section>
        )}
      </div>
    </>
  )
}
