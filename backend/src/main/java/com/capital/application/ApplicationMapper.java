package com.capital.application;

import com.capital.application.ApplicationRequests.CollateralInput;
import com.capital.application.ApplicationRequests.Corporate;
import com.capital.application.ApplicationRequests.GuarantorInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ApplicationMapper {
    List<Application> findAll(@Param("status") ApplicationStatus status);

    List<Application> findByCustomer(long customerId);

    Application find(long id);

    CorporateTerms corporateTerms(long id);

    LeaseTerms leaseTerms(long id);

    List<Collateral> collaterals(long id);

    List<Guarantor> guarantors(long id);

    void insert(@Param("id") long id, @Param("no") String no, @Param("customerId") long customerId,
            @Param("productCode") String productCode, @Param("status") ApplicationStatus status,
            @Param("amount") BigDecimal amount, @Param("months") int months, @Param("applicantId") Long applicantId,
            @Param("date") LocalDate date);

    void insertCorporate(@Param("id") long id, @Param("r") Corporate request);

    void insertLease(@Param("id") long id, @Param("t") LeaseTerms terms);

    void insertCollateral(@Param("id") long id, @Param("applicationId") long applicationId,
            @Param("c") CollateralInput input);

    void insertGuarantor(@Param("id") long id, @Param("applicationId") long applicationId,
            @Param("g") GuarantorInput input);

    int updateStatus(@Param("id") long id, @Param("from") ApplicationStatus from, @Param("to") ApplicationStatus to);

    void updateLien(@Param("id") long collateralId, @Param("registrationNo") String registrationNo);

    void releaseLien(long collateralId);
}
