package com.capital.application;

import com.capital.calculation.Installment;
import com.capital.calculation.RepaymentMethod;
import com.capital.calculation.ScheduleCalculator;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.product.Product;
import com.capital.product.ProductMapper;
import com.capital.product.ProductType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

/** 대출 납입액 시뮬레이션. */
@Service
public class LoanQuoteService {
    /** 심사 전 예상 금리에 쓰는 등급. 리스 견적과 같은 기준이다. */
    private static final int QUOTE_GRADE = 4;

    public record Input(@NotBlank String productCode,
            @NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal amount, @Min(1) @Max(120) int termMonths,
            @NotNull RepaymentMethod repaymentMethod) {
    }

    public record Quote(BigDecimal rate, BigDecimal firstPayment, BigDecimal lastPayment, BigDecimal totalInterest) {
    }

    private final ProductMapper products;
    private final CommonService common;

    public LoanQuoteService(ProductMapper products, CommonService common) {
        this.products = products;
        this.common = common;
    }

    public Quote quote(Input q) {
        Product product = products.find(q.productCode());
        BusinessException.require(product != null && product.productType() == ProductType.CORPORATE_LOAN,
                "대출 상품을 선택하세요.");
        product.checkRange(q.amount(), q.termMonths());
        BigDecimal rate = products.rate(q.productCode(), QUOTE_GRADE);
        List<Installment> plan = ScheduleCalculator.generate(q.repaymentMethod(), q.amount(), BigDecimal.ZERO, rate,
                q.termMonths(), common.today(), d -> d);
        return new Quote(rate, plan.get(0).payment(), plan.get(plan.size() - 1).payment(),
                plan.stream().map(Installment::interest).reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
