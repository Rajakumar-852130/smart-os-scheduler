package com.smartos.scheduler.controller;

import com.smartos.scheduler.repo.ProcessRecordRepository;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

	private final ProcessRecordRepository processRecordRepository;

	private final DataSource dataSource;

	private final Environment environment;

	public HealthController(ProcessRecordRepository processRecordRepository, DataSource dataSource,
			Environment environment) {
		this.processRecordRepository = processRecordRepository;
		this.dataSource = dataSource;
		this.environment = environment;
	}

	@GetMapping("/health")
	public Map<String, Object> health() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("status", "UP");

		List<String> profiles = Arrays.asList(environment.getActiveProfiles());
		body.put("springProfiles", profiles.isEmpty() ? List.of("default") : profiles);

		String product = "unknown";
		String jdbcUrl = "";
		boolean databaseOk = false;
		try (Connection conn = dataSource.getConnection()) {
			DatabaseMetaData md = conn.getMetaData();
			product = md.getDatabaseProductName();
			jdbcUrl = md.getURL();
			processRecordRepository.count();
			databaseOk = true;
		}
		catch (Exception ex) {
			databaseOk = false;
			body.put("databaseError", ex.getMessage());
		}
		body.put("database", databaseOk);
		body.put("databaseProduct", product);
		body.put("jdbcUrl", jdbcUrl);
		body.put("usingMySQL", "MySQL".equalsIgnoreCase(product));
		return body;
	}
}
