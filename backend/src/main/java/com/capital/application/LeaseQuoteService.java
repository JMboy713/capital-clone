package com.capital.application;

import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.calculation.Money;
import com.capital.calculation.ScheduleCalculator;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.external.ExternalGateway;
import com.capital.external.VehicleClient;
import com.capital.product.Product;
import com.capital.product.ProductMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 리스 견적(시뮬레이션). 저장하지 않고 계산 결과만 돌려준다. */
@Service
public class LeaseQuoteService {
    /** 심사 전 견적에는 중간 등급의 금리를 쓴다. 실제 금리는 심사에서 정해진다. */
    private static final int QUOTE_GRADE = 4;

    private static final List<Integer> TABLE_MONTHS = List.of(24, 36, 48, 60);
    private static final List<Integer> TABLE_RESIDUALS = List.of(20, 30, 40, 50, 60);

    public record Cell(int termMonths, int residualPercent, BigDecimal residualValue, BigDecimal payment) {
    }

    public record Quote(LeaseTerms terms, BigDecimal financedAmount, BigDecimal totalPayment,
            BigDecimal marketResidual) {
    }

    private final ProductMapper products;
    private final CommonService common;
    private final ExternalGateway gateway;
    private final VehicleClient vehicles;

    public LeaseQuoteService(ProductMapper products, CommonService common, ExternalGateway gateway,
            VehicleClient vehicles) {
        this.products = products;
        this.common = common;
        this.gateway = gateway;
        this.vehicles = vehicles;
    }

    public Quote quote(LeaseQuote q) {
        LeaseTerms terms = terms(q);
        BigDecimal market = gateway.call("중고차 시세사", "예상 잔존가치", q.vehicleName(),
                () -> vehicles.marketValue(q.vehicleName(), terms.netPrice(), q.termMonths()));
        return new Quote(terms, terms.acquisitionCost().subtract(terms.prepayment()),
                terms.quotePayment().multiply(BigDecimal.valueOf(q.termMonths())), market);
    }

    /** 조건표: 기간과 잔존가치율을 바꿔 가며 월 리스료를 비교한다. 판매할 수 없는 조합은 payment가 null이다. */
    public List<Cell> table(LeaseQuote q) {
        BigDecimal price = q.vehiclePrice().add(q.optionPrice()).subtract(q.discount());
        List<Cell> cells = new ArrayList<>();
        for (int months : TABLE_MONTHS) {
            for (int percent : TABLE_RESIDUALS) {
                BigDecimal residual = Money.percentOf(price, BigDecimal.valueOf(percent));
                BigDecimal payment;
                try {
                    payment = terms(new LeaseQuote(q.productCode(), q.vehicleName(), q.dealerName(), q.vehiclePrice(),
                            q.optionPrice(), q.discount(), q.prepayment(), q.deposit(), residual, months)).quotePayment();
                } catch (BusinessException e) {
                    payment = null;
                }
                cells.add(new Cell(months, percent, residual, payment));
            }
        }
        return cells;
    }

    private LeaseTerms terms(LeaseQuote q) {
        Product product = products.find(q.productCode());
        BusinessException.require(product != null && product.productType().lease(), "리스 상품을 선택하세요.");
        BigDecimal price = q.vehiclePrice().add(q.optionPrice()).subtract(q.discount());
        BusinessException.require(price.signum() > 0, "할인액이 차량가격보다 큽니다.");
        BigDecimal supplyPrice = price.divide(new BigDecimal("1.1"), 0, RoundingMode.DOWN);
        BigDecimal tax = Money.percentOf(supplyPrice, common.parameter("ACQ_TAX_RATE"));
        BigDecimal cost = price.add(tax);
        BigDecimal financed = cost.subtract(q.prepayment());
        product.checkRange(financed, q.termMonths());
        BusinessException.require(q.residualValue().compareTo(financed) < 0, "잔존가치는 리스 이용금액보다 작아야 합니다.");
        BusinessException.require(q.deposit().compareTo(financed) <= 0, "보증금은 리스 이용금액을 넘을 수 없습니다.");
        BigDecimal rate = products.rate(q.productCode(), QUOTE_GRADE);
        BigDecimal payment = ScheduleCalculator.payment(financed, q.residualValue(), rate, q.termMonths());
        return new LeaseTerms(q.vehicleName(), q.dealerName(), q.vehiclePrice(), q.optionPrice(),
                q.discount(), tax, cost, q.prepayment(), q.deposit(), q.residualValue(), rate, payment);
    }
}
