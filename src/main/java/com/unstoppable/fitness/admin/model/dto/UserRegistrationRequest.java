package com.unstoppable.fitness.admin.model.dto;

public record UserRegistrationRequest(String email, String password,
                                      String firstName, String lastName,
                                      String phone) {}
