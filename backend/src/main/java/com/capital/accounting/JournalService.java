package com.capital.accounting;

import com.capital.common.CommonService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JournalService {
    private final JournalMapper mapper;
    private final CommonService common;

    public JournalService(JournalMapper mapper, CommonService common) {
        this.mapper = mapper;
        this.common = common;
    }

    /** 업무 처리와 같은 트랜잭션에서만 기표한다. 차변과 대변이 다르면 업무 전체가 취소된다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void post(long contractId, String type, String description, JournalEntry entry) {
        if (entry.difference().signum() != 0) {
            throw new IllegalStateException("차변과 대변이 일치하지 않습니다: " + entry.lines());
        }
        if (entry.lines().isEmpty()) {
            return;
        }
        long id = common.nextId();
        mapper.insert(id, contractId, common.today(), type, description);
        int no = 1;
        for (JournalEntry.Line line : entry.lines()) {
            mapper.insertLine(id, no++, line, line.account().code(), line.account().title());
        }
    }
}
