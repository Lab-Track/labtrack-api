package com.labtrack.labtrack.dto;

import com.labtrack.labtrack.model.UserRole;

public record TechnicianResponse(
        Long id,
        String name,
        String email,
        UserRole role) {
}
