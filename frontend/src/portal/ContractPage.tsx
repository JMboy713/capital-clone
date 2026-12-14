import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Popconfirm, Spin, Table } from 'antd'
import { useState, type ReactNode } from 'react'
import { useParams } from 'react-router'
import { api } from '../api/client'
import type { Settlement } from '../api/types'
import { won } from '../components/common'
import { useAction } from '../session'
import { Badge, Rows } from './parts'
import { CONTRACT, type MyContractDetail, type MyInstallment } from './types'

const INSTALLMENT: Record<MyInstallment['status'], { text: string; tone: string }> = {
  PLANNED: { text: '예상', tone: '' }, UPCOMING: { text: '예정', tone: '' }, BILLED: { text: '납부할 차례', tone: 'warn' },
  OVERDUE: { text: '연체', tone: 'bad' }, PAID: { text: '납부 완료', tone: 'good' }, CLOSED: { text: '해지 정산', tone: '' },
}
const CHANNEL: Record<string, string> = { MANUAL: '영업점 납부', AUTO_DEBIT: '자동이체', ONLINE: '온라인 납부' }

export default function ContractPage() {
  const { id } = useParams()
  const path = `/my/contracts/${id}`
  const { data, error } = useQuery({ queryKey: ['my', 'contract', id], queryFn: () => api.get<MyContractDetail>(path) })
  const [requestKey, setRequestKey] = useState(() => crypto.randomUUID())
  const [estimate, setEstimate] = useState<Settlement>()
  const pay = useAction((expectedAmount: number) => api.post(`${path}/payments`, { expectedAmount, requestKey }), '납부했습니다',
    () => { setRequestKey(crypto.randomUUID()); setEstimate(undefined) })
  const quote = useAction(() => api.get<Settlement>(`${path}/termination`), '예상 금액을 계산했습니다', setEstimate)
  if (error) return <Alert type="error" title={error.message} />
  if (!data) return <Spin />
  const { contract: c, schedule, receipts } = data
  const lease = c.productType !== 'CORPORATE_LOAN'
  const due = c.due?.total ? c.due : undefined
  const payments = receipts.filter((r, i) => receipts.findIndex((x) => x.receiptId === r.receiptId) === i)
  const dueItems: [string, ReactNode][] = due ? [[lease ? '리스료' : '원금과 이자', won(due.principal + due.interest)]] : []
  if (due?.late) dueItems.push(['연체이자', won(due.late)])
  if (due?.cost) dueItems.push(['비용', won(due.cost)])
  const info: [string, ReactNode][] = [
    [lease ? '리스 이용금액' : '대출금', won(c.principal)], ['남은 금액', won(c.balance)], ['금리', `연 ${c.rate}%`],
    ['기간', c.startDate ? `${c.startDate} ~ ${c.endDate}` : `${c.termMonths}개월 (시작 전)`],
  ]
  if (lease) info.push(['차량번호', c.plateNo ?? '등록 전'], ['잔존가치', won(c.residualValue)], ['보증금', won(c.deposit)])
  const message = {
    SIGNED: lease ? '차량 인도를 준비하고 있습니다. 시작되면 납부일이 확정됩니다.' : '대출금 지급을 준비하고 있습니다. 지급되면 납부일이 확정됩니다.',
    ACTIVE: '모든 회차를 납부했습니다. 차량 반납, 인수, 재리스는 영업점에서 처리해 주세요.', OVERDUE: '영업점에 문의해 주세요.',
    TERMINATED: '중도해지로 종료된 계약입니다.', MATURED: '만기까지 이용한 계약입니다.',
  }[c.status]
  return (
    <>
      <div>
        <h1>{c.vehicleName ?? c.productName} <Badge {...CONTRACT[c.status]} /></h1>
        <p className="sub">{c.productName} · {c.contractNo}</p>
      </div>
      <div className="my-split">
        <section className="my-quote" style={{ display: 'grid', gap: 18 }}>
          {due ? (
            <>
              <div><p className="sub">지금 낼 금액</p><p className="amount">{won(due.total)}</p></div>
              <Rows items={dueItems} />
              <Popconfirm title={`${c.bankName} ${c.maskedAccountNo} 계좌에서 ${won(due.total)}을 출금할까요?`} okText="납부" cancelText="취소" onConfirm={() => pay.mutate(due.total)}>
                <Button size="large" block loading={pay.isPending}>바로 납부하기</Button>
              </Popconfirm>
            </>
          ) : c.next ? (
            <div><p className="sub">다음 납부일 {c.next.dueDate}</p><p className="amount">{won(c.next.payment)}</p><p className="sub small">{c.bankName} {c.maskedAccountNo} 계좌에서 출금됩니다.</p></div>
          ) : <p>{message}</p>}
        </section>
        <section className="my-panel"><h2>계약 정보</h2><Rows items={info} /></section>
      </div>
      <section className="my-panel">
        <h2>납부 일정</h2>
        {!c.startDate && <p className="sub" style={{ marginBottom: 12 }}>오늘 시작한다고 가정한 예상 일정입니다.</p>}
        <Table size="middle" rowKey="seq" dataSource={schedule} scroll={{ x: 'max-content' }} pagination={{ pageSize: 12, showSizeChanger: false, hideOnSinglePage: true }} columns={[
          { title: '회차', dataIndex: 'seq' }, { title: '납부일', dataIndex: 'dueDate' },
          { title: lease ? '리스료' : '납부액', align: 'right', render: (_, r) => won(r.payment) },
          { title: '상태', render: (_, r) => <Badge {...INSTALLMENT[r.status]} /> },
          { title: '원금', align: 'right', render: (_, r) => won(r.principal) }, { title: '이자', align: 'right', render: (_, r) => won(r.interest) },
          { title: '남은 금액', align: 'right', render: (_, r) => won(r.balance) },
        ]} />
      </section>
      {payments.length > 0 && (
        <section className="my-panel">
          <h2>납부 내역</h2>
          <dl className="my-rows">{payments.map((r) => <div key={r.receiptId}><dt>{r.receiptDate} {CHANNEL[r.channel]}</dt><dd>{won(r.amount)}</dd></div>)}</dl>
        </section>
      )}
      {c.due && (!lease || schedule.some((r) => r.status !== 'PAID')) && (
        <section className="my-panel">
          <h2>중도해지 예상 금액</h2>
          {estimate ? (
            <>
              <Rows items={[
                ['남은 원금', won(estimate.unduePrincipal)], ['미납금', won(estimate.due.total)], ['지난 납부일 이후 이자', won(estimate.accruedInterest)], ['해지수수료', won(estimate.fee)],
                ...(lease ? [['보증금', won(-estimate.deposit)], ['반납 차량 평가액(가상)', won(-estimate.vehicleValue)]] as [string, string][] : []),
                [estimate.total >= 0 ? '내실 금액' : '돌려받을 금액', <strong key="t">{won(Math.abs(estimate.total))}</strong>],
              ]} />
              <p className="sub small" style={{ marginTop: 12 }}>오늘 기준 예상입니다. 실제 해지는 영업점에서 처리합니다.</p>
            </>
          ) : (
            <><p className="sub" style={{ marginBottom: 16 }}>만기 전에 끝낼 때 정산할 금액을 미리 확인합니다. 조회만으로 해지되지 않습니다.</p>
              <Button loading={quote.isPending} onClick={() => quote.mutate(undefined)}>예상 금액 보기</Button></>
          )}
        </section>
      )}
    </>
  )
}
