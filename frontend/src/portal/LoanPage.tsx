import { useQuery } from '@tanstack/react-query'
import { Form, Input, InputNumber, Radio } from 'antd'
import { useNavigate } from 'react-router'
import { api } from '../api/client'
import { MoneyInput, won } from '../components/common'
import { useAction } from '../session'
import { useDebounced, useDraft, usePortal } from './context'
import { ApplyBox, Rows } from './parts'
import { METHOD, type LoanQuote, type MyApplication, type RepaymentMethod } from './types'

const INITIAL = { productCode: 'CL-WORK', amount: 100000000 as number | null, termMonths: 12 as number | null, repaymentMethod: 'ANNUITY' as RepaymentMethod, fundPurpose: '' }

export default function LoanPage() {
  const { me, info } = usePortal()
  const navigate = useNavigate()
  const [draft, update] = useDraft('my-loan', INITIAL)
  const { fundPurpose, ...terms } = draft
  const products = info.products.filter((p) => p.productType === 'CORPORATE_LOAN')
  const product = products.find((p) => p.productCode === draft.productCode) ?? products[0]
  const key = useDebounced(JSON.stringify(terms))
  const current = key === JSON.stringify(terms)
  const { data: quote, error, isFetching } = useQuery({
    queryKey: ['my', 'loan-quote', key], enabled: !!JSON.parse(key).amount && !!JSON.parse(key).termMonths, staleTime: Infinity,
    queryFn: () => api.post<LoanQuote>('/my/public/loan-quote', JSON.parse(key)),
  })
  const apply = useAction(
    () => api.post<MyApplication>('/my/applications/loan', { quote: terms, fundPurpose: fundPurpose.trim(), creditConsent: true }),
    '신청했습니다', (a) => { sessionStorage.removeItem('my-loan'); navigate(`/my/applications/${a.applicationId}`) },
  )
  return (
    <>
      <h1>기업대출 납입액 계산</h1>
      <div className="my-split">
        <div className="my-panel">
          <Form layout="vertical" component="div">
            <Form.Item label="자금 종류">
              <Radio.Group value={draft.productCode} onChange={(e) => update({ productCode: e.target.value })} options={products.map((p) => ({ value: p.productCode, label: p.productName.replace(/기업 |대출/g, '') }))} />
            </Form.Item>
            <Form.Item label="대출 금액" htmlFor="amount" extra={`${won(product.minAmount)} ~ ${won(product.maxAmount)}`}><MoneyInput id="amount" step={10000000} value={draft.amount} onChange={(v) => update({ amount: v })} /></Form.Item>
            <Form.Item label="기간(개월)" htmlFor="termMonths" extra={`${product.minTerm} ~ ${product.maxTerm}개월`}>
              <InputNumber id="termMonths" min={1} max={120} precision={0} style={{ width: '100%' }} value={draft.termMonths} onChange={(v) => update({ termMonths: v })} />
            </Form.Item>
            <Form.Item label="갚는 방식">
              <Radio.Group value={draft.repaymentMethod} onChange={(e) => update({ repaymentMethod: e.target.value })} options={Object.entries(METHOD).map(([value, label]) => ({ value, label }))} />
            </Form.Item>
            <Form.Item label="자금을 어디에 쓰시나요?" htmlFor="fundPurpose"><Input.TextArea id="fundPurpose" maxLength={500} rows={2} placeholder="예: 원자재 구입" value={fundPurpose} onChange={(e) => update({ fundPurpose: e.target.value })} /></Form.Item>
          </Form>
        </div>
        <section className="my-quote" aria-live="polite" style={{ display: 'grid', gap: 20 }}>
          {error ? <p>{error.message}</p> : !quote ? <p>금액과 기간을 입력하면 납입액을 계산합니다.</p> : (
            <>
              <div><p className="sub">예상 첫 달 납입액</p><p className="amount">{won(quote.firstPayment)}</p></div>
              <Rows items={[['마지막 달 납입액', won(quote.lastPayment)], ['총 이자', won(quote.totalInterest)], ['예상 금리', `연 ${quote.rate}%`]]} />
            </>
          )}
          <ApplyBox ready={!!quote && current && !isFetching && fundPurpose.trim() !== ''} busy={apply.isPending} onApply={() => apply.mutate(undefined)}
            blocked={me && me.customerType !== 'CORPORATE' ? '기업대출은 법인 고객만 신청할 수 있습니다.' : undefined} />
          {me?.customerType === 'CORPORATE' && !fundPurpose.trim() && <p className="sub small">신청하려면 자금 용도를 입력하세요.</p>}
          <p className="sub small">온라인 신청은 담보 없이 접수합니다. 담보가 있다면 영업점에서 신청해 주세요. 실제 금리는 심사 결과에 따라 달라집니다.</p>
        </section>
      </div>
    </>
  )
}
