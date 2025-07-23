package dev.al.internship.security;

import dev.al.internship.entity.CustomUserDetails;
import dev.al.internship.entity.File;
import dev.al.internship.entity.Folder;
import dev.al.internship.entity.User;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;


@RequiredArgsConstructor
public class SecurityUtil {

//    private static  FileRepository fileRepository;
//    private static FolderRepository folderRepository;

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

    public static User.Role getCurrentUserRole() {
        User user = getCurrentUser();
        if (user == null) {
            new IllegalStateException("Nuk jeni i autentikuar.").printStackTrace();
            throw new IllegalStateException("Nuk jeni i autentikuar.");
        }
        return user.getRole();
    }
    public static boolean isCurrentUserAdmin() {
        User.Role role = getCurrentUserRole();
        return role == User.Role.ADMIN;
    }

    public static User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() &&
                authentication.getPrincipal() instanceof CustomUserDetails customUserDetails) {
            return customUserDetails.getUserEntity();
        }
        return null;
    }

//    public static User getPronari(Long targetId, String targetType) {
//        if(targetType.toLowerCase().equals("file")) {
//            File file = fileRepository.findById(targetId).get();
//            if(file != null) {
//                return file.getCreatedBy() ;
//            }
//        }else {
//            Folder folder = folderRepository.findById(targetId).get();
//            if(folder != null) {
//                return folder.getCreatedBy() ;
//            }
//        }
//        return null;
//    }
}
