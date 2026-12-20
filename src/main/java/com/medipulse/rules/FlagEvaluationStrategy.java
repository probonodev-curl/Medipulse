package com.medipulse.rules;

import com.medipulse.model.ReferenceRange;
import com.medipulse.model.ResultFlag;

public interface FlagEvaluationStrategy {
    boolean supports(String testType, String parameterName);
    ResultFlag evaluate(double value, ReferenceRange range);
}
