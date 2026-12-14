import { Alert, InputNumber, Table, Tag, Typography, type InputNumberProps } from 'antd'
import dayjs from 'dayjs'
import type { ReactNode } from 'react'
import type { History } from '../api/types'
import { useSession } from '../session'

export const won = (value?: number | null) => (value == null ? '-' : `${value.toLocaleString('ko-KR')}원`)

export const Won = ({ value }: { value?: number | null }) => <span className="num">{won(value)}</span>

const COLORS: Record<string, string> = {
  DRAFT: 'default', SUBMITTED: 'blue', SCREENING: 'processing', APPROVAL_PENDING: 'gold', APPROVED: 'green',
  CONDITIONAL: 'lime', REJECTED: 'red', CONTRACTED: 'purple', SIGNED: 'blue', ACTIVE: 'green', OVERDUE: 'red',
  TERMINATED: 'default', MATURED: 'purple', APPROVE: 'green', REJECT: 'red',
}

export function CodeTag({ group, code }: { group: string; code?: string }) {
  const { label } = useSession()
  return <Tag color={COLORS[code ?? '']}>{label(group, code)}</Tag>
}

/** 화면마다 이 단계에서 하는 일을 설명한다. */
export function Guide({ title, children }: { title: string; children: ReactNode }) {
  return <Alert type="info" showIcon closable title={title} description={children} style={{ marginBottom: 16 }} />
}

export function PageTitle({ children, extra }: { children: ReactNode; extra?: ReactNode }) {
  return (
    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16, gap: 16 }}>
      <Typography.Title level={3} style={{ margin: 0 }}>{children}</Typography.Title>
      {extra}
    </div>
  )
}

export function HistoryTable({ group, rows }: { group: string; rows: History[] }) {
  const { label } = useSession()
  return (
    <Table
      size="small" pagination={false} rowKey={(r) => r.createdAt + r.toStatus} dataSource={rows} scroll={{ x: 'max-content' }}
      columns={[
        { title: '기준일', dataIndex: 'baseDate' },
        { title: '변경', render: (_, r) => `${label(group, r.fromStatus)} → ${label(group, r.toStatus)}` },
        { title: '사유', dataIndex: 'reason', className: 'prewrap' },
        { title: '처리자', dataIndex: 'createdBy' },
        { title: '처리시각', render: (_, r) => dayjs(r.createdAt).format('YYYY-MM-DD HH:mm:ss') },
      ]}
    />
  )
}

/** 천 단위 구분 기호가 있는 원화 입력. */
export function MoneyInput(props: InputNumberProps<number>) {
  return (
    <InputNumber<number>
      min={0} precision={0} step={1000000} style={{ width: '100%' }} suffix="원" {...props}
      formatter={(v) => (v == null ? '' : String(v).replace(/\B(?=(\d{3})+(?!\d))/g, ','))}
      parser={(v) => Number((v ?? '').replace(/[^\d]/g, ''))}
    />
  )
}
