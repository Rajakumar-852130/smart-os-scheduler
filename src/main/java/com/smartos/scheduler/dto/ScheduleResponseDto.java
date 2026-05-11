package com.smartos.scheduler.dto;

import java.util.List;

public record ScheduleResponseDto(String algorithm, List<GanttSegmentDto> gantt, List<ProcessMetricsDto> metrics,
		double avgWaitingTime, double avgTurnaroundTime, int makespan, List<String> readyQueueLog,
		double cpuUtilizationPercent, double ramUsagePercent) {
}
