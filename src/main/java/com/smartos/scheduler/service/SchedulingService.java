package com.smartos.scheduler.service;

import com.smartos.scheduler.dto.GanttSegmentDto;
import com.smartos.scheduler.dto.ProcessInputDto;
import com.smartos.scheduler.dto.ProcessMetricsDto;
import com.smartos.scheduler.dto.ScheduleRequestDto;
import com.smartos.scheduler.dto.ScheduleResponseDto;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Service
public class SchedulingService {

	private static final int ASSUMED_RAM_MB = 8192;
	private static final int MB_PER_BURST_UNIT = 180;

	public ScheduleResponseDto simulate(ScheduleRequestDto request) {
		if (request.processes() == null || request.processes().isEmpty()) {
			throw new IllegalArgumentException("Add at least one process.");
		}
		String algo = request.algorithm() == null ? "FCFS" : request.algorithm().trim().toUpperCase(Locale.ROOT);
		int quantum = request.quantum() == null ? 2 : request.quantum();

		List<ProcessInputDto> inputs = request.processes();
		int n = inputs.size();
		int[] arrival = new int[n];
		int[] burst = new int[n];
		String[] name = new String[n];
		int[] priority = new int[n];
		for (int i = 0; i < n; i++) {
			ProcessInputDto p = inputs.get(i);
			arrival[i] = p.arrivalTime();
			burst[i] = p.burstTime();
			name[i] = p.name();
			priority[i] = p.priority();
		}

		return switch (algo) {
			case "FCFS" -> runFcfs(arrival, burst, name, priority, "FCFS");
			case "SJF" -> runSjf(arrival, burst, name, priority, "SJF");
			case "RR", "ROUND_ROBIN", "ROUNDROBIN" -> runRoundRobin(arrival, burst, name, priority, quantum, "RR");
			case "PRIORITY", "PRI" -> runPriorityNp(arrival, burst, name, priority, "PRIORITY");
			default -> throw new IllegalArgumentException("Unknown algorithm: " + request.algorithm()
					+ ". Use FCFS, SJF, RR, or PRIORITY.");
		};
	}

	private ScheduleResponseDto runFcfs(int[] arrival, int[] burst, String[] name, int[] priority, String algo) {
		int n = arrival.length;
		Integer[] order = IntStream.range(0, n).boxed()
				.sorted(Comparator.comparingInt((Integer i) -> arrival[i]).thenComparingInt(i -> i))
				.toArray(Integer[]::new);

		List<GanttSegmentDto> gantt = new ArrayList<>();
		int[] completion = new int[n];
		int[] firstStart = new int[n];
		java.util.Arrays.fill(firstStart, -1);

		int time = 0;
		for (Integer idx : order) {
			if (time < arrival[idx]) {
				gantt.add(new GanttSegmentDto("IDLE", time, arrival[idx]));
				time = arrival[idx];
			}
			int start = time;
			int end = time + burst[idx];
			gantt.add(new GanttSegmentDto(name[idx], start, end));
			firstStart[idx] = start;
			completion[idx] = end;
			time = end;
		}

		int makespan = time;
		List<String> readyLog = buildReadyLogFromFcfsOrder(order, name);
		return buildResponse(algo, gantt, arrival, burst, name, completion, firstStart, makespan, readyLog);
	}

	private List<String> buildReadyLogFromFcfsOrder(Integer[] order, String[] name) {
		List<String> log = new ArrayList<>();
		StringBuilder line = new StringBuilder("Ready queue (arrival order): ");
		for (int i = 0; i < order.length; i++) {
			if (i > 0) {
				line.append(" → ");
			}
			line.append(name[order[i]]);
		}
		log.add(line.toString());
		return log;
	}

	private ScheduleResponseDto runSjf(int[] arrival, int[] burst, String[] name, int[] priority, String algo) {
		int n = arrival.length;
		boolean[] done = new boolean[n];
		int[] completion = new int[n];
		int[] firstStart = new int[n];
		java.util.Arrays.fill(firstStart, -1);

		List<GanttSegmentDto> gantt = new ArrayList<>();
		List<String> readyLog = new ArrayList<>();
		int finished = 0;
		int time = 0;

		while (finished < n) {
			int best = -1;
			for (int i = 0; i < n; i++) {
				if (done[i] || arrival[i] > time) {
					continue;
				}
				if (best < 0) {
					best = i;
				}
				else if (burst[i] < burst[best]) {
					best = i;
				}
				else if (burst[i] == burst[best]) {
					if (arrival[i] < arrival[best] || (arrival[i] == arrival[best] && i < best)) {
						best = i;
					}
				}
			}

			if (best < 0) {
				int nextArr = Integer.MAX_VALUE;
				for (int i = 0; i < n; i++) {
					if (!done[i]) {
						nextArr = Math.min(nextArr, arrival[i]);
					}
				}
				if (time < nextArr) {
					gantt.add(new GanttSegmentDto("IDLE", time, nextArr));
					time = nextArr;
				}
				continue;
			}

			appendReadyQueueLog(arrival, burst, name, done, time, readyLog);
			int start = time;
			int end = time + burst[best];
			gantt.add(new GanttSegmentDto(name[best], start, end));
			if (firstStart[best] < 0) {
				firstStart[best] = start;
			}
			completion[best] = end;
			time = end;
			done[best] = true;
			finished++;
		}

		int makespan = time;
		return buildResponse(algo, gantt, arrival, burst, name, completion, firstStart, makespan, readyLog);
	}

	private void appendReadyQueueLog(int[] arrival, int[] burst, String[] name, boolean[] done, int time,
			List<String> readyLog) {
		List<Integer> ready = new ArrayList<>();
		for (int i = 0; i < arrival.length; i++) {
			if (!done[i] && arrival[i] <= time) {
				ready.add(i);
			}
		}
		ready.sort(Comparator.comparingInt((Integer i) -> burst[i]).thenComparingInt(i -> arrival[i]).thenComparingInt(i -> i));
		StringBuilder sb = new StringBuilder("Ready (SJF): ");
		for (int i = 0; i < ready.size(); i++) {
			if (i > 0) {
				sb.append(" → ");
			}
			sb.append(name[ready.get(i)]).append("(").append(burst[ready.get(i)]).append(")");
		}
		readyLog.add(sb.toString());
	}

	private ScheduleResponseDto runPriorityNp(int[] arrival, int[] burst, String[] name, int[] priority,
			String algo) {
		int n = arrival.length;
		boolean[] done = new boolean[n];
		int[] completion = new int[n];
		int[] firstStart = new int[n];
		java.util.Arrays.fill(firstStart, -1);

		List<GanttSegmentDto> gantt = new ArrayList<>();
		List<String> readyLog = new ArrayList<>();
		int finished = 0;
		int time = 0;

		while (finished < n) {
			int best = -1;
			for (int i = 0; i < n; i++) {
				if (done[i] || arrival[i] > time) {
					continue;
				}
				if (best < 0) {
					best = i;
				}
				else if (priority[i] < priority[best]) {
					best = i;
				}
				else if (priority[i] == priority[best]) {
					if (arrival[i] < arrival[best] || (arrival[i] == arrival[best] && i < best)) {
						best = i;
					}
				}
			}

			if (best < 0) {
				int nextArr = Integer.MAX_VALUE;
				for (int i = 0; i < n; i++) {
					if (!done[i]) {
						nextArr = Math.min(nextArr, arrival[i]);
					}
				}
				if (time < nextArr) {
					gantt.add(new GanttSegmentDto("IDLE", time, nextArr));
					time = nextArr;
				}
				continue;
			}

			appendPriorityReadyLog(arrival, name, priority, done, time, readyLog);
			int start = time;
			int end = time + burst[best];
			gantt.add(new GanttSegmentDto(name[best], start, end));
			if (firstStart[best] < 0) {
				firstStart[best] = start;
			}
			completion[best] = end;
			time = end;
			done[best] = true;
			finished++;
		}

		int makespan = time;
		return buildResponse(algo, gantt, arrival, burst, name, completion, firstStart, makespan, readyLog);
	}

	private void appendPriorityReadyLog(int[] arrival, String[] name, int[] priority, boolean[] done, int time,
			List<String> readyLog) {
		List<Integer> ready = new ArrayList<>();
		for (int i = 0; i < arrival.length; i++) {
			if (!done[i] && arrival[i] <= time) {
				ready.add(i);
			}
		}
		ready.sort(Comparator.comparingInt((Integer i) -> priority[i]).thenComparingInt(i -> arrival[i])
				.thenComparingInt(i -> i));
		StringBuilder sb = new StringBuilder("Ready (priority): ");
		for (int i = 0; i < ready.size(); i++) {
			if (i > 0) {
				sb.append(" → ");
			}
			int idx = ready.get(i);
			sb.append(name[idx]).append("[pri=").append(priority[idx]).append("]");
		}
		readyLog.add(sb.toString());
	}

	private ScheduleResponseDto runRoundRobin(int[] arrival, int[] burst, String[] name, int[] priority, int quantum,
			String algo) {
		int n = arrival.length;
		int[] remaining = java.util.Arrays.copyOf(burst, n);
		int[] completion = new int[n];
		int[] firstStart = new int[n];
		java.util.Arrays.fill(firstStart, -1);
		boolean[] finished = new boolean[n];

		ArrayDeque<Integer> queue = new ArrayDeque<>();
		boolean[] inQueue = new boolean[n];
		List<GanttSegmentDto> gantt = new ArrayList<>();
		List<String> readyLog = new ArrayList<>();

		int time = 0;
		int doneCount = 0;

		while (doneCount < n) {
			for (int i = 0; i < n; i++) {
				if (!finished[i] && arrival[i] <= time && remaining[i] > 0 && !inQueue[i]) {
					queue.addLast(i);
					inQueue[i] = true;
				}
			}

			if (queue.isEmpty()) {
				int next = Integer.MAX_VALUE;
				for (int i = 0; i < n; i++) {
					if (!finished[i] && remaining[i] > 0) {
						next = Math.min(next, arrival[i]);
					}
				}
				if (next == Integer.MAX_VALUE) {
					break;
				}
				if (time < next) {
					gantt.add(new GanttSegmentDto("IDLE", time, next));
					time = next;
				}
				continue;
			}

			logQueueState(name, queue, readyLog);
			int idx = queue.pollFirst();
			inQueue[idx] = false;
			if (remaining[idx] <= 0) {
				continue;
			}

			int slice = Math.min(quantum, remaining[idx]);
			int start = time;
			if (firstStart[idx] < 0) {
				firstStart[idx] = start;
			}
			int end = start + slice;
			gantt.add(new GanttSegmentDto(name[idx], start, end));
			remaining[idx] -= slice;
			time = end;

			if (remaining[idx] == 0) {
				finished[idx] = true;
				completion[idx] = time;
				doneCount++;
			}

			List<Integer> arrivals = new ArrayList<>();
			for (int j = 0; j < n; j++) {
				if (j == idx) {
					continue;
				}
				if (!finished[j] && remaining[j] > 0 && arrival[j] <= time && !inQueue[j]) {
					arrivals.add(j);
				}
			}
			arrivals.sort(Comparator.comparingInt((Integer j) -> arrival[j]).thenComparingInt(j -> j));
			for (int j : arrivals) {
				queue.addLast(j);
				inQueue[j] = true;
			}

			if (remaining[idx] > 0) {
				queue.addLast(idx);
				inQueue[idx] = true;
			}
		}

		int makespan = time;
		return buildResponse(algo, gantt, arrival, burst, name, completion, firstStart, makespan, readyLog);
	}

	private void logQueueState(String[] name, ArrayDeque<Integer> queue, List<String> readyLog) {
		StringBuilder sb = new StringBuilder("Ready queue: ");
		int k = 0;
		for (int idx : queue) {
			if (k++ > 0) {
				sb.append(" → ");
			}
			sb.append(name[idx]);
		}
		readyLog.add(sb.toString());
	}

	private ScheduleResponseDto buildResponse(String algo, List<GanttSegmentDto> gantt, int[] arrival, int[] burst,
			String[] name, int[] completion, int[] firstStart, int makespan, List<String> readyQueueLog) {
		int n = arrival.length;
		List<ProcessMetricsDto> metrics = new ArrayList<>();
		double sumWt = 0;
		double sumTat = 0;

		for (int i = 0; i < n; i++) {
			int tat = completion[i] - arrival[i];
			int wt = tat - burst[i];
			int rt = firstStart[i] - arrival[i];
			metrics.add(new ProcessMetricsDto(name[i], arrival[i], burst[i], wt, tat, rt));
			sumWt += wt;
			sumTat += tat;
		}

		double busy = 0;
		for (GanttSegmentDto seg : gantt) {
			if (!"IDLE".equals(seg.processName())) {
				busy += (seg.end() - seg.start());
			}
		}
		double cpuUtil = makespan == 0 ? 0 : (busy / makespan) * 100.0;

		int totalMem = 0;
		for (int b : burst) {
			totalMem += b * MB_PER_BURST_UNIT + 256;
		}
		double ramPct = Math.min(95.0, (totalMem / (double) ASSUMED_RAM_MB) * 100.0);

		return new ScheduleResponseDto(algo, gantt, metrics, sumWt / n, sumTat / n, makespan, readyQueueLog, cpuUtil,
				ramPct);
	}
}
