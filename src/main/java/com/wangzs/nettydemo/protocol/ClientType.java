package com.wangzs.nettydemo.protocol;

/**
 * 客户端类型枚举
 */
public enum ClientType {
    WEB("web", "网页客户端"),
    MOBILE("mobile", "移动端客户端"),
    DESKTOP("desktop", "桌面客户端"),
    API("api", "API接口客户端");

    private final String code;
    private final String description;

    ClientType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static ClientType fromCode(String code) {
        for (ClientType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return WEB; // 默认返回web类型
    }
}