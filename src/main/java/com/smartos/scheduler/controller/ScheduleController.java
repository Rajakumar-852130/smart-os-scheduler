package com.smartos.scheduler.controller;

import com.smartos.scheduler.dto.ScheduleRequestDto;
import com.smartos.scheduler.dto.ScheduleResponseDto;
import com.smartos.scheduler.service.SchedulingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ScheduleController {

	private final SchedulingService schedulingService;

	public ScheduleController(SchedulingService schedulingService) {
		this.schedulingService = schedulingService;
	}

	@PostMapping("/simulate")
	public ResponseEntity<ScheduleResponseDto> simulate(@RequestBody ScheduleRequestDto body) {
		return ResponseEntity.ok(schedulingService.simulate(body));
	}
}
