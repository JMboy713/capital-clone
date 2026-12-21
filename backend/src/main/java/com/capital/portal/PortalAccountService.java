package com.capital.portal;

import com.capital.common.BusinessException;
import com.capital.customer.Customer;
import com.capital.customer.CustomerMapper;
import com.capital.customer.CustomerRequest;
import com.capital.customer.CustomerService;
import com.capital.external.ExternalGateway;
import com.capital.external.IdentityClient;
import com.capital.portal.PortalRequests.Join;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입. 영업점에서 이미 등록한 고객이면 그 고객정보에 계정을 연결한다. */
@Service
public class PortalAccountService {
    private final CustomerAccountMapper accounts;
    private final CustomerMapper customerMapper;
    private final CustomerService customers;
    private final PasswordEncoder encoder;
    private final ExternalGateway gateway;
    private final IdentityClient identity;

    public PortalAccountService(CustomerAccountMapper accounts, CustomerMapper customerMapper,
            CustomerService customers, PasswordEncoder encoder, ExternalGateway gateway, IdentityClient identity) {
        this.accounts = accounts;
        this.customerMapper = customerMapper;
        this.customers = customers;
        this.encoder = encoder;
        this.gateway = gateway;
        this.identity = identity;
    }

    @Transactional
    public void join(Join request) {
        CustomerRequest input = request.customer();
        BusinessException.require(input.phone() != null && digits(input.phone()).matches("01\\d{8,9}"),
                "휴대전화 번호 10~11자리를 입력하세요.");
        boolean verified = gateway.callForPerson("본인확인기관", "본인확인", input.idNo(),
                () -> identity.verify(input.customerName(), input.idNo(), input.phone()));
        BusinessException.require(verified, "본인확인에 실패했습니다.");
        if (accounts.findByLoginId(request.loginId()) != null) {
            throw BusinessException.conflict("이미 사용 중인 아이디입니다.");
        }
        Customer customer = customerMapper.findByIdNo(input.idNo());
        if (customer == null) {
            customer = customers.create(input);
        } else {
            BusinessException.require(matches(customer, input), "입력한 정보가 등록된 고객정보와 다릅니다. 영업점에 문의하세요.");
            if (accounts.countByCustomer(customer.customerId()) > 0) {
                throw BusinessException.conflict("이미 가입한 고객입니다. 로그인해 주세요.");
            }
        }
        accounts.insert(customer.customerId(), request.loginId(), encoder.encode(request.password()));
    }

    private static boolean matches(Customer customer, CustomerRequest input) {
        return customer.customerType() == input.customerType()
                && customer.customerName().equals(input.customerName().strip())
                && (customer.phone() == null || customer.phone().isBlank()
                        || digits(customer.phone()).equals(digits(input.phone())));
    }

    private static String digits(String value) {
        return value.replaceAll("\\D", "");
    }
}
