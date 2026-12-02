package com.dbfinalproject.model;

import java.time.LocalDateTime;

public record UserResponse(
    int user_id,
    String email,
    String username,
    LocalDateTime created_at
) {
    public static UserResponse fromUser(User user) {
        return new UserResponse(
            user.userId(),
            user.email(),
            user.username(),
            user.createdAt()
        );
    }
}
