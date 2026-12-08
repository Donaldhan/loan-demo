package com.loandemo.common.id;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class Ids {

    private static final DateTimeFormatter NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private Ids() {
    }

    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 生成带前缀的业务编号，例如 LN-20261208153012-8f3a1c。
     * 业务编号只用于展示和对接，数据库主键仍使用 UUID。
     */
    public static String businessNo(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        return prefix + "-" + LocalDateTime.now().format(NO_TIME) + "-" + suffix;
    }
}
