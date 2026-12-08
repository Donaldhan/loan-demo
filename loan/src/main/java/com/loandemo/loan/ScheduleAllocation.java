package com.loandemo.loan;

/**
 * 单期还款分配结果，由还款模块计算，贷款模块负责落到还款计划。
 */
public record ScheduleAllocation(String scheduleId, long principalMinor, long interestMinor, long feeMinor) {
}
