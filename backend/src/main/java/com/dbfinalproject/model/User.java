package com.dbfinalproject.model;

import java.time.LocalDateTime;

public record User(
    int userId,
    String email,
    String password,
    String username,
    LocalDateTime createdAt
) {}
