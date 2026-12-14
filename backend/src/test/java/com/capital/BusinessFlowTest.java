package com.capital;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 화면이 부르는 API로 신청부터 종결까지 처리한다. 실제 Oracle에서 실행된다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BusinessFlowTest {
    private static final AtomicInteger SERIAL = new AtomicInteger(100000);

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    UserDetailsService users;
    @Autowired
    JdbcTemplate jdbc;

    record Response(int status, JsonNode body) {
        JsonNode ok() {
            assertEquals(200, status, () -> String.valueOf(body));
            return body;
        }

        void fails(int expected, String message) {
            assertEquals(expected, status, () -> String.valueOf(body));
            assertTrue(body.path("detail").asString().contains(message), () -> body.toString());
        }
    }

    private Response send(MockHttpServletRequestBuilder request, String login) {
        try {
            MvcResult r = mvc.perform(request.with(user(users.loadUserByUsername(login))).with(csrf())).andReturn();
            String text = r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            return new Response(r.getResponse().getStatus(), text.isBlank() ? null : json.readTree(text));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Response call(String login, String path, String body) {
        return send(post("/api" + path).contentType(MediaType.APPLICATION_JSON).content(body), login);
    }

    private JsonNode read(String login, String path) {
        return send(get("/api" + path), login).ok();
    }

    /** 시나리오는 식별번호 끝자리로 정해진다. */
    private long customer(String type, int scenario) {
        String id = (type.equals("INDIVIDUAL") ? "V00" : "999") + SERIAL.incrementAndGet() + scenario;
        long customerId = call("sales1", "/customers", """
                {"customerType":"%s","customerName":"테스트고객","idNo":"%s","ceoName":"홍길동"}""".formatted(type, id))
                .ok().get("customerId").asLong();
        call("sales1", "/customers/" + customerId + "/consents", "{}").ok();
        return customerId;
    }

    private long corporate(int scenario, long amount, int months, String method) {
        long id = call("sales1", "/applications/corporate", """
                {"customerId":%d,"productCode":"CL-WORK","requestAmount":%d,"termMonths":%d,"fundPurpose":"원자재 구입",
                 "repaymentMethod":"%s","collaterals":[{"collateralType":"REAL_ESTATE","description":"가상 공장",
                 "appraisedValue":%d,"priorLien":0}],"guarantors":[]}"""
                .formatted(customer("CORPORATE", scenario), amount, months, method, amount * 2)).ok()
                .get("applicationId").asLong();
        call("sales1", "/applications/" + id + "/submit", "{}").ok();
        return id;
    }

    private long lease(String product, int scenario, int months, long deposit, long residual) {
        long id = call("sales1", "/applications/lease", """
                {"customerId":%d,"quote":{"productCode":"%s","vehicleName":"가상 세단","dealerName":"가상모터스",
                 "vehiclePrice":50000000,"optionPrice":0,"discount":0,"prepayment":5000000,"deposit":%d,
                 "residualValue":%d,"termMonths":%d}}"""
                .formatted(customer("INDIVIDUAL", scenario), product, deposit, residual, months)).ok()
                .get("applicationId").asLong();
        call("sales1", "/applications/" + id + "/submit", "{}").ok();
        return id;
    }

    /** 심사, 승인, 계약까지 진행하고 계약번호를 돌려준다. */
    private long contract(long applicationId) {
        JsonNode s = call("screen1", "/applications/" + applicationId + "/screening", "{}").ok().get("screening");
        call("screen1", "/applications/" + applicationId + "/opinion", """
                {"opinion":"APPROVE","text":"양호","approvedAmount":%s,"approvedRate":%s}"""
                .formatted(s.get("suggestedLimit").asString(), s.get("suggestedRate").asString())).ok();
        call("approve3", "/applications/" + applicationId + "/approval", """
                {"approved":true,"text":"승인"}""").ok();
        return call("sales1", "/contracts", """
                {"applicationId":%d,"bankName":"가상은행","accountNo":"000-111-222333","conditionsConfirmed":false}""".formatted(applicationId)).ok()
                .get("contractId").asLong();
    }

    private long executed(long applicationId) {
        long id = contract(applicationId);
        if (!detail(id).get("contract").get("productType").asString().equals("CORPORATE_LOAN")) {
            deliver(id, 5_000_000);
        }
        call("ops1", "/contracts/" + id + "/execution", "{}").ok();
        return id;
    }

    private Response order(long contractId, long advance) {
        return call("ops1", "/assets/" + contractId + "/order", """
                {"expectedDate":"%s","advanceAmount":%d}""".formatted(today(), advance));
    }

    private void deliver(long contractId, long advance) {
        assertEquals(204, order(contractId, advance).status());
        assertEquals(204, call("ops1", "/assets/" + contractId + "/inspection", "{\"note\":\"이상 없음\"}").status());
    }

    private LocalDate today() {
        return LocalDate.parse(read("ops1", "/reference").get("businessDate").asString());
    }

    private Response expense(long contractId, String kind, String bearer, long amount, String key) {
        return call("ops1", "/assets/" + contractId + "/expenses", """
                {"kind":"%s","bearer":"%s","payee":"가상업체","amount":%d,"description":"테스트","requestKey":"%s"}"""
                .formatted(kind, bearer, amount, key));
    }

    private JsonNode detail(long contractId) {
        return read("ops1", "/contracts/" + contractId);
    }

    private String status(long contractId) {
        return detail(contractId).get("contract").get("status").asString();
    }

    private JsonNode closeTo(LocalDate date, boolean autoDebit) {
        return call("ops1", "/closing", """
                {"targetDate":"%s","autoDebit":%s}""".formatted(date, autoDebit)).ok();
    }

    private LocalDate dueDate(long contractId, int index) {
        return LocalDate.parse(detail(contractId).get("schedule").get(index).get("dueDate").asString());
    }

    private Response receive(long contractId, long amount, String key) {
        return call("ops1", "/contracts/" + contractId + "/receipts", """
                {"amount":%d,"requestKey":"%s"}""".formatted(amount, key));
    }

    private long due(long contractId) {
        return detail(contractId).get("due").get("total").asLong();
    }

    /** 만기일까지 자동이체로 납부한다. 일마감 한 번의 한도는 400일이다. */
    private void payUntilEnd(long contractId) {
        int last = detail(contractId).get("schedule").size() - 1;
        LocalDate end = dueDate(contractId, last);
        LocalDate now = LocalDate.parse(read("ops1", "/reference").get("businessDate").asString());
        while (now.isBefore(end)) {
            now = now.plusDays(400).isBefore(end) ? now.plusDays(400) : end;
            closeTo(now, true);
        }
    }

    /** 계정별 잔액(차변 - 대변). */
    private long balance(long contractId, String accountCode) {
        return jdbc.queryForObject("""
                SELECT NVL(SUM(DECODE(L.SIDE, 'DEBIT', L.AMOUNT, -L.AMOUNT)), 0) FROM JOURNAL J
                JOIN JOURNAL_LINE L ON L.JOURNAL_ID = J.JOURNAL_ID WHERE J.CONTRACT_ID = ? AND L.ACCOUNT_CODE = ?""",
                Long.class, contractId, accountCode);
    }

    private void assertAccountsClosed(long contractId, String... codes) {
        for (String code : codes) {
            assertEquals(0, balance(contractId, code), "계정 잔액이 남음: " + code);
        }
    }

    @AfterEach
    void 모든_전표는_차변과_대변이_같다() {
        assertEquals(0, jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT JOURNAL_ID FROM JOURNAL_LINE GROUP BY JOURNAL_ID
                HAVING SUM(DECODE(SIDE, 'DEBIT', AMOUNT, -AMOUNT)) <> 0)""", Integer.class));
    }

    @Test
    void 상담에서_신청으로_이어지고_조건표를_비교한다() {
        String quote = """
                {"productCode":"LS-OPERATING","vehicleName":"가상 세단","dealerName":"가상모터스","vehiclePrice":50000000,
                 "optionPrice":0,"discount":0,"prepayment":5000000,"deposit":5000000,"residualValue":25000000,"termMonths":36}""";
        JsonNode cells = call("sales1", "/consultations/condition-table", quote).ok();
        assertEquals(20, cells.size());
        for (JsonNode cell : cells) {
            if (cell.get("termMonths").asInt() == 36 && cell.get("residualPercent").asInt() == 50) {
                assertEquals(880_497, cell.get("payment").asLong());
            }
        }
        long id = call("sales1", "/consultations", "{\"customerId\":" + customer("INDIVIDUAL", 1) + ",\"quote\":" + quote + "}")
                .ok().get("consultationId").asLong();
        JsonNode app = call("sales1", "/consultations/" + id + "/application", "{}").ok();
        assertEquals("DRAFT", app.get("status").asString());
        call("sales1", "/consultations/" + id + "/application", "{}").fails(409, "이미 신청");
    }

    @Test
    void 리스는_발주와_검수를_마쳐야_실행되고_선급금은_잔금에서_빠진다() {
        long id = contract(lease("LS-OPERATING", 1, 24, 0, 25_000_000));
        call("ops1", "/contracts/" + id + "/execution", "{}").fails(422, "인수 검수");
        order(id, 50_000_000).fails(422, "차량대금보다");
        assertEquals(204, order(id, 5_000_000).status());
        order(id, 5_000_000).fails(422, "이미 발주");
        assertEquals(5_000_000, balance(id, "1330"));
        call("ops1", "/contracts/" + id + "/execution", "{}").fails(422, "인수 검수");
        assertEquals(204, call("ops1", "/assets/" + id + "/inspection", "{\"note\":\"이상 없음\"}").status());
        call("ops1", "/contracts/" + id + "/execution", "{}").ok();
        assertAccountsClosed(id, "1330");
        assertEquals(48_181_818, jdbc.queryForObject("SELECT AMOUNT FROM DISBURSEMENT WHERE CONTRACT_ID = ?", Long.class, id));
        order(contract(corporate(1, 50_000_000, 12, "ANNUITY")), 0).fails(422, "리스 계약만");

        JsonNode journey = read("ops1", "/work/contracts/" + id + "/journey");
        StringBuilder kinds = new StringBuilder();
        for (JsonNode step : journey) {
            if (step.get("kind").asString().equals("DISBURSE")) {
                // 잔금 48,181,818 지급, 선납금 5,000,000 입금
                assertEquals(-43_181_818, step.get("cash").asLong());
            }
        }
        journey.forEach(step -> kinds.append(step.get("kind").asString()).append(' '));
        assertTrue(kinds.toString().contains("CONTRACT ORDER ADVANCE DELIVERY DISBURSE CONTRACT"), kinds.toString());
    }

    @Test
    void 물건비용은_부담자에_따라_비용이나_고객청구가_된다() {
        long id = executed(lease("LS-FINANCE", 1, 24, 0, 20_000_000));
        expense(id, "COMMISSION", "CUSTOMER", 100_000, "x" + id).fails(422, "영업수수료");
        assertEquals(204, expense(id, "COMMISSION", "COMPANY", 480_000, "a" + id).status());
        assertEquals(204, expense(id, "TAX", "COMPANY", 260_000, "b" + id).status());
        assertEquals(204, expense(id, "FINE", "CUSTOMER", 40_000, "c" + id).status());
        expense(id, "FINE", "CUSTOMER", 40_000, "c" + id).fails(409, "이미");
        assertEquals(480_000, balance(id, "5030"));
        assertEquals(260_000, balance(id, "5040"));
        assertEquals(40_000, balance(id, "1410"));
        assertEquals(40_000, due(id));
    }

    @Test
    void 반납차량_매각손익() {
        long id = executed(lease("LS-OPERATING", 1, 12, 0, 30_000_000));
        call("ops1", "/assets/" + id + "/disposal", "{\"buyer\":\"가상매매\",\"salePrice\":31000000}").fails(422, "반납된 차량이");
        payUntilEnd(id);
        call("ops1", "/contracts/" + id + "/maturity", "{\"option\":\"RETURN\"}").ok();
        assertEquals(204, call("ops1", "/assets/" + id + "/disposal", "{\"buyer\":\"가상매매\",\"salePrice\":31000000}").status());
        assertAccountsClosed(id, "1520");
        assertEquals(-1_000_000, balance(id, "4060"));
        call("ops1", "/assets/" + id + "/disposal", "{\"buyer\":\"가상매매\",\"salePrice\":31000000}").fails(409, "이미 매각");
    }

    @Test
    void 청구서는_회차마다_한_번만_발행하고_리스만_계산서가_있다() {
        long loan = executed(corporate(1, 50_000_000, 12, "ANNUITY"));
        long lease = executed(lease("LS-OPERATING", 1, 24, 0, 25_000_000));
        call("ops1", "/work/bills", "{\"days\":40}").ok();
        JsonNode loanBills = read("ops1", "/work/bills?contractId=" + loan);
        JsonNode leaseBills = read("ops1", "/work/bills?contractId=" + lease);
        assertEquals(1, loanBills.size());
        assertTrue(loanBills.get(0).get("taxDocumentNo").isNull());
        assertFalse(leaseBills.get(0).get("taxDocumentNo").isNull());
        call("ops1", "/work/bills", "{\"days\":0}").fails(422, "새로 발행할");
    }

    @Test
    void 수익보정은_다음날_되돌려지고_연체는_독촉을_기록한다() {
        long loan = executed(corporate(5, 100_000_000, 12, "BULLET"));
        long lease = executed(lease("LS-OPERATING", 1, 24, 0, 25_000_000));
        String note = "{\"method\":\"PHONE\",\"content\":\"납부 약속\"}";
        call("ops1", "/work/contracts/" + loan + "/notes", note).fails(422, "연체 중인");
        closeTo(today().plusDays(10), true);
        assertEquals(204, call("ops1", "/work/accruals", "{}").status());
        call("ops1", "/work/accruals", "{}").fails(409, "이미 처리");
        // 1억 x 6.5% x 10일 / 365
        assertEquals(178_082, balance(loan, "1420"));
        assertEquals(-178_082, balance(loan, "4010"));
        assertTrue(balance(lease, "1420") > 0);
        closeTo(today().plusDays(1), true);
        assertAccountsClosed(loan, "1420", "4010");
        assertAccountsClosed(lease, "1420");

        closeTo(dueDate(loan, 0).plusDays(3), true);
        assertEquals(204, call("ops1", "/work/contracts/" + loan + "/notes", note).status());
        for (JsonNode o : read("ops1", "/work/overdues")) {
            if (o.get("contractId").asLong() == loan) {
                assertEquals(3, o.get("days").asInt());
                assertFalse(o.get("lastNoteDate").isNull());
                assertTrue(o.get("due").get("late").asLong() > 0);
                return;
            }
        }
        fail("연체 목록에 없음");
    }

    @Test
    void 업무별_건수와_목록이_조회된다() {
        assertEquals(13, read("ops1", "/work/counts").size());
        for (String work : new String[] {"ORDER", "EXECUTION", "LEDGER", "BILLING", "CLOSEOUT", "ASSET"}) {
            read("ops1", "/work/contracts?work=" + work);
        }
        read("ops1", "/assets/depreciations");
        read("ops1", "/assets/returned");
        read("ops1", "/assets/expenses");
        read("ops1", "/consultations");
    }

    @Test
    void 기업대출_실행_수납_중도상환() {
        long id = executed(corporate(1, 100_000_000, 12, "ANNUITY"));
        assertEquals(100_000_000, balance(id, "1310"));
        closeTo(dueDate(id, 0), false);
        long amount = due(id);
        JsonNode first = detail(id).get("schedule").get(0);
        assertEquals(first.get("principal").asLong() + first.get("interest").asLong(), amount);
        receive(id, amount + 1, "over-" + id).fails(422, "청구액보다");
        receive(id, amount, "r-" + id).ok();
        receive(id, amount, "r-" + id).fails(409, "이미");
        assertEquals(0, due(id));

        String total = read("ops1", "/contracts/" + id + "/termination").get("total").asString();
        call("ops1", "/contracts/" + id + "/termination", "{\"expectedTotal\":1}").fails(409, "변경");
        call("ops1", "/contracts/" + id + "/termination", "{\"expectedTotal\":" + total + "}").ok();
        assertEquals("TERMINATED", status(id));
        assertAccountsClosed(id, "1310");
    }

    @Test
    void 기업대출_만기까지_납부하면_종결되고_담보가_말소된다() {
        long id = executed(corporate(2, 50_000_000, 6, "BULLET"));
        payUntilEnd(id);
        assertEquals("MATURED", status(id));
        assertAccountsClosed(id, "1310");
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM COLLATERAL L JOIN CONTRACT C ON C.APPLICATION_ID = L.APPLICATION_ID
                WHERE C.CONTRACT_ID = ? AND L.RELEASED = 1""", Integer.class, id));
    }

    @Test
    void 휴업법인은_부결권고되고_부결후에는_계약할_수_없다() {
        long app = corporate(8, 50_000_000, 12, "ANNUITY");
        JsonNode s = call("screen1", "/applications/" + app + "/screening", "{}").ok().get("screening");
        assertEquals("REJECT", s.get("recommendation").asString());
        assertTrue(s.get("reasons").asString().contains("휴업"));
        call("screen1", "/applications/" + app + "/opinion", """
                {"opinion":"REJECT","text":"휴업"}""").ok();
        call("sales1", "/contracts", """
                {"applicationId":%d,"bankName":"가상은행","accountNo":"000-111-222333","conditionsConfirmed":false}""".formatted(app))
                .fails(409, "REJECTED");
    }

    @Test
    void 운용리스_만기반납시_자산과_보증금이_정리된다() {
        long id = executed(lease("LS-OPERATING", 1, 12, 5_000_000, 30_000_000));
        assertFalse(detail(id).get("vehicle").get("plateNo").isNull());
        call("ops1", "/contracts/" + id + "/maturity", "{\"option\":\"RETURN\"}").fails(422, "아직 만기일이");
        payUntilEnd(id);
        assertEquals("ACTIVE", status(id));
        call("ops1", "/contracts/" + id + "/maturity", "{\"option\":\"RETURN\"}").ok();
        assertEquals("MATURED", status(id));
        assertAccountsClosed(id, "1510", "1519", "2110", "2120");
        assertEquals(30_000_000, balance(id, "1520"));
    }

    @Test
    void 금융리스_재리스후_인수() {
        long id = executed(lease("LS-FINANCE", 2, 12, 0, 20_000_000));
        payUntilEnd(id);
        assertEquals(20_000_000, balance(id, "1320"));
        call("ops1", "/contracts/" + id + "/maturity", """
                {"option":"EXTEND","extendMonths":6,"newResidual":10000000}""").ok();
        assertEquals(18, detail(id).get("schedule").size());
        payUntilEnd(id);
        call("ops1", "/contracts/" + id + "/maturity", "{\"option\":\"PURCHASE\"}").ok();
        assertEquals("MATURED", status(id));
        assertAccountsClosed(id, "1320");
    }

    @Test
    void 금융리스_연체발생_해소_중도해지() {
        // 끝자리 5: 심사는 정상, 자동이체는 잔액부족
        long id = executed(lease("LS-FINANCE", 5, 24, 3_000_000, 20_000_000));
        LocalDate due = dueDate(id, 0);
        closeTo(due, true);
        assertEquals("ACTIVE", status(id));
        closeTo(due.plusDays(10), true);
        assertEquals("OVERDUE", status(id));
        assertTrue(detail(id).get("due").get("late").asLong() > 0);
        call("ops1", "/contracts/" + id + "/costs", "{\"amount\":30000,\"description\":\"독촉비용\"}").ok();
        receive(id, 100_000, "part-" + id).ok();
        assertEquals("OVERDUE", status(id));
        receive(id, due(id), "rest-" + id).ok();
        assertEquals("ACTIVE", status(id));
        assertAccountsClosed(id, "1410");

        JsonNode quote = read("ops1", "/contracts/" + id + "/termination");
        call("ops1", "/contracts/" + id + "/termination",
                "{\"expectedTotal\":" + quote.get("total").asString() + "}").ok();
        assertEquals("TERMINATED", status(id));
        assertAccountsClosed(id, "1320", "2110");
    }

    @Test
    void 운용리스_중도해지시_장부가_정리된다() {
        long id = executed(lease("LS-OPERATING", 3, 36, 4_000_000, 20_000_000));
        closeTo(dueDate(id, 1), true);
        JsonNode quote = read("ops1", "/contracts/" + id + "/termination");
        call("ops1", "/contracts/" + id + "/termination",
                "{\"expectedTotal\":" + quote.get("total").asString() + "}").ok();
        assertAccountsClosed(id, "1510", "1519", "2110", "2120");
    }

    @Test
    void 직무와_전결권한을_벗어난_처리는_거부된다() {
        long app = corporate(3, 300_000_000, 12, "ANNUITY");
        assertEquals(403, call("sales1", "/applications/" + app + "/screening", "{}").status());
        call("screen1", "/applications/" + app + "/screening", "{}").ok();
        call("screen1", "/applications/" + app + "/opinion", """
                {"opinion":"APPROVE","text":"양호","approvedAmount":300000000,"approvedRate":21}""")
                .fails(422, "최고금리");
        call("screen1", "/applications/" + app + "/opinion", """
                {"opinion":"APPROVE","text":"양호","approvedAmount":300000000,"approvedRate":8}""").ok();
        call("approve1", "/applications/" + app + "/approval", "{\"approved\":true,\"text\":\"승인\"}")
                .fails(422, "전결권한");

        // 신청자가 승인 직무를 겸하더라도 본인 건은 승인할 수 없다
        long approver = jdbc.queryForObject("SELECT EMPLOYEE_ID FROM EMPLOYEE WHERE LOGIN_ID = 'approve2'", Long.class);
        jdbc.update("UPDATE APPLICATION SET APPLICANT_ID = ? WHERE APPLICATION_ID = ?", approver, app);
        call("approve2", "/applications/" + app + "/approval", "{\"approved\":true,\"text\":\"승인\"}")
                .fails(422, "본인 건");
    }

    @Test
    void 동의가_없으면_신용조회를_할_수_없다() {
        long app = corporate(4, 50_000_000, 12, "ANNUITY");
        jdbc.update("""
                DELETE FROM CUSTOMER_CONSENT WHERE CUSTOMER_ID =
                (SELECT CUSTOMER_ID FROM APPLICATION WHERE APPLICATION_ID = ?)""", app);
        call("screen1", "/applications/" + app + "/screening", "{}").fails(422, "동의");
    }

    @Test
    void 외부기관_장애시_업무는_취소되고_호출기록은_남는다() {
        long app = corporate(9, 50_000_000, 12, "ANNUITY");
        call("screen1", "/applications/" + app + "/screening", "{}").fails(504, "지연");
        assertEquals("SUBMITTED", read("screen1", "/applications/" + app).get("application").get("status").asString());
        JsonNode log = read("screen1", "/external-calls").get(0);
        assertFalse(log.get("success").asBoolean());
        assertEquals("********", log.get("subject").asString().substring(0, 8));
    }

    @Test
    void 동시에_실행해도_한_번만_지급된다() throws Exception {
        long id = contract(corporate(1, 70_000_000, 12, "EQUAL_PRINCIPAL"));
        Callable<Integer> task = () -> call("ops1", "/contracts/" + id + "/execution", "{}").status();
        try (var pool = new AutoCloseablePool()) {
            List<Integer> results = pool.run(List.of(task, task, task));
            assertEquals(1, results.stream().filter(s -> s == 200).count(), results::toString);
        }
        assertEquals(70_000_000, balance(id, "1310"));
    }

    private static final class AutoCloseablePool implements AutoCloseable {
        private final java.util.concurrent.ExecutorService pool = Executors.newFixedThreadPool(3);

        List<Integer> run(List<Callable<Integer>> tasks) throws Exception {
            List<Integer> out = new java.util.ArrayList<>();
            for (var future : pool.invokeAll(tasks)) {
                out.add(future.get());
            }
            return out;
        }

        @Override
        public void close() {
            pool.shutdownNow();
        }
    }

    @Test
    void 로그인하지_않았거나_CSRF_토큰이_없으면_거부된다() throws Exception {
        assertEquals(401, mvc.perform(get("/api/customers")).andReturn().getResponse().getStatus());
        assertEquals(403, mvc.perform(post("/api/closing").with(user(users.loadUserByUsername("ops1"))))
                .andReturn().getResponse().getStatus());
    }

    @Test
    void 응답에_식별번호와_계좌번호_원문이_없다() {
        long id = contract(corporate(1, 50_000_000, 12, "ANNUITY"));
        String text = detail(id).toString();
        assertFalse(text.contains("idNo\"") || text.contains("accountNo\":\"000"), text);
        assertTrue(text.contains("maskedAccountNo"));
    }
}
