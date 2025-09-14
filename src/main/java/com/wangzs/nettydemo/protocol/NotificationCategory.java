package com.wangzs.nettydemo.protocol;

/**
 * 通知类别枚举
 */
public enum NotificationCategory {
    SYSTEM("system", "系统通知"),
    CHAT("chat", "聊天通知"),
    USER("user", "用户通知"),
    MAINTENANCE("maintenance", "维护通知"),
    SECURITY("security", "安全通知");

    private final String code;
    private final String description;

    NotificationCategory(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static NotificationCategory fromCode(String code) {
        for (NotificationCategory category : values()) {
            if (category.code.equals(code)) {
                return category;
            }
        }
        return SYSTEM; // 默认返回系统类别
    }
}