import { useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Form, Input, Radio } from 'antd'
import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router'
import { ApiError, api } from '../api/client'
import { usePortal } from './context'

const BASE = '/my/auth'

function useSignIn() {
  const client = useQueryClient()
  return async (id: string, password: string) => {
    await api.login(id, password, BASE)
    await client.invalidateQueries()
  }
}

export function LoginPage() {
  const { me } = usePortal()
  const state = useLocation().state as { from?: string } | null
  const signIn = useSignIn()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (me) return <Navigate to={state?.from ?? '/my/finance'} replace />
  const submit = async (v: { loginId: string; password: string }) => {
    setBusy(true)
    setError('')
    try {
      await signIn(v.loginId, v.password)
    } catch (e) {
      setError(e instanceof ApiError && e.status === 401 ? '아이디 또는 비밀번호가 맞지 않습니다.' : (e as Error).message)
      setBusy(false)
    }
  }
  return (
    <div className="my-narrow my-panel">
      <h2>로그인</h2>
      <Form layout="vertical" onFinish={submit} requiredMark={false}>
        <Form.Item name="loginId" label="아이디" rules={[{ required: true, message: '아이디를 입력하세요' }]}><Input autoComplete="username" autoFocus /></Form.Item>
        <Form.Item name="password" label="비밀번호" rules={[{ required: true, message: '비밀번호를 입력하세요' }]}><Input.Password autoComplete="current-password" /></Form.Item>
        {error && <Alert type="error" title={error} style={{ marginBottom: 16 }} />}
        <Button type="primary" htmlType="submit" block loading={busy}>로그인</Button>
      </Form>
      <p className="small sub" style={{ marginTop: 20 }}>처음이신가요? <Link to="/my/join" state={state}>회원가입</Link></p>
      <p className="small sub">직원이신가요? <a href="/">직원 화면</a></p>
    </div>
  )
}

interface JoinForm {
  customerType: string; customerName: string; idNo: string; phone: string; ceoName?: string; loginId: string; password: string
}

/** 숫자만 남겨 11자리에서 자르고 010-1234-5678 형태로 하이픈을 넣는다. */
function formatPhone(value = '') {
  const d = value.replace(/\D/g, '').slice(0, 11)
  if (d.length <= 3) return d
  if (d.length <= 7) return `${d.slice(0, 3)}-${d.slice(3)}`
  if (d.length === 10) return `${d.slice(0, 3)}-${d.slice(3, 6)}-${d.slice(6)}`
  return `${d.slice(0, 3)}-${d.slice(3, 7)}-${d.slice(7)}`
}

export function JoinPage() {
  const { me } = usePortal()
  const state = useLocation().state as { from?: string } | null
  const signIn = useSignIn()
  const [form] = Form.useForm<JoinForm>()
  const business = (Form.useWatch('customerType', form) ?? 'INDIVIDUAL') !== 'INDIVIDUAL'
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (me) return <Navigate to={state?.from ?? '/my/finance'} replace />
  const submit = async ({ loginId, password, ...customer }: JoinForm) => {
    setBusy(true)
    setError('')
    try {
      await api.post(`${BASE}/join`, { customer, loginId, password })
      await signIn(loginId, password)
    } catch (e) {
      setError((e as Error).message)
      setBusy(false)
    }
  }
  const required = (message: string) => [{ required: true, message }]
  return (
    <div className="my-narrow my-panel">
      <h2>회원가입</h2>
      <Alert type="warning" showIcon title="실제 주민번호나 사업자번호를 입력하지 마세요" description="본인확인은 흉내만 내는 가상 절차입니다." style={{ marginBottom: 20 }} />
      <Form form={form} layout="vertical" onFinish={submit} requiredMark={false} initialValues={{ customerType: 'INDIVIDUAL' }}>
        <Form.Item name="customerType" label="고객 유형">
          <Radio.Group options={[{ value: 'INDIVIDUAL', label: '개인' }, { value: 'SOLE', label: '개인사업자' }, { value: 'CORPORATE', label: '법인' }]} />
        </Form.Item>
        <Form.Item name="customerName" label={business ? '상호 또는 법인명' : '이름'} extra="영업점에 등록된 고객이면 같은 정보로 가입해야 기존 계약이 연결됩니다." rules={required('이름을 입력하세요')}><Input maxLength={100} /></Form.Item>
        <Form.Item name="idNo" label="가상 식별번호" extra={business ? '999로 시작하는 숫자 10자리' : 'V와 숫자 9자리'}
          rules={[{ required: true, pattern: business ? /^999\d{7}$/ : /^V\d{9}$/, message: '형식에 맞게 입력하세요' }]}>
          <Input maxLength={10} placeholder={business ? '9990000021' : 'V000000021'} />
        </Form.Item>
        {business && <Form.Item name="ceoName" label="대표자명" rules={required('대표자명을 입력하세요')}><Input maxLength={50} /></Form.Item>}
        <Form.Item name="phone" label="휴대전화 (가상번호)" normalize={formatPhone}
          rules={[{ required: true, pattern: /^01\d-\d{3,4}-\d{4}$/, message: '휴대전화 번호 10~11자리를 입력하세요' }]}>
          <Input inputMode="numeric" autoComplete="tel" placeholder="010-0000-0000" />
        </Form.Item>
        <Form.Item name="loginId" label="아이디" extra="영문 소문자와 숫자 4~20자" rules={[{ required: true, pattern: /^[a-z0-9]{4,20}$/, message: '형식에 맞게 입력하세요' }]}><Input autoComplete="username" /></Form.Item>
        <Form.Item name="password" label="비밀번호" extra="공백 없는 영문·숫자·기호 8자 이상" rules={[{ required: true, pattern: /^[\x21-\x7E]{8,64}$/, message: '형식에 맞게 입력하세요' }]}><Input.Password autoComplete="new-password" /></Form.Item>
        {error && <Alert type="error" title={error} style={{ marginBottom: 16 }} />}
        <Button type="primary" htmlType="submit" block loading={busy}>본인확인하고 가입</Button>
      </Form>
    </div>
  )
}
