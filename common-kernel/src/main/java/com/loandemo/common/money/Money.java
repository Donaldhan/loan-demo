package com.loandemo.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 金额值对象。内部始终使用最小货币单位（long）存储，避免浮点精度问题。
 */
public record Money(long minor, String currency) implements Comparable<Money> {

    public Money {
        Objects.requireNonNull(currency, "currency");
    }

    public static Money zero(String currency) {
        return new Money(0L, currency);
    }

    public static Money ofMinor(long minor, String currency) {
        return new Money(minor, currency);
    }

    public static Money ofMajor(BigDecimal major, String currency) {
        if (major == null) {
            throw new IllegalArgumentException("amount is required");
        }
        int scale = Currencies.scale(currency);
        BigDecimal scaled = major.setScale(scale, RoundingMode.HALF_UP);
        return new Money(scaled.movePointRight(scale).longValueExact(), currency);
    }

    public BigDecimal toMajor() {
        return BigDecimal.valueOf(minor, Currencies.scale(currency));
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minor, other.minor), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minor, other.minor), currency);
    }

    public Money negate() {
        return new Money(Math.negateExact(minor), currency);
    }

    public Money multiply(BigDecimal factor) {
        BigDecimal result = BigDecimal.valueOf(minor).multiply(factor).setScale(0, RoundingMode.HALF_UP);
        return new Money(result.longValueExact(), currency);
    }

    public boolean isZero() {
        return minor == 0L;
    }

    public boolean isPositive() {
        return minor > 0L;
    }

    public boolean isNegative() {
        return minor < 0L;
    }

    public Money requirePositive(String field) {
        if (minor <= 0L) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return this;
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currency mismatch: " + currency + " vs " + other.currency);
        }
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return Long.compare(minor, other.minor);
    }
}
