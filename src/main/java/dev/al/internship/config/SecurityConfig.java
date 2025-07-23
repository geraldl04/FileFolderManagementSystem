package dev.al.internship.config;


import dev.al.internship.security.JwtFilter;

import dev.al.internship.serviceImpl.CustomUserDetailsServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private final CustomUserDetailsServiceImpl userDetailsService;

    @Autowired
    private JwtFilter jwtFilter ;

    public SecurityConfig(CustomUserDetailsServiceImpl userDetailsService) {
        this.userDetailsService = userDetailsService;
    }
//cafr du te arrij per tokenin . di qe nje filter i spring security eshte Uuser pasword authentication by default ,
    //ajo qe du eshte qe ky filter te aktivvizohet i dyti dhe filteri i pare te jete per jwtToken , pasi tokeni te verifikohet
    //si filteri i pare do i dergoje kerkese upaf dhe i thote qe jam i verifikuar dhe lere userin te vazhdoje punen
    @Bean

    //definon spring security duke zevendesuar WebSecurityConfigurerAdapter , i  thot springun mos vazhdo me security by default por
    //ndiq kete
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/auth/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/file/upload", "/file/uploadToPath", "/file/rename",

                                "/file/download", "/file/save", "/folder/create", "/folder/rename",
                                "/folder/move", "/file/move" , "/file/version").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/file/delete", "/folder/delete").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
//nuk do krijohet session , jwt do identifikoje userin ne cdo kersese
                //stateless nuk ruan session pra nuk "mban mend kush je "
                .sessionManagement(sess -> sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //cross site request forgery , nqs per ndonje arsye kerkesa vjen me te njejten session id qwe un mund te kem
                //por vjen nga nje cross site mos e lejo , ket ben csrf
                .csrf(AbstractHttpConfigurer::disable)
                .authenticationProvider(daoAuthenticationProvider())
                .addFilterBefore(jwtFilter , UsernamePasswordAuthenticationFilter.class) ;

        return http.build();
    }
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
 //aktivizohet ne login
    //verifikon kredencialet e userit gjate loginit , x
    //pa kete me jepte runtime exceptions epse behej nje thirrje rekursive e Authentiaction manager
    //jane disa autentication providers nje nga ato qe ka lidhje me databazen este DaoAuthProvider


    //kur kerkesa dergohet , objekti i autentikimit shkon ne server dhe dicka qe quhet authentication manager , thrret aut provider
    //by default auth manager handles these
    //me jep nje warn ne log sepse kur e implementoj ket spring ma len mu controllin e autentikimit
    //nuk e perdor me userdetailsservice per username.password
    @Bean
    public DaoAuthenticationProvider daoAuthenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

//    @Bean
//    public DaoAuthenticationProvider daoAuthenticationProvider() {
//        return new DaoAuthenticationProvider(userDetailsService);
//    }
}


