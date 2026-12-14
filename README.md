# capital-clone

캐피탈 업무 이해하기

캐피탈사 직원이 쓰는 여신 업무를 상담부터 종결까지 직접 처리해 보는 학습용 시스템입니다. 기업금융(운전·시설자금 대출)과 차량리스(금융·운용)를 다룹니다. 외부기관 응답은 모두 가상 데이터입니다.

업무가 처음이라면 [입문 안내서(PDF)](docs/캐피탈-업무-이해하기.pdf)를 먼저 보세요. 고객 한 명의 리스가 상담에서 매각까지 가는 과정을 금액과 함께 설명합니다.

## 구성

| 구분 | 기술 |
|---|---|
| `backend/` | Java 17, Spring Boot 4.1, MyBatis, Flyway, Spring Security |
| `frontend/` | React, TypeScript, Vite, Ant Design |
| DB | Oracle Free (Docker) |

## 실행

Docker Desktop만 있으면 DB, 백엔드, 화면이 한 번에 뜹니다. PowerShell 기준입니다.

```powershell
Copy-Item .env.example .env         # 처음 한 번. 비밀번호를 바꿔 주세요
docker compose up -d --build --wait # http://localhost:5173
```

멈추기, 백업, 문제 해결은 [배포 방법](docs/배포.md)에 있습니다.

### 코드를 고치며 개발할 때

JDK 17과 Node.js 24가 필요합니다. 컨테이너는 DB만 켜고 나머지는 직접 실행합니다.

```powershell
docker compose stop frontend backend
docker compose up -d --wait oracle

cd backend
.\gradlew.bat bootRun          # http://localhost:8080

# 새 터미널
cd frontend
npm install                    # 처음 한 번
npm run dev                    # http://localhost:5173
```

테이블과 기초데이터는 백엔드가 처음 뜰 때 자동으로 만들어집니다.

## 화면

| 주소 | 사용자 | 내용 |
|---|---|---|
| `http://localhost:5173` | 직원 | 업무흐름도에서 시작해 단계별 화면으로 이동. 단계마다 "이 업무 이해하기" 설명이 있음 |
| `http://localhost:5173/my` | 고객 | 리스료·대출 계산, 가입, 신청, 전자서명, 납부, 중도해지 예상 금액 |

고객 계정은 `/my`에서 가입해 만듭니다. 직원 계정과 고객 계정은 서로의 API를 쓸 수 없습니다.

## 직원 계정

비밀번호는 모두 `.env`의 `DEMO_PASSWORD`입니다. 계정이 처음 만들어질 때의 값이 저장됩니다.

| 계정 | 직무 |
|---|---|
| `sales1` | 영업: 상담, 고객, 신청, 계약 |
| `screen1` | 심사 |
| `approve1` / `approve2` / `approve3` | 승인: 1억 이하 / 5억 이하 / 제한 없음 |
| `ops1` | 발주, 실행, 청구·수납, 연체, 해지, 만기, 물건관리, 매각, 수익보정, 일마감 |
| `admin` | 일마감 |

## 처음 해 볼 시나리오

1. `sales1`: 법인 고객 등록(가상번호 `9990000011`) → 동의 등록 → 기업금융 신청 → 접수
2. `screen1`: 외부정보 조회 → 의견 등록
3. `approve1`: 결재
4. `sales1`: 계약 체결
5. `ops1`: 대출 실행 → 일마감 1개월(자동이체 끔) → 수납 → 전표 확인 → 중도해지

리스는 5번에서 실행 전에 차량 발주와 인수 검수를 먼저 합니다. 자세한 순서는 입문 안내서의 "직접 해 보기"에 있습니다.

가상 식별번호 끝자리를 바꾸면 다른 상황을 볼 수 있습니다.

| 끝자리 | 상황 |
|---|---|
| 0~4 | 정상 |
| 5 | 심사는 정상, 자동이체는 잔액부족(연체 실습) |
| 6 / 7 / 8 | 저신용 / 타사 연체 / 휴업(사업자) |
| 9 | 외부기관 응답지연 |

## 코드에서 중요한 부분

경로는 `backend/src/main/java/com/capital/` 기준이고, 요청은 모두 Controller → Service → Mapper(`resources/mapper/*.xml`) 순서로 지나갑니다.

| 패키지 | 맡은 일 |
|---|---|
| `consulting`, `application` | 상담, 견적, 신청 |
| `screening` | 외부조회, 심사의견, 전결 |
| `contract` | 계약 체결, 스케줄, 상태 변경 |
| `asset` | 발주, 검수, 물건관리, 매각 |
| `servicing` | 실행, 수납, 해지·만기, 일마감 |
| `workflow` | 단계별 건수, 청구서, 독촉, 수익보정, 진행 과정 |
| `calculation` | DB를 쓰지 않는 순수 계산 |
| `accounting` | 계정과목, 전표 |
| `external` | 외부기관 인터페이스와 가상 구현 |
| `portal` | 고객 화면 전용 API |

### 1. 상태는 정해진 길로만 움직인다: [`common/StatusTransition`](backend/src/main/java/com/capital/common/StatusTransition.java)

```java
SUBMITTED, Set.of(SCREENING),
SCREENING, Set.of(APPROVAL_PENDING, REJECTED),
APPROVAL_PENDING, Set.of(APPROVED, CONDITIONAL, REJECTED),
```

심사 없이 승인하거나 부결된 건을 계약하는 일을 막습니다. 규칙이 한 곳에 있어서 업무 순서를 알고 싶을 때 가장 먼저 볼 파일입니다. 바뀐 내역은 `STATUS_HISTORY`에 남습니다.

### 2. 심사 권고와 직무 분리: [`screening/ScreeningService`](backend/src/main/java/com/capital/screening/ScreeningService.java)

- `start`: 조회 동의를 확인한 뒤 신용, 타사 대출, 소득을 조회하고 권고를 만듭니다. 부결 사유가 하나라도 있으면 부결, 주의 사유만 있으면 조건부입니다.
- `opinion`: 심사 담당의 의견을 저장하고, 금액에 맞는 전결 단계를 정합니다.
- `decide`: 신청한 사람, 심사한 사람, 전결권이 부족한 사람의 결재를 막습니다.

```java
requireDifferentPerson(screening.screenerId(), user, "심사 담당자는 본인이 심사한 건을 승인할 수 없습니다.");
BusinessException.require(user.employee().approvalLevel() >= approval.requiredLevel(), ...);
```

### 3. 월 납입액 계산: [`calculation/ScheduleCalculator`](backend/src/main/java/com/capital/calculation/ScheduleCalculator.java)

```java
BigDecimal present = principal.subtract(residual.multiply(discount, Money.MC));
return Money.won(present.multiply(i, Money.MC).divide(BigDecimal.ONE.subtract(discount), Money.MC));
```

대출과 리스가 같은 식을 씁니다. 대출은 잔존가치(`residual`)가 0이고, 리스는 잔존가치를 남기고 나머지만 나눠 냅니다. 금액은 오차가 없도록 `BigDecimal`로 계산하고 원 미만은 버리며, 그 차이는 마지막 회차에서 맞춥니다.

### 4. 실행은 한 번만, 한 묶음으로: [`servicing/ExecutionService`](backend/src/main/java/com/capital/servicing/ExecutionService.java)

`execute` 하나가 실행 업무 전체입니다.

1. 계약 행을 잠그고 실행대기 상태인지 확인
2. 리스면 발주와 검수를 마쳤는지 확인하고 선급금을 가져옴
3. 계좌와 보험 확인
4. 회차표 저장
5. 돈 지급(리스는 선급금을 뺀 잔금), 차량 등록
6. 전표를 만들고 상태를 정상으로 변경

DB 작업은 한 트랜잭션이라 중간에 실패하면 함께 취소됩니다. 여기서는 은행이 가상이라 충분하지만, 실제 은행 이체는 DB와 함께 취소되지 않으므로 이체 결과 확인과 취소 절차가 따로 필요합니다.

### 5. 받은 돈을 채우는 순서: [`calculation/ReceiptAllocator`](backend/src/main/java/com/capital/calculation/ReceiptAllocator.java)

```java
left = take(left, late, row.seq(), AllocationKind.LATE, allocations);
left = take(left, row.unpaidInterest(), row.seq(), AllocationKind.INTEREST, allocations);
left = take(left, row.unpaidPrincipal(), row.seq(), AllocationKind.PRINCIPAL, allocations);
```

비용을 먼저 채우고, 오래된 회차부터 연체이자 → 이자 → 원금 순으로 채웁니다. 일부만 낸 고객의 남은 빚이 이 순서로 정해집니다. 저장과 전표는 [`servicing/ReceiptService`](backend/src/main/java/com/capital/servicing/ReceiptService.java)가 맡고, 요청마다 다른 키를 저장해 같은 납부가 두 번 처리되지 않게 합니다.

### 6. 모든 돈은 전표로 남는다: [`accounting/JournalService`](backend/src/main/java/com/capital/accounting/JournalService.java)

```java
if (entry.difference().signum() != 0) {
    throw new IllegalStateException("차변과 대변이 일치하지 않습니다: " + entry.lines());
}
```

차변과 대변이 다르면 예외가 나서 업무까지 취소됩니다. `Propagation.MANDATORY`라서 업무 트랜잭션 밖에서는 전표를 만들 수 없습니다. 같은 월 납입액도 상품마다 다르게 적는 부분은 `ReceiptService.creditInstallment`에 있습니다.

| 상품 | 월 납입액을 받으면 |
|---|---|
| 대출, 금융리스 | 원금은 채권 감소, 이자만 수익 |
| 운용리스 | 전액 수익. 대신 감가상각비를 따로 기록 |

### 7. 하루를 넘기는 일마감: [`servicing/DailyClosingService`](backend/src/main/java/com/capital/servicing/DailyClosingService.java)

업무 날짜는 PC 시계가 아니라 `BUSINESS_DATE` 값입니다. 목표일까지 하루씩 넘기며 매일 다음을 처리합니다.

미수수익 되돌림 → 운용리스 감가상각 → 자동이체 → 연체 전환

자동이체 다음에 연체를 판단해야 그날 낸 사람이 연체로 잡히지 않습니다. 결산 때 미수수익을 잡는 쪽은 [`workflow/AccrualService`](backend/src/main/java/com/capital/workflow/AccrualService.java)입니다.

### 8. 중도해지 정산: [`calculation/TerminationCalculator`](backend/src/main/java/com/capital/calculation/TerminationCalculator.java)

`미도래 원금 + 미납금 + 경과이자 + 수수료 − 보증금 − 반납차량 평가액`입니다. 수수료는 남은 기간에 비례해 줄고, 결과가 음수면 고객에게 돌려줍니다.

### 9. 가상 외부기관: [`external/ExternalGateway`](backend/src/main/java/com/capital/external/ExternalGateway.java)

업무 코드는 `CreditBureauClient` 같은 인터페이스만 알고, 응답은 `external/mock`이 만듭니다. [`MockData`](backend/src/main/java/com/capital/external/mock/MockData.java)가 번호 끝자리로 상황을 정하고, 같은 고객에게는 항상 같은 값을 줍니다. 모든 호출은 `ExternalGateway`를 지나며 번호를 가려 기록합니다. 업무가 취소되어도 호출 기록은 남습니다.

### 10. 고객과 직원의 분리: [`auth/SecurityConfig`](backend/src/main/java/com/capital/auth/SecurityConfig.java)

```java
http.securityMatcher("/api/my/**")...anyRequest().hasRole("CUSTOMER")   // 고객
http...anyRequest().hasAnyRole(STAFF)                                   // 직원
```

보안 설정을 둘로 나눠 직원 계정으로 고객 API를, 고객 계정으로 직원 API를 쓸 수 없습니다. [`portal/PortalService`](backend/src/main/java/com/capital/portal/PortalService.java)는 본인 건인지 먼저 확인하고, 남의 건은 "찾을 수 없음"으로 답합니다.

### 11. 화면

| 파일(`frontend/src/`) | 내용 |
|---|---|
| [`App.tsx`](frontend/src/App.tsx) | 메뉴와 주소 |
| [`pages/FlowPage.tsx`](frontend/src/pages/FlowPage.tsx) | 업무흐름도와 단계별 건수 |
| [`pages/work/`](frontend/src/pages/work) | 단계별 업무 화면 |
| [`guide/content.ts`](frontend/src/guide/content.ts) | "이 업무 이해하기" 설명 |
| [`components/Journey.tsx`](frontend/src/components/Journey.tsx) | 계약의 진행 과정 |
| [`portal/`](frontend/src/portal) | 고객 화면 |
| [`api/client.ts`](frontend/src/api/client.ts) | 서버 호출 |

### 처음 읽는 순서

`StatusTransition` → `ScreeningService` → `ExecutionService` → `ReceiptService` → `DailyClosingService` 순서로 보면 업무 흐름과 같습니다. 전 과정을 실제로 실행하는 [`BusinessFlowTest`](backend/src/test/java/com/capital/BusinessFlowTest.java)를 함께 보면 이해가 빠릅니다.

## 테스트

```powershell
cd backend
.\gradlew.bat test             # Docker 필요. 별도 Oracle을 띄우므로 개발 DB에 영향이 없습니다
```

## 문서

- [배포 방법](docs/배포.md): 실행, 백업, 문제 해결
- [입문 안내서(PDF)](docs/캐피탈-업무-이해하기.pdf): 원본은 `docs/guide/guide.html`. 화면에서 이 파일을 열기 때문에 이름을 바꾸면 프론트 빌드가 깨집니다
- [업무 흐름과 용어](docs/업무흐름.md)
- [계산식과 분개](docs/계산과-회계.md)
- [데이터 모델](docs/데이터모델.md)

## 개발 DB 초기화

`docker compose down -v`는 입력한 데이터를 모두 지웁니다. 기준일을 되돌리고 싶을 때 사용합니다.
