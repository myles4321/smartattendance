package com.smartattendance.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateSessionRequest(@NotNull LocalDate classDate) {}
