import { Descriptions } from 'antd'
import type { LeaseTerms } from '../api/types'
import { Won } from './common'

export default function LeaseTermsView({ terms }: { terms: LeaseTerms }) {
  return (
    <Descriptions size="small" bordered column={{ xs: 1, md: 2 }} items={[
      { key: 1, label: '차량', children: terms.vehicleName },
      { key: 2, label: '판매사', children: terms.dealerName },
      { key: 3, label: '차량가 + 옵션 − 할인', children: <Won value={terms.vehiclePrice + terms.optionPrice - terms.discount} /> },
      { key: 4, label: '취득세', children: <Won value={terms.acquisitionTax} /> },
      { key: 5, label: '취득원가', children: <Won value={terms.acquisitionCost} /> },
      { key: 6, label: '선납금', children: <Won value={terms.prepayment} /> },
      { key: 7, label: '리스 이용금액', children: <strong><Won value={terms.acquisitionCost - terms.prepayment} /></strong> },
      { key: 8, label: '보증금', children: <Won value={terms.deposit} /> },
      { key: 9, label: '잔존가치', children: <Won value={terms.residualValue} /> },
      { key: 10, label: `견적 월리스료 (연 ${terms.quoteRate}%)`, children: <strong><Won value={terms.quotePayment} /></strong> },
    ]} />
  )
}
