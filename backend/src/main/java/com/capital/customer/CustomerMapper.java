package com.capital.customer;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CustomerMapper {
    List<Customer> search(@Param("keyword") String keyword);

    Customer find(long id);

    Customer findByIdNo(String idNo);

    void insert(@Param("id") long id, @Param("no") String no, @Param("c") CustomerRequest request);

    void insertCorp(@Param("id") long id, @Param("c") CustomerRequest request);

    void insertConsent(@Param("id") long id, @Param("customerId") long customerId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}
