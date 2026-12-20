package com.medipulse.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.medipulse.model.ReferenceRange;
import com.medipulse.model.ResultFlag;
import com.medipulse.repository.ReferenceRangeRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RuleEngineServiceTest {

    private ReferenceRangeRepository rangeRepository;
    private RuleEngineService ruleEngineService;

    @BeforeEach
    void setUp() {
        rangeRepository = mock(ReferenceRangeRepository.class);
        ruleEngineService = new RuleEngineService(rangeRepository, List.of(new RangeBasedEvaluationStrategy()));
    }

    @Test
    void evaluatesNormalLowHighAndCriticalPlatelets() {
        ReferenceRange platelets = new ReferenceRange("DENGUE_PANEL", "PLATELETS", "10^3/uL", 150.0, 450.0, 50.0, 1000.0);
        when(rangeRepository.findByTestTypeIgnoreCaseAndParameterNameIgnoreCase("DENGUE_PANEL", "PLATELETS"))
            .thenReturn(Optional.of(platelets));

        assertThat(ruleEngineService.evaluate("DENGUE_PANEL", "PLATELETS", 210.0).flag()).isEqualTo(ResultFlag.NORMAL);
        assertThat(ruleEngineService.evaluate("DENGUE_PANEL", "PLATELETS", 110.0).flag()).isEqualTo(ResultFlag.LOW);
        assertThat(ruleEngineService.evaluate("DENGUE_PANEL", "PLATELETS", 500.0).flag()).isEqualTo(ResultFlag.HIGH);
        assertThat(ruleEngineService.evaluate("DENGUE_PANEL", "PLATELETS", 32.0).flag()).isEqualTo(ResultFlag.CRITICAL);
        assertThat(ruleEngineService.evaluate("DENGUE_PANEL", "PLATELETS", 1200.0).flag()).isEqualTo(ResultFlag.CRITICAL);
    }
}
