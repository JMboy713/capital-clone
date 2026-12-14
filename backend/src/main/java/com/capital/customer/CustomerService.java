package com.capital.customer;

import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {
    private final CustomerMapper mapper;
    private final CommonService common;

    public CustomerService(CustomerMapper mapper, CommonService common) {
        this.mapper = mapper;
        this.common = common;
    }

    public List<Customer> search(String keyword) {
        return mapper.search(keyword);
    }

    public Customer get(long id) {
        Customer customer = mapper.find(id);
        if (customer == null) {
            throw BusinessException.notFound("고객");
        }
        return customer;
    }

    @Transactional
    public Customer create(CustomerRequest request) {
        long id = common.nextId();
        mapper.insert(id, common.businessNo("CU", id), request);
        if (request.customerType() != CustomerType.INDIVIDUAL) {
            mapper.insertCorp(id, request);
        }
        return get(id);
    }

    @Transactional
    public Customer consent(long id) {
        get(id);
        LocalDate today = common.today();
        mapper.insertConsent(common.nextId(), id, today,
                today.plusMonths(common.parameter("CONSENT_MONTHS").longValue()));
        return get(id);
    }
}
