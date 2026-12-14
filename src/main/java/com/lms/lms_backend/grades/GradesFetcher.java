package com.lms.lms_backend.grades;


import java.util.UUID;

public interface GradesFetcher {
    Integer getEnrollmentId();
    Integer getCourseId();
    UUID getStudentId();
    // Hidden Getter: Spring JPA automatically maps this to your SMALLINT column
    Integer getGradeData();

    // get the grade easily from the grades column
    default Grade getGrade() {
        if (getGradeData() == null) return null;
        int rawGradeCode = getGradeData() & 0xFF; // Decodes last 8 bits
        return Grade.fromCode(rawGradeCode);      // Returns Grade.A_PLUS, Grade.B, etc.
    }

    //processing the Attempt Count
    default int getAttempt() {
        if (getGradeData() == null) return 0;
        return getGradeData() >> 8; // Bitwise right-shift directly returns the primitive int
    }
}