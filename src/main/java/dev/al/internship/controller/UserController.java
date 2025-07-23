package dev.al.internship.controller;

import dev.al.internship.entity.ApiResponse;
import dev.al.internship.entity.ResponseUtil;
import dev.al.internship.entity.User;
import dev.al.internship.service.UserService;
import dev.al.internship.serviceImpl.UserServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserServiceImpl userService;

    @PostMapping("/changeUserRole")
    public ResponseEntity<ApiResponse<String>> changeUserRole(
            @RequestParam long userId,
            @RequestParam User.Role role) {
        try {
            String message = userService.changeUserRole(userId, role);
            return ResponseEntity.ok(ResponseUtil.success(message, null, null));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ResponseUtil.error(e.getMessage(), null));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("Gabim i brendshem " + e.getMessage(), null));
        }
    }

}
