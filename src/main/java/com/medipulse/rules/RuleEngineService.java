package com.medipulse.rules;

import com.medipulse.model.ReferenceRange;
import com.medipulse.model.ResultFlag;
import com.medipulse.repository.ReferenceRangeRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RuleEngineService {

    private final ReferenceRangeRepository referenceRangeRepository;
    private final List<FlagEvaluationStrategy> strategies;

    public RuleEngineService(ReferenceRangeRepository referenceRangeRepository,
                             List<FlagEvaluationStrategy> strategies) {
        this.referenceRangeRepository = referenceRangeRepository;
        this.strategies = strategies;
    }

    public EvaluationOutcome evaluate(String testType, String parameterName, double value) {
        ReferenceRange range = referenceRangeRepository
            .findByTestTypeIgnoreCaseAndParameterNameIgnoreCase(testType, parameterName)
            .orElse(null);

        FlagEvaluationStrategy strategy = strategies.stream()
            .filter(s -> s.supports(testType, parameterName))
            .findFirst()
            .orElseThrow();

        ResultFlag flag = strategy.evaluate(value, range);
        Double low = range != null ? range.getNormalLow() : null;
        Double high = range != null ? range.getNormalHigh() : null;
        return new EvaluationOutcome(flag, low, high);
    }

    public record EvaluationOutcome(ResultFlag flag, Double referenceLow, Double referenceHigh) {}
}
