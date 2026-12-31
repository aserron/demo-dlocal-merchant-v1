package com.dlocal.simulator.web;

import com.dlocal.simulator.model.SimulatorConfig;
import com.dlocal.simulator.service.SimulatorEngine;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;

@RestController
public class SimulatorController {
    private final SimulatorEngine engine;

    public SimulatorController(SimulatorEngine engine) {
        this.engine = engine;
    }

    @GetMapping("/api/stats")
    public Map<String, Object> stats() {
        return engine.snapshot();
    }

    @PostMapping("/api/start")
    public Map<String, Object> start(@RequestBody(required = false) SimulatorConfig config) {
        engine.start(config);
        return engine.snapshot();
    }

    @PostMapping("/api/stop")
    public Map<String, Object> stop() {
        engine.stop();
        return engine.snapshot();
    }

    @PostMapping("/api/burst")
    public Map<String, Object> burst(@RequestParam(value = "count", defaultValue = "20") int count,
                                     @RequestBody(required = false) SimulatorConfig config) {
        engine.burst(count, config);
        return Collections.singletonMap("queued", count);
    }

    @PostMapping("/api/refresh-statuses")
    public Map<String, Object> refreshStatuses() {
        return Collections.singletonMap("checked", engine.refreshStatuses());
    }

    @GetMapping("/api/balances")
    public Map<String, Object> balances() {
        return engine.fetchBalances();
    }

    @PostMapping("/api/reset")
    public Map<String, Object> reset() {
        engine.reset();
        return engine.snapshot();
    }
}
