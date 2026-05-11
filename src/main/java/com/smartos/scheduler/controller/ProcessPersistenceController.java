package com.smartos.scheduler.controller;

import com.smartos.scheduler.dto.ProcessInputDto;
import com.smartos.scheduler.entity.ProcessRecord;
import com.smartos.scheduler.repo.ProcessRecordRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/processes")
public class ProcessPersistenceController {

	private final ProcessRecordRepository repository;

	public ProcessPersistenceController(ProcessRecordRepository repository) {
		this.repository = repository;
	}

	@GetMapping
	public List<ProcessRecord> list() {
		return repository.findAll();
	}

	@PostMapping
	public ProcessRecord save(@RequestBody ProcessInputDto dto) {
		ProcessRecord e = new ProcessRecord();
		e.setName(dto.name());
		e.setBurstTime(dto.burstTime());
		e.setArrivalTime(dto.arrivalTime());
		e.setPriority(dto.priority());
		e.setCreatedAt(Instant.now());
		return repository.save(e);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		repository.deleteById(id);
		return ResponseEntity.noContent().build();
	}
}
