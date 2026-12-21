package com.capital;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 고객이 실제로 가입하고 로그인한 세션으로 고객 화면 API를 사용한다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CustomerPortalTest {
    private static final AtomicInteger SERIAL = new AtomicInteger(500000);
    private static final String PASSWORD = "customer1!";
    private static final String LEASE = """
            {"quote":{"productCode":"LS-FINANCE","vehicleName":"가상 세단","dealerName":"가상모터스","vehiclePrice":50000000,
             "optionPrice":0,"discount":0,"prepayment":5000000,"deposit":0,"residualValue":20000000,"termMonths":36},
             "creditConsent":%s}""";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    UserDetailsService employees;
    @Autowired
    JdbcTemplate jdbc;

    record Response(int status, String text, JsonNode body) {
        JsonNode ok() {
            assertEquals(200, status, text);
            return body;
        }

        void fails(int expected, String message) {
            assertEquals(expected, status, text);
            assertTrue(text.contains(message), text);
        }
    }

    private Response send(MockHttpServletRequestBuilder request) {
        try {
            var r = mvc.perform(request.with(csrf())).andReturn().getResponse();
            String text = r.getContentAsString(StandardCharsets.UTF_8);
            return new Response(r.getStatus(), text, text.startsWith("{") || text.startsWith("[") ? json.readTree(text) : null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Response my(MockHttpSession session, String path) {
        return send(get("/api/my" + path).session(session));
    }

    private Response my(MockHttpSession session, String path, String body) {
        return send(post("/api/my" + path).session(session).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Response staff(String login, String path, String body) {
        return send(post("/api" + path).with(user(employees.loadUserByUsername(login)))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Response join(String loginId, String type, String name, String idNo, String phone) {
        return my(new MockHttpSession(), "/auth/join", """
                {"customer":{"customerType":"%s","customerName":"%s","idNo":"%s","phone":"%s","ceoName":"홍길동"},
                 "loginId":"%s","password":"%s"}""".formatted(type, name, idNo, phone, loginId, PASSWORD));
    }

    private int login(MockHttpSession session, String path, String id, String password) {
        return send(post(path).session(session).param("username", id).param("password", password)).status();
    }

    /** 가입 후 로그인한 세션. scenario는 가상 식별번호 끝자리다. */
    private MockHttpSession customer(String type, int scenario) {
        int n = SERIAL.incrementAndGet();
        String loginId = "user" + n;
        Response r = join(loginId, type, "고객" + n, (type.equals("INDIVIDUAL") ? "V00" : "999") + n + scenario, "010-0000-0000");
        assertEquals(204, r.status(), r.text());
        MockHttpSession session = new MockHttpSession();
        assertEquals(204, login(session, "/api/my/auth/login", loginId, PASSWORD));
        return session;
    }

    private void approve(long id, String opinion) {
        JsonNode s = staff("screen1", "/applications/" + id + "/screening", "{}").ok().get("screening");
        staff("screen1", "/applications/" + id + "/opinion", """
                {"opinion":"%s","text":"내부심사의견","approvedAmount":%s,"approvedRate":%s}""".formatted(opinion,
                s.get("suggestedLimit").asString(), s.get("suggestedRate").asString())).ok();
        staff("approve3", "/applications/" + id + "/approval", "{\"approved\":true,\"text\":\"내부결재의견\"}").ok();
    }

    private static final String SIGN = "{\"bankName\":\"가상은행\",\"accountNo\":\"000-111-222333\",\"agreed\":true}";

    /** 직원이 차량을 발주, 검수하고 리스를 실행한다. */
    private void execute(long contract) {
        String today = send(get("/api/my/public/info")).ok().get("businessDate").asString();
        assertEquals(204, staff("ops1", "/assets/" + contract + "/order",
                "{\"expectedDate\":\"" + today + "\",\"advanceAmount\":0}").status());
        assertEquals(204, staff("ops1", "/assets/" + contract + "/inspection", "{\"note\":\"이상 없음\"}").status());
        staff("ops1", "/contracts/" + contract + "/execution", "{}").ok();
    }

    private long lease(MockHttpSession session) {
        return my(session, "/applications/lease", LEASE.formatted(true)).ok().get("applicationId").asLong();
    }

    private long executedLease(MockHttpSession session) {
        long app = lease(session);
        approve(app, "APPROVE");
        long id = my(session, "/applications/" + app + "/contract", SIGN).ok().get("contract").get("contractId").asLong();
        execute(id);
        return id;
    }

    private void closeUntilFirstDue(MockHttpSession session, long contract) {
        LocalDate due = LocalDate.parse(my(session, "/contracts/" + contract).ok().get("schedule").get(0).get("dueDate").asString());
        staff("ops1", "/closing", "{\"targetDate\":\"" + due + "\",\"autoDebit\":false}").ok();
    }

    @Test
    void 온라인_리스신청부터_약정과_납부까지() {
        MockHttpSession session = customer("INDIVIDUAL", 1);
        my(session, "/applications/lease", LEASE.formatted(false)).fails(400, "동의");
        long app = lease(session);
        assertEquals("RECEIVED", my(session, "/applications/" + app).ok().get("progress").asString());
        my(session, "/applications/" + app + "/contract", SIGN).fails(409, "처리를 할 수 없습니다");
        approve(app, "APPROVE");

        Response approved = my(session, "/applications/" + app);
        assertEquals("APPROVED", approved.ok().get("progress").asString());
        for (String secret : new String[] {"내부심사의견", "내부결재의견", "credit", "screen", "recommend"}) {
            assertFalse(approved.text().contains(secret), "고객 응답에 내부 정보가 있음: " + secret);
        }
        long id = my(session, "/applications/" + app + "/contract", SIGN).ok().get("contract").get("contractId").asLong();
        execute(id);
        my(session, "/contracts/" + id + "/payments", "{\"expectedAmount\":1,\"requestKey\":\"a\"}").fails(422, "납부할 금액이 없습니다");

        closeUntilFirstDue(session, id);
        JsonNode contract = my(session, "/contracts/" + id).ok();
        assertEquals("BILLED", contract.get("schedule").get(0).get("status").asString());
        assertFalse(contract.get("schedule").get(0).has("depreciation"));
        String total = contract.get("contract").get("due").get("total").asString();
        my(session, "/contracts/" + id + "/payments", "{\"expectedAmount\":1,\"requestKey\":\"a\"}").fails(409, "변경");
        String pay = "{\"expectedAmount\":" + total + ",\"requestKey\":\"p" + id + "\"}";
        assertEquals("PAID", my(session, "/contracts/" + id + "/payments", pay).ok().get("schedule").get(0).get("status").asString());
        my(session, "/contracts/" + id + "/payments", pay).fails(422, "납부할 금액이 없습니다");
        assertTrue(my(session, "/contracts/" + id + "/termination").ok().has("total"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM RECEIPT WHERE CONTRACT_ID = ? AND CREATED_BY LIKE 'CU%'", Integer.class, id));
    }

    @Test
    void 다른_고객의_신청과_계약은_볼_수도_처리할_수도_없다() {
        MockHttpSession owner = customer("INDIVIDUAL", 1);
        MockHttpSession other = customer("INDIVIDUAL", 2);
        long app = lease(owner);
        my(other, "/applications/" + app).fails(404, "찾을 수 없습니다");
        approve(app, "APPROVE");
        my(other, "/applications/" + app + "/contract", SIGN).fails(404, "찾을 수 없습니다");
        long id = my(owner, "/applications/" + app + "/contract", SIGN).ok().get("contract").get("contractId").asLong();
        my(other, "/contracts/" + id).fails(404, "찾을 수 없습니다");
        my(other, "/contracts/" + id + "/termination").fails(404, "찾을 수 없습니다");
        my(other, "/contracts/" + id + "/payments", "{\"expectedAmount\":1,\"requestKey\":\"x\"}").fails(404, "찾을 수 없습니다");
        assertEquals(0, my(other, "/contracts").ok().size());
        assertEquals(0, my(other, "/applications").ok().size());
    }

    @Test
    void 휴대전화_번호가_형식에_맞지_않으면_가입할_수_없다() {
        int n = SERIAL.incrementAndGet();
        for (String phone : new String[] {"", "010-123-456", "010-1234-56789", "02-1234-5678"}) {
            join("user" + n, "INDIVIDUAL", "고객" + n, "V00" + n + "1", phone).fails(422, "휴대전화 번호 10~11자리를 입력하세요");
        }
        assertEquals(204, join("user" + n, "INDIVIDUAL", "고객" + n, "V00" + n + "1", "011-123-4567").status());
    }

    @Test
    void 고객과_직원의_로그인과_권한은_섞이지_않는다() {
        MockHttpSession session = customer("INDIVIDUAL", 1);
        for (String path : new String[] {"/customers", "/applications", "/contracts", "/journals", "/external-calls", "/dashboard", "/reference", "/work/counts", "/work/bills", "/assets/expenses", "/consultations"}) {
            assertEquals(403, send(get("/api" + path).session(session)).status(), path);
        }
        assertEquals(403, send(get("/api/my/contracts").with(user(employees.loadUserByUsername("admin")))).status());
        assertEquals(401, my(new MockHttpSession(), "/contracts").status());
        // 직원 계정은 고객 로그인에서, 고객 계정은 직원 로그인에서 통하지 않는다
        assertEquals(204, login(new MockHttpSession(), "/api/auth/login", "sales1", "capital1!"));
        assertEquals(401, login(new MockHttpSession(), "/api/my/auth/login", "sales1", "capital1!"));
        assertEquals(401, login(new MockHttpSession(), "/api/auth/login", "user" + SERIAL.get(), PASSWORD));
    }

    @Test
    void 영업점_고객은_정보가_일치할_때만_기존_고객에_연결된다() {
        int n = SERIAL.incrementAndGet();
        String idNo = "V00" + n + "1";
        long id = staff("sales1", "/customers", """
                {"customerType":"INDIVIDUAL","customerName":"기존고객","idNo":"%s","phone":"010-1234-0000"}""".formatted(idNo))
                .ok().get("customerId").asLong();
        join("old" + n, "INDIVIDUAL", "다른이름", idNo, "010-1234-0000").fails(422, "등록된 고객정보와 다릅니다");
        join("old" + n, "INDIVIDUAL", "기존고객", idNo, "010-9999-0000").fails(422, "등록된 고객정보와 다릅니다");
        assertEquals(204, join("old" + n, "INDIVIDUAL", "기존고객", idNo, "01012340000").status());
        join("new" + n, "INDIVIDUAL", "기존고객", idNo, "01012340000").fails(409, "이미 가입한");
        assertEquals(id, jdbc.queryForObject("SELECT CUSTOMER_ID FROM CUSTOMER_ACCOUNT WHERE LOGIN_ID = ?", Long.class, "old" + n));
    }

    @Test
    void 온라인_대출은_법인만_가능하고_조건부승인은_고객이_약정할_수_없다() {
        String loan = """
                {"quote":{"productCode":"CL-WORK","amount":50000000,"termMonths":12,"repaymentMethod":"ANNUITY"},
                 "fundPurpose":"원자재 구입","creditConsent":true}""";
        my(customer("INDIVIDUAL", 1), "/applications/loan", loan).fails(422, "법인 고객만");
        MockHttpSession company = customer("CORPORATE", 1);
        long app = my(company, "/applications/loan", loan).ok().get("applicationId").asLong();
        approve(app, "CONDITIONAL");
        assertEquals("CONDITIONAL", my(company, "/applications/" + app).ok().get("progress").asString());
        my(company, "/applications/" + app + "/contract", SIGN).fails(422, "담당자의 안내");
    }

    @Test
    void 잔액부족이면_납부되지_않는다() {
        MockHttpSession session = customer("INDIVIDUAL", 5);
        long id = executedLease(session);
        closeUntilFirstDue(session, id);
        String total = my(session, "/contracts/" + id).ok().get("contract").get("due").get("total").asString();
        my(session, "/contracts/" + id + "/payments", "{\"expectedAmount\":" + total + ",\"requestKey\":\"f" + id + "\"}").fails(422, "잔액부족");
        assertEquals(total, my(session, "/contracts/" + id).ok().get("contract").get("due").get("total").asString());
    }

    @Test
    void 로그인_없이_상품과_견적을_볼_수_있다() {
        assertEquals(4, send(get("/api/my/public/info")).ok().get("products").size());
        assertTrue(my(new MockHttpSession(), "/public/loan-quote", """
                {"productCode":"CL-WORK","amount":100000000,"termMonths":12,"repaymentMethod":"ANNUITY"}""").ok()
                .get("firstPayment").asLong() > 8_000_000);
    }
}
