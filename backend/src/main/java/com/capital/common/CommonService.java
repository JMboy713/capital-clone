package com.capital.common;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;

/** 채번, 업무 기준일, 영업일, 기준값, 상태 이력. */
@Service
public class CommonService {
    private final CommonMapper mapper;

    public CommonService(CommonMapper mapper) {
        this.mapper = mapper;
    }

    public long nextId() {
        return mapper.nextId();
    }

    /** 예: AP20261214-001000 */
    public String businessNo(String prefix, long id) {
        return prefix + today().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%06d", id);
    }

    /** PC 시각이 아니라 일마감으로 움직이는 업무 기준일. */
    public LocalDate today() {
        return mapper.baseDate();
    }

    /** 주말·휴일이면 다음 영업일. */
    public LocalDate adjustToBusinessDay(LocalDate date) {
        LocalDate result = date;
        while (result.getDayOfWeek() == DayOfWeek.SATURDAY || result.getDayOfWeek() == DayOfWeek.SUNDAY
                || mapper.countHoliday(result) > 0) {
            result = result.plusDays(1);
        }
        return result;
    }

    public BigDecimal parameter(String key) {
        BigDecimal value = mapper.parameter(key);
        if (value == null) {
            throw new IllegalStateException("기준값 누락: " + key);
        }
        return value;
    }

    public void history(String type, long entityId, Enum<?> from, Enum<?> to, String reason) {
        mapper.insertHistory(nextId(), type, entityId, from == null ? null : from.name(), to.name(), reason, today());
    }
}
