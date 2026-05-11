package com.smartos.scheduler.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScheduleRequestDto(String algorithm, Integer quantum, List<ProcessInputDto> processes) {

	public ScheduleRequestDto {
		if (quantum == null || quantum < 1) {
			quantum = 2;
		}
	}
}
