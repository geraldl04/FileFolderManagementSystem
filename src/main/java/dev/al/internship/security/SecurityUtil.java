package dev.al.internship.security;

import dev.al.internship.entity.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class SecurityUtil {

    //te marr id e userit qe ta perdor te loget dhe tmos perseris kod perhere
    public static Long getCurrentUserId() {
        //ruhet ne security context holder
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
//duke qene se tek doFilter si principal kam vendosur customuserdetials do e bej keshtu
        Object principal = authentication.getPrincipal();
        if (principal instanceof CustomUserDetails) {
            return ((CustomUserDetails) principal).getUserEntity().getId();
        }

        return null;
    }
}
