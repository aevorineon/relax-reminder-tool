package com.lxwise.reminder.model;

/**
 * @author lstar
 * @create 2025-02
 * @description: 键值 对
 */
// K 为逻辑值类型（如 String, Integer）, V 为显示的标签（String）
public record KeyValue<K>(K key, String label) {
    @Override
    public String toString() {
        return label; // 默认显示 label
    }
}