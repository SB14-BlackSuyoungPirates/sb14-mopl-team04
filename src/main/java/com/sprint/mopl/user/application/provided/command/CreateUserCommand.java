package com.sprint.mopl.user.application.provided.command;

public record CreateUserCommand(String name, String email, String password) {}
