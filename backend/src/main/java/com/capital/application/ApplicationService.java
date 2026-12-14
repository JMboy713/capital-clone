package com.capital.application;

import com.capital.application.ApplicationRequests.Corporate;
import com.capital.application.ApplicationRequests.Lease;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.common.StatusTransition;
import com.capital.customer.Customer;
import com.capital.customer.CustomerService;
import com.capital.customer.CustomerType;
import com.capital.product.Product;
import com.capital.product.ProductMapper;
import com.capital.product.ProductType;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationService {
    private final ApplicationMapper mapper;
    private final CommonService common;
    private final CustomerService customers;
    private final ProductMapper products;
    private final LeaseQuoteService quotes;

    public ApplicationService(ApplicationMapper mapper, CommonService common, CustomerService customers,
            ProductMapper products, LeaseQuoteService quotes) {
        this.mapper = mapper;
        this.common = common;
        this.customers = customers;
        this.products = products;
        this.quotes = quotes;
    }

    public List<Application> findAll(ApplicationStatus status) {
        return mapper.findAll(status);
    }

    public Application get(long id) {
        Application application = mapper.find(id);
        if (application == null) {
            throw BusinessException.notFound("신청");
        }
        return application;
    }

    /** employeeId가 null이면 고객이 온라인으로 직접 신청한 건이다. */
    @Transactional
    public Application createCorporate(Corporate request, Long employeeId) {
        Customer customer = customers.get(request.customerId());
        BusinessException.require(customer.customerType() == CustomerType.CORPORATE, "기업금융은 법인 고객만 신청할 수 있습니다.");
        Product product = products.find(request.productCode());
        BusinessException.require(product != null && product.productType() == ProductType.CORPORATE_LOAN,
                "기업금융 상품을 선택하세요.");
        product.checkRange(request.requestAmount(), request.termMonths());
        long id = common.nextId();
        mapper.insert(id, common.businessNo("AP", id), customer.customerId(), product.productCode(),
                ApplicationStatus.DRAFT, request.requestAmount(), request.termMonths(), employeeId, common.today());
        mapper.insertCorporate(id, request);
        request.collaterals().forEach(c -> mapper.insertCollateral(common.nextId(), id, c));
        request.guarantors().forEach(g -> mapper.insertGuarantor(common.nextId(), id, g));
        common.history("APPLICATION", id, null, ApplicationStatus.DRAFT, "기업금융 신청서 작성");
        return get(id);
    }

    @Transactional
    public Application createLease(Lease request, Long employeeId) {
        Customer customer = customers.get(request.customerId());
        LeaseQuoteService.Quote quote = quotes.quote(request.quote());
        long id = common.nextId();
        mapper.insert(id, common.businessNo("AP", id), customer.customerId(), request.quote().productCode(),
                ApplicationStatus.DRAFT, quote.financedAmount(), request.quote().termMonths(), employeeId,
                common.today());
        mapper.insertLease(id, quote.terms());
        common.history("APPLICATION", id, null, ApplicationStatus.DRAFT, "차량리스 신청서 작성");
        return get(id);
    }

    @Transactional
    public Application submit(long id) {
        Application application = get(id);
        changeStatus(application, ApplicationStatus.SUBMITTED, "신청서 접수");
        return get(id);
    }

    /** 전이 규칙을 확인하고, 다른 사용자가 먼저 처리했으면 거부한다. */
    @Transactional
    public void changeStatus(Application application, ApplicationStatus to, String reason) {
        StatusTransition.check(application.status(), to);
        if (mapper.updateStatus(application.applicationId(), application.status(), to) != 1) {
            throw BusinessException.conflict("다른 사용자가 먼저 처리했습니다. 새로고침 후 확인하세요.");
        }
        common.history("APPLICATION", application.applicationId(), application.status(), to, reason);
    }
}
