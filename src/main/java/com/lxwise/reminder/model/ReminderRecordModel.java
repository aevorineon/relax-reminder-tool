package com.lxwise.reminder.model;

import com.lxwise.reminder.client.ReminderRecordClient;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;

/**
 * @author lstar
 * @create 2026-01
 * @description: 记录分页模型
 */
public class ReminderRecordModel {

    private final ObservableList<ReminderRecordProperty> items = FXCollections.observableArrayList();
    private final IntegerProperty total = new SimpleIntegerProperty(0);
    private final IntegerProperty pageNum = new SimpleIntegerProperty(1);
    private final IntegerProperty pageSize = new SimpleIntegerProperty(10);

    public ObservableList<ReminderRecordProperty> getItems() {
        return items;
    }

    public int getTotal() {
        return total.get();
    }

    public IntegerProperty totalProperty() {
        return total;
    }

    public void setTotal(int total) {
        this.total.set(total);
    }

    public int getPageNum() {
        return pageNum.get();
    }

    public IntegerProperty pageNumProperty() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum.set(pageNum);
    }

    public int getPageSize() {
        return pageSize.get();
    }

    public IntegerProperty pageSizeProperty() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize.set(pageSize);
    }

    /**
     * 从数据库加载分页数据，并更新 items 和 total
     */
    public void loadData(int pageNum, int pageSize) {

        List<ReminderRecordProperty> list =
                ReminderRecordClient.listRelax(pageNum, pageSize);

        int total = ReminderRecordClient.countRelax();

        items.setAll(list);
        setTotal(total);
    }
}
