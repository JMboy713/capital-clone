package com.capital.common;

import static com.capital.application.ApplicationStatus.*;

import com.capital.application.ApplicationStatus;
import com.capital.contract.ContractStatus;
import java.util.Map;
import java.util.Set;

/** 신청과 계약의 상태 전이 규칙을 한 곳에서 관리한다. */
public final class StatusTransition {
    private static final Map<ApplicationStatus, Set<ApplicationStatus>> APPLICATION = Map.of(
            DRAFT, Set.of(SUBMITTED),
            SUBMITTED, Set.of(SCREENING),
            SCREENING, Set.of(APPROVAL_PENDING, REJECTED),
            APPROVAL_PENDING, Set.of(APPROVED, CONDITIONAL, REJECTED),
            APPROVED, Set.of(CONTRACTED),
            CONDITIONAL, Set.of(CONTRACTED));

    private static final Map<ContractStatus, Set<ContractStatus>> CONTRACT = Map.of(
            ContractStatus.SIGNED, Set.of(ContractStatus.ACTIVE),
            ContractStatus.ACTIVE, Set.of(ContractStatus.OVERDUE, ContractStatus.TERMINATED, ContractStatus.MATURED),
            ContractStatus.OVERDUE, Set.of(ContractStatus.ACTIVE, ContractStatus.TERMINATED));

    private StatusTransition() {
    }

    public static void check(ApplicationStatus from, ApplicationStatus to) {
        verify(APPLICATION, from, to);
    }

    public static void check(ContractStatus from, ContractStatus to) {
        verify(CONTRACT, from, to);
    }

    private static <T> void verify(Map<T, Set<T>> allowed, T from, T to) {
        if (!allowed.getOrDefault(from, Set.of()).contains(to)) {
            throw BusinessException.conflict("현재 상태(" + from + ")에서는 " + to + " 처리를 할 수 없습니다.");
        }
    }
}
