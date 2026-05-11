package com.smartos.scheduler.service;

import org.springframework.stereotype.Service;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.hardware.HWDiskStore;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OsMonitorService {
    private final SystemInfo systemInfo = new SystemInfo();
    private final HardwareAbstractionLayer hal = systemInfo.getHardware();
    private final OperatingSystem os = systemInfo.getOperatingSystem();
    private final CentralProcessor processor = hal.getProcessor();

    private long[] prevTicks = processor.getSystemCpuLoadTicks();
    private long prevNetRxBytes = 0;
    private long prevNetTxBytes = 0;
    private long prevDiskReadBytes = 0;
    private long prevDiskWriteBytes = 0;
    private long prevTimeMs = System.currentTimeMillis();

    public Map<String, Object> getLiveMetrics() {
        Map<String, Object> metrics = new HashMap<>();

        // 1. CPU Load
        double cpuLoad = processor.getSystemCpuLoadBetweenTicks(prevTicks) * 100;
        prevTicks = processor.getSystemCpuLoadTicks();
        metrics.put("cpuLoad", Math.round(cpuLoad * 10.0) / 10.0);

        // 2. RAM Usage
        GlobalMemory memory = hal.getMemory();
        long totalMemory = memory.getTotal();
        long availableMemory = memory.getAvailable();
        long usedMemory = totalMemory - availableMemory;
        double ramPercent = ((double) usedMemory / totalMemory) * 100;
        metrics.put("ramPercent", Math.round(ramPercent * 10.0) / 10.0);
        metrics.put("totalRamGb", Math.round((totalMemory / 1.073e+9) * 10.0) / 10.0);
        metrics.put("usedRamGb", Math.round((usedMemory / 1.073e+9) * 10.0) / 10.0);

        // 3. Top Processes by Memory (Grouped by Name)
        List<OSProcess> processes = os.getProcesses();
        Map<String, Long> aggregatedRam = new HashMap<>();
        Map<String, Integer> aggregatedPid = new HashMap<>();
        
        for (OSProcess p : processes) {
            String name = p.getName().replace(".exe", "");
            aggregatedRam.merge(name, p.getResidentSetSize(), Long::sum);
            aggregatedPid.putIfAbsent(name, p.getProcessID());
        }

        List<Map<String, Object>> topProcesses = aggregatedRam.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("name", entry.getKey());
                    map.put("pid", aggregatedPid.get(entry.getKey()));
                    map.put("ram", entry.getValue() / (1024 * 1024)); // MB
                    return map;
                })
                .collect(Collectors.toList());
        
        metrics.put("topProcesses", topProcesses);

        // 4. Network and Disk I/O Speeds
        long currentNetRx = 0, currentNetTx = 0;
        for (NetworkIF net : hal.getNetworkIFs()) {
            net.updateAttributes();
            currentNetRx += net.getBytesRecv();
            currentNetTx += net.getBytesSent();
        }

        long currentDiskRead = 0, currentDiskWrite = 0;
        for (HWDiskStore disk : hal.getDiskStores()) {
            disk.updateAttributes();
            currentDiskRead += disk.getReadBytes();
            currentDiskWrite += disk.getWriteBytes();
        }

        long currentTimeMs = System.currentTimeMillis();
        double timeDeltaS = (currentTimeMs - prevTimeMs) / 1000.0;
        if (timeDeltaS <= 0) timeDeltaS = 1.0;

        double downloadKbps = ((currentNetRx - prevNetRxBytes) / timeDeltaS) / 1024.0;
        double uploadKbps = ((currentNetTx - prevNetTxBytes) / timeDeltaS) / 1024.0;
        double diskReadKbps = ((currentDiskRead - prevDiskReadBytes) / timeDeltaS) / 1024.0;
        double diskWriteKbps = ((currentDiskWrite - prevDiskWriteBytes) / timeDeltaS) / 1024.0;

        if (prevNetRxBytes > 0) { // Avoid spike on first load
            metrics.put("downloadSpeed", Math.round(Math.max(0, downloadKbps)));
            metrics.put("uploadSpeed", Math.round(Math.max(0, uploadKbps)));
            metrics.put("diskReadSpeed", Math.round(Math.max(0, diskReadKbps)));
            metrics.put("diskWriteSpeed", Math.round(Math.max(0, diskWriteKbps)));
        } else {
            metrics.put("downloadSpeed", 0);
            metrics.put("uploadSpeed", 0);
            metrics.put("diskReadSpeed", 0);
            metrics.put("diskWriteSpeed", 0);
        }

        prevNetRxBytes = currentNetRx;
        prevNetTxBytes = currentNetTx;
        prevDiskReadBytes = currentDiskRead;
        prevDiskWriteBytes = currentDiskWrite;
        prevTimeMs = currentTimeMs;

        return metrics;
    }

    public Map<String, Object> getSystemInfo() {
        Map<String, Object> info = new HashMap<>();
        
        info.put("osFamily", os.getFamily());
        info.put("osVersion", os.getVersionInfo().getVersion());
        
        var compSystem = hal.getComputerSystem();
        info.put("manufacturer", compSystem.getManufacturer());
        info.put("model", compSystem.getModel());
        
        info.put("processorName", processor.getProcessorIdentifier().getName());
        info.put("logicalCores", processor.getLogicalProcessorCount());
        info.put("physicalCores", processor.getPhysicalProcessorCount());

        // System uptime in seconds
        info.put("uptimeSeconds", os.getSystemUptime());
        
        return info;
    }
}
