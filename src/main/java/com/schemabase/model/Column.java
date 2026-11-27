package com.schemabase.model;

/**
 * Representa uma coluna de uma tabela.
 */
public class Column {

    private String name;
    private String dataType;
    private boolean nullable;
    private String defaultValue;
    private Integer length;
    private Integer precision;
    private Integer scale;
    private boolean autoIncrement;

    public Column(String name, String dataType) {
        this.name = name;
        this.dataType = dataType;
        this.nullable = true;
        this.autoIncrement = false;
    }

    public Column(String name, String dataType, boolean nullable) {
        this.name = name;
        this.dataType = dataType;
        this.nullable = nullable;
        this.autoIncrement = false;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public boolean isNullable() {
        return nullable;
    }

    public void setNullable(boolean nullable) {
        this.nullable = nullable;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public Integer getLength() {
        return length;
    }

    public void setLength(Integer length) {
        this.length = length;
    }

    public Integer getPrecision() {
        return precision;
    }

    public void setPrecision(Integer precision) {
        this.precision = precision;
    }

    public Integer getScale() {
        return scale;
    }

    public void setScale(Integer scale) {
        this.scale = scale;
    }

    public boolean isAutoIncrement() {
        return autoIncrement;
    }

    public void setAutoIncrement(boolean autoIncrement) {
        this.autoIncrement = autoIncrement;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(name).append(" ").append(dataType);
        if (length != null) {
            sb.append("(").append(length).append(")");
        }
        if (!nullable) {
            sb.append(" NOT NULL");
        }
        if (defaultValue != null) {
            sb.append(" DEFAULT ").append(defaultValue);
        }
        if (autoIncrement) {
            sb.append(" AUTO_INCREMENT");
        }
        return sb.toString();
    }
}