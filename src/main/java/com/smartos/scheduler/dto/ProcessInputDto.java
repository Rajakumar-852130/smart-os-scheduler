package com.smartos.scheduler.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProcessInputDto(String name, Integer burstTime, Integer arrivalTime, Integer priority) {

	public ProcessInputDto {
		if (name == null || name.isBlank()) {
			name = "Process";
		}
		if (burstTime == null || burstTime < 1) {
			burstTime = 1;
		}
		if (arrivalTime == null || arrivalTime < 0) {
			arrivalTime = 0;
		}
		if (priority == null) {
			priority = 5;
		}
	}
}
