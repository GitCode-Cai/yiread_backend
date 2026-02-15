package com.yiread.base.infra.dao;

import com.alibaba.fastjson.JSON;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.apache.commons.lang3.StringUtils;

@Converter(autoApply = true)
public class JsonStoredAttributeConverter<T extends JsonStored<T>> implements AttributeConverter<T, String> {
    private final Class<T> clazz;

    public JsonStoredAttributeConverter(Class<T> clazz) {
        this.clazz = clazz;
    }

    @Override
    public String convertToDatabaseColumn(T attribute) {
        if (attribute == null) {
            return null;
        }

        return JSON.toJSONString(attribute);
    }

    @Override
    public T convertToEntityAttribute(String dbData) {
        if (StringUtils.isEmpty(dbData)) {
            return null;
        }

        try {
            return JSON.parseObject(dbData, clazz);
        } catch (Exception ex) {
            throw new RuntimeException("parse json failed. " + dbData, ex);
        }
    }
}
