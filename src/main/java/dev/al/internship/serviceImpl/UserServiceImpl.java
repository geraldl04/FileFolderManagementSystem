package dev.al.internship.serviceImpl;

import dev.al.internship.dtos.RegisterRequest;
import dev.al.internship.entity.User;
import dev.al.internship.repository.UserRepository;
import dev.al.internship.service.EmailService;
import dev.al.internship.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl implements UserService {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    public String register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already registered.");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(User.Role.USER);

        userRepository.save(user);

        emailService.sendEmail(
                "U regjistrua nje user i ri\n",
                "Username i user eshte : "
                        + user.getUsername() + "\nEmail: " + user.getEmail()
        );

        return "User u regjistrua me sukses";
    }
}
