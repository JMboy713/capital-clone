package com.capital.external;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExternalLogController {
    private final ExternalLogMapper mapper;

    public ExternalLogController(ExternalLogMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping("/api/external-calls")
    List<ExternalCallLog> recent() {
        return mapper.recent();
    }
}
