package com.yiread.base.infra.dao;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class EnumIntAttributeConverter<E extends Enum<E> & EnumInt<E>> implements AttributeConverter<E, Integer> {
    private final Class<E> cls;

    public EnumIntAttributeConverter(Class<E> cls) {
        this.cls = cls;
    }

    @Override
    public Integer convertToDatabaseColumn(E attribute) {
        return attribute.intValue();
    }

    @Override
    public E convertToEntityAttribute(Integer dbData) {
        return EnumInt.valueOf(this.cls, dbData);
    }
}
