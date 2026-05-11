const COLORS = [
	"#3d5afe",
	"#00c853",
	"#ff6d00",
	"#aa00ff",
	"#00bcd4",
	"#ffc107",
	"#e91e63",
	"#795548",
];

const colorMap = new Map();

function colorFor(name) {
	if (name === "IDLE") {
		return null;
	}
	if (!colorMap.has(name)) {
		colorMap.set(name, COLORS[colorMap.size % COLORS.length]);
	}
	return colorMap.get(name);
}

function theme() {
	return document.body.getAttribute("data-theme") || "light";
}

function initThemeToggle() {
	const saved = localStorage.getItem("smartos-theme") || "dark";
	document.body.setAttribute("data-theme", saved);
	
	const updateIcon = (t) => {
		const icon = document.getElementById("themeIcon");
		if (icon) {
			icon.className = t === "dark" ? "bi bi-sun-fill text-warning" : "bi bi-moon-stars-fill";
		}
	};
	updateIcon(saved);

	document.getElementById("themeToggle").addEventListener("click", () => {
		const next = document.body.getAttribute("data-theme") === "dark" ? "light" : "dark";
		document.body.setAttribute("data-theme", next);
		localStorage.setItem("smartos-theme", next);
		updateIcon(next);
		
		if (window.cpuRamChart) {
			window.cpuRamChart.destroy();
			window.cpuRamChart = null;
		}
		const last = window.lastResourcePayload;
		if (last) {
			renderCharts(last.cpu, last.ram);
		}
	});
}

function showToast(message, variant) {
	const el = document.getElementById("appToast");
	const body = document.getElementById("appToastBody");
	if (!el || !body || typeof bootstrap === "undefined") {
		return;
	}
	body.textContent = message;
	el.classList.remove("text-bg-success", "text-bg-danger", "text-bg-warning");
	el.classList.add(
		variant === "danger" ? "text-bg-danger" : variant === "warning" ? "text-bg-warning" : "text-bg-success",
	);
	const t = bootstrap.Toast.getOrCreateInstance(el, { delay: 3500 });
	t.show();
}


async function loadSavedProcesses() {
	const tbody = document.querySelector("#procTable tbody");
	tbody.innerHTML = "";
	try {
		const res = await fetch("/api/processes");
		if (!res.ok) {
			throw new Error("load");
		}
		const rows = await res.json();
		if (rows.length === 0) {
			addRowToTable("Chrome", 5, 0, 5, null);
			addRowToTable("VS Code", 3, 0, 5, null);
			return;
		}
		rows.forEach((r) => {
			addRowToTable(r.name, r.burstTime, r.arrivalTime, r.priority, r.id);
		});
	} catch {
		addRowToTable("Chrome", 5, 0, 5, null);
		addRowToTable("VS Code", 3, 0, 5, null);
	}
}

function addRowToTable(name, burst, arrival, priority, savedId) {
	const tbody = document.querySelector("#procTable tbody");
	const tr = document.createElement("tr");
	tr.dataset.savedId = savedId ?? "";
	tr.innerHTML = `
		<td><input class="form-control form-control-sm" value="${escapeHtml(name)}" data-field="name" /></td>
		<td><input type="number" min="1" class="form-control form-control-sm" value="${burst}" data-field="burst" /></td>
		<td><input type="number" min="0" class="form-control form-control-sm" value="${arrival}" data-field="arrival" /></td>
		<td><input type="number" min="0" class="form-control form-control-sm" value="${priority}" data-field="priority" /></td>
		<td class="text-end">
			<button type="button" class="btn btn-sm btn-outline-primary me-1 btn-save-row">Save</button>
			<button type="button" class="btn btn-sm btn-outline-danger btn-del-row">Remove</button>
		</td>`;
	tbody.appendChild(tr);
}

function escapeHtml(s) {
	return String(s)
		.replaceAll("&", "&amp;")
		.replaceAll("<", "&lt;")
		.replaceAll(">", "&gt;")
		.replaceAll('"', "&quot;");
}

function collectProcesses() {
	const rows = [...document.querySelectorAll("#procTable tbody tr")];
	return rows.map((tr) => ({
		name: tr.querySelector('[data-field="name"]').value.trim() || "Process",
		burstTime: Number(tr.querySelector('[data-field="burst"]').value || 1),
		arrivalTime: Number(tr.querySelector('[data-field="arrival"]').value || 0),
		priority: Number(tr.querySelector('[data-field="priority"]').value || 5),
	}));
}

function renderGantt(gantt, makespan) {
	const bar = document.getElementById("ganttBar");
	const ticks = document.getElementById("ganttTicks");
	bar.innerHTML = "";
	ticks.innerHTML = "";
	if (!gantt || gantt.length === 0) {
		return;
	}
	gantt.forEach((seg) => {
		const span = seg.end - seg.start;
		const pct = makespan > 0 ? (span / makespan) * 100 : 0;
		const el = document.createElement("div");
		el.className = "gantt-seg" + (seg.processName === "IDLE" ? " idle" : "");
		el.style.flex = `0 0 ${pct}%`;
		el.textContent = seg.processName;
		const c = colorFor(seg.processName);
		if (c) {
			el.style.background = c;
		}
		bar.appendChild(el);
	});
	const tickSet = new Set();
	tickSet.add(gantt[0].start);
	gantt.forEach((seg) => tickSet.add(seg.end));

	tickSet.forEach((t) => {
		const pct = makespan > 0 ? (t / makespan) * 100 : 0;
		const span = document.createElement("span");
		span.className = "gantt-tick-label";
		span.style.left = `${pct}%`;
		span.textContent = t;
		
		// Adjust edges so they don't overflow the screen
		if (pct === 0) span.style.transform = "translateX(0)";
		if (pct === 100) span.style.transform = "translateX(-100%)";
		
		ticks.appendChild(span);
	});
}

function renderMetrics(metrics) {
	const tbody = document.querySelector("#metricsTable tbody");
	tbody.innerHTML = "";
	metrics.forEach((m) => {
		const tr = document.createElement("tr");
		tr.innerHTML = `<td>${escapeHtml(m.name)}</td><td>${m.arrivalTime}</td><td>${m.burstTime}</td><td>${m.waitingTime}</td><td>${m.turnaroundTime}</td><td>${m.responseTime}</td>`;
		tbody.appendChild(tr);
	});
}

function renderReadyLog(lines) {
	const el = document.getElementById("readyLog");
	el.textContent = (lines || []).join("\n");
}

function renderCharts(cpu, ram) {
	const ctx = document.getElementById("resourceChart").getContext("2d");
	const isDark = theme() === "dark";
	const text = isDark ? "#ffffff" : "#0f172a";
	const grid = isDark ? "rgba(255,255,255,0.1)" : "rgba(0,0,0,0.05)";
	
	const gradCpu = ctx.createLinearGradient(0, 0, 0, 400);
	gradCpu.addColorStop(0, '#0ea5e9');
	gradCpu.addColorStop(1, 'rgba(14, 165, 233, 0.2)');

	const gradRam = ctx.createLinearGradient(0, 0, 0, 400);
	gradRam.addColorStop(0, '#2dd4bf');
	gradRam.addColorStop(1, 'rgba(45, 212, 191, 0.2)');

	const data = {
		labels: ["CPU utilization", "RAM (model)"],
		datasets: [
			{
				label: "%",
				data: [Math.min(100, cpu), Math.min(100, ram)],
				backgroundColor: [gradCpu, gradRam],
				borderRadius: 8,
				borderWidth: 1,
				borderColor: ["#0ea5e9", "#2dd4bf"],
				maxBarThickness: 50,
			},
		],
	};
	if (window.cpuRamChart) {
		window.cpuRamChart.destroy();
	}
	window.cpuRamChart = new Chart(ctx, {
		type: "bar",
		data,
		options: {
			responsive: true,
			scales: {
				y: {
					beginAtZero: true,
					max: 100,
					grid: { color: grid },
					ticks: { color: text },
				},
				x: {
					grid: { display: false },
					ticks: { color: text },
				},
			},
			plugins: {
				legend: { display: false },
				title: {
					display: true,
					text: "Resource panel (CPU from Gantt; RAM heuristic)",
					color: text,
				},
			},
		},
	});
}

function setSimulateLoading(loading) {
	const btn = document.getElementById("btnSimulate");
	const sp = document.getElementById("simSpinner");
	const lbl = document.getElementById("simBtnLabel");
	if (!btn || !sp || !lbl) {
		return;
	}
	btn.disabled = loading;
	sp.classList.toggle("d-none", !loading);
	lbl.textContent = loading ? "Running…" : "Run simulation";
}

async function simulate() {
	const algorithm = document.getElementById("algorithm").value;
	const quantum = Number(document.getElementById("quantum").value || 2);
	const processes = collectProcesses();
	document.getElementById("simError").classList.add("d-none");
	setSimulateLoading(true);
	try {
		const res = await fetch("/api/simulate", {
			method: "POST",
			headers: { "Content-Type": "application/json" },
			body: JSON.stringify({ algorithm, quantum, processes }),
		});
		const data = await res.json();
		if (!res.ok) {
			throw new Error(data.error || "Simulation failed");
		}
		document.getElementById("avgWt").textContent = data.avgWaitingTime.toFixed(2);
		document.getElementById("avgTat").textContent = data.avgTurnaroundTime.toFixed(2);
		document.getElementById("makespan").textContent = data.makespan;
		document.getElementById("algoUsed").textContent = data.algorithm;
		document.getElementById("ramPct").textContent = `${data.ramUsagePercent.toFixed(1)}%`;
		document.getElementById("cpuPct").textContent = `${data.cpuUtilizationPercent.toFixed(1)}%`;
		renderGantt(data.gantt, data.makespan);
		renderMetrics(data.metrics);
		renderReadyLog(data.readyQueueLog);
		window.lastResourcePayload = { cpu: data.cpuUtilizationPercent, ram: data.ramUsagePercent };
		renderCharts(data.cpuUtilizationPercent, data.ramUsagePercent);
		showToast("Simulation complete.", "success");
	} catch (e) {
		document.getElementById("simError").textContent = e.message;
		document.getElementById("simError").classList.remove("d-none");
		showToast(e.message, "danger");
	}
	finally {
		setSimulateLoading(false);
	}
}

async function parseJsonOrText(res) {
	const text = await res.text();
	if (!text) {
		return {};
	}
	try {
		return JSON.parse(text);
	}
	catch {
		return { error: text.slice(0, 240) };
	}
}

function wireTableButtons() {
	const tbody = document.querySelector("#procTable tbody");
	tbody.addEventListener("click", async (ev) => {
		const tr = ev.target.closest("tr");
		if (!tr || !tbody.contains(tr)) {
			return;
		}
		const delBtn = ev.target.closest(".btn-del-row");
		const saveBtn = ev.target.closest(".btn-save-row");

		if (delBtn) {
			const id = tr.dataset.savedId;
			if (id) {
				const dr = await fetch(`/api/processes/${id}`, { method: "DELETE" });
				if (!dr.ok) {
					const err = await parseJsonOrText(dr);
					showToast(err.error || `Delete fail (${dr.status})`, "danger");
					return;
				}
				showToast("Delete OK.", "success");
			}
			tr.remove();
			return;
		}

		if (saveBtn) {
			const body = {
				name: tr.querySelector('[data-field="name"]').value.trim() || "Process",
				burstTime: Number(tr.querySelector('[data-field="burst"]').value || 1),
				arrivalTime: Number(tr.querySelector('[data-field="arrival"]').value || 0),
				priority: Number(tr.querySelector('[data-field="priority"]').value || 5),
			};
			const res = await fetch("/api/processes", {
				method: "POST",
				headers: { "Content-Type": "application/json", Accept: "application/json" },
				body: JSON.stringify(body),
			});
			const data = await parseJsonOrText(res);
			if (res.ok && data.id != null) {
				tr.dataset.savedId = String(data.id);
				showToast(`Save OK — id ${data.id}`, "success");
			}
			else {
				const msg = data.error || data.message || `Save fail HTTP ${res.status}`;
				showToast(msg, "danger");
				console.error("Save POST", res.status, data);
			}
		}
	});
}

// --- LIVE OS MONITOR LOGIC ---
let liveMonitorInterval = null;
let liveChartObj = null;
let isLiveMode = false;

const maxDataPoints = 30; // 30 seconds of history
const cpuHistory = Array(maxDataPoints).fill(0);
const ramHistory = Array(maxDataPoints).fill(0);
const timeLabels = Array(maxDataPoints).fill("");

function toggleMode() {
	isLiveMode = !isLiveMode;
	const simSec = document.querySelector("main.container:not(#liveMonitorSection)");
	const liveSec = document.getElementById("liveMonitorSection");
	const btn = document.getElementById("btnToggleMode");
	
	if (isLiveMode) {
		simSec.classList.add("d-none");
		liveSec.classList.remove("d-none");
		btn.innerHTML = `<i class="bi bi-cpu me-1"></i> Simulator Mode`;
		btn.classList.replace("btn-outline-info", "btn-outline-warning");
		startLiveMonitor();
	} else {
		liveSec.classList.add("d-none");
		simSec.classList.remove("d-none");
		btn.innerHTML = `<i class="bi bi-display me-1"></i> Live OS Monitor`;
		btn.classList.replace("btn-outline-warning", "btn-outline-info");
		stopLiveMonitor();
	}
}

function initLiveChart() {
	const canvas = document.getElementById("liveChart");
	const ctx = canvas.getContext("2d");
	const isDark = theme() === "dark";
	const text = isDark ? "#ffffff" : "#0f172a";
	const grid = isDark ? "rgba(255,255,255,0.1)" : "rgba(0,0,0,0.05)";
	
	const gradCpu = ctx.createLinearGradient(0, 0, 0, 300);
	gradCpu.addColorStop(0, 'rgba(14, 165, 233, 0.7)');
	gradCpu.addColorStop(1, 'rgba(14, 165, 233, 0.0)');

	const gradRam = ctx.createLinearGradient(0, 0, 0, 300);
	gradRam.addColorStop(0, 'rgba(45, 212, 191, 0.7)');
	gradRam.addColorStop(1, 'rgba(45, 212, 191, 0.0)');
	
	if (liveChartObj) {
		liveChartObj.destroy();
	}
	liveChartObj = new Chart(canvas, {
		type: "line",
		data: {
			labels: timeLabels,
			datasets: [
				{
					label: "CPU Usage (%)",
					borderColor: "#0ea5e9",
					backgroundColor: gradCpu,
					data: cpuHistory,
					fill: true,
					tension: 0.4,
					pointBackgroundColor: "#0ea5e9",
					pointBorderColor: "#fff",
					pointHoverRadius: 6
				},
				{
					label: "RAM Usage (%)",
					borderColor: "#2dd4bf",
					backgroundColor: gradRam,
					data: ramHistory,
					fill: true,
					tension: 0.4,
					pointBackgroundColor: "#2dd4bf",
					pointBorderColor: "#fff",
					pointHoverRadius: 6
				}
			]
		},
		options: {
			responsive: true,
			maintainAspectRatio: false,
			animation: { duration: 400, easing: 'easeOutQuart' },
			interaction: { mode: 'index', intersect: false },
			scales: {
				y: { beginAtZero: true, max: 100, grid: { color: grid }, ticks: { color: text, font: { weight: 'bold' } } },
				x: { grid: { display: false }, ticks: { display: false } }
			},
			plugins: { 
				legend: { labels: { color: text, font: { size: 13, weight: 'bold' } } },
				tooltip: { backgroundColor: 'rgba(0,0,0,0.8)', titleFont: { size: 14 }, bodyFont: { size: 13 } }
			}
		}
	});
}

async function fetchLiveMetrics() {
	try {
		const res = await fetch("/api/monitor/live");
		if (!res.ok) return;
		const data = await res.json();
		
		document.getElementById("liveCpuText").textContent = data.cpuLoad + "%";

		// CPU Alert: show if > 80%
		const alertBanner = document.getElementById('cpuAlertBanner');
		if (alertBanner) {
			if (data.cpuLoad > 80) {
				alertBanner.classList.remove('d-none');
			} else {
				alertBanner.classList.add('d-none');
			}
		}
		document.getElementById("liveRamText").textContent = data.usedRamGb + " GB / " + data.totalRamGb + " GB";
		document.getElementById("liveRamPct").textContent = data.ramPercent + "% Used";
		
		document.getElementById("liveNetDown").textContent = data.downloadSpeed;
		document.getElementById("liveNetUp").textContent = data.uploadSpeed;
		document.getElementById("liveDiskRead").textContent = data.diskReadSpeed;
		document.getElementById("liveDiskWrite").textContent = data.diskWriteSpeed;
		
		cpuHistory.push(data.cpuLoad);
		cpuHistory.shift();
		ramHistory.push(data.ramPercent);
		ramHistory.shift();
		
		if (!liveChartObj) initLiveChart();
		liveChartObj.update();
		
		const tbody = document.querySelector("#liveProcessTable tbody");
		tbody.innerHTML = "";
		data.topProcesses.forEach(p => {
			const tr = document.createElement("tr");
			tr.innerHTML = `<td>${escapeHtml(p.name)}</td><td>${p.pid}</td><td>${p.ram} MB</td>`;
			tbody.appendChild(tr);
		});
	} catch (e) {
		console.error("Live metrics fail", e);
	}
}

async function fetchSystemInfo() {
	try {
		const res = await fetch("/api/monitor/info");
		if (!res.ok) return;
		const info = await res.json();
		
		document.getElementById("sysModel").textContent = `${info.manufacturer} ${info.model}`;
		document.getElementById("sysOs").innerHTML = `<i class="bi bi-windows"></i> ${info.osFamily} ${info.osVersion}`;
		document.getElementById("sysCpu").innerHTML = `<i class="bi bi-cpu"></i> ${info.processorName} (${info.physicalCores} Cores, ${info.logicalCores} Threads)`;

		// Format uptime for navbar
		const totalSec = info.uptimeSeconds;
		const days = Math.floor(totalSec / 86400);
		const hrs = Math.floor((totalSec % 86400) / 3600);
		const mins = Math.floor((totalSec % 3600) / 60);
		let uptimeStr = '';
		if (days > 0) uptimeStr += `${days}d `;
		uptimeStr += `${hrs}h ${mins}m`;
		const uptimeEl = document.getElementById('navUptime');
		if (uptimeEl) uptimeEl.innerHTML = `<i class="bi bi-power me-1 text-success"></i>Uptime: ${uptimeStr}`;
	} catch (e) {
		console.error("Sys Info Fail", e);
	}
}

function startLiveMonitor() {
	initLiveChart();
	fetchSystemInfo();
	fetchLiveMetrics();
	liveMonitorInterval = setInterval(fetchLiveMetrics, 2000);
}

function stopLiveMonitor() {
	if (liveMonitorInterval) {
		clearInterval(liveMonitorInterval);
		liveMonitorInterval = null;
	}
}

document.addEventListener("DOMContentLoaded", () => {
	initThemeToggle();

	// Live Clock - updates every second using browser JS
	function updateClock() {
		const now = new Date();
		const hh = String(now.getHours()).padStart(2, '0');
		const mm = String(now.getMinutes()).padStart(2, '0');
		const ss = String(now.getSeconds()).padStart(2, '0');
		const el = document.getElementById('navClock');
		if (el) el.textContent = `${hh}:${mm}:${ss}`;
	}
	updateClock();
	setInterval(updateClock, 1000);
	document.getElementById("btnAddRow").addEventListener("click", () => addRowToTable("Chrome", 5, 0, 5));
	document.getElementById("btnSimulate").addEventListener("click", simulate);
	document.getElementById("algorithm").addEventListener("change", () => {
		const rr = document.getElementById("algorithm").value === "RR";
		document.getElementById("quantumWrap").classList.toggle("d-none", !rr);
	});
	
	const btnToggle = document.getElementById("btnToggleMode");
	if (btnToggle) btnToggle.addEventListener("click", toggleMode);

	const cpuAlertClose = document.getElementById("cpuAlertClose");
	if (cpuAlertClose) cpuAlertClose.addEventListener("click", () => {
		document.getElementById("cpuAlertBanner").classList.add("d-none");
	});
	
	wireTableButtons();
	loadSavedProcesses();
});
