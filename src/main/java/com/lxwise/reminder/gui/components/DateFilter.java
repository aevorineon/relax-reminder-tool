package com.lxwise.reminder.gui.components;

import javafx.beans.property.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Popup;

import java.time.*;
import java.util.function.BooleanSupplier;

/** Theme-aware calendar with no native date-picker skin. */
public final class DateFilter extends Button {
    private final ObjectProperty<LocalDate> value = new SimpleObjectProperty<>();
    private final Popup popup = new Popup();
    private YearMonth month = YearMonth.now();
    private final BooleanSupplier dark;
    private final String prompt;

    public DateFilter(BooleanSupplier dark) {
        this(dark, "选择日期  ▦");
    }

    public DateFilter(BooleanSupplier dark, String prompt) {
        this.prompt = prompt;
        this.dark = dark;
        setText(prompt);
        setAccessibleText("筛选记录日期");
        value.addListener((o, a, b) -> setText(b == null ? prompt : b.toString() + "  ▦"));
        setOnAction(e -> {
            if (popup.isShowing()) {
                popup.hide();
                return;
            }
            draw();
            var p = localToScreen(0, getHeight() + 6);
            popup.show(this, p.getX(), p.getY());
        });
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
    }

    public ObjectProperty<LocalDate> valueProperty() {
        return value;
    }

    public LocalDate getValue() {
        return value.get();
    }

    public void setValue(LocalDate d) {
        value.set(d);
    }

    private void draw() {
        VBox panel = new VBox(14);
        panel.getStyleClass().addAll("app", "calendar");
        if (dark.getAsBoolean()) panel.getStyleClass().add("dark");
        panel.getStylesheets()
                .add(getClass().getResource("/com/lxwise/reminder/css/style.css").toExternalForm());
        Button prev = new Button("‹"), next = new Button("›");
        Label title = new Label(month.getYear() + " 年 " + month.getMonthValue() + " 月");
        title.setMaxWidth(Double.MAX_VALUE);
        title.setAlignment(javafx.geometry.Pos.CENTER);
        HBox.setHgrow(title, Priority.ALWAYS);
        prev.setOnAction(e -> {
            month = month.minusMonths(1);
            draw();
        });
        next.setOnAction(e -> {
            month = month.plusMonths(1);
            draw();
        });
        HBox header = new HBox(8, prev, title, next);
        GridPane grid = new GridPane();
        grid.setHgap(3);
        grid.setVgap(3);
        String[] names = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < 7; i++) {
            Label l = new Label(names[i]);
            l.getStyleClass().add("small");
            l.setPrefWidth(36);
            l.setAlignment(javafx.geometry.Pos.CENTER);
            grid.add(l, i, 0);
        }
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 1; i <= month.lengthOfMonth(); i++) {
            LocalDate d = month.atDay(i);
            Button day = new Button("" + i);
            day.getStyleClass().add("calendar-day");
            if (d.equals(value.get())) day.getStyleClass().add("primary");
            day.setDisable(
                    d.isAfter(LocalDate.now()) || d.isBefore(LocalDate.now().minusMonths(1)));
            day.setOnAction(e -> {
                value.set(d);
                popup.hide();
            });
            grid.add(day, (offset + i - 1) % 7, 1 + (offset + i - 1) / 7);
        }
        Button clear = new Button("清除日期");
        clear.setOnAction(e -> {
            value.set(null);
            popup.hide();
        });
        panel.getChildren().addAll(header, grid, clear);
        popup.getContent().setAll(panel);
    }
}
