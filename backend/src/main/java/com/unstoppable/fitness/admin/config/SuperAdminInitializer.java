package com.unstoppable.fitness.admin.config;

import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.model.SuperAdminProperties;
import com.unstoppable.fitness.admin.repo.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SuperAdminInitializer implements ApplicationRunner {

    /**
        This class is used to seed Super admin from config to DB
    */

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SuperAdminProperties props;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        /*
         * If user already exists in DB simply return
        */
        if (userRepository.findByEmail(props.email()).isPresent()) {
            return; // already seeded, don't overwrite
        }

        /*
         * If Super Admin not present in DB,
         * copy super admin to DB
        */
        User user = User.builder()
                .email(props.email())
                .password(passwordEncoder.encode(props.password()))
                .phone("8766224012")
                .firstName("Super")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .mustChangePassword(false)
                .build();
        userRepository.save(user);
    }
}
