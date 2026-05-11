package com.smartos.scheduler.controller;

import com.smartos.scheduler.service.OsMonitorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api/monitor")
public class OsMonitorController {

    @Autowired
    private OsMonitorService monitorService;

    @GetMapping("/live")
    public Map<String, Object> getLiveMetrics() {
        return monitorService.getLiveMetrics();
    }

    @GetMapping("/info")
    public Map<String, Object> getSystemInfo() {
        return monitorService.getSystemInfo();
    }
}
