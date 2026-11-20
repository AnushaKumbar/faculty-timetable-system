package com.team13.timetable.e3.service;

import com.team13.timetable.e3.domain.ValidationReport;

public record PublishContext(ValidationReport combinedValidation, boolean validationFresh,
                             boolean allYearsSubmitted, boolean anyYearNeedsRevalidation,
                             boolean hodApprovalPresent) {
}
