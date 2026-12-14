package com.capital.product;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper {
    List<Product> findAll();

    Product find(String code);

    List<ProductRate> rates();

    BigDecimal rate(@Param("code") String code, @Param("grade") int grade);

    List<ApprovalAuthority> authorities();

    int requiredLevel(BigDecimal amount);
}
