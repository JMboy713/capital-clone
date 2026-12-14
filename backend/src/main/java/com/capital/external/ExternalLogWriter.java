package com.capital.external;

import com.capital.common.CommonMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 업무 처리가 롤백되어도 외부 호출 기록은 남도록 별도 트랜잭션으로 저장한다. */
@Component
class ExternalLogWriter {
    private final ExternalLogMapper mapper;
    private final CommonMapper common;

    ExternalLogWriter(ExternalLogMapper mapper, CommonMapper common) {
        this.mapper = mapper;
        this.common = common;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(String institution, String operation, String subject, boolean success, String summary) {
        mapper.insert(common.nextId(), institution, operation, subject, success,
                summary.length() > 1900 ? summary.substring(0, 1900) : summary);
    }
}
