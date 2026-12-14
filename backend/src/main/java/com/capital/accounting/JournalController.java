package com.capital.accounting;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JournalController {
    private final JournalMapper mapper;

    public JournalController(JournalMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping("/api/journals")
    List<JournalRow> find(@RequestParam(required = false) Long contractId) {
        return mapper.find(contractId);
    }
}
