package com.smartos.scheduler;

import com.smartos.scheduler.dto.GanttSegmentDto;
import com.smartos.scheduler.dto.ProcessInputDto;
import com.smartos.scheduler.dto.ScheduleRequestDto;
import com.smartos.scheduler.dto.ScheduleResponseDto;
import com.smartos.scheduler.service.SchedulingService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchedulingServiceTest {

	private final SchedulingService service = new SchedulingService();

	@Test
	void fcfsSimpleOrder() {
		List<ProcessInputDto> procs = List.of(
				new ProcessInputDto("P1", 5, 0, 5),
				new ProcessInputDto("P2", 3, 0, 5),
				new ProcessInputDto("P3", 8, 0, 5));
		ScheduleResponseDto r = service.simulate(new ScheduleRequestDto("FCFS", 2, procs));
		assertThat(r.makespan()).isEqualTo(16);
		assertThat(r.gantt().stream().filter(g -> !"IDLE".equals(g.processName())).map(GanttSegmentDto::processName))
				.containsExactly("P1", "P2", "P3");
	}

	@Test
	void sjfPicksShorterJob() {
		List<ProcessInputDto> procs = List.of(
				new ProcessInputDto("A", 6, 0, 5),
				new ProcessInputDto("B", 2, 0, 5),
				new ProcessInputDto("C", 8, 0, 5));
		ScheduleResponseDto r = service.simulate(new ScheduleRequestDto("SJF", 2, procs));
		assertThat(r.gantt().getFirst().processName()).isEqualTo("B");
	}
}
