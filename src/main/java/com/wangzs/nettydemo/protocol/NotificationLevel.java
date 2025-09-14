package com.wangzs.nettydemo.protocol;

/**
 * 通知级别枚举
 */
public enum NotificationLevel {
    INFO("info", "信息", 1),
    WARNING("warning", "警告", 2),
    ERROR("error", "错误", 3),
    SUCCESS("success", "成功", 0);

    private final String code;
    private final String description;
    private final int priority; // 优先级，数字越大越重要

    NotificationLevel(String code, String description, int priority) {
        this.code = code;
        this.description = description;
        this.priority = priority;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public int getPriority() {
        return priority;
    }

    public static NotificationLevel fromCode(String code) {
        for (NotificationLevel level : values()) {
            if (level.code.equals(code)) {
                return level;
            }
        }
        return INFO; // 默认返回信息级别
    }
}