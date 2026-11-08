package vn.edu.lms.course.exception;

import lombok.Getter;

@Getter
public class BusinessRuleViolationException extends RuntimeException {
    private final String errorCode;
    private final String ruleCode;

    public BusinessRuleViolationException(String ruleCode, String message) {
        super(message);
        this.errorCode = CourseErrorCode.BUSINESS_RULE_VIOLATION;
        this.ruleCode = ruleCode;
    }

    public BusinessRuleViolationException(String errorCode, String ruleCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.ruleCode = ruleCode;
    }
}
