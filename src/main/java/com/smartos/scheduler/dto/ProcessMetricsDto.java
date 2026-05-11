package com.smartos.scheduler.dto;

public record ProcessMetricsDto(String name, int arrivalTime, int burstTime, int waitingTime, int turnaroundTime,
		int responseTime) {
}
