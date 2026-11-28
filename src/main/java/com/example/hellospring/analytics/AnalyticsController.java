package com.example.hellospring.analytics;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/analytics")
public class AnalyticsController {
    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/top")
    public List<AnalyticsService.PopularContent> top(@RequestParam(defaultValue = "10") int limit) {
        return analytics.top(Math.min(Math.max(limit, 1), 100));
    }

    @ExceptionHandler(AnalyticsService.AnalyticsUnavailableException.class)
    ResponseEntity<Map<String, String>> unavailable(AnalyticsService.AnalyticsUnavailableException failure) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "5")
                .body(Map.of("error", failure.getMessage()));
    }
}
