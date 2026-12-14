package com.lms.lms_backend.grades;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GradeResponse {
    private Integer enrollmentId;
    private String grade;
    private int attemptCount;
}
