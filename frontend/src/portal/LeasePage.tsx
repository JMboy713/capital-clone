import { useQuery } from '@tanstack/react-query'
import { Form, Input, Radio, Slider } from 'antd'
import { useNavigate } from 'react-router'
import { api } from '../api/client'
import type { LeaseQuote } from '../api/types'
import { MoneyInput, won } from '../components/common'
import { useAction } from '../session'
import { useDebounced, useDraft, usePortal } from './context'
import { ApplyBox, Rows } from './parts'
import type { MyApplication } from './types'

const INITIAL = {
  productCode: 'LS-OPERATING', vehicleName: '', dealerName: '', vehiclePrice: 40000000 as number | null, termMonths: 36,
  prepayment: 10, deposit: 10, residual: 40,
}
const RATIOS = [
  ['prepayment', '선납금', 30, '먼저 내는 리스료입니다. 돌려받지 않는 대신 매달 내는 돈이 줄어듭니다.'],
  ['deposit', '보증금', 30, '맡겨 두는 돈입니다. 계약이 끝날 때 정산합니다.'],
  ['residual', '잔존가치', 60, '만기에 남는 차량 가치입니다. 높을수록 월 리스료는 낮고, 인수할 때 낼 돈은 커집니다.'],
] as const

export default function LeasePage() {
  const { info } = usePortal()
  const navigate = useNavigate()
  const [draft, update] = useDraft('my-lease', INITIAL)
  const price = draft.vehiclePrice ?? 0
  const portion = (percent: number) => Math.floor((price * percent) / 100 / 10000) * 10000
  const terms = {
    productCode: draft.productCode, vehiclePrice: price, optionPrice: 0, discount: 0, termMonths: draft.termMonths,
    prepayment: portion(draft.prepayment), deposit: portion(draft.deposit), residualValue: portion(draft.residual),
  }
  const key = useDebounced(JSON.stringify(terms))
  const current = key === JSON.stringify(terms)
  // 차량 이름은 금액에 영향이 없으므로 계산에는 고정된 이름을 보낸다.
  const { data: quote, error, isFetching } = useQuery({
    queryKey: ['my', 'lease-quote', key], enabled: JSON.parse(key).vehiclePrice > 0, staleTime: Infinity,
    queryFn: () => api.post<LeaseQuote>('/my/public/lease-quote', { ...JSON.parse(key), vehicleName: '견적 차량', dealerName: '미정' }),
  })
  const apply = useAction(
    () => api.post<MyApplication>('/my/applications/lease', {
      quote: { ...terms, vehicleName: draft.vehicleName.trim(), dealerName: draft.dealerName.trim() }, creditConsent: true,
    }),
    '신청했습니다', (a) => { sessionStorage.removeItem('my-lease'); navigate(`/my/applications/${a.applicationId}`) },
  )
  const products = info.products.filter((p) => p.productType !== 'CORPORATE_LOAN')
  const named = draft.vehicleName.trim() !== '' && draft.dealerName.trim() !== ''
  return (
    <>
      <h1>월 리스료 계산</h1>
      <div className="my-split">
        <div className="my-panel">
          <Form layout="vertical" component="div">
            <Form.Item label="리스 종류" extra={draft.productCode === 'LS-OPERATING' ? '빌려 타는 방식에 가깝습니다. 만기 반납이 쉽습니다.' : '할부로 사는 방식에 가깝습니다. 반납할 때 차량 시세가 잔존가치보다 낮으면 차액을 냅니다.'}>
              <Radio.Group value={draft.productCode} onChange={(e) => update({ productCode: e.target.value })} options={products.map((p) => ({ value: p.productCode, label: p.productName.replace('자동차 ', '') }))} />
            </Form.Item>
            <Form.Item label="차량" htmlFor="vehicleName"><Input id="vehicleName" maxLength={100} placeholder="예: 가상 세단 2.0" value={draft.vehicleName} onChange={(e) => update({ vehicleName: e.target.value })} /></Form.Item>
            <Form.Item label="판매사" htmlFor="dealerName"><Input id="dealerName" maxLength={100} placeholder="예: 가상모터스 강남점" value={draft.dealerName} onChange={(e) => update({ dealerName: e.target.value })} /></Form.Item>
            <Form.Item label="차량 가격 (부가세 포함)" htmlFor="vehiclePrice"><MoneyInput id="vehiclePrice" max={300000000} value={draft.vehiclePrice} onChange={(v) => update({ vehiclePrice: v })} /></Form.Item>
            <Form.Item label="이용 기간">
              <Radio.Group value={draft.termMonths} onChange={(e) => update({ termMonths: e.target.value })} options={[24, 36, 48, 60].map((m) => ({ value: m, label: `${m}개월` }))} />
            </Form.Item>
            {RATIOS.map(([name, label, max, help]) => (
              <Form.Item key={name} label={`${label} ${draft[name]}% · ${won(portion(draft[name]))}`} extra={help}>
                <Slider min={0} max={max} step={5} value={draft[name]} onChange={(v) => update({ [name]: v })} ariaLabelForHandle={label} />
              </Form.Item>
            ))}
          </Form>
        </div>
        <section className="my-quote" aria-live="polite" style={{ display: 'grid', gap: 20 }}>
          {error ? <p>{error.message}</p> : !quote ? <p>{price ? '계산하고 있습니다.' : '차량 가격을 입력하면 월 리스료를 계산합니다.'}</p> : (
            <>
              <div><p className="sub">예상 월 리스료</p><p className="amount">{won(quote.terms.quotePayment)}</p></div>
              <Rows items={[
                ['취득세 포함 차량 원가', won(quote.terms.acquisitionCost)], ['리스 이용금액', won(quote.financedAmount)],
                ['처음 내는 돈 (선납금 + 보증금)', won(quote.terms.prepayment + quote.terms.deposit)],
                ['만기에 인수할 때 낼 돈', won(quote.terms.residualValue)], ['예상 금리', `연 ${quote.terms.quoteRate}%`],
              ]} />
            </>
          )}
          <ApplyBox ready={!!quote && current && !isFetching && named} busy={apply.isPending} onApply={() => apply.mutate(undefined)} />
          {!named && <p className="sub small">신청하려면 차량과 판매사를 입력하세요.</p>}
          <p className="sub small">실제 금리와 월 리스료는 심사 결과에 따라 달라집니다. 자동차세와 보험료는 포함하지 않았습니다.</p>
        </section>
      </div>
    </>
  )
}
