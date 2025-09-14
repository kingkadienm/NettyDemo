package com.wangzs.nettydemo.protocol;

/**
 * 聊天消息类型枚举
 */
public enum ChatMessageType {
    TEXT("text", "文本消息"),
    IMAGE("image", "图片消息"),
    FILE("file", "文件消息"),
    SYSTEM("system", "系统消息"),
    VOICE("voice", "语音消息"),
    VIDEO("video", "视频消息");

    private final String code;
    private final String description;

    ChatMessageType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static ChatMessageType fromCode(String code) {
        for (ChatMessageType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return TEXT; // 默认返回文本类型
    }
}