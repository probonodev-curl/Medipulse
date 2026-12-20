package com.medipulse.service;

import com.medipulse.dto.KafkaEvents.RawLabResultEvent;

public interface PipelineDispatcher {
    void dispatch(RawLabResultEvent event);
}
