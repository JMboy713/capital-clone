package com.capital.auth;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EmployeeMapper {
    Employee findByLoginId(String loginId);

    void insert(Employee employee);
}
