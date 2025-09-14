package com.wangzs.nettydemo.protocol;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 通知消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMessage {
    private String title;
    private String content;
    private NotificationLevel level;       // 通知级别
    private NotificationCategory category; // 通知类别
    private List<Action> actions;          // 可操作按钮（可选）
    
    // 便捷构造方法
    public NotificationMessage(String title, String content, String level, String category) {
        this.title = title;
        this.content = content;
        this.level = NotificationLevel.fromCode(level);
        this.category = NotificationCategory.fromCode(category);
    }
    
    /**
     * 创建系统通知
     */
    public static NotificationMessage systemNotification(String title, String content) {
        return new NotificationMessage(title, content, NotificationLevel.INFO, NotificationCategory.SYSTEM, null);
    }
    
    /**
     * 创建警告通知
     */
    public static NotificationMessage warningNotification(String title, String content) {
        return new NotificationMessage(title, content, NotificationLevel.WARNING, NotificationCategory.SYSTEM, null);
    }
    
    /**
     * 创建错误通知
     */
    public static NotificationMessage errorNotification(String title, String content) {
        return new NotificationMessage(title, content, NotificationLevel.ERROR, NotificationCategory.SYSTEM, null);
    }
    
    /**
     * 创建维护通知
     */
    public static NotificationMessage maintenanceNotification(String content) {
        return new NotificationMessage("系统维护通知", content, NotificationLevel.WARNING, NotificationCategory.MAINTENANCE, null);
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Action {
        private String text;
        private String action;
    }
}