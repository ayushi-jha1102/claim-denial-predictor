package com.claimdenial.controller;

import com.claimdenial.rules.SyntheticCodeCatalog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ReferenceController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/reference/codes")
    public Map<String, Object> codes() {
        return Map.of(
                "insurer", SyntheticCodeCatalog.INSURER_NAME,
                "procedures", SyntheticCodeCatalog.PROCEDURES,
                "diagnoses", SyntheticCodeCatalog.DIAGNOSES
        );
    }
}
