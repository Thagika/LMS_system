package com.lms.lms_backend.grades;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.stream.Stream;

@Converter(autoApply = true)
public class GradeConverter implements AttributeConverter<Grade, Integer> {

    @Override
    public Integer convertToDatabaseColumn(Grade grade) {
        return (grade == null) ? null : grade.getCode();
    }

    @Override
    public Grade convertToEntityAttribute(Integer code) {
        if (code == null) return null;

        return Stream.of(Grade.values())
                .filter(g -> g.getCode() == code)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown grade: " + code));
    }
}
