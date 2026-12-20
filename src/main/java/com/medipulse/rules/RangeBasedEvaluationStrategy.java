package com.medipulse.rules;

import com.medipulse.model.ReferenceRange;
import com.medipulse.model.ResultFlag;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(100)
public class RangeBasedEvaluationStrategy implements FlagEvaluationStrategy {

    @Override
    public boolean supports(String testType, String parameterName) {
        return true;
    }

    @Override
    public ResultFlag evaluate(double value, ReferenceRange range) {
        if (range == null) {
            return ResultFlag.NORMAL;
        }
        if (range.getCriticalLow() != null && value < range.getCriticalLow()) {
            return ResultFlag.CRITICAL;
        }
        if (range.getCriticalHigh() != null && value > range.getCriticalHigh()) {
            return ResultFlag.CRITICAL;
        }
        if (range.getNormalLow() != null && value < range.getNormalLow()) {
            return ResultFlag.LOW;
        }
        if (range.getNormalHigh() != null && value > range.getNormalHigh()) {
            return ResultFlag.HIGH;
        }
        return ResultFlag.NORMAL;
    }
}
