package com.bib.assignment3.dto;

import java.time.Instant;

public record TaskImportSummary(Integer id, String fileName, Instant importedAt, int taskCount) {
}
