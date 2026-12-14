import { useQuery } from '@tanstack/react-query'
import { Button, DatePicker, Form, Input, Modal, Select, Table, Tag } from 'antd'
import type { Dayjs } from 'dayjs'
import { useState } from 'react'
import { api } from '../api/client'
import type { Customer, CustomerType } from '../api/types'
import { Guide, PageTitle } from '../components/common'
import { useAction, useSession } from '../session'

interface CustomerForm {
  customerType: CustomerType; customerName: string; idNo: string; phone?: string; address?: string
  ceoName?: string; industry?: string; establishedDate?: Dayjs
}

export default function CustomersPage() {
  const { can, label, options, reference } = useSession()
  const [keyword, setKeyword] = useState('')
  const [open, setOpen] = useState(false)
  const [form] = Form.useForm<CustomerForm>()
  const type = Form.useWatch('customerType', form)
  const business = type !== 'INDIVIDUAL'
  const { data, isLoading } = useQuery({
    queryKey: ['customers', keyword],
    queryFn: () => api.get<Customer[]>(`/customers?keyword=${encodeURIComponent(keyword)}`),
  })
  const create = useAction(
    (v: CustomerForm) => api.post<Customer>('/customers', { ...v, establishedDate: v.establishedDate?.format('YYYY-MM-DD') }),
    '고객을 등록했습니다', () => { setOpen(false); form.resetFields() },
  )
  const consent = useAction((id: number) => api.post(`/customers/${id}/consents`), '신용정보 조회 동의를 등록했습니다')
  return (
    <>
      <PageTitle extra={can('SALES') && <Button type="primary" onClick={() => setOpen(true)}>고객 등록</Button>}>고객</PageTitle>
      <Guide title="고객 등록과 동의">
        신용조회에는 고객의 동의가 먼저 필요합니다. 유효한 동의가 없으면 심사 단계에서 조회가 막힙니다.
      </Guide>
      <Input.Search placeholder="고객명 또는 고객번호" allowClear onSearch={setKeyword} style={{ maxWidth: 320, marginBottom: 16 }} />
      <Table
        rowKey="customerId" loading={isLoading} dataSource={data} scroll={{ x: 'max-content' }}
        columns={[
          { title: '고객번호', dataIndex: 'customerNo' },
          { title: '유형', render: (_, r) => label('CUSTOMER_TYPE', r.customerType) },
          { title: '고객명', dataIndex: 'customerName' },
          { title: '가상 식별번호', dataIndex: 'maskedIdNo' },
          { title: '대표자', dataIndex: 'ceoName' },
          { title: '업종', dataIndex: 'industry' },
          {
            title: '조회 동의',
            render: (_, r) => r.consentExpiry && r.consentExpiry >= reference.businessDate
              ? <Tag color="green">{r.consentExpiry}까지</Tag> : <Tag>{r.consentExpiry ? '만료' : '없음'}</Tag>,
          },
          ...(can('SALES') ? [{
            title: '', render: (_: unknown, r: Customer) =>
              <Button size="small" onClick={() => consent.mutate(r.customerId)}>동의 등록</Button>,
          }] : []),
        ]}
      />
      <Modal title="고객 등록" open={open} onCancel={() => setOpen(false)} onOk={form.submit} okText="등록" confirmLoading={create.isPending}>
        <Form form={form} layout="vertical" onFinish={create.mutate} initialValues={{ customerType: 'CORPORATE' }}>
          <Form.Item name="customerType" label="고객 유형"><Select options={options('CUSTOMER_TYPE')} /></Form.Item>
          <Form.Item name="customerName" label={type === 'CORPORATE' ? '법인명' : '고객명'} rules={[{ required: true }]}><Input maxLength={100} /></Form.Item>
          <Form.Item
            name="idNo" label="가상 식별번호 (실제 번호를 입력하지 마세요)"
            extra="끝자리로 시나리오가 정해집니다. 0~4 정상, 5 자동이체 잔액부족, 6 저신용, 7 타사 연체, 8 휴업, 9 기관 응답지연"
            rules={[
              { required: true },
              { pattern: business ? /^999\d{7}$/ : /^V\d{9}$/, message: business ? '999로 시작하는 숫자 10자리' : 'V와 숫자 9자리' },
            ]}>
            <Input maxLength={10} placeholder={business ? '9990000001' : 'V000000001'} />
          </Form.Item>
          <Form.Item name="phone" label="연락처" rules={[{ pattern: /^[0-9-]*$/, message: '숫자와 - 만 입력하세요' }]}><Input maxLength={20} /></Form.Item>
          <Form.Item name="address" label="주소"><Input maxLength={200} /></Form.Item>
          {business && (
            <>
              <Form.Item name="ceoName" label="대표자명" rules={[{ required: true }]}><Input maxLength={50} /></Form.Item>
              <Form.Item name="industry" label="업종"><Input maxLength={100} /></Form.Item>
              <Form.Item name="establishedDate" label="설립일"><DatePicker style={{ width: '100%' }} /></Form.Item>
            </>
          )}
        </Form>
      </Modal>
    </>
  )
}
