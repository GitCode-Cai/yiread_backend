package com.yiread.base.infra.dao;

public interface EnumInt<T extends Enum<T> & EnumInt<T>> {

    @SuppressWarnings("unchecked")
    default int intValue() {
        return ((Enum<T>) this).ordinal();
    }

    static <E extends Enum<E> & EnumInt<E>> E valueOf(Class<E> enumType, int value) {
        for (E e : enumType.getEnumConstants()) {
            if (e.intValue() == value) {
                return e;
            }
        }
        throw new IllegalStateException("No enum constant " + enumType.getCanonicalName() + "." + value);
    }
}
