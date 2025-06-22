package dev.al.internship.serviceImpl;

import dev.al.internship.entity.CustomUserDetails;
import dev.al.internship.entity.User;
import dev.al.internship.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;



    @Service
    public class CustomUserDetailsServiceImpl implements UserDetailsService {
        //perdoret si klase gjate loginit , thirret nga vete spring merr te dhenat e nje useri nga databaza dhe nese gjendet ju ben wrap
        //ne nje CustomUserDetails , dhe pastaj spring automatikisht , e ruan si authentication object , bazuar ne SecurityContext
        @Autowired
        private final UserRepository userRepository;

        public CustomUserDetailsServiceImpl(UserRepository userRepo) {
            this.userRepository = userRepo;
        }
       // @Override
        //po perdor email meqe do jete unik
        //po me dikllte nje error me perpara prandaj e bana kshtu qe te printoj stack trace
        @Override
        public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
            try {
                Optional<User> userOpt = userRepository.findByEmail(email);
                User user = userOpt.orElseThrow(() -> new UsernameNotFoundException("Uuser me email nuk u gjet : " + email));
                return new CustomUserDetails(user);
            } catch (UsernameNotFoundException ex) {
                ex.printStackTrace();
                throw ex;
            }
        }
    }


