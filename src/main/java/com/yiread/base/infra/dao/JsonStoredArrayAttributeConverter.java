package com.yiread.base.infra.dao;

import com.alibaba.fastjson.JSON;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

@Converter(autoApply = true)
public class JsonStoredArrayAttributeConverter<T extends JsonStored<T>> implements AttributeConverter<List<T>, String> {
    private final Class<T> clazz;

    public JsonStoredArrayAttributeConverter(Class<T> clazz) {
        this.clazz = clazz;
    }

    @Override
    public String convertToDatabaseColumn(List<T> attribute) {
        if (attribute == null) {
            return null;
        }

        return JSON.toJSONString(attribute);
    }

    @Override
    public List<T> convertToEntityAttribute(String dbData) {
        if (StringUtils.isEmpty(dbData)) {
            return null;
        }

        try {
            return JSON.parseArray(dbData, clazz);
        } catch (Exception ex) {
            throw new RuntimeException("parse json failed. " + dbData, ex);
        }
    }
}
