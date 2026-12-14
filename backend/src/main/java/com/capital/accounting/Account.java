package com.capital.accounting;

/** 학습용으로 단순화한 계정과목. */
public enum Account {
    CASH("1010", "보통예금"),
    LOAN("1310", "대출채권"),
    FINANCE_LEASE("1320", "금융리스채권"),
    ADVANCE("1330", "선급자산"),
    SUSPENSE("1410", "가지급금(회수비용)"),
    ACCRUED_INCOME("1420", "미수수익"),
    OPERATING_ASSET("1510", "운용리스자산"),
    ACCUMULATED_DEPRECIATION("1519", "감가상각누계액"),
    RETURNED_VEHICLE("1520", "반납차량"),
    DEPOSIT("2110", "리스보증금"),
    PREPAID_RENT("2120", "선수리스료"),
    LOAN_INTEREST("4010", "대출이자수익"),
    FINANCE_LEASE_INTEREST("4020", "금융리스이자수익"),
    OPERATING_RENT("4030", "운용리스료수익"),
    LATE_INTEREST("4040", "연체이자수익"),
    FEE("4050", "해지수수료수익"),
    DISPOSAL_GAIN("4060", "리스자산처분이익"),
    DEPRECIATION("5010", "감가상각비"),
    DISPOSAL_LOSS("5020", "리스자산처분손실"),
    COMMISSION_EXPENSE("5030", "지급수수료"),
    ASSET_COST("5040", "리스자산관리비");

    private final String code;
    private final String title;

    Account(String code, String title) {
        this.code = code;
        this.title = title;
    }

    public String code() {
        return code;
    }

    public String title() {
        return title;
    }
}
