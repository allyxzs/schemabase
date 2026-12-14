package com.schemabase.model;

import java.util.Objects;

/** Representa uma coluna de uma tabela. */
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
        this(name, dataType, true);
    }

    public Column(String name, String dataType, boolean nullable) {
        this.name = requireText(name, "nome da coluna");
        this.dataType = requireText(dataType, "tipo da coluna").toUpperCase();
        this.nullable = nullable;
        this.autoIncrement = false;
    }

    static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("O campo " + field + " não pode ser vazio.");
        }
        return value.trim();
    }

    public Column copy() {
        Column c = new Column(name, dataType, nullable);
        c.defaultValue = defaultValue;
        c.length = length;
        c.precision = precision;
        c.scale = scale;
        c.autoIncrement = autoIncrement;
        return c;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = requireText(name, "nome da coluna"); }
    public String getDataType() { return dataType; }
    public void setDataType(String dataType) { this.dataType = requireText(dataType, "tipo da coluna").toUpperCase(); }
    public boolean isNullable() { return nullable; }
    public void setNullable(boolean nullable) { this.nullable = nullable; }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) {
        this.defaultValue = (defaultValue == null || defaultValue.isBlank()) ? null : defaultValue.trim();
    }
    public Integer getLength() { return length; }
    public void setLength(Integer length) {
        if (length != null && length <= 0) {
            throw new IllegalArgumentException("O comprimento da coluna deve ser positivo: " + length);
        }
        this.length = length;
    }
    public Integer getPrecision() { return precision; }
    public void setPrecision(Integer precision) {
        if (precision != null && precision <= 0) {
            throw new IllegalArgumentException("A precisão deve ser positiva: " + precision);
        }
        if (precision != null && scale != null && scale > precision) {
            throw new IllegalArgumentException("A escala (" + scale + ") não pode superar a precisão (" + precision + ").");
        }
        this.precision = precision;
    }
    public Integer getScale() { return scale; }
    public void setScale(Integer scale) {
        if (scale != null && scale < 0) {
            throw new IllegalArgumentException("A escala não pode ser negativa: " + scale);
        }
        if (scale != null && precision != null && scale > precision) {
            throw new IllegalArgumentException("A escala (" + scale + ") não pode superar a precisão (" + precision + ").");
        }
        this.scale = scale;
    }
    public boolean isAutoIncrement() { return autoIncrement; }
    public void setAutoIncrement(boolean autoIncrement) { this.autoIncrement = autoIncrement; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Column other = (Column) o;
        return nullable == other.nullable && autoIncrement == other.autoIncrement
                && name.equals(other.name) && dataType.equals(other.dataType)
                && Objects.equals(defaultValue, other.defaultValue)
                && Objects.equals(length, other.length)
                && Objects.equals(precision, other.precision)
                && Objects.equals(scale, other.scale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, dataType, nullable, defaultValue, length, precision, scale, autoIncrement);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(name).append(' ').append(dataType);
        if (length != null) sb.append('(').append(length).append(')');
        else if (precision != null) {
            sb.append('(').append(precision);
            if (scale != null) sb.append(',').append(scale);
            sb.append(')');
        }
        if (!nullable) sb.append(" NOT NULL");
        if (defaultValue != null) sb.append(" DEFAULT ").append(defaultValue);
        if (autoIncrement) sb.append(" AUTO_INCREMENT");
        return sb.toString();
    }
}
