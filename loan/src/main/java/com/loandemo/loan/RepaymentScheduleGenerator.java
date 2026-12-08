package com.loandemo.loan;

import com.loandemo.common.id.Ids;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 等额本金还款计划：每期本金相同，利息按剩余本金计算，末期本金取余数。
 */
public final class RepaymentScheduleGenerator {

    private RepaymentScheduleGenerator() {
    }

    public static List<RepaymentSchedule> generate(String loanId,
                                                   long principalMinor,
                                                   BigDecimal annualRate,
                                                   int termMonths,
                                                   LocalDate firstDueDate) {
        if (termMonths <= 0) {
            throw new IllegalArgumentException("termMonths must be positive");
        }
        BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(12), 10, RoundingMode.HALF_UP);
        long basePrincipal = principalMinor / termMonths;
        long remaining = principalMinor;
        List<RepaymentSchedule> schedules = new ArrayList<>(termMonths);

        for (int i = 1; i <= termMonths; i++) {
            long principalDue = (i == termMonths) ? remaining : basePrincipal;
            long interestDue = BigDecimal.valueOf(remaining)
                    .multiply(monthlyRate)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
            remaining -= principalDue;

            schedules.add(RepaymentSchedule.create(
                    Ids.uuid(),
                    loanId,
                    i,
                    firstDueDate.plusMonths(i - 1L),
                    principalDue,
                    interestDue,
                    0L
            ));
        }
        return schedules;
    }
}
