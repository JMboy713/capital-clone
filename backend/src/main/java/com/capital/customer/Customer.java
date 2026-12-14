package com.capital.customer;

import com.capital.common.Masking;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record Customer(long customerId, String customerNo, CustomerType customerType, String customerName,
        @JsonIgnore String idNo, String phone, String address, String ceoName, String industry,
        LocalDate establishedDate, LocalDate consentExpiry) {

    @JsonProperty
    public String maskedIdNo() {
        return Masking.tail(idNo);
    }
}
