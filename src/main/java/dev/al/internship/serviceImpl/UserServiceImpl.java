package dev.al.internship.serviceImpl;

import dev.al.internship.dtos.RegisterRequest;
import dev.al.internship.entity.User;
import dev.al.internship.repository.UserRepository;
import dev.al.internship.service.EmailService;
import dev.al.internship.service.UserService;
import dev.al.internship.security.SecurityUtil ;


import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    public String register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Ky email ekziston.");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        if (userRepository.count() == 0) {
            user.setRole(User.Role.ADMIN);
        } else {
            user.setRole(User.Role.USER);
        }


        userRepository.save(user);

        List<User> admins = userRepository.findAllByRole(User.Role.ADMIN);
    if(admins.size() > 0) {
        for (User admin : admins) {
            emailService.sendEmail(
                    admin.getEmail(),
                    "U regjistrua nje user i ri",
                    "Username i user eshte : " + user.getUsername() + "\nEmail: " + user.getEmail()

            );
        }
    }

        return "User u regjistrua me sukses";
    }
//ideja vetem admini kryesor nuk mund te ndryshohet , nje user mund te behetr admin nga admini
    //kryesor dhe adminat e tjere , por nje admin nuk mund te behet user nga adminat e tjere vetem
    //nga admini kryesor
    public String changeUserRole(Long userId, User.Role newRole) {
        if (userId == null || userId < 0) {
            throw new IllegalArgumentException("Ky id nuk eshte i sakte.");
        }
        if (userId == 1L) {
            return "Roli i user-it me id 1 nuk mund te ndryshohet sepse eshte admini kryesor";
        }
        User currentUser = SecurityUtil.getCurrentUser();
        if (currentUser == null) {
            throw new AccessDeniedException("User jo i autentikuar");
        }

        if (currentUser.getRole() != User.Role.ADMIN) {
            return "Ju nuk jeni admin, nuk mund të ndryshoni rolin e user-ave.";
        }

        User user = userRepository.findById(userId).orElse(null);

        if (user == null ) {
            return "Nuk u gjet user me kete id: " + userId;
        }
        if(currentUser.getId()!=1 && user.getRole()==User.Role.ADMIN && newRole==User.Role.USER){
            return "Ju nuk jeni admin kryesor , nuk mund te ndryshoni rolin e nje admini ne user" ;
        }

        String roliIVjeter = user.getRole().toString();
        if (user.getRole() == newRole) {
            return "User " + user.getUsername() + " ka tashme rolin " + newRole;
        }

        user.setRole(newRole);
        userRepository.save(user);
        return "Roli i user " + user.getUsername() + " u ndryshua nga "+ roliIVjeter + " ne " + newRole;
    }

}
