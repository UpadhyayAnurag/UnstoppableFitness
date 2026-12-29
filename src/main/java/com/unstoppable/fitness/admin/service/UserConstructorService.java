package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.UserAccountAlreadyExistsException;
import com.unstoppable.fitness.admin.model.ClientProfile;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.ClientRegistrationRequest;
import com.unstoppable.fitness.admin.model.dto.UserRegistrationRequest;

import com.unstoppable.fitness.admin.repo.ClientProfileRepository;
import com.unstoppable.fitness.admin.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserConstructorService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ClientProfileRepository clientProfileRepository;


    public User buildAdmin(User user) {
        user = User.builder()
                .email(user.getEmail())
                .password(passwordEncoder.encode(user.getPassword()))
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(Role.ADMIN)
                .phone(user.getPhone())
                .isAccountNonExpired(true)
                .isEnabled(true)
                .mustChangePassword(true)
                .createdAt(System.currentTimeMillis())
                .build();
        try{
            return userRepository.save(user);
        }catch(DataIntegrityViolationException e){
            throw new UserAccountAlreadyExistsException("User already exists with this email");
        }
    }


    @Transactional
    public User buildClient(ClientRegistrationRequest request) {
        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .firstName(request.firstName())
                .lastName(request.lastName())
                .role(Role.CLIENT)
                .phone(request.phone())
                .isAccountNonExpired(true)
                .isEnabled(true)
                .mustChangePassword(null) // for now client don't require password change
                .createdAt(System.currentTimeMillis())
                .build();

        ClientProfile clientProfile1 = ClientProfile.builder()
                .user(user)
                .emergencyContact(request.emergencyContact())
                .build();

        try{
            User savedUser = userRepository.save(user);
            ClientProfile savedProfile = clientProfileRepository.save(clientProfile1);
            return savedUser;
        }
        catch (DataIntegrityViolationException e){
            throw new UserAccountAlreadyExistsException("User already exists with this email");
        }
    }

    public User buildOpsUser(UserRegistrationRequest request) {
        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .firstName(request.firstName())
                .lastName(request.lastName())
                .role(Role.OPS)
                .phone(request.phone())
                .isAccountNonExpired(true)
                .isEnabled(true)
                .mustChangePassword(true)
                .createdAt(System.currentTimeMillis())
                .build();
        try{
            return userRepository.save(user);
        }catch(DataIntegrityViolationException e){
            throw new UserAccountAlreadyExistsException("User already exists with this email");
        }
    }
}
