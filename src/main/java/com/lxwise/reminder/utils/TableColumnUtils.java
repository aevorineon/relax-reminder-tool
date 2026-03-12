package com.lxwise.reminder.utils;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.control.TableColumn;
import javafx.util.Callback;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.temporal.TemporalAccessor;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * TableColumn 生成工具
 *
 * 特性：
 * ✔ 高性能反射缓存
 * ✔ 支持 getter / property
 * ✔ 支持国际化
 * ✔ 支持自定义列名
 * ✔ 支持字段过滤
 * ✔ 支持自定义 cellValueFactory
 * ✔ 支持列顺序控制
 * ✔ 支持列配置回调
 *


 示例：
 @FXML
 private TableView<EsCommandHistoryProperty> historyTableView;
 
List<TableColumn<EsCommandHistoryProperty, String>> columns =
TableColumnUtils.<EsCommandHistoryProperty>builder(EsCommandHistoryProperty.class)

.columnNames(Map.of(
"id", "Id",
"method", "方法",
"command", "命令",
"createTime", "创建时间"
))

.exclude("commandValue")

.order("id", "createTime", "command","method")

.customize(col -> {

if ("创建时间".equals(col.getText())) {
col.setPrefWidth(30);
col.setSortable(false);
}

})

.build();

 historyTableView.getColumns().addAll(columns);
 
 */
public final class TableColumnUtils {

    private TableColumnUtils() {}

    /**
     * 反射字段缓存
     */
    private static final Map<Class<?>, Field[]> FIELD_CACHE = new ConcurrentHashMap<>();

    /**
     * getter 缓存
     */
    private static final Map<Class<?>, Map<String, Method>> GETTER_CACHE = new ConcurrentHashMap<>();


    // =============================
    // Builder API
    // =============================

    public static <T> Builder<T> builder(Class<T> clazz) {
        return new Builder<>(clazz);
    }


    public static class Builder<T> {

        private final Class<T> clazz;

        private Map<String, String> columnNames = new HashMap<>();

        private Map<String, Callback<TableColumn.CellDataFeatures<T, String>, ObservableValue<String>>> cellFactories = new HashMap<>();

        private Set<String> excludedFields = new HashSet<>();

        private ResourceBundle bundle;

        private List<String> fieldOrder;

        private Consumer<TableColumn<T, String>> columnCustomizer;

        Builder(Class<T> clazz) {
            this.clazz = clazz;
        }

        /**
         * 设置列名映射
         */
        public Builder<T> columnNames(Map<String, String> names) {
            this.columnNames = names;
            return this;
        }

        /**
         * 设置国际化
         */
        public Builder<T> bundle(ResourceBundle bundle) {
            this.bundle = bundle;
            return this;
        }

        /**
         * 自定义 cellFactory
         */
        public Builder<T> cellFactories(
                Map<String, Callback<TableColumn.CellDataFeatures<T, String>, ObservableValue<String>>> factories) {
            this.cellFactories = factories;
            return this;
        }

        /**
         * 排除字段
         */
        public Builder<T> exclude(String... fields) {
            excludedFields.addAll(Arrays.asList(fields));
            return this;
        }

        /**
         * 指定列顺序
         */
        public Builder<T> order(String... fields) {
            this.fieldOrder = Arrays.asList(fields);
            return this;
        }

        /**
         * 列自定义
         */
        public Builder<T> customize(Consumer<TableColumn<T, String>> customizer) {
            this.columnCustomizer = customizer;
            return this;
        }

        /**
         * 构建 TableColumns
         */
        public List<TableColumn<T, String>> build() {

            List<TableColumn<T, String>> columns = new ArrayList<>();

            List<Field> fields = resolveFields(clazz);

            for (Field field : fields) {

                String fieldName = field.getName();

                if (excludedFields.contains(fieldName)) {
                    continue;
                }

                TableColumn<T, String> column = new TableColumn<>(resolveColumnName(fieldName));

                column.setCellValueFactory(resolveCellFactory(fieldName));

                if (columnCustomizer != null) {
                    columnCustomizer.accept(column);
                }

                columns.add(column);
            }

            return columns;
        }

        private String resolveColumnName(String fieldName) {

            if (columnNames != null && columnNames.containsKey(fieldName)) {
                return columnNames.get(fieldName);
            }

            if (bundle != null && bundle.containsKey(fieldName)) {
                return bundle.getString(fieldName);
            }

            return capitalize(fieldName);
        }

        private Callback<TableColumn.CellDataFeatures<T, String>, ObservableValue<String>> resolveCellFactory(
                String fieldName) {

            if (cellFactories.containsKey(fieldName)) {
                return cellFactories.get(fieldName);
            }

            return param -> {

                try {

                    Object value = readFieldValue(param.getValue(), fieldName);

                    if (value == null) {
                        return new ReadOnlyStringWrapper("");
                    }

                    if (value instanceof StringProperty sp) {
                        return sp;
                    }

                    if (value instanceof TemporalAccessor) {
                        return new ReadOnlyStringWrapper(value.toString());
                    }

                    return new ReadOnlyStringWrapper(String.valueOf(value));

                } catch (Exception e) {
                    return new ReadOnlyStringWrapper("");
                }

            };
        }

        private Object readFieldValue(T obj, String fieldName) throws Exception {

            Map<String, Method> getterMap = GETTER_CACHE.computeIfAbsent(clazz, c -> {

                Map<String, Method> map = new HashMap<>();

                for (Method method : c.getMethods()) {

                    if (method.getName().startsWith("get")) {

                        String name = method.getName().substring(3);
                        name = Character.toLowerCase(name.charAt(0)) + name.substring(1);

                        map.put(name, method);
                    }
                }

                return map;
            });

            Method getter = getterMap.get(fieldName);

            if (getter != null) {
                return getter.invoke(obj);
            }

            Field field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);

            return field.get(obj);
        }

        private List<Field> resolveFields(Class<T> clazz) {

            Field[] fields = FIELD_CACHE.computeIfAbsent(clazz, Class::getDeclaredFields);

            List<Field> fieldList = new ArrayList<>(Arrays.asList(fields));

            if (fieldOrder != null && !fieldOrder.isEmpty()) {

                fieldList.sort(Comparator.comparingInt(f -> {

                    int index = fieldOrder.indexOf(f.getName());
                    return index == -1 ? Integer.MAX_VALUE : index;
                }));
            }

            return fieldList;
        }
    }

    /**
     * 首字母大写
     */
    private static String capitalize(String str) {

        if (str == null || str.isEmpty()) {
            return str;
        }

        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }
}