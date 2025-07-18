package dev.al.internship.controller;

import dev.al.internship.dtos.AuthResponse;
import dev.al.internship.dtos.LoginRequest;
import dev.al.internship.dtos.RegisterRequest;
import dev.al.internship.entity.CustomUserDetails;
import dev.al.internship.entity.User;
import dev.al.internship.repository.UserRepository;
import dev.al.internship.security.JwtUtil;
import dev.al.internship.service.UserService;
import dev.al.internship.serviceImpl.UserServiceImpl;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

//@RestController
//@RequestMapping("/api/auth")
//public class AuthController {

//    @Autowired
//    private AuthenticationManager authenticationManager;
//
//    @Autowired
//    private JwtUtil jwtUtil;
//
//    @PostMapping("/login")
//    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest) {
//        try {
//            Authentication authentication = authenticationManager.authenticate(
//                    new UsernamePasswordAuthenticationToken(loginRequest.getEmail(), loginRequest.getPassword()));
//
//            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
//            String jwt = jwtUtil.generateToken(userDetails.getUsername());
//
//            return ResponseEntity.ok(new AuthResponse(jwt));
//        } catch (Exception e) {
//            // For debugging: print or log the exception
//            e.printStackTrace();
//            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid email or password");
//        }
//    }

    @RestController
    @RequestMapping("/api/auth")
    public class AuthController {


        @Autowired
        private JwtUtil jwtUtil;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private UserServiceImpl userService;

        @Autowired
        private PasswordEncoder passwordEncoder;


        @PostMapping("/register")
        public ResponseEntity<?> register(@RequestBody @Valid RegisterRequest request) {
            if (userRepository.findByEmail(request.getEmail()).isPresent()) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Ky email ekziston");
            }

            userService.register(request);
            return ResponseEntity.status(HttpStatus.CREATED).body("Perdoruesi u regjistrua me sukses");
        }


        @Autowired
        private AuthenticationManager authenticationManager;

//        @PostMapping("/login")
//        public ResponseEntity<?> login(@RequestBody @Valid LoginRequest request) {
//            try {
//                Authentication auth = authenticationManager.authenticate(
//                        new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
//                );
//
//                // Just return a dummy response for now
//                return ResponseEntity.ok("Login successful.");
//            } catch (Exception e) {
//                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid credentials");
//            }
//        }

        @PostMapping("/login")
        public ResponseEntity<?> login(@RequestBody @Valid LoginRequest request) {
            try {


                Authentication auth = authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
                );

                User user = ((CustomUserDetails) auth.getPrincipal()).getUserEntity();
                String jwt = jwtUtil.generateToken(user.getEmail());

                return ResponseEntity.ok(new AuthResponse(jwt));
            } catch (Exception e) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Kredencialet e vendosura jan gabim");
            }
        }
    }

