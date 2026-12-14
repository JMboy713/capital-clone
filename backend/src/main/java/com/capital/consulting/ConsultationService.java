package com.capital.consulting;

import com.capital.application.Application;
import com.capital.application.ApplicationRequests.Lease;
import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.application.ApplicationService;
import com.capital.application.LeaseQuoteService;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.consulting.ConsultationController.Save;
import com.capital.customer.CustomerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultationService {
    private final ConsultationMapper mapper;
    private final CommonService common;
    private final CustomerService customers;
    private final LeaseQuoteService quotes;
    private final ApplicationService applications;

    public ConsultationService(ConsultationMapper mapper, CommonService common, CustomerService customers,
            LeaseQuoteService quotes, ApplicationService applications) {
        this.mapper = mapper;
        this.common = common;
        this.customers = customers;
        this.quotes = quotes;
        this.applications = applications;
    }

    @Transactional
    public Consultation save(Save request) {
        customers.get(request.customerId());
        long id = common.nextId();
        mapper.insert(id, common.businessNo("CS", id), request.customerId(), common.today(), request.quote(),
                quotes.quote(request.quote()).terms(), request.memo());
        return mapper.find(id);
    }

    /** 상담 조건 그대로 신청서를 만든다. 견적은 신청 시점의 기준으로 다시 계산한다. */
    @Transactional
    public Application apply(long id, long employeeId) {
        Consultation c = mapper.find(id);
        if (c == null) {
            throw BusinessException.notFound("상담");
        }
        Application application = applications.createLease(new Lease(c.customerId(),
                new LeaseQuote(c.productCode(), c.vehicleName(), c.dealerName(), c.vehiclePrice(), c.optionPrice(),
                        c.discount(), c.prepayment(), c.deposit(), c.residualValue(), c.termMonths())), employeeId);
        if (mapper.linkApplication(id, application.applicationId()) != 1) {
            throw BusinessException.conflict("이미 신청으로 이어진 상담입니다.");
        }
        return application;
    }
}
