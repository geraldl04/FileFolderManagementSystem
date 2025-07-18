package dev.al.internship.controller;

import dev.al.internship.dtos.PermissionDto;
import dev.al.internship.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/permissions")
@RequiredArgsConstructor
public class PermissionController {


    private final PermissionService permissionService;

    @PostMapping("/requestPermission")
    public ResponseEntity<?> requestPermission(@RequestBody PermissionDto dto) {
        return permissionService.requestPermission(dto);
    }

    @PostMapping("/handlePermissions")
    public ResponseEntity<?> handlePermissions(@RequestParam Long id, @RequestParam String action) {
        return permissionService.handlePermissions(id, action);
    }

    @GetMapping("/myRequests")
    public ResponseEntity<?> myRequests() {
        return permissionService.getMyRequests();
    }

    @GetMapping("/myPermissionsToHandle")
    public ResponseEntity<?> myPermissionsToHandle() {
        return permissionService.getPermissionsToHandle();
    }


}
