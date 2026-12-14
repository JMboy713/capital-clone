package com.capital.portal;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CustomerAccountMapper {
    CustomerAccount findByLoginId(String loginId);

    int countByCustomer(long customerId);

    void insert(@Param("customerId") long customerId, @Param("loginId") String loginId, @Param("hash") String hash);
}
