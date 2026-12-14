import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Checkbox, DatePicker, Flex, Form, Table, Tag } from 'antd'
import dayjs, { type Dayjs } from 'dayjs'
import { useState } from 'react'
import { api } from '../api/client'
import type { ClosingResult, ExternalCall } from '../api/types'
import { Guide, PageTitle, Won } from '../components/common'
import JournalTable from '../components/JournalTable'
import StageGuide from '../components/StageGuide'
import { useAction, useSession } from '../session'

export function ClosingPage() {
  const { reference, can } = useSession()
  const today = dayjs(reference.businessDate)
  const [result, setResult] = useState<ClosingResult>()
  const [form] = Form.useForm()
  const close = useAction(
    (v: { targetDate: Dayjs; autoDebit: boolean }) =>
      api.post<ClosingResult>('/closing', { targetDate: v.targetDate.format('YYYY-MM-DD'), autoDebit: v.autoDebit }),
    '일마감을 완료했습니다', (r) => { setResult(r); form.resetFields() },
  )
  // 되돌릴 수 없는 작업이라 Enter로 제출되지 않도록 form 태그를 쓰지 않는다.
  return (
    <>
      <PageTitle>일마감</PageTitle>
      <Guide title="이 단계에서 하는 일">
        업무 기준일을 하루씩 넘기며 미수수익 되돌림, 운용리스 감가상각, 자동이체 출금, 연체 전환을 차례로 처리합니다. 되돌릴 수 없으며, 연체를 실습하려면 자동이체를 끄세요.
      </Guide>
      <Card title={`현재 기준일 ${reference.businessDate}`} style={{ maxWidth: 480 }}>
        {!can('OPERATIONS', 'ADMIN') ? '운영 담당자 또는 관리자만 처리할 수 있습니다.' : (
          <Form form={form} component={false} layout="vertical" onFinish={close.mutate} initialValues={{ autoDebit: true }}>
            <Form.Item name="targetDate" label="목표 기준일 (최대 400일 뒤)" rules={[{ required: true, message: '날짜를 선택하세요' }]}>
              <DatePicker style={{ width: '100%' }} minDate={today.add(1, 'day')} maxDate={today.add(400, 'day')} presets={[
                { label: '1일 뒤', value: today.add(1, 'day') }, { label: '1개월 뒤', value: today.add(1, 'month') },
                { label: '12개월 뒤', value: today.add(12, 'month') },
              ]} />
            </Form.Item>
            <Form.Item name="autoDebit" valuePropName="checked"><Checkbox>납입일에 자동이체 출금</Checkbox></Form.Item>
            <Button type="primary" onClick={form.submit} loading={close.isPending}>마감 실행</Button>
          </Form>
        )}
      </Card>
      {result && (
        <Alert type="success" style={{ marginTop: 16, maxWidth: 480 }} title={`${result.days}일 마감 완료, 기준일 ${result.businessDate}`}
          description={`자동이체 성공 ${result.debited}건, 실패 ${result.debitFailed}건, 신규 연체 ${result.newOverdue}건`} />
      )}
    </>
  )
}

export function JournalsPage() {
  return (
    <>
      <PageTitle>회계정보</PageTitle>
      <StageGuide stage="accounting" />
      <Card><JournalTable /></Card>
    </>
  )
}

export function ExternalCallsPage() {
  const { data, isLoading } = useQuery({ queryKey: ['external-calls'], queryFn: () => api.get<ExternalCall[]>('/external-calls') })
  return (
    <>
      <PageTitle>외부기관 호출</PageTitle>
      <Guide title="가상 데이터">실제 기관에 연결하지 않습니다. 실패한 호출도 기록되며, 식별번호는 끝 두 자리만 남깁니다.</Guide>
      <Table rowKey="logId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }} columns={[
        { title: '시각', render: (_, r) => dayjs(r.createdAt).format('YYYY-MM-DD HH:mm:ss') },
        { title: '기관', dataIndex: 'institution' }, { title: '업무', dataIndex: 'operation' }, { title: '대상', dataIndex: 'subject' },
        { title: '결과', render: (_, r) => <Tag color={r.success ? 'green' : 'red'}>{r.success ? '성공' : '실패'}</Tag> },
        { title: '응답', render: (_, r) => <div style={{ maxWidth: 520, overflowWrap: 'anywhere', whiteSpace: 'normal' }}>{r.responseSummary}</div> },
        { title: '요청자', dataIndex: 'createdBy' },
      ]} />
    </>
  )
}

export function ProductsPage() {
  const { reference, label } = useSession()
  return (
    <Flex vertical gap={16}>
      <PageTitle>상품·전결 기준</PageTitle>
      <Guide title="모두 학습용 가정값입니다">실제 금리, 수수료, 전결 금액은 회사마다 다릅니다. DB의 기준 테이블에서 바꿀 수 있습니다.</Guide>
      <Card title="상품">
        <Table size="small" pagination={false} rowKey="productCode" dataSource={reference.products} scroll={{ x: 'max-content' }} columns={[
          { title: '상품', dataIndex: 'productName' }, { title: '구분', render: (_, r) => label('PRODUCT_TYPE', r.productType) },
          { title: '최소금액', align: 'right', render: (_, r) => <Won value={r.minAmount} /> },
          { title: '최대금액', align: 'right', render: (_, r) => <Won value={r.maxAmount} /> },
          { title: '기간', render: (_, r) => `${r.minTerm}~${r.maxTerm}개월` },
          { title: '등급별 금리', render: (_, r) => reference.rates.filter((x) => x.productCode === r.productCode).map((x) => `${x.gradeFrom}~${x.gradeTo}등급 ${x.rate}%`).join(', ') },
          { title: '해지수수료율', align: 'right', render: (_, r) => `${r.terminationFeeRate}%` },
        ]} />
      </Card>
      <Card title="전결 규정">
        <Table size="small" pagination={false} rowKey="approvalLevel" dataSource={reference.authorities} columns={[
          { title: '전결권자', dataIndex: 'levelName' },
          { title: '승인 가능 금액', align: 'right', render: (_, r) => (r.maxAmount > 1e14 ? '제한 없음' : <><Won value={r.maxAmount} /> 이하</>) },
        ]} />
      </Card>
    </Flex>
  )
}
