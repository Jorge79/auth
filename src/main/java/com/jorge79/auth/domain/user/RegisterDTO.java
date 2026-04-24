package com.jorge79.auth.domain.user;

public record RegisterDTO(String login, String password, UserRole role) {
}