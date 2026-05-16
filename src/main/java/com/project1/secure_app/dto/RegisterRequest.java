package com.project1.secure_app.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(
    @NotBlank @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Alphanumeric only")
    String username,

    @NotBlank @Size(min = 8, max = 128)
    String password
) {}