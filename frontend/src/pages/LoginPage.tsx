import { useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Flex, Form, Input, Select } from 'antd'
import { useState } from 'react'
import { ApiError, api } from '../api/client'

const ACCOUNTS = [
  ['sales1', '영업담당'], ['screen1', '심사담당'], ['approve1', '심사팀장 (1억 이하)'], ['approve2', '심사본부장 (5억 이하)'],
  ['approve3', '여신위원장 (제한 없음)'], ['ops1', '운영담당 (실행·수납)'], ['admin', '관리자 (일마감)'],
]

export default function LoginPage() {
  const client = useQueryClient()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const login = async ({ username, password }: { username: string; password: string }) => {
    setBusy(true)
    try {
      await api.login(username, password)
      await client.resetQueries()
    } catch (e) {
      setError(e instanceof ApiError && e.status === 401 ? '비밀번호가 맞지 않습니다.' : (e as Error).message)
      setBusy(false)
    }
  }
  return (
    <Flex justify="center" align="center" style={{ minHeight: '100vh', padding: 16, background: '#f5f7fa' }}>
      <Card title="캐피탈 여신업무 학습 시스템" style={{ width: 400 }}>
        <Form layout="vertical" onFinish={login} initialValues={{ username: 'sales1' }}>
          <Form.Item name="username" label="직원" extra="업무 단계마다 담당 직원으로 바꿔 로그인합니다.">
            <Select options={ACCOUNTS.map(([value, text]) => ({ value, label: `${text} · ${value}` }))} />
          </Form.Item>
          <Form.Item name="password" label="비밀번호" extra=".env 파일의 DEMO_PASSWORD 값입니다."
            rules={[{ required: true, message: '비밀번호를 입력하세요' }]}>
            <Input.Password autoFocus autoComplete="current-password" />
          </Form.Item>
          {error && <Alert type="error" title={error} style={{ marginBottom: 16 }} />}
          <Button type="primary" htmlType="submit" block loading={busy}>로그인</Button>
        </Form>
        <a href="/my" style={{ display: 'block', marginTop: 16, textAlign: 'center' }}>고객 화면으로 가기</a>
      </Card>
    </Flex>
  )
}
