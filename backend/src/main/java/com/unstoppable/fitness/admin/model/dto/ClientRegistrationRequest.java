package com.unstoppable.fitness.admin.model.dto;

public record ClientRegistrationRequest(String email, String password,
                                        String firstName, String lastName,
                                        String phone, String emergencyContact) {}
