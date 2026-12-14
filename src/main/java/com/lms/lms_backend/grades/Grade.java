package com.lms.lms_backend.grades;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum Grade {
    // A Tiers
    A_PLUS(1, "A+", 4.0), //A+	1	00000000 00000001
    A(2, "A", 4.0),       //A   	2   00000000 00000010
    A_MINUS(3, "A-", 3.7),//A-	3	00000000 00000011

    // B Tiers
    B_PLUS(4, "B+", 3.3), //B+	4   00000000 00000100
    B(5, "B", 3.0),       //B	    5	00000000 00000101
    B_MINUS(6, "B-", 2.7),//B-	6	00000000 00000110

    // C Tiers
    C_PLUS(7, "C+", 2.3), //C+	7	00000000 00000111
    C(8, "C", 2.0),       //C	    8	00000000 00001000

    // F Tier (Leaving a gap before failing to add any grades in future(dont do it) )
    F(15, "F", 0.0);      //F	    15	00000000 00001111

    private final int code;        // saved in the Database (TINYINT(16bits))
    @JsonValue
    private final String displayName; // sent to the Frontend JSON ("A+")
    private final double gpaValue;   // Used for gpa math

    public static Grade fromCode(int code) {
        for (Grade g : Grade.values()) {
            if (g.getCode() == code) return g;
        }
        throw new IllegalArgumentException("Unknown raw grade code: " + code);
    }
}
