package com.capital.workflow;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public final class WorkRequests {
    private WorkRequests() {
    }

    /** 오늘부터 days일 안에 납입일이 오는 회차의 청구서를 발행한다. */
    public record BillInput(@Min(0) @Max(62) int days) {
    }

    public record NoteInput(@NotNull @Pattern(regexp = "PHONE|MESSAGE|LETTER|VISIT") String method,
            @NotBlank @Size(max = 1000) String content, LocalDate promisedDate) {
    }
}
